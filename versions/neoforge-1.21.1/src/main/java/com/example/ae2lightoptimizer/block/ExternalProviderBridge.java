package com.example.ae2lightoptimizer.block;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import appeng.helpers.patternprovider.PatternContainer;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.parts.AEBasePart;
import com.example.ae2lightoptimizer.crafting.BroadcastDispatchContext;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.EndpointKey;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import com.example.ae2lightoptimizer.crafting.BroadcastFamily;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import com.example.ae2lightoptimizer.mixin.PatternProviderLogicInvoker;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.security.IActionHost;
import appeng.api.parts.IPartHost;
import appeng.me.helpers.IGridConnectedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Discovers every pattern-provider-like node on the ME grid (vanilla AE2 and compatibility-matrix
 * addons including ExtendedAE, ExtendedAE+, AdvancedAE, AE2CS, AE2LT, NeoECO, NeoECO Prototype,
 * Data Energistics, OmniSequence, AE2VE, GravityTech, and Loop Factory) and dispatches broadcasted
 * patterns safely without mutating the target's permanent pattern inventory.
 */
final class ExternalProviderBridge {
    record DiscoveredProvider(
            EndpointKey key,
            String displayName,
            String iconItemId,
            String machineKey,
            boolean online,
            Object owner,
            ICraftingProvider provider,
            PatternProviderLogic logic,
            BroadcastFamily family) {
        boolean accepts(IPatternDetails pattern) {
            return pattern != null && family.accepts(BroadcastFamily.recipe(pattern.getClass().getName()));
        }

        MachineTargets targets() {
            return machineTargets(this);
        }
    }

    record MachineTargets(String names, String ids, PatternContainerGroup single) {
        static final MachineTargets EMPTY = new MachineTargets("", "", null);
    }

