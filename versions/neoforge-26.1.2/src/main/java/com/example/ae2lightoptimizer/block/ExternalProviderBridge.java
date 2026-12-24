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
            boolean online,
            Object owner,
            ICraftingProvider provider,
            PatternProviderLogic logic,
            BroadcastFamily family) {
        boolean accepts(IPatternDetails pattern) {
            if (pattern == null || !family.accepts(BroadcastFamily.recipe(pattern.getClass().getName()))) return false;
            // Mek Energistics owns recipe registration and pattern multiplication. Never modify that list.
            if (family != BroadcastFamily.REGISTERED) return true;
            try {
                for (var local : provider.getAvailablePatterns()) {
                    if (local.equals(pattern) || local.getDefinition().equals(pattern.getDefinition())) return true;
                }
            } catch (RuntimeException ignored) {
                return false;
            }
            return false;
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
                var method = tp.provider().getClass().getDeclaredMethod("getActiveSides");
                method.setAccessible(true);
                sides = (Iterable<?>) method.invoke(tp.provider());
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
                var container = tp.owner() instanceof PatternContainer pc ? pc
                        : tp.provider() instanceof PatternContainer pc ? pc : null;
                var group = container == null ? null : container.getTerminalGroup();
                if (group != null && group.icon() != null && !group.equals(PatternContainerGroup.nothing())
                        && (tp.family().needsMachineId() || !group.icon().getId().toString().equals(tp.iconItemId()))) groups.add(group);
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

    private static BroadcastFamily familyOf(Object owner, ICraftingProvider provider) {
        String type = owner.getClass().getName();
        try {
            if (type.equals("dev.ae2virtualexecutor.content.StellarPortEntity")) {
                if (owner.getClass().getMethod("starwebController").invoke(owner) != null) return BroadcastFamily.STARWEB;
                return owner.getClass().getMethod("controller").invoke(owner) == null
                        ? BroadcastFamily.UNKNOWN : BroadcastFamily.VIRTUAL;
            }
            if (type.equals("dev.ae2virtualexecutor.content.DeviceEntity")) {
                return Boolean.FALSE.equals(owner.getClass().getMethod("isStellar").invoke(owner))
                        ? BroadcastFamily.VIRTUAL : BroadcastFamily.UNKNOWN;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return BroadcastFamily.UNKNOWN;
        }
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
        String dim = be.getLevel().dimension().identifier().toString();
        String side = owner instanceof AEBasePart part && part.getSide() != null
                ? part.getSide().getSerializedName() : "";
        var pos = be.getBlockPos();
        return new EndpointKey(dim, pos.getX(), pos.getY(), pos.getZ(), side);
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
            if (!isHost && !(isContainer && provider != null)) continue;
            if (!seenOwners.add(owner)) continue;

            BlockEntity be = resolveBlockEntity(owner);
            if (be == null || be.isRemoved() || be.getLevel() == null) continue;
            var key = address(owner);
            if (key == null || hidden.contains(key)) continue;

            PatternProviderLogic logic = owner instanceof PatternProviderLogicHost host ? host.getLogic() : null;
            if (provider == null && logic != null) provider = logic;
            if (provider == null) continue;

            var item = be.getBlockState().getBlock().asItem();
            if (owner instanceof AEBasePart part) item = part.getPartItem().asItem();
            String iconId = BuiltInRegistries.ITEM.getKey(item).toString();
            String displayName = owner instanceof net.minecraft.world.Nameable named && named.hasCustomName()
                    ? named.getCustomName().getString() : item.getDefaultInstance().getHoverName().getString();
            var candidate = new DiscoveredProvider(key, displayName, iconId, node.isActive(), owner, provider, logic, familyOf(owner, provider));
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
            // Direct path for non-PatternProviderLogic targets (e.g., AE2VE, NeoECO buses, ExtendedAE matrix, AdvancedAE).
            try (var ignored = BroadcastDispatchContext.enter(target.provider(), pattern)) {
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
