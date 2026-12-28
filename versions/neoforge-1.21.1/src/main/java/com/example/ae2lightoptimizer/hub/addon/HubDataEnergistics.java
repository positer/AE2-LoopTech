package com.example.ae2lightoptimizer.hub.addon;

import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/** Supplies real interior positions to Data Energistics' native match application and lifecycle. */
public final class HubDataEnergistics implements HubStructures.Listener {
    private static final String DATA = "com.fish_dan_.data_energistics.";
    private static final String MDL = "com.modularmc.mdl.api.multiblock.";
    private static HubDataEnergistics instance;

    private final Api api;
    private final Map<BlockEntity, HubStructure> mounted = new WeakHashMap<>();
    private final Map<HubStructure, Map<BlockPos, Integer>> cpuLayers = new IdentityHashMap<>();
    private final Map<BlockEntity, Boolean> detached = new WeakHashMap<>();

    private HubDataEnergistics(Api api) {
        this.api = api;
    }

    public static void register() {
        if (!ModList.get().isLoaded("data_energistics")) return;
        try {
            instance = new HubDataEnergistics(new Api());
            var adapter = instance;
            HubStructures.acceptAdditional((level, pos, entity) ->
                    com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("data_energistics")
                            && (adapter.api.component.isInstance(level.getBlockState(pos).getBlock())
                                || adapter.api.depot.isInstance(entity) || adapter.towerSegment(level, pos)
                                || adapter.planeSegment(level, pos)));
            HubStructures.listen(adapter);
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            LoggerFactory.getLogger(HubDataEnergistics.class)
                    .warn("Data Energistics Trinity integration API unavailable", incompatible);
        }
    }

    private boolean towerSegment(ServerLevel level, BlockPos position) {
        var state = level.getBlockState(position);
        if (!api.tower.isInstance(state.getBlock())) return false;
        int part = part(state);
        if (part < 1 || part > 2) return false;
        var base = position.below(part);
        if (!api.towerBase.isInstance(level.getBlockEntity(base))) return false;
        for (int i = 0; i <= 2; i++) {
            var segment = level.getBlockState(base.above(i));
            if (!segment.is(state.getBlock()) || part(segment) != i) return false;
        }
        return true;
    }

    private static int part(BlockState state) {
        var property = state.getBlock().getStateDefinition().getProperty("part");
        return property != null && state.getValue(property) instanceof Integer value ? value : -1;
    }

    private boolean planeSegment(ServerLevel level, BlockPos position) {
        var state = level.getBlockState(position);
        if (!api.planeSegment.isInstance(state.getBlock())) return false;
        var center = (BlockPos) invoke(api.planeCenter, null, position, state);
        if (center == null || !level.hasChunkAt(center)) return false;
        var owner = level.getBlockEntity(center);
        if (!api.planeBase.isInstance(owner) || owner.isRemoved()) return false;
        var layout = invoke(api.planeLayout, owner);
        var properties = state.getBlock().getStateDefinition();
        return state.getValue(properties.getProperty("facing")) == invoke(api.planeFacing, layout)
                && (boolean) invoke(api.planeContains, layout, state.getValue(properties.getProperty("segment")));
    }