    // Resolve actual output faces even if the player has renamed the provider.
    private static MachineTargets machineTargets(DiscoveredProvider tp) {
        var be = resolveBlockEntity(tp.owner());
        if (be == null || be.getLevel() == null || be.isRemoved()) return MachineTargets.EMPTY;
        var groups = new LinkedHashSet<PatternContainerGroup>();
        var names = new LinkedHashSet<String>();
        var ids = new LinkedHashSet<String>();
        boolean complete = true;
        try {
            Iterable<?> sides = null;
            if (tp.logic() != null && !(HubCrafting.isHubManagedProvider(be) && HubCrafting.structure(be) != null)) {
                sides = ((PatternProviderLogicInvoker)(Object) tp.logic()).ae2lpt$activeSides();
            } else if (tp.family() == BroadcastFamily.ADVANCED) {
                var method = ADV_ACTIVE_SIDES.get(tp.provider().getClass()).orElse(null);
                if (method != null) sides = (Iterable<?>) method.invoke(tp.provider());
            }
            if (sides != null) {
                for (var side : sides) {
                    if (!(side instanceof Direction dir)) continue;
                    var pos = be.getBlockPos().relative(dir);
                    if (!be.getLevel().hasChunkAt(pos)) {
                        complete = false;
                        continue;
                    }
                    var group = PatternContainerGroup.fromMachine(be.getLevel(), pos, dir.getOpposite());
                    if (group != null && !group.equals(PatternContainerGroup.nothing())) groups.add(group);
                }
            } else {
                var ae2mmGroup = Ae2mmBroadcastBridge.machineGroup(tp.owner());
                if (ae2mmGroup != null) {
                    groups.add(ae2mmGroup);
                } else {
                    var container = tp.owner() instanceof PatternContainer pc ? pc
                            : tp.provider() instanceof PatternContainer pc ? pc : null;
                    var group = container == null ? null : container.getTerminalGroup();
                    if (group != null && group.icon() != null && !group.equals(PatternContainerGroup.nothing())
                            && (tp.family().needsMachineId() || !group.icon().getId().toString().equals(tp.iconItemId()))) groups.add(group);
                }
            }
            for (var group : groups) {
                if (group.name() != null) names.add(group.name().getString());
                if (group.icon() != null) ids.add(group.icon().getId().toString());
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return MachineTargets.EMPTY;
        }
        return new MachineTargets(String.join(" / ", names), String.join(" ", ids),
                complete && groups.size() == 1 && !names.isEmpty() ? groups.iterator().next() : null);
    }

    private static final ConcurrentHashMap<String, Optional<ResourceKey<Level>>> DIMENSION_KEYS =
            new ConcurrentHashMap<>();

    private static ResourceKey<Level> dimensionKey(String dimId) {
        return DIMENSION_KEYS.computeIfAbsent(dimId, id -> {
            var rl = ResourceLocation.tryParse(id);
            return rl == null ? Optional.empty() : Optional.of(ResourceKey.create(Registries.DIMENSION, rl));
        }).orElse(null);
    }

    private static final ClassValue<Optional<Method>> ADV_ACTIVE_SIDES = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            try {
                Method m = type.getDeclaredMethod("getActiveSides");
                m.setAccessible(true);
                return Optional.of(m);
            } catch (NoSuchMethodException | LinkageError ignored) {
                return Optional.empty();
            }
        }
    };

    private static final ClassValue<Optional<Method>> AE2VE_STARWEB_GETTER = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            try {
                return Optional.of(type.getMethod("starwebController"));
            } catch (NoSuchMethodException | LinkageError ignored) {
                return Optional.empty();
            }
        }
    };

    private static final ClassValue<Optional<Method>> AE2VE_CONTROLLER_GETTER = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            try {
                return Optional.of(type.getMethod("controller"));
            } catch (NoSuchMethodException | LinkageError ignored) {
                return Optional.empty();
            }
        }
    };

    private static final ClassValue<Optional<Method>> AE2VE_IS_STELLAR = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            try {
                return Optional.of(type.getMethod("isStellar"));
            } catch (NoSuchMethodException | LinkageError ignored) {
                return Optional.empty();
            }
        }
    };

    private static final ClassValue<Optional<Method>> MEK_MODE_IS_INTERFACE_ONLY = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            return findNoArgMethod(type, "isInterfaceOnly");
        }
    };

    private static final ClassValue<Optional<Method>> MEK_MODE_IS_OUTPUT = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            return findNoArgMethod(type, "isOutputInterface");
        }
    };

    private static final ClassValue<Optional<Method>> MEK_STATIC_MODE_OF = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            try {
                Class<?> api = Class.forName("com.beipuo.mekenergistics.blockentity.api.MeAeMachine",
                        false, type.getClassLoader());
                if (!api.isAssignableFrom(type)) return Optional.empty();
                Method m = api.getMethod("modeOf", api);
                m.setAccessible(true);
                return Optional.of(m);
            } catch (ClassNotFoundException | NoSuchMethodException | LinkageError ignored) {
                return Optional.empty();
            }
        }
    };

    private static BroadcastFamily familyOf(Object owner, ICraftingProvider provider) {
        String type = owner.getClass().getName();
        try {
            if (type.equals("dev.ae2virtualexecutor.content.StellarPortEntity")) {
                var sw = AE2VE_STARWEB_GETTER.get(owner.getClass()).orElse(null);
                if (sw != null && sw.invoke(owner) != null) return BroadcastFamily.STARWEB;
                var ctrl = AE2VE_CONTROLLER_GETTER.get(owner.getClass()).orElse(null);
                return (ctrl == null || ctrl.invoke(owner) == null)
                        ? BroadcastFamily.UNKNOWN : BroadcastFamily.VIRTUAL;
            }
            if (type.equals("dev.ae2virtualexecutor.content.DeviceEntity")) {
                var stellar = AE2VE_IS_STELLAR.get(owner.getClass()).orElse(null);
                return (stellar != null && Boolean.FALSE.equals(stellar.invoke(owner)))
                        ? BroadcastFamily.VIRTUAL : BroadcastFamily.UNKNOWN;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return BroadcastFamily.UNKNOWN;
        }
        var ae2mmFamily = Ae2mmBroadcastBridge.familyOf(owner);
        if (ae2mmFamily != null) return ae2mmFamily;
        var family = BroadcastFamily.provider(type);
        if (family == BroadcastFamily.UNKNOWN) family = BroadcastFamily.provider(provider.getClass().getName());
        if (family == BroadcastFamily.UNKNOWN
                && (MEK_UPGRADE_OWNER.get(owner.getClass()) || MEK_UPGRADE_OWNER.get(provider.getClass()))) {
            return BroadcastFamily.REGISTERED;
        }
        return family;
    }

    private static final ClassValue<Boolean> MEK_UPGRADE_OWNER = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return implementsAnyInterface(type,
                    "com.beipuo.mekenergistics.blockentity.api.MeAeMachine",
                    "com.beipuo.mekenergistics.blockentity.api.MePatternIoOwner");
        }
    };

    private static final ClassValue<Optional<Method>> MEK_MODE_GETTER = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            return findNoArgMethod(type, "getMeMachineMode");
        }
    };

    private static final ClassValue<Optional<Method>> MEK_SUPPORT_GETTER = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            var getter = findNoArgMethod(type, "getPatternAeSupport");
            return getter.isPresent() ? getter : findNoArgMethod(type, "getRecipeAeSupport");
        }
    };

    private static final ClassValue<Optional<Field>> MEK_SUPPORT_PATTERNS = new ClassValue<>() {
        @Override
        protected Optional<Field> computeValue(Class<?> type) {
            return findSupportCollectionField(type, "patterns", List.class);
        }
    };

    private static final ClassValue<Optional<Field>> MEK_SUPPORT_PATTERN_LOOKUP = new ClassValue<>() {
        @Override
        protected Optional<Field> computeValue(Class<?> type) {
            return findSupportCollectionField(type, "patternLookup", Set.class);
        }
    };

    private static final ClassValue<Optional<Field>> MEK_SUPPORT_PATTERN_DEFS = new ClassValue<>() {
        @Override
        protected Optional<Field> computeValue(Class<?> type) {
            return findSupportCollectionField(type, "patternDefinitions", Set.class);
        }
    };

    private static Optional<Field> findSupportCollectionField(Class<?> type, String name, Class<?> expected) {
        for (Class<?> cur = type; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            try {
                Field f = cur.getDeclaredField(name);
                if (expected.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    return Optional.of(f);
                }
            } catch (NoSuchFieldException | LinkageError ignored) {
            }
        }
        return Optional.empty();
    }

    private static Optional<Method> findNoArgMethod(Class<?> type, String methodName) {
        var visited = Collections.newSetFromMap(new IdentityHashMap<Class<?>, Boolean>());
        var queue = new ArrayList<Class<?>>();
        queue.add(type);
        for (int i = 0; i < queue.size(); i++) {
            Class<?> cur = queue.get(i);
            if (cur == null || cur == Object.class || !visited.add(cur)) continue;
            try {
                Method m = cur.getDeclaredMethod(methodName);
                if (m.getParameterCount() == 0) {
                    m.setAccessible(true);
                    return Optional.of(m);
                }
            } catch (NoSuchMethodException | LinkageError ignored) {
            }
            if (cur.getSuperclass() != null) queue.add(cur.getSuperclass());
            Collections.addAll(queue, cur.getInterfaces());
        }
        return Optional.empty();
    }

    private static boolean isMekOutputInterface(Object owner, ICraftingProvider provider) {
        if (!MEK_UPGRADE_OWNER.get(owner.getClass()) && !MEK_UPGRADE_OWNER.get(provider.getClass())) return false;
        try {
            Object mode = resolveMekMode(owner, provider);
            return isExcludedMekMode(mode);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    private static Object resolveMekMode(Object owner, Object provider) throws ReflectiveOperationException {
        Method modeGetter = MEK_MODE_GETTER.get(owner.getClass()).orElse(null);
        if (modeGetter != null) return modeGetter.invoke(owner);
        if (provider != null) {
            modeGetter = MEK_MODE_GETTER.get(provider.getClass()).orElse(null);
            if (modeGetter != null) return modeGetter.invoke(provider);
        }
        Method staticMode = MEK_STATIC_MODE_OF.get(owner.getClass()).orElse(null);
        if (staticMode != null) return staticMode.invoke(null, owner);
        if (provider != null) {
            staticMode = MEK_STATIC_MODE_OF.get(provider.getClass()).orElse(null);
            if (staticMode != null) return staticMode.invoke(null, provider);
        }
        return null;
    }

    static boolean isExcludedMekMode(Object mode) throws ReflectiveOperationException {
        if (mode == null) return false;
        // Mek Energistics 4.x: COMBINED has both isPatternProvider() and isOutputInterface(),
        // and only OUTPUT_INTERFACE returns isInterfaceOnly() == true.
        // Built-in ME machines default to NONE (not excluded when exposed as ICraftingProvider).
        Method isInterfaceOnly = MEK_MODE_IS_INTERFACE_ONLY.get(mode.getClass()).orElse(null);
        if (isInterfaceOnly != null) {
            return Boolean.TRUE.equals(isInterfaceOnly.invoke(mode));
        }
        // Mek Energistics 3.x: only OUTPUT_INTERFACE returns isOutputInterface() == true.
        Method flag = MEK_MODE_IS_OUTPUT.get(mode.getClass()).orElse(null);
        return flag != null && Boolean.TRUE.equals(flag.invoke(mode));
    }

    private static boolean implementsAnyInterface(Class<?> cls, String... names) {
        var visited = Collections.newSetFromMap(new IdentityHashMap<Class<?>, Boolean>());
        var stack = new ArrayList<Class<?>>();
        stack.add(cls);
        while (!stack.isEmpty()) {
            Class<?> cur = stack.remove(stack.size() - 1);
            if (cur == null || !visited.add(cur)) continue;
            String name = cur.getName();
            for (String target : names) {
                if (target.equals(name)) return true;
            }
            if (cur.getSuperclass() != null) stack.add(cur.getSuperclass());
            Collections.addAll(stack, cur.getInterfaces());
        }
        return false;
    }

    private enum BorrowKind { LIST, SET, MAP, ITEM_SLOTS }

    private record BorrowField(Field field, BorrowKind kind) {}

    private static final ClassValue<Optional<Method>> GET_BLOCK_ENTITY = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            for (Class<?> cur = type; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
                try {
                    var method = cur.getDeclaredMethod("getBlockEntity");
                    if (method.getParameterCount() == 0 && BlockEntity.class.isAssignableFrom(method.getReturnType())) {
                        method.setAccessible(true);
                        return Optional.of(method);
                    }
                } catch (NoSuchMethodException | LinkageError ignored) {
                }
            }
            return Optional.empty();
        }
    };

    private static final ClassValue<List<BorrowField>> BORROW_FIELDS = new ClassValue<>() {
        @Override
        protected List<BorrowField> computeValue(Class<?> type) {
            var found = new ArrayList<BorrowField>();
            var names = List.of(
                    Map.entry("patterns", BorrowKind.LIST),
                    Map.entry("compatiblePatternSet", BorrowKind.SET),
                    Map.entry("patternSet", BorrowKind.SET),
                    Map.entry("availablePatterns", BorrowKind.SET),
                    Map.entry("slots", BorrowKind.MAP),
                    Map.entry("patternSlots", BorrowKind.ITEM_SLOTS));
            for (var spec : names) {
                for (Class<?> cur = type; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
                    try {
                        Field f = cur.getDeclaredField(spec.getKey());
                        Class<?> ft = f.getType();
                        boolean ok = switch (spec.getValue()) {
                            case LIST, ITEM_SLOTS -> List.class.isAssignableFrom(ft);
                            case SET -> Set.class.isAssignableFrom(ft);
                            case MAP -> Map.class.isAssignableFrom(ft);
                        };
                        if (ok) {
                            f.setAccessible(true);
                            found.add(new BorrowField(f, spec.getValue()));
                            break;
                        }
                    } catch (NoSuchFieldException | LinkageError ignored) {
                    }
                }
            }
            return List.copyOf(found);
        }
    };

    private ExternalProviderBridge() {}

    static EndpointKey address(Object owner) {
        var be = resolveBlockEntity(owner);
        if (be == null || be.isRemoved() || be.getLevel() == null) return null;
        String dim = be.getLevel().dimension().location().toString();
        String side = owner instanceof AEBasePart part && part.getSide() != null
                ? part.getSide().getSerializedName() : "";
        var pos = be.getBlockPos();
        return new EndpointKey(dim, pos.getX(), pos.getY(), pos.getZ(), side);
    }

    private static IGridNode nodeForOwner(Object owner, BlockEntity be) {
        if (owner instanceof AEBasePart part) return part.getGridNode();
        if (owner instanceof IGridConnectedBlockEntity gc) return gc.getMainNode().getNode();
        if (owner instanceof IActionHost ah) {
            var n = ah.getActionableNode();
            if (n != null) return n;
        }
        if (owner instanceof IInWorldGridNodeHost nh) {
            IGridNode single = null;
            for (Direction dir : Direction.values()) {
                var n = nh.getGridNode(dir);
                if (n != null) {
                    if (single != null && single != n) return null;
                    single = n;
                }
            }
            return single;
        }
        if (be instanceof IGridConnectedBlockEntity gc) return gc.getMainNode().getNode();
        return null;
    }

    /** O(1) per bound member lookup; never force-loads chunks or allocates display names. */
    static Map<EndpointKey, DiscoveredProvider> resolveBoundProviders(
            IGrid grid, LoopPatternProviderProviderBlockEntity self, Collection<EndpointKey> keys) {
        if (grid == null || keys.isEmpty()) return Map.of();
        var selfLevel = self.getLevel();
        var server = selfLevel == null ? null : selfLevel.getServer();
        if (server == null) {
            Map<EndpointKey, DiscoveredProvider> fallback = new LinkedHashMap<>();
            for (var tp : discoverProviders(grid, self)) fallback.put(tp.key(), tp);
            return fallback;
        }
        var hidden = LoopPatternProviderProviderLogic.hiddenKeys(grid, self);
        Map<EndpointKey, DiscoveredProvider> resolved = new LinkedHashMap<>();
        List<EndpointKey> missed = null;
        for (EndpointKey key : keys) {
            if (key == null || hidden.contains(key)) continue;
            var dimKey = dimensionKey(key.dimension());
            ServerLevel targetLevel = dimKey == null ? null : server.getLevel(dimKey);
            if (targetLevel == null) continue;
            var pos = new BlockPos(key.x(), key.y(), key.z());
            if (!targetLevel.hasChunkAt(pos)) continue;
            BlockEntity be = targetLevel.getBlockEntity(pos);
            if (be == null || be.isRemoved()) continue;

            Object owner;
            if (!key.side().isEmpty()) {
                if (!(be instanceof IPartHost partHost)) {
                    if (missed == null) missed = new ArrayList<>();
                    missed.add(key);
                    continue;
                }
                Direction dir = Direction.byName(key.side());
                owner = dir == null ? null : partHost.getPart(dir);
                if (owner == null) continue;
            } else {
                owner = be;
            }

            if (owner == self
                    || owner instanceof LoopPatternProviderProviderBlockEntity
                    || owner instanceof CraftingRipperBlockEntity) continue;
            if (Ae2mmBroadcastBridge.shouldSkip(owner)) continue;

            IGridNode node = nodeForOwner(owner, be);
            if (node == null || node.getGrid() != grid) {
                if (missed == null) missed = new ArrayList<>();
                missed.add(key);
                continue;
            }

            ICraftingProvider provider = node.getService(ICraftingProvider.class);
            if (provider == null && owner instanceof ICraftingProvider cp) provider = cp;
            boolean isHost = owner instanceof PatternProviderLogicHost;
            boolean isContainer = owner instanceof PatternContainer || provider instanceof PatternContainer;
            boolean isAe2mm = Ae2mmBroadcastBridge.isController(owner);
            if (!isHost && !isAe2mm && !(isContainer && provider != null)) continue;

            PatternProviderLogic logic = owner instanceof PatternProviderLogicHost host ? host.getLogic() : null;
            if (provider == null && logic != null) provider = logic;
            if (provider == null || isMekOutputInterface(owner, provider)) continue;

            DiscoveredProvider candidate;
            var ae2mmMeta = isAe2mm ? Ae2mmBroadcastBridge.inspectFast(owner, node.isActive()) : null;
            if (ae2mmMeta != null) {
                candidate = new DiscoveredProvider(key, "", ae2mmMeta.iconItemId(),
                        ae2mmMeta.machineKey(), ae2mmMeta.online(), owner, provider, logic, ae2mmMeta.family());
            } else {
                var item = owner instanceof AEBasePart part
                        ? part.getPartItem().asItem()
                        : be.getBlockState().getBlock().asItem();
                String iconId = BuiltInRegistries.ITEM.getKey(item).toString();
                candidate = new DiscoveredProvider(key, "", iconId, iconId, node.isActive(),
                        owner, provider, logic, familyOf(owner, provider));
            }
            resolved.put(key, candidate);
        }
        if (missed != null) {
            for (var tp : discoverProviders(grid, self)) {
                resolved.putIfAbsent(tp.key(), tp);
            }
        }
        return resolved;
    }

    static List<DiscoveredProvider> discoverProviders(IGrid grid, LoopPatternProviderProviderBlockEntity self) {
        if (grid == null) return List.of();
        var hidden = LoopPatternProviderProviderLogic.hiddenKeys(grid, self);
        Set<Object> seenOwners = Collections.newSetFromMap(new IdentityHashMap<>());
        Map<EndpointKey, DiscoveredProvider> byKey = new LinkedHashMap<>();
        for (IGridNode node : grid.getNodes()) {
            Object owner = node.getOwner();
            if (owner == null || owner == self
                    || owner instanceof LoopPatternProviderProviderBlockEntity
                    || owner instanceof CraftingRipperBlockEntity) continue;
            ICraftingProvider provider = node.getService(ICraftingProvider.class);
            if (provider == null && owner instanceof ICraftingProvider cp) provider = cp;
            boolean isHost = owner instanceof PatternProviderLogicHost;
            boolean isContainer = owner instanceof PatternContainer || provider instanceof PatternContainer;
            boolean isAe2mm = Ae2mmBroadcastBridge.isController(owner);
            if (!isHost && !isAe2mm && !(isContainer && provider != null)) continue;
            if (Ae2mmBroadcastBridge.shouldSkip(owner)) continue;
            if (!seenOwners.add(owner)) continue;

            BlockEntity be = resolveBlockEntity(owner);
            if (be == null || be.isRemoved() || be.getLevel() == null) continue;
            var key = address(owner);
            if (key == null || hidden.contains(key)) continue;

            PatternProviderLogic logic = owner instanceof PatternProviderLogicHost host ? host.getLogic() : null;
            if (provider == null && logic != null) provider = logic;
            if (provider == null) continue;
            if (isMekOutputInterface(owner, provider)) continue;

            var ae2mmMeta = Ae2mmBroadcastBridge.inspect(owner, node.isActive());
            DiscoveredProvider candidate;
            if (ae2mmMeta != null) {
                candidate = new DiscoveredProvider(key, ae2mmMeta.displayName(), ae2mmMeta.iconItemId(),
                        ae2mmMeta.machineKey(), ae2mmMeta.online(), owner, provider, logic, ae2mmMeta.family());
            } else {
                var item = be.getBlockState().getBlock().asItem();
                if (owner instanceof AEBasePart part) item = part.getPartItem().asItem();
                String iconId = BuiltInRegistries.ITEM.getKey(item).toString();
                String displayName = owner instanceof net.minecraft.world.Nameable named && named.hasCustomName()
                        ? named.getCustomName().getString() : item.getDefaultInstance().getHoverName().getString();
                candidate = new DiscoveredProvider(key, displayName, iconId, iconId, node.isActive(), owner, provider, logic, familyOf(owner, provider));
            }
            var prev = byKey.get(key);
            if (prev == null || (!prev.online() && candidate.online()) || (prev.logic() == null && candidate.logic() != null)) {
                byKey.put(key, candidate);
            }
        }
        List<DiscoveredProvider> sorted = new ArrayList<>(byKey.values());
        sorted.sort((a, b) -> EndpointKey.ORDER.compare(a.key(), b.key()));
        return sorted;
    }

    static BlockEntity resolveBlockEntity(Object owner) {
        if (owner instanceof PatternProviderLogicHost host) return host.getBlockEntity();
        if (owner instanceof BlockEntity be) return be;
        if (owner instanceof AEBasePart part) return part.getBlockEntity();
        var getter = GET_BLOCK_ENTITY.get(owner.getClass()).orElse(null);
        if (getter != null) {
            try {
                return (BlockEntity) getter.invoke(owner);
            } catch (ReflectiveOperationException | ClassCastException ignored) {
            }
        }
        return null;
    }

    static boolean dispatch(DiscoveredProvider target, IPatternDetails pattern, KeyCounter[] inputs) {
        try {
            return dispatchChecked(target, pattern, inputs);
        } catch (RuntimeException | LinkageError ignored) {
            // A broken addon provider must only lose its turn; never abort round-robin for other members.
            return false;
        }
    }

    private static boolean dispatchChecked(DiscoveredProvider target, IPatternDetails pattern, KeyCounter[] inputs) {
        if (target == null || !target.accepts(pattern)
                || !target.online() || target.provider() == null || target.provider().isBusy()) {
            return false;
        }
        KeyCounter[] attempt = copyInputs(inputs);
        ICraftingProvider borrowTarget = target.provider();
        if (target.family() == BroadcastFamily.REGISTERED && isMekSupportEmpty(target, borrowTarget)) {
            if (tryBorrowMekSupport(target, borrowTarget, pattern, attempt)) {
                copyBack(attempt, inputs);
                return true;
            }
            return false;
        }
        if (target.logic() != null) {
            try (var ignored = BroadcastDispatchContext.enter(target.logic(), pattern)) {
                Boolean routed = HubCrafting.dispatch(target.logic(), pattern, attempt);
                boolean ok = routed != null ? routed : target.logic().pushPattern(pattern, attempt);
                if (ok) {
                    copyBack(attempt, inputs);
                    return true;
                }
            } catch (RuntimeException ex) {
                return false;
            }
            if (target.logic().getClass() == PatternProviderLogic.class) {
                return false;
            }
            borrowTarget = target.logic();
        } else {
            // Direct path for non-PatternProviderLogic targets (e.g., AE2VE, AE2MM, NeoECO buses, ExtendedAE matrix, AdvancedAE).
            BlockEntity ae2mmBe = Ae2mmBroadcastBridge.isController(target.owner()) ? resolveBlockEntity(target.owner()) : null;
            try (var ignored = BroadcastDispatchContext.enter(target.provider(), pattern);
                 var ae2mmScope = Ae2mmBroadcastBridge.enterDispatch(ae2mmBe, pattern)) {
                if (target.provider().pushPattern(pattern, attempt)) {
                    copyBack(attempt, inputs);
                    return true;
                }
            } catch (RuntimeException ignored) {
                return false;
            }
        }

        // Fallback: borrow membership in known addon ownership collections only for the duration of pushPattern.
        if (!target.family().allowsBorrow() || target.provider().isBusy()) return false;
        if (target.family() == BroadcastFamily.REGISTERED) {
            attempt = copyInputs(inputs);
            if (tryBorrowMekSupport(target, borrowTarget, pattern, attempt)) {
                copyBack(attempt, inputs);
                return true;
            }
        }
        for (BorrowField bf : BORROW_FIELDS.get(borrowTarget.getClass())) {
            try {
                attempt = copyInputs(inputs);
                Object collection = bf.field().get(borrowTarget);
                if (collection == null) continue;
                boolean pushed = switch (bf.kind()) {
                    case LIST -> tryBorrowList(borrowTarget, castList(collection), pattern, attempt);
                    case SET -> tryBorrowSet(borrowTarget, castSet(collection), pattern, attempt);
                    case MAP -> tryBorrowMap(borrowTarget, castMap(collection), pattern, attempt);
                    case ITEM_SLOTS -> target.family() == BroadcastFamily.EMBEDDED
                            && tryBorrowItemSlots(borrowTarget, castList(collection), pattern, attempt);
                };
                if (pushed) {
                    copyBack(attempt, inputs);
                    return true;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> castList(Object o) { return (List<Object>) o; }

    @SuppressWarnings("unchecked")
    private static Set<Object> castSet(Object o) { return (Set<Object>) o; }

    @SuppressWarnings("unchecked")
    private static Map<Object, Object> castMap(Object o) { return (Map<Object, Object>) o; }

    private static boolean isMekSupportEmpty(DiscoveredProvider target, ICraftingProvider provider) {
        try {
            Object host = MEK_SUPPORT_GETTER.get(target.owner().getClass()).isPresent() ? target.owner() : provider;
            Method getter = MEK_SUPPORT_GETTER.get(host.getClass()).orElse(null);
            if (getter == null) return false;
            Object support = getter.invoke(host);
            if (support == null) return false;
            provider.getAvailablePatterns();
            Field patternsField = MEK_SUPPORT_PATTERNS.get(support.getClass()).orElse(null);
            if (patternsField == null) return false;
            Object raw = patternsField.get(support);
            return raw instanceof List<?> list && list.isEmpty();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    private static boolean tryBorrowMekSupport(DiscoveredProvider target, ICraftingProvider provider,
            IPatternDetails pattern, KeyCounter[] attempt) {
        try {
            Object host = MEK_SUPPORT_GETTER.get(target.owner().getClass()).isPresent() ? target.owner() : provider;
            Method getter = MEK_SUPPORT_GETTER.get(host.getClass()).orElse(null);
            if (getter == null) return false;
            Object support = getter.invoke(host);
            if (support == null) return false;
            // Ensure MekEnergistics initializes its lazy pattern cache before borrowing into patterns.
            provider.getAvailablePatterns();
            return borrowMekSupportCollections(support, pattern, pattern.getDefinition(),
                    () -> {
                        try (var ignored = BroadcastDispatchContext.enter(provider, pattern)) {
                            return provider.pushPattern(pattern, attempt);
                        }
                    });
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    static boolean borrowMekSupportCollections(Object support, Object pattern, Object def,
            java.util.function.BooleanSupplier pushAction) throws ReflectiveOperationException {
        Field patternsField = MEK_SUPPORT_PATTERNS.get(support.getClass()).orElse(null);
        if (patternsField == null) return false;
        Object raw = patternsField.get(support);
        if (!(raw instanceof List<?>)) return false;
        List<Object> patterns = castList(raw);
        for (Object existing : patterns) {
            if (existing == pattern || (existing instanceof IPatternDetails pd
                    && def != null && def.equals(pd.getDefinition()))) {
                return false;
            }
        }
        Field lookupField = MEK_SUPPORT_PATTERN_LOOKUP.get(support.getClass()).orElse(null);
        Object rawLookup = lookupField == null ? null : lookupField.get(support);
        Set<Object> lookup = rawLookup instanceof Set<?> ? castSet(rawLookup) : null;
        Field defsField = MEK_SUPPORT_PATTERN_DEFS.get(support.getClass()).orElse(null);
        Object rawDefs = defsField == null ? null : defsField.get(support);
        Set<Object> defs = rawDefs instanceof Set<?> ? castSet(rawDefs) : null;
        if (defs != null && def != null && defs.contains(def)) {
            return false;
        }
        int addedIndex = patterns.size();
        patterns.add(pattern);
        try {
            // Each successful insertion must be protected before touching the next optional cache.
            boolean addedLookup = lookup != null && lookup.add(pattern);
            try {
                boolean addedDef = defs != null && def != null && defs.add(def);
                try {
                    return pushAction.getAsBoolean();
                } finally {
                    if (addedDef) defs.remove(def);
                }
            } finally {
                if (addedLookup) lookup.remove(pattern);
            }
        } finally {
            if (addedIndex < patterns.size() && patterns.get(addedIndex) == pattern) {
                patterns.remove(addedIndex);
            } else {
                patterns.removeIf(e -> e == pattern);
            }
        }
    }

    private static boolean tryBorrowList(ICraftingProvider provider, List<Object> list,
            IPatternDetails pattern, KeyCounter[] attempt) {
        if (list.contains(pattern)) return false;
        list.add(pattern);
        try (var ignored = BroadcastDispatchContext.enter(provider, pattern)) {
            return provider.pushPattern(pattern, attempt);
        } finally {
            list.remove(pattern);
        }
    }

    private static boolean tryBorrowSet(ICraftingProvider provider, Set<Object> set,
            IPatternDetails pattern, KeyCounter[] attempt) {
        if (set.contains(pattern)) return false;
        set.add(pattern);
        try (var ignored = BroadcastDispatchContext.enter(provider, pattern)) {
            return provider.pushPattern(pattern, attempt);
        } finally {
            set.remove(pattern);
        }
    }

    private static boolean tryBorrowMap(ICraftingProvider provider, Map<Object, Object> map,
            IPatternDetails pattern, KeyCounter[] attempt) {
        if (map.containsKey(pattern)) return false;
        if (!map.getClass().getName().contains("Object2Int")
                || !"appeng.crafting.pattern.AECraftingPattern".equals(pattern.getClass().getName())) {
            return false;
        }
        map.put(pattern, 0);
        try (var ignored = BroadcastDispatchContext.enter(provider, pattern)) {
            return provider.pushPattern(pattern, attempt);
        } finally {
            map.remove(pattern);
        }
    }

    private static boolean tryBorrowItemSlots(ICraftingProvider provider, List<Object> slots,
            IPatternDetails pattern, KeyCounter[] attempt) {
        if (slots.isEmpty()) return false;
        var def = pattern.getDefinition();
        if (def == null) return false;
        ItemStack stack = def.toStack();
        if (stack.isEmpty()) return false;
        int emptyIdx = -1;
        for (int i = 0; i < slots.size(); i++) {
            Object entry = slots.get(i);
            if (!(entry instanceof ItemStack existing)) return false;
            if (existing.isEmpty()) {
                if (emptyIdx < 0) emptyIdx = i;
            } else if (def.matches(existing)) {
                return false;
            }
        }
        int slotIdx = emptyIdx >= 0 ? emptyIdx : 0;
        Object prev = slots.set(slotIdx, stack);
        try (var ignored = BroadcastDispatchContext.enter(provider, pattern)) {
            return provider.pushPattern(pattern, attempt);
        } finally {
            slots.set(slotIdx, prev);
        }
    }

    private static KeyCounter[] copyInputs(KeyCounter[] src) {
        var copy = new KeyCounter[src.length];
        for (int i = 0; i < src.length; i++) {
            copy[i] = new KeyCounter();
            copy[i].addAll(src[i]);
        }
        return copy;
    }

    private static void copyBack(KeyCounter[] from, KeyCounter[] to) {
        for (int i = 0; i < to.length && i < from.length; i++) {
            to[i].clear();
            to[i].addAll(from[i]);
        }
    }
}
