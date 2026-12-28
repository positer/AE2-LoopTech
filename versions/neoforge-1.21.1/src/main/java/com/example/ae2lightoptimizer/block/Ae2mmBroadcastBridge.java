package com.example.ae2lightoptimizer.block;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEItemKey;
import appeng.crafting.pattern.AEProcessingPattern;
import com.example.ae2lightoptimizer.crafting.BroadcastFamily;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.EndpointKey;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.HubAe2mmStructures;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Nameable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Optional reflection bridge for AE2MM multiblock crafting providers so the broadcaster can
 * discover controllers without PatternContainer, hide their paired pattern assemblies, and
 * dispatch patterns stored solely in the broadcaster.
 */
public final class Ae2mmBroadcastBridge {
    private static final String FACTORY_BE = "com.appliedmoremachines.FactoryControllerBlockEntity";
    private static final String REACTOR_BE = "com.appliedmoremachines.ReactorControllerBlockEntity";
    private static final String DISPLAY_BE = "com.appliedmoremachines.MultiblockDisplayBlockEntity";
    private static final String FACTORY_PATTERN_BE = "com.appliedmoremachines.FactoryPatternBlockEntity";
    private static final String REACTOR_PATTERN_BE = "com.appliedmoremachines.ReactorPatternBlockEntity";

    private static final String KEY_FACTORY = "ae2mm:ae_factory_controller";
    private static final String KEY_REACTOR = "ae2mm:ae_reactors_controller";
    private static final String KEY_DISPLAY = "ae2mm:ae_multiblock_display";
    private static final String KEY_TOWER = "ae2mm:ae_immersive_tower";
    private static final String KEY_MYSTIC = "ae2mm:ae_mystic_projection_factory";

    record Meta(String displayName, String iconItemId, String machineKey, boolean online, BroadcastFamily family) {}

    public record DispatchScope(BlockEntity controller, IPatternDetails pattern) {}

    private static final ThreadLocal<DispatchScope> ACTIVE_DISPATCH = new ThreadLocal<>();

    public static final class ScopeHandle implements AutoCloseable {
        private final DispatchScope previous;
        private boolean closed;

        private ScopeHandle(DispatchScope previous) {
            this.previous = previous;
        }

        @Override
        public void close() {
            if (closed) return;
            closed = true;
            if (previous == null) ACTIVE_DISPATCH.remove();
            else ACTIVE_DISPATCH.set(previous);
        }
    }

    private static final class ReflectionHolder {
        static final ReflectionHolder INSTANCE = create();

        final Method factoryFormed;
        final Method factoryHost;
        final Method factoryProcessor;
        final Method factoryFormation;
        final Method factoryFormationPos;
        final Method factoryPatternOffsets;
        final Method factoryDef;
        final Method reactorFormed;
        final Method reactorHost;
        final Method reactorProcessor;
        final Method reactorFormation;
        final Method reactorFormationPos;
        final Method reactorPatternOffsets;
        final Method reactorDef;
        final Method displayRole;
        final Method displayFormed;
        final Method displayLeftMystic;
        final Method towerEntries;
        final Method towerMatch;
        final Constructor<?> selectionCtor;
        final Field mysticOwner;
        final Method towerFormation;
        final Method towerScreen;
        final Class<?> factoryControllerClass;
        final Class<?> reactorControllerClass;