    @Override
    public void formed(ServerLevel level, HubStructure hub) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("data_energistics")) return;
        for (BlockPos pos : hub.members()) {
            var entity = level.getBlockEntity(pos);
            if (api.owner.isInstance(entity)) {
                detached.remove(entity);
                invoke(api.recheck, entity);
            }
        }
    }

    @Override
    public void removed(ServerLevel level, HubStructure hub, boolean unloading) {
        cpuLayers.remove(hub);
        for (var entry : List.copyOf(mounted.entrySet())) {
            if (entry.getValue() != hub) continue;
            var entity = entry.getKey();
            mounted.remove(entity);
            if (!unloading && entity != null && !entity.isRemoved() && level.hasChunkAt(entity.getBlockPos())) {
                detached.put(entity, Boolean.TRUE);
                invoke(api.recheck, entity);
            }
        }
    }

    public static Object match(Object view, BlockPos anchor, Direction facing, String structure) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("data_energistics")) return null;
        var adapter = instance;
        if (adapter == null || !adapter.api.level.getDeclaringClass().isInstance(view)) return null;
        if (!"main".equals(structure) && !"cpu".equals(structure) && !"crafting".equals(structure)) return null;
        if (!(read(adapter.api.level, view) instanceof ServerLevel level) || !level.hasChunkAt(anchor)) return null;
        var owner = level.getBlockEntity(anchor);
        if (!adapter.api.owner.isInstance(owner)) return null;
        return adapter.match(level, owner, facing, structure);
    }

    private Object match(ServerLevel level, BlockEntity owner, Direction facing, String structure) {
        var anchor = owner.getBlockPos();
        var hub = HubStructures.find(level, anchor);
        if (hub == null) {
            if ("main".equals(structure) && detached.containsKey(owner)) {
                if ((boolean) invoke(api.formed, owner)) {
                    return failure(anchor, facing, "Integration Hub shell is incomplete");
                }
                detached.remove(owner);
            }
            return null;
        }
        if (!hub.contains(anchor)
                || level.getBlockState(anchor).getBlock() instanceof com.example.ae2lightoptimizer.hub.HubBlock) return null;
        var kind = api.kinds.get(structure);
        var positions = new ArrayList<BlockPos>();
        BlockPos depotPosition = null;
        Object depotType = null;
        for (BlockPos pos : hub.members()) {
            var entity = level.getBlockEntity(pos);
            if (entity != owner && api.owner.isInstance(entity)) {
                return failure(anchor, facing, "More than one Trinity Data Core inside the Integration Hub");
            }
            var block = level.getBlockState(pos).getBlock();
            if (api.component.isInstance(block) && (boolean) invoke(api.contributes, block, kind)) {
                if (!"crafting".equals(structure) || api.patternCore.isInstance(entity)) positions.add(pos);
            }
            if ("main".equals(structure) && api.depot.isInstance(entity)) {
                if (depotPosition != null) {
                    return failure(anchor, facing, "More than one Trinity Information Exchange Depot inside the Integration Hub");
                }
                var previous = invoke(api.depotHost, entity);
                if (previous != null && previous != owner) {
                    return failure(anchor, facing, "Trinity Information Exchange Depot belongs to another controller");
                }
                depotPosition = pos;
                depotType = invoke(api.depotType, entity);
            }
        }
        if (positions.isEmpty()) return failure(anchor, facing, "Missing Trinity " + structure + " core inside the Integration Hub");
        if ("cpu".equals(structure)) {
            var layers = new HashMap<BlockPos, Integer>();
            for (int i = 0; i < positions.size(); i++) {
                layers.put(positions.get(i), Math.min(api.cpuRepeatStart + i, api.cpuRepeatEnd));
            }
            cpuLayers.put(hub, Map.copyOf(layers));
        }
        Object context = context();
        if (depotPosition != null) {
            positions.add(depotPosition);
            invoke(api.recordDepot, null, context, depotPosition, depotType);
        }
        if ("main".equals(structure)) mounted.put(owner, hub);
        return invoke(api.success, null, false, facing, List.copyOf(positions), context);
    }

    /** Native CPU profiles count consecutive repeat layers. Inside a hub, each real CPU
     * component contributes one consecutive slot, up to the native repeat limit. */
    public static Integer cpuLayer(BlockEntity owner, BlockPos part) {
        var adapter = instance;
        if (adapter == null || !(owner.getLevel() instanceof ServerLevel level)) return null;
        var hub = HubStructures.find(level, owner.getBlockPos());
        var layers = hub == null || hub != HubStructures.find(level, part) ? null : adapter.cpuLayers.get(hub);
        return layers == null ? null : layers.get(part);
    }

    private Object failure(BlockPos anchor, Direction facing, String reason) {
        var diagnostic = invoke(api.diagnostic, null, "ae2lpt:trinity_hub_geometry", reason, anchor, Collections.emptyList());
        return invoke(api.failure, null, facing, context(), diagnostic);
    }

    private Object context() {
        try {
            return api.newContext.newInstance();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Trinity Integration Hub match context", error);
        }
    }

    private static Object invoke(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Trinity Integration Hub method " + method.getName(), error);
        }
    }

    private static Object read(Field field, Object target) {
        try {
            return field.get(target);
        } catch (IllegalAccessException error) {
            throw new IllegalStateException("Trinity Integration Hub world view", error);
        }
    }

    private static final class Api {
        private final Class<?> owner, component, depot, patternCore, tower, towerBase, planeSegment, planeBase;
        private final Field level;
        private final Method contributes, recheck, formed, depotHost, depotType, recordDepot, success, failure, diagnostic;
        private final Constructor<?> newContext;
        private final Method planeCenter, planeLayout, planeFacing, planeContains;
        private final Map<String, Object> kinds;
        private final int cpuRepeatStart, cpuRepeatEnd;

        private Api() throws ReflectiveOperationException {
            owner = type(DATA + "common.blockentity.trinity.TrinityDataCoreBlockEntity");
            component = type(DATA + "common.trinity.core.TrinityCoreComponent");
            depot = type(DATA + "common.blockentity.trinity.TrinityInformationExchangeDepotBlockEntity");
            patternCore = type(DATA + "common.trinity.pattern.TrinityPatternCore");
            tower = type(DATA + "common.block.tower.DataDistributionTowerBlock");
            towerBase = type(DATA + "common.blockentity.tower.DataDistributionTowerBlockEntity");
            planeSegment = type(DATA + "common.block.plane.AreaPlaneSegmentBlock");
            planeBase = type(DATA + "common.blockentity.plane.AreaPlaneBlockEntity");
            planeCenter = planeSegment.getMethod("center", BlockPos.class, BlockState.class);
            planeLayout = planeBase.getMethod("layout");
            planeFacing = planeLayout.getReturnType().getMethod("facing");
            planeContains = planeLayout.getReturnType().getMethod("containsSegment", int.class);
            var kind = type(DATA + "common.trinity.core.TrinityCoreKind");
            var cpuProfile = type(DATA + "common.trinity.core.TrinityDataCoreCpuCoreProfile");
            cpuRepeatStart = cpuProfile.getField("REPEAT_START_Y").getInt(null);
            cpuRepeatEnd = cpuProfile.getField("REPEAT_END_Y").getInt(null);
            var view = type(DATA + "common.trinity.autobuild.LevelTrackingStructureWorldViewFactory$LevelView");
            level = view.getDeclaredField("level");
            level.setAccessible(true);
            contributes = component.getMethod("contributesToKind", kind);
            recheck = owner.getMethod("requestStructureRecheck");
            formed = owner.getMethod("isStructureFormed");
            depotHost = depot.getMethod("compartmentHost");
            depotType = depot.getMethod("compartmentType");
            var context = type(MDL + "PatternMatchContext");
            var result = type(MDL + "StructureMatchResult");
            var diag = type(MDL + "PatternDiagnostic");
            recordDepot = type(DATA + "common.multiblock.json.matching.JsonMultiBlockCompartmentPredicate")
                    .getMethod("recordMatchedCompartment", context, BlockPos.class, depotType.getReturnType());
            newContext = context.getConstructor();
            success = result.getMethod("success", boolean.class, Direction.class, List.class, context);
            failure = result.getMethod("failure", Direction.class, context, diag);
            diagnostic = diag.getMethod("of", String.class, String.class, BlockPos.class, List.class);
            kinds = Map.of("main", kind.getField("STORAGE_TYPES").get(null),
                    "cpu", kind.getField("PARALLEL_CPU").get(null),
                    "crafting", kind.getField("PATTERN_PROCESSING").get(null));
        }

        private static Class<?> type(String name) throws ClassNotFoundException {
            return Class.forName(name, false, HubDataEnergistics.class.getClassLoader());
        }
    }
}

