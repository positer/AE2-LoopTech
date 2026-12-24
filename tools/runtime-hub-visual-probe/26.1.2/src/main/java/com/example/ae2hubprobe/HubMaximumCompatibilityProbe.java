package com.example.ae2hubprobe;

import appeng.api.networking.IGridNode;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.google.gson.GsonBuilder;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class HubMaximumCompatibilityProbe {
    private static final BlockPos ORIGIN = new BlockPos(32, 150, 32);
    private static final BlockPos SCRATCH = ORIGIN.offset(14, 0, 0);
    private static final Set<String> NAMESPACES = Set.of("ae2", "ae2lpt", "ae2lt", "ae2cs",
            "ae2wtlib", "extendedae", "extendedae_plus", "neoecoae", "neoecoprototype",
            "data_energistics", "appflux", "advanced_ae", "megacells", "ae2things");
    private static final String HUB = "ae2lpt:loop_integration_hub_";
    private static final String LIGHTNING = "ae2lt:";
    private static final String DATA = "data_energistics:";
    private static volatile boolean done;
    private static HubMaximumCompatibilityProbe probe;
    private final MinecraftServer server;
    private final ServerLevel world;
    private final Path evidence;
    private final Method member, memberNode;
    private final Map<String, Block> blocks = new TreeMap<>();
    private final Map<String, Object> report = new LinkedHashMap<>();
    private final List<Map<String, Object>> inventory = new ArrayList<>();
    private final List<Map<String, Object>> stages = new ArrayList<>();
    private final Map<BlockPos, String> installed = new LinkedHashMap<>();
    private final Map<BlockPos, String> upperHalves = new LinkedHashMap<>();
    private final List<String> candidates = new ArrayList<>();
    private final List<String> admitted = new ArrayList<>();
    private final List<String> deferred = new ArrayList<>();
    private int cursor, ticks, stage, stageTick;

    private HubMaximumCompatibilityProbe(MinecraftServer server, Path evidence) throws Exception {
        this.server = server;
        this.world = server.overworld();
        this.evidence = evidence;
        member = HubStructures.class.getDeclaredMethod("member", ServerLevel.class, BlockPos.class, BlockEntity.class);
        memberNode = HubNetwork.class.getDeclaredMethod("member", ServerLevel.class, BlockPos.class, BlockEntity.class);
        member.setAccessible(true);
        memberNode.setAccessible(true);
        BuiltInRegistries.BLOCK.forEach(block -> {
            var key = BuiltInRegistries.BLOCK.getKey(block);
            if (NAMESPACES.contains(key.getNamespace())) blocks.put(key.toString(), block);
        });
        candidates.addAll(blocks.keySet());
        report.put("registered_block_count", candidates.size());
        report.put("origin", ORIGIN.toShortString());
        report.put("inventory", inventory);
        report.put("stages", stages);
        report.put("alternate_or_structural_variants", deferred);
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    public static boolean finished() { return done; }

    public static void start(MinecraftServer server, Path evidence) {
        if (!server.isSameThread()) {
            server.execute(() -> start(server, evidence));
            return;
        }
        if (probe != null || done) return;
        try {
            probe = new HubMaximumCompatibilityProbe(server, evidence);
        } catch (Exception error) {
            error.printStackTrace();
            done = true;
        }
    }

    private void tick(ServerTickEvent.Post event) {
        if (done || event.getServer() != server) return;
        try {
            ticks++;
            if (stage == 0) {
                if (ticks <= 8) return;
                for (int i = 0; i < 20 && cursor < candidates.size(); i++) inventory(candidates.get(cursor++));
                if (cursor >= candidates.size()) {
                    build();
                    advance();
                }
                return;
            }
            if (stage == 1 && ticks - stageTick == 45) restoreRemovedPlacementCells();
            if (ticks - stageTick < 145) return;
            stages.add(observe(switch (stage) {
                case 1 -> "maximal_independent_members_and_valid_structures";
                case 2 -> "incomplete_multiblock_keeps_shared_network";
                case 3 -> "invalid_structure_coexists_with_other_members";
                case 4 -> "invalid_structure_recovered";
                case 5 -> "shell_break_releases_native_ownership";
                default -> "shell_rebuild_restores_native_ownership";
            }));
            if (stage == 1) {
                put(ORIGIN.offset(9, 1, 9), DATA + "trinity_data_core");
                put(ORIGIN.offset(10, 1, 9), DATA + "overlimit_me_digital_pattern_processing_core");
            } else if (stage == 2) {
                put(ORIGIN.offset(9, 1, 10), DATA + "me_digital_storage_core_256m");
                put(ORIGIN.offset(9, 1, 11), DATA + "me_digital_merged_storage_core_256m");
                put(ORIGIN.offset(10, 1, 10), DATA + "trinity_information_exchange_depot");
                if (blocks.containsKey(LIGHTNING + "tianshu_supercomputer_controller")) {
                    put(ORIGIN.offset(3, 1, 3), LIGHTNING + "tianshu_quantum_main_core");
                } else {
                    put(ORIGIN.offset(7, 1, 3), HUB + "placeholder");
                }
            } else if (stage == 3) {
                if (blocks.containsKey(LIGHTNING + "tianshu_supercomputer_controller")) {
                    put(ORIGIN.offset(3, 1, 3), HUB + "placeholder");
                } else {
                    put(ORIGIN.offset(7, 1, 3), "extendedae:assembler_matrix_crafter");
                }
            } else if (stage == 4) {
                world.setBlockAndUpdate(ORIGIN, Blocks.AIR.defaultBlockState());
            } else if (stage == 5) {
                world.setBlockAndUpdate(ORIGIN, blocks.get(HUB + "frame").defaultBlockState());
            } else {
                finish(null);
                return;
            }
            advance();
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void restoreRemovedPlacementCells() {
        var lost = new LinkedHashMap<String, String>();
        for (var entry : List.copyOf(installed.entrySet())) {
            if (!world.getBlockState(entry.getKey()).isAir()) continue;
            lost.put(entry.getKey().toShortString(), entry.getValue());
            put(entry.getKey(), HUB + "placeholder");
        }
        for (var entry : upperHalves.entrySet()) {
            if (!world.getBlockState(entry.getKey()).isAir()) continue;
            lost.put(entry.getKey().toShortString(), entry.getValue() + " (upper)");
            put(entry.getKey(), HUB + "placeholder");
        }
        report.put("placement_requiring_native_build_rules", lost);
    }

    private void advance() {
        stage++;
        stageTick = ticks;
    }

    private void inventory(String id) throws Exception {
        var block = blocks.get(id);
        if (id.startsWith(HUB)) return;
        var state = block.defaultBlockState();
        if (!state.hasBlockEntity() && !isStructureVariant(id)) return;
        var row = new LinkedHashMap<String, Object>();
        row.put("id", id);
        try {
            world.setBlockAndUpdate(SCRATCH, state);
            var entity = world.getBlockEntity(SCRATCH);
            boolean accepted = (boolean) member.invoke(null, world, SCRATCH, entity);
            row.put("entity", entity == null ? null : entity.getClass().getName());
            row.put("admitted", accepted);
            if (accepted) {
                if (isStructureVariant(id) || declaresNativeFormation(entity)) {
                    deferred.add(id);
                } else {
                    admitted.add(id);
                }
            }
        } catch (RuntimeException error) {
            row.put("placement_error", error.toString());
        } finally {
            world.setBlockAndUpdate(SCRATCH, Blocks.AIR.defaultBlockState());
        }
        inventory.add(row);
    }

    private static boolean declaresNativeFormation(BlockEntity entity) {
        if (entity == null) return false;
        for (String name : new String[]{"getCluster", "getCurrentCluster", "isStructureFormed", "multiBlock$isFormed"}) {
            try {
                entity.getClass().getMethod(name);
                return true;
            } catch (NoSuchMethodException ignored) {}
        }
        return false;
    }

    private static boolean isStructureVariant(String id) {
        return id.contains("assembler_matrix") || id.contains("matter_warping_matrix")
                || id.contains("tianshu") || id.contains("supercomputing_unit")
                || id.contains("closed_loop_") || id.contains("trinity") || id.contains("digital_storage_core")
                || id.contains("digital_merged_storage_core") || id.contains("digital_pattern_processing_core")
                || id.contains("quantum_") || id.contains("crafting_storage") || id.contains("crafting_accelerator")
                || id.contains("crafting_unit") || id.contains("crafting_monitor") || id.endsWith(":controller")
                || id.contains("overloaded_controller") || id.contains("integrated_working_station")
                || id.contains(":simplify_storage_") || id.contains(":simplify_computation_")
                || id.contains(":simplify_crafting_");
    }

    private void build() {
        var placeholder = blocks.get(HUB + "placeholder");
        for (int x = 0; x < 13; x++) for (int y = 0; y < 13; y++) for (int z = 0; z < 13; z++) {
            int planes = (x == 0 || x == 12 ? 1 : 0) + (y == 0 || y == 12 ? 1 : 0) + (z == 0 || z == 12 ? 1 : 0);
            Block block = planes >= 2 ? blocks.get(HUB + "frame") : planes == 1 ? blocks.get(HUB + "glass") : placeholder;
            world.setBlockAndUpdate(ORIGIN.offset(x,y,z), block.defaultBlockState());
        }
        layout(1, 1, 1, "ae2:controller", "ae2:creative_energy_cell", "ae2:drive", "ae2lpt:loop_integrated_cpu");
        layout(7, 1, 2, "extendedae:assembler_matrix_pattern", "extendedae:assembler_matrix_crafter",
                "extendedae:assembler_matrix_speed", "extendedae_plus:assembler_matrix_hybrid_plus",
                "extendedae_plus:assembler_matrix_pattern_plus", "extendedae_plus:assembler_matrix_crafter_plus",
                "extendedae_plus:assembler_matrix_speed_plus", "extendedae_plus:assembler_matrix_upload_core");
        layout(3, 1, 1, LIGHTNING+"tianshu_supercomputer_controller", LIGHTNING+"tianshu_supercomputer_port");
        layout(4, 1, 1, LIGHTNING+"tianshu_baseline_main_core", LIGHTNING+"storage_supercomputing_unit",
                LIGHTNING+"parallel_supercomputing_unit", LIGHTNING+"closed_loop_pattern_storage", LIGHTNING+"closed_loop_seed_storage");
        layout(5, 1, 1, LIGHTNING+"matter_warping_matrix_controller", LIGHTNING+"matter_warping_matrix_port",
                LIGHTNING+"matter_warping_matrix_stable_main_core", LIGHTNING+"matter_warping_matrix_thread_unit_t1",
                LIGHTNING+"matter_warping_matrix_pattern_storage_t1");
        layout(6, 1, 1, "ae2:quantum_link");
        layout(1, 2, 1, "neoecoprototype:simplify_storage_controller", "neoecoprototype:simplify_storage_casing",
                "neoecoprototype:simplify_storage_network_interface", "neoecoprototype:simplify_storage_interface",
                "neoecoprototype:simplify_storage_vent", "neoecoprototype:simplify_drive");
        layout(2, 2, 1, "neoecoprototype:simplify_computation_system", "neoecoprototype:simplify_computation_casing",
                "neoecoprototype:simplify_computation_network_interface", "neoecoprototype:simplify_computation_drive",
                "neoecoprototype:simplify_computation_interface", "neoecoprototype:simplify_computation_parallel_core",
                "neoecoprototype:simplify_computation_threading_core", "neoecoprototype:simplify_computation_cooling_controller");
        layout(3, 2, 1, "neoecoprototype:simplify_crafting_system", "neoecoprototype:simplify_crafting_casing",
                "neoecoprototype:simplify_crafting_network_interface", "neoecoprototype:simplify_crafting_pattern_bus",
                "neoecoprototype:simplify_crafting_interface", "neoecoprototype:simplify_crafting_worker",
                "neoecoprototype:simplify_crafting_parallel_core", "neoecoprototype:simplify_crafting_vent");
        layout(4, 2, 1, "neoecoae:large_integrated_working_station_interface",
                "neoecoae:large_integrated_working_station_casing", "neoecoae:large_integrated_working_station_input_hatch",
                "neoecoae:large_integrated_working_station_output_hatch", "neoecoae:large_integrated_working_station_smart_cooling_module");
        layout(4, 2, 6, "neoecoae:integrated_working_station");
        layout(5, 2, 1, "neoecoprototype:simplify_trinity_controller",
                "neoecoprototype:simplify_trinity_storage_module", "neoecoprototype:simplify_trinity_computation_module",
                "neoecoprototype:simplify_trinity_crafting_module");
        placeDouble(ORIGIN.offset(11, 2, 1), "ae2cs:ender_emitter");
        placeDouble(ORIGIN.offset(11, 2, 3), "ae2lt:atmospheric_ionizer");
        placeDouble(ORIGIN.offset(11, 2, 5), "ae2lt:tesla_coil");
        Set<String> known = new HashSet<>(installed.values());
        var it = admitted.stream().filter(id -> !known.contains(id)).iterator();
        for (int y = 3; y <= 11 && it.hasNext(); y++) for (int x = 1; x <= 11 && it.hasNext(); x += 2)
            for (int z = 1; z <= 11 && it.hasNext(); z += 2) {
                var position = ORIGIN.offset(x, y, z);
                if (!installed.containsKey(position) && !upperHalves.containsKey(position)) put(position, it.next());
            }
        if (it.hasNext()) throw new IllegalStateException("Single-member placement capacity exceeded");
        report.put("single_member_candidates", admitted.size());
    }

    private void placeDouble(BlockPos position, String id) {
        var block = blocks.get(id);
        if (block == null) return;
        var state = block.defaultBlockState();
        var half = BlockStateProperties.DOUBLE_BLOCK_HALF;
        if (!state.hasProperty(half)) throw new IllegalStateException("Missing native half property for " + id);
        world.setBlock(position, state.setValue(half, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        world.setBlock(position.above(), state.setValue(half, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        installed.put(position, id);
        upperHalves.put(position.above(), id);
    }

    private void layout(int x, int y, int start, String... ids) {
        for (String id : ids) put(ORIGIN.offset(x, y, start++), id);
    }

    private void put(BlockPos pos, String id) {
        var block = blocks.get(id);
        if (block == null) return;
        world.setBlockAndUpdate(pos, block.defaultBlockState());
        if (id.equals(HUB + "placeholder")) installed.remove(pos);
        else installed.put(pos, id);
    }

    private Map<String, Object> observe(String name) throws Exception {
        var snapshot = new LinkedHashMap<String, Object>();
        var hub = HubStructures.find(world, ORIGIN);
        var grid = hub == null ? null : HubNetwork.grid(world, hub);
        snapshot.put("phase", name);
        snapshot.put("hub_formed", hub != null);
        snapshot.put("shell_formed_count", countFormedShell());
        snapshot.put("same_grid_available", grid != null);
        snapshot.put("controller_online", hub != null && HubNetwork.isControllerOnline(world,hub));
        snapshot.put("network_powered", grid != null && grid.getEnergyService().isNetworkPowered());
        snapshot.put("grid_cpus", grid == null ? List.of() : grid.getCraftingService().getCpus().stream()
                .map(cpu -> cpu.getClass().getName()).sorted().toList());
        var members = new ArrayList<Map<String, Object>>();
        for (var entry : installed.entrySet()) {
            var pos = entry.getKey();
            var entity = world.getBlockEntity(pos);
            var row = new LinkedHashMap<String, Object>();
            row.put("pos", pos.toShortString());
            row.put("id", entry.getValue());
            row.put("accepted_by_hub", (boolean) member.invoke(null, world, pos, entity));
            row.put("member_of_formed_hub", hub != null && hub.members().contains(pos));
            row.put("state", world.getBlockState(pos).toString());
            if (entity != null) {
                row.put("entity", entity.getClass().getName());
                var node = (IGridNode) memberNode.invoke(null, world, pos, entity);
                row.put("native_node_present", node != null);
                row.put("on_hub_grid", node != null && grid != null && node.getGrid() == grid);
                row.put("native_node_active", node != null && node.isActive());
                for (String field : new String[]{"isStructureFormed", "multiBlock$isFormed", "isCpuStructureFormed",
                        "isCraftingStructureFormed", "isFormed", "isCpuActive", "getCluster", "getCurrentCluster",
                        "getCpuStorageBytes", "getCpuCoProcessors", "getCraftingPatternCoreCount", "getLastFailureReason"}) {
                    try {
                        Object value = entity.getClass().getMethod(field).invoke(entity);
                        row.put(field, value == null || value instanceof Boolean || value instanceof Number || value instanceof String ? value : value.getClass().getName());
                    } catch (NoSuchMethodException ignored) {}
                }
            }
            members.add(row);
        }
        snapshot.put("members", members);
        var nativeUpperHalves = new LinkedHashMap<String, Boolean>();
        for (var entry : upperHalves.entrySet()) {
            nativeUpperHalves.put(entry.getValue(), world.getBlockState(entry.getKey()).is(blocks.get(entry.getValue())));
        }
        snapshot.put("native_upper_halves_present", nativeUpperHalves);
        return snapshot;
    }

    private int countFormedShell() {
        int count = 0;
        for (int x = 0; x < 13; x++) for (int y = 0; y < 13; y++) for (int z = 0; z < 13; z++) {
            if (x != 0 && x != 12 && y != 0 && y != 12 && z != 0 && z != 12) continue;
            var state = world.getBlockState(ORIGIN.offset(x,y,z));
            var property = state.getBlock().getStateDefinition().getProperty("formed");
            if (property != null && Boolean.TRUE.equals(state.getValue(property))) count++;
        }
        return count;
    }

    private void finish(Throwable error) {
        report.put("ticks", ticks);
        report.put("finished_all_phases", error == null);
        if (error != null) {
            report.put("error", error.toString());
            error.printStackTrace();
        }
        try {
            Files.writeString(evidence.resolve("maximum-compatibility.json"),
                    new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(report));
        } catch (Exception writeError) {
            writeError.printStackTrace();
        }
        done = true;
    }
}

