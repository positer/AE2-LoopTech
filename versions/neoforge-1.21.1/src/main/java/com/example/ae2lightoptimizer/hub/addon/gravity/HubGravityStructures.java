package com.example.ae2lightoptimizer.hub.addon.gravity;

import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/** One compact Lumina instance per eligible anchor. Its footprint contains only actual hub members. */
public final class HubGravityStructures implements HubStructures.Listener {
    static final String MOD = "ae2_gvt";
    private static final String PORT = "hub_port";
    private static final String ENERGY = "energy_port";
    private static final String CONSTRAINER = "gravity_constrainer";
    private static final String TWIN = "twin_star_hub";
    private static final String FUSION = "fusion_controller";
    private static final String ELEVATOR = "space_elevator";
    private static final int FUSION_CONSTRAINERS = 6;

    private static final Map<Object, WeakReference<ServerLevel>> WORLDS = new WeakHashMap<>();
    private static HubGravityStructures installed;
    private final Map<ServerLevel, Map<BlockPos, Object>> mounts = new WeakHashMap<>();
    private final LuminaStructures api;

    private HubGravityStructures(LuminaStructures api) {
        this.api = api;
    }

    public static void register() {
        if (!ModList.get().isLoaded(MOD)) return;
        try {
            installed = new HubGravityStructures(new LuminaStructures());
            HubStructures.acceptAdditional((level, pos, be) ->
                    com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows(MOD)
                            && switch (kind(level.getBlockState(pos))) {
                                case ENERGY, CONSTRAINER, ELEVATOR -> true;
                                default -> false;
                            });
            HubStructures.listen(installed);
        } catch (ReflectiveOperationException | LinkageError unsupported) {
            LoggerFactory.getLogger(HubGravityStructures.class)
                    .warn("Unsupported Gravity Tech multiblock API; leaving native structures in use", unsupported);
        }
    }

    public static void observe(ServerLevel level, Object engine) {
        if (installed != null && engine != null) WORLDS.put(engine, new WeakReference<>(level));
    }

    public static Object compact(Object engine, long anchor) {
        var level = WORLDS.get(engine);
        return level == null ? null : compact(level.get(), BlockPos.of(anchor));
    }

    public static Object compact(ServerLevel level, BlockPos anchor) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows(MOD)) return null;
        if (installed == null || level == null || HubStructures.findForIO(level, anchor) == null) return null;
        var cubes = installed.mounts.get(level);
        return cubes == null ? null : cubes.get(anchor);
    }

    @Override
    public void formed(ServerLevel level, HubStructure hub) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows(MOD)) return;
        var anchors = new ArrayList<BlockPos>();
        var parts = new ArrayList<BlockPos>();
        for (var pos : hub.members()) {
            switch (kind(level.getBlockState(pos))) {
                case TWIN, FUSION, ELEVATOR -> anchors.add(pos);
                case PORT, ENERGY, CONSTRAINER -> parts.add(pos);
                default -> { }
            }
        }
        // Allocate required parts first so a nearby already-complete machine cannot
        // starve another anchor. A physical port belongs to at most one structure.
        var unassigned = new ArrayList<>(parts);
        var layouts = new HashMap<BlockPos, Map<BlockPos, String>>();
        for (var anchor : anchors) {
            String controller = kind(level.getBlockState(anchor));
            var cells = new HashMap<BlockPos, String>();
            cells.put(anchor, "controller");
            if (controller.equals(FUSION) && !select(level, anchor, unassigned, cells,
                    CONSTRAINER, FUSION_CONSTRAINERS)) continue;
            if (!controller.equals(ELEVATOR) && !select(level, anchor, unassigned, cells, PORT, 1)) continue;
            cells.keySet().forEach(unassigned::remove);
            layouts.put(anchor, cells);
        }
        for (var pos : unassigned) {
            String part = kind(level.getBlockState(pos));
            if (part.equals(CONSTRAINER)) continue;
            var eligible = anchors.stream().filter(layouts::containsKey).filter(anchor -> {
                String controller = kind(level.getBlockState(anchor));
                return controller.equals(FUSION) || part.equals(PORT) && controller.equals(TWIN);
            });
            eligible.min(nearest(pos)).ifPresent(anchor -> layouts.get(anchor).put(pos, MOD + ":" + part));
        }
        for (var anchor : anchors) {
            var cells = layouts.get(anchor);
            if (cells == null) continue;
            String controller = kind(level.getBlockState(anchor));
            String definition = switch (controller) {
                case FUSION -> "fusion_chamber";
                case TWIN -> "hexagram_hub";
                default -> ELEVATOR;
            };
            Object instance = api.form(level, hub, anchor, MOD + ":" + definition, cells);
            if (instance == null) continue;
            mounts.computeIfAbsent(level, key -> new HashMap<>()).put(anchor, instance);
            if (!controller.equals(FUSION)) paint(level, anchor, true);
        }
    }

    @Override
    public void removed(ServerLevel level, HubStructure hub, boolean unloading) {
        var cubes = mounts.get(level);
        if (cubes == null) return;
        for (var pos : hub.members()) {
            if (cubes.remove(pos) == null || !level.hasChunkAt(pos)) continue;
            String controller = kind(level.getBlockState(pos));
            if (controller.equals(TWIN) || controller.equals(ELEVATOR)) paint(level, pos, false);
        }
        if (cubes.isEmpty()) mounts.remove(level);
    }

    private static boolean select(ServerLevel level, BlockPos anchor, List<BlockPos> parts,
            Map<BlockPos, String> cells, String part, int count) {
        var nearest = parts.stream().filter(pos -> kind(level.getBlockState(pos)).equals(part))
                .sorted(nearest(anchor)).limit(count).toList();
        if (nearest.size() != count) return false;
        for (var pos : nearest) cells.put(pos, MOD + ":" + part);
        return true;
    }

    private static Comparator<BlockPos> nearest(BlockPos origin) {
        return Comparator.<BlockPos>comparingInt(origin::distManhattan).thenComparing(Comparator.naturalOrder());
    }

    static String kind(BlockState state) {
        var key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key.getNamespace().equals(MOD) ? key.getPath() : "";
    }

    private static void paint(ServerLevel level, BlockPos pos, boolean formed) {
        var state = level.getBlockState(pos);
        if (state.getBlock().getStateDefinition().getProperty("formed") instanceof BooleanProperty property
                && state.getValue(property) != formed) {
            level.setBlock(pos, state.setValue(property, formed), 2);
        }
    }
}