        private ReflectionHolder(
                Class<?> factoryControllerClass, Class<?> reactorControllerClass,
                Method factoryFormed, Method factoryHost, Method factoryProcessor, Method factoryFormation,
                Method factoryFormationPos, Method factoryPatternOffsets, Method factoryDef,
                Method reactorFormed, Method reactorHost, Method reactorProcessor, Method reactorFormation,
                Method reactorFormationPos, Method reactorPatternOffsets, Method reactorDef,
                Method displayRole, Method displayFormed, Method displayLeftMystic,
                Method towerEntries, Method towerMatch, Constructor<?> selectionCtor,
                Field mysticOwner, Method towerFormation, Method towerScreen) {
            this.factoryControllerClass = factoryControllerClass;
            this.reactorControllerClass = reactorControllerClass;
            this.factoryFormed = factoryFormed;
            this.factoryHost = factoryHost;
            this.factoryProcessor = factoryProcessor;
            this.factoryFormation = factoryFormation;
            this.factoryFormationPos = factoryFormationPos;
            this.factoryPatternOffsets = factoryPatternOffsets;
            this.factoryDef = factoryDef;
            this.reactorFormed = reactorFormed;
            this.reactorHost = reactorHost;
            this.reactorProcessor = reactorProcessor;
            this.reactorFormation = reactorFormation;
            this.reactorFormationPos = reactorFormationPos;
            this.reactorPatternOffsets = reactorPatternOffsets;
            this.reactorDef = reactorDef;
            this.displayRole = displayRole;
            this.displayFormed = displayFormed;
            this.displayLeftMystic = displayLeftMystic;
            this.towerEntries = towerEntries;
            this.towerMatch = towerMatch;
            this.selectionCtor = selectionCtor;
            this.mysticOwner = mysticOwner;
            this.towerFormation = towerFormation;
            this.towerScreen = towerScreen;
        }

        private static ReflectionHolder create() {
            try {
                ClassLoader cl = Ae2mmBroadcastBridge.class.getClassLoader();
                Class<?> fbe = Class.forName(FACTORY_BE, false, cl);
                Class<?> rbe = Class.forName(REACTOR_BE, false, cl);
                Class<?> dbe = Class.forName(DISPLAY_BE, false, cl);
                Class<?> fp = Class.forName("com.appliedmoremachines.factory.FactoryProcessor", false, cl);
                Class<?> rp = Class.forName("com.appliedmoremachines.reactor.ReactorProcessor", false, cl);
                Class<?> ff = Class.forName("com.appliedmoremachines.factory.FactoryFormation", false, cl);
                Class<?> fs = Class.forName("com.appliedmoremachines.factory.FactoryStructure", false, cl);
                Class<?> rf = Class.forName("com.appliedmoremachines.reactor.ReactorFormation", false, cl);
                Class<?> rs = Class.forName("com.appliedmoremachines.reactor.ReactorStructure", false, cl);
                Class<?> tf = Class.forName("com.appliedmoremachines.structure.ImmersiveTowerFormation", false, cl);
                Class<?> tr = Class.forName("com.appliedmoremachines.tower.TowerRecipes", false, cl);
                Class<?> mp = Class.forName("com.appliedmoremachines.occultism.MysticProcessor", false, cl);
                Class<?> sel = Class.forName("com.appliedmoremachines.occultism.MysticProcessor$Selection", false, cl);
                Class<?> om = Class.forName("com.appliedmoremachines.occultism.OccultismRecipes$Match", false, cl);
                Class<?> pc = Class.forName("com.appliedmoremachines.occultism.PentacleRequirements$Check", false, cl);
                Constructor<?> ctor = sel.getDeclaredConstructor(IPatternDetails.class, om, pc);
                ctor.setAccessible(true);
                Field ownerField = mp.getDeclaredField("owner");
                ownerField.setAccessible(true);
                return new ReflectionHolder(
                        fbe, rbe,
                        fbe.getMethod("isFormed"), fp.getMethod("host", fbe), fbe.getMethod("processor"),
                        fbe.getMethod("formation"), ff.getMethod("position", BlockPos.class),
                        fs.getMethod("patternOffsets"), fs.getMethod("definition"),
                        rbe.getMethod("isFormed"), rp.getMethod("host", rbe), rbe.getMethod("processor"),
                        rbe.getMethod("formation"), rf.getMethod("position", BlockPos.class),
                        rs.getMethod("patternOffsets"), rs.getMethod("definition"),
                        dbe.getMethod("role"), dbe.getMethod("formed"), dbe.getMethod("leftMysticController"),
                        tr.getMethod("entries", Level.class), tr.getMethod("match", List.class, IPatternDetails.class),
                        ctor, ownerField,
                        method(dbe, "immersiveTower"), tf.getMethod("screen", int.class));
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }

        private static Method method(Class<?> cls, String name) throws NoSuchMethodException {
            var m = cls.getDeclaredMethod(name);
            m.setAccessible(true);
            return m;
        }
    }

    static boolean isController(Object owner) {
        if (owner == null) return false;
        String name = owner.getClass().getName();
        return FACTORY_BE.equals(name) || REACTOR_BE.equals(name) || DISPLAY_BE.equals(name);
    }

    static boolean shouldSkip(Object owner) {
        if (owner == null) return false;
        String name = owner.getClass().getName();
        ReflectionHolder api = ReflectionHolder.INSTANCE;
        if (api == null) return false;
        try {
            if (FACTORY_BE.equals(name)) {
                boolean formed = Boolean.TRUE.equals(api.factoryFormed.invoke(owner));
                if (!formed) return false;
                Object host = api.factoryHost.invoke(null, owner);
                return host != null && host != owner;
            }
            if (REACTOR_BE.equals(name)) {
                boolean formed = Boolean.TRUE.equals(api.reactorFormed.invoke(owner));
                if (!formed) return false;
                Object host = api.reactorHost.invoke(null, owner);
                return host != null && host != owner;
            }
            if (DISPLAY_BE.equals(name)) {
                String role = roleName(api, owner);
                return !"IMMERSIVE_TOWER_CONTROLLER".equals(role) && !"CONTROLLER".equals(role);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
        return false;
    }

    static BroadcastFamily familyOf(Object owner) {
        if (owner == null) return null;
        String name = owner.getClass().getName();
        if (FACTORY_BE.equals(name) || REACTOR_BE.equals(name)) return BroadcastFamily.DEDICATED;
        if (DISPLAY_BE.equals(name)) {
            ReflectionHolder api = ReflectionHolder.INSTANCE;
            if (api == null) return BroadcastFamily.UNKNOWN;
            String role = roleName(api, owner);
            return ("IMMERSIVE_TOWER_CONTROLLER".equals(role) || "CONTROLLER".equals(role))
                    ? BroadcastFamily.DEDICATED : BroadcastFamily.UNKNOWN;
        }
        return null;
    }

    static Meta inspect(Object owner, boolean nodeActive) {
        return inspectImpl(owner, nodeActive, true);
    }

    static Meta inspectFast(Object owner, boolean nodeActive) {
        return inspectImpl(owner, nodeActive, false);
    }

    private static Meta inspectImpl(Object owner, boolean nodeActive, boolean includeName) {
        if (!isController(owner)) return null;
        ReflectionHolder api = ReflectionHolder.INSTANCE;
        if (api == null) return null;
        String name = owner.getClass().getName();
        try {
            if (FACTORY_BE.equals(name)) {
                boolean formed = Boolean.TRUE.equals(api.factoryFormed.invoke(owner));
                return new Meta(includeName ? displayName(owner, KEY_FACTORY) : "", KEY_FACTORY, KEY_FACTORY,
                        nodeActive && formed, BroadcastFamily.DEDICATED);
            }
            if (REACTOR_BE.equals(name)) {
                boolean formed = Boolean.TRUE.equals(api.reactorFormed.invoke(owner));
                return new Meta(includeName ? displayName(owner, KEY_REACTOR) : "", KEY_REACTOR, KEY_REACTOR,
                        nodeActive && formed, BroadcastFamily.DEDICATED);
            }
            if (DISPLAY_BE.equals(name)) {
                String role = roleName(api, owner);
                boolean formed = Boolean.TRUE.equals(api.displayFormed.invoke(owner));
                if ("IMMERSIVE_TOWER_CONTROLLER".equals(role)) {
                    return new Meta(includeName ? displayName(owner, KEY_DISPLAY) : "", KEY_DISPLAY, KEY_TOWER,
                            nodeActive && formed, BroadcastFamily.DEDICATED);
                }
                if ("CONTROLLER".equals(role)) {
                    return new Meta(includeName ? displayName(owner, KEY_DISPLAY) : "", KEY_DISPLAY, KEY_MYSTIC,
                            nodeActive && formed, BroadcastFamily.DEDICATED);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return null;
    }

    static PatternContainerGroup machineGroup(Object owner) {
        if (!isController(owner) || !(owner instanceof BlockEntity be)) return null;
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(
                FACTORY_BE.equals(owner.getClass().getName()) ? KEY_FACTORY
                        : REACTOR_BE.equals(owner.getClass().getName()) ? KEY_REACTOR : KEY_DISPLAY));
        AEItemKey icon = AEItemKey.of(item);
        Component title = owner instanceof Nameable named ? named.getDisplayName() : item.getDefaultInstance().getHoverName();
        return new PatternContainerGroup(icon, title, List.of());
    }

    private static String displayName(Object owner, String fallbackItemId) {
        if (owner instanceof Nameable named) {
            Component custom = named.hasCustomName() ? named.getCustomName() : named.getDisplayName();
            if (custom != null) return custom.getString();
        }
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(fallbackItemId)).getDefaultInstance().getHoverName().getString();
    }

    private static String roleName(ReflectionHolder api, Object display) {
        try {
            Object role = api.displayRole.invoke(display);
            return role instanceof Enum<?> e ? e.name() : "";
        } catch (ReflectiveOperationException ignored) {
            return "";
        }
    }

    static ScopeHandle enterDispatch(BlockEntity controller, IPatternDetails pattern) {
        DispatchScope prev = ACTIVE_DISPATCH.get();
        if (controller == null || pattern == null) {
            return new ScopeHandle(prev);
        }
        ACTIVE_DISPATCH.set(new DispatchScope(controller, pattern));
        return new ScopeHandle(prev);
    }

    public static IPatternDetails borrowedPattern(Object controller, Object requestedKey) {
        DispatchScope scope = ACTIVE_DISPATCH.get();
        if (scope == null || scope.controller() != controller) return null;
        AEItemKey def = scope.pattern().getDefinition();
        if (def == null || !def.equals(requestedKey)) return null;
        if (scope.pattern() instanceof AEProcessingPattern) {
            return scope.pattern();
        }
        Level level = scope.controller().getLevel();
        if (level != null) {
            try {
                IPatternDetails decoded = PatternDetailsHelper.decodePattern(def, level);
                if (decoded != null) return decoded;
            } catch (RuntimeException ignored) {
            }
        }
        return scope.pattern();
    }

    public static IPatternDetails borrowedPatternForProcessor(Object processor, Object requestedKey) {
        DispatchScope scope = ACTIVE_DISPATCH.get();
        ReflectionHolder api = ReflectionHolder.INSTANCE;
        if (scope == null || api == null || processor == null) return null;
        BlockEntity controller = scope.controller();
        String name = controller.getClass().getName();
        try {
            Object expectedProcessor;
            if (FACTORY_BE.equals(name)) {
                expectedProcessor = api.factoryProcessor.invoke(controller);
            } else if (REACTOR_BE.equals(name)) {
                expectedProcessor = api.reactorProcessor.invoke(controller);
            } else {
                return null;
            }
            return expectedProcessor == processor ? borrowedPattern(controller, requestedKey) : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    public static Object matchBorrowedTower(IPatternDetails pattern) {
        DispatchScope scope = ACTIVE_DISPATCH.get();
        ReflectionHolder api = ReflectionHolder.INSTANCE;
        if (scope == null || api == null || pattern == null) return null;
        if (!DISPLAY_BE.equals(scope.controller().getClass().getName())) return null;
        if (!"IMMERSIVE_TOWER_CONTROLLER".equals(roleName(api, scope.controller()))) return null;
        IPatternDetails base = borrowedPattern(scope.controller(), pattern.getDefinition());
        if (base == null) return null;
        Level level = scope.controller().getLevel();
        if (level == null) return null;
        try {
            Object entries = api.towerEntries.invoke(null, level);
            return api.towerMatch.invoke(null, entries, base);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    public static Object borrowedMysticSelection(Object controller, Object requestedKey) {
        ReflectionHolder api = ReflectionHolder.INSTANCE;
        if (api == null) return null;
        IPatternDetails base = borrowedPattern(controller, requestedKey);
        if (base == null) return null;
        try {
            return api.selectionCtor.newInstance(base, null, null);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    public static Object borrowedMysticSelectionForProcessor(Object processor, Object requestedKey) {
        ReflectionHolder api = ReflectionHolder.INSTANCE;
        if (api == null || processor == null) return null;
        try {
            Object owner = api.mysticOwner.get(processor);
            return borrowedMysticSelection(owner, requestedKey);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    /** Hides AE2MM pattern assemblies when their owning controller is hidden by a broadcaster. */
    static boolean isHiddenAssembly(IGrid grid, Object machine, Set<EndpointKey> hidden) {
        if (machine == null || hidden.isEmpty()) return false;
        String name = machine.getClass().getName();
        if (!FACTORY_PATTERN_BE.equals(name) && !REACTOR_PATTERN_BE.equals(name) && !DISPLAY_BE.equals(name)) {
            return false;
        }
        if (!(machine instanceof BlockEntity be) || be.getLevel() == null) return false;

        // First check Loop Integration Hub managed ownership.
        BlockEntity managedCtrl = HubAe2mmStructures.managedControllerForAssembly(be);
        if (managedCtrl != null) {
            EndpointKey ctrlKey = ExternalProviderBridge.address(managedCtrl);
            return ctrlKey != null && hidden.contains(ctrlKey);
        }

        // Fallback: native AE2MM multiblock lookup via the owning controller/display/formation.
        ReflectionHolder api = ReflectionHolder.INSTANCE;
        if (api == null) return false;
        try {
            if (FACTORY_PATTERN_BE.equals(name) && grid != null) {
                return matchesHiddenNativeController(grid, hidden, be.getBlockPos(),
                        api.factoryControllerClass, api.factoryFormed, api.factoryFormation,
                        api.factoryDef, api.factoryPatternOffsets, api.factoryFormationPos);
            }
            if (REACTOR_PATTERN_BE.equals(name) && grid != null) {
                return matchesHiddenNativeController(grid, hidden, be.getBlockPos(),
                        api.reactorControllerClass, api.reactorFormed, api.reactorFormation,
                        api.reactorDef, api.reactorPatternOffsets, api.reactorFormationPos);
            }
            if (DISPLAY_BE.equals(name)) {
                String role = roleName(api, be);
                if ("PATTERN".equals(role)) {
                    Object ctrl = api.displayLeftMystic.invoke(be);
                    if (ctrl != null) {
                        EndpointKey key = ExternalProviderBridge.address(ctrl);
                        return key != null && hidden.contains(key);
                    }
                } else if ("IMMERSIVE_TOWER_PATTERN".equals(role)) {
                    Object tower = api.towerFormation.invoke(be);
                    if (tower != null) {
                        BlockPos pos = (BlockPos) api.towerScreen.invoke(tower, 1);
                        if (be.getLevel().hasChunkAt(pos)) {
                            BlockEntity ctrl = be.getLevel().getBlockEntity(pos);
                            EndpointKey key = ctrl == null ? null : ExternalProviderBridge.address(ctrl);
                            return key != null && hidden.contains(key);
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return false;
    }

    private static boolean matchesHiddenNativeController(
            IGrid grid, Set<EndpointKey> hidden, BlockPos assemblyPos,
            Class<?> controllerClass, Method formedMethod, Method formationMethod,
            Method defMethod, Method patternOffsetsMethod, Method formationPosMethod)
            throws ReflectiveOperationException {
        List<?> offsets = null;
        for (var node : grid.getMachineNodes(controllerClass)) {
            Object ctrl = node.getOwner();
            EndpointKey key = ExternalProviderBridge.address(ctrl);
            if (key == null || !hidden.contains(key)) continue;
            if (!Boolean.TRUE.equals(formedMethod.invoke(ctrl))) continue;
            Object formation = formationMethod.invoke(ctrl);
            if (formation == null) continue;
            if (offsets == null) {
                Object def = defMethod.invoke(null);
                offsets = (List<?>) patternOffsetsMethod.invoke(def);
            }
            for (Object off : offsets) {
                BlockPos pos = (BlockPos) formationPosMethod.invoke(formation, off);
                if (assemblyPos.equals(pos)) return true;
            }
        }
        return false;
    }

    private Ae2mmBroadcastBridge() {}
}
