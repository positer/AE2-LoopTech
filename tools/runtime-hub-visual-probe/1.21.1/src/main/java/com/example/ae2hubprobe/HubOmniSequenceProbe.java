package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import com.example.ae2lightoptimizer.item.ModItems;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.core.definitions.AEBlocks;
import appeng.me.helpers.IGridConnectedBlockEntity;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.google.gson.GsonBuilder;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Observes native structure state and addressing without assigning addon ownership or formed flags. */
public final class HubOmniSequenceProbe {
    private static final BlockPos A = new BlockPos(96, 175, 96);
    private static final String MOD = "molecularmanipulator";
    private static final List<String> MAIN = List.of(
            "omni_computation_controller", "molecular_center_controller", "matter_fabrication_controller",
            "event_horizon_singularity_hub", "star_computation_engine_core", "star_sea_calculation_mainframe",
            "transfinite_compute_nexus", "molecular_auto_crafter");
    private static final List<String> PARTS = List.of(
            "infinite_crafting_storage", "infinite_parallel_matrix", "universal_pattern_matrix",
            "computation_data_entangler", "computation_energy_stabilizer", "computation_output_node",
            "computation_crystal_pylon", "matter_fabrication_pattern_assembly",
            "matter_fabrication_item_input", "matter_fabrication_item_output",
            "matter_fabrication_fluid_input", "matter_fabrication_fluid_output",
            "molecular_center_core", "star_computation_observation_port", "reference_star_position_anchor",
            "event_horizon_flux_pillar", "event_horizon_stabilizer", "event_horizon_lens",
            "matter_fabrication_core", "matter_fabrication_coil", "matter_fabrication_stabilizer");
    private static final Map<String, Object> RESULT = new LinkedHashMap<>();
    private static final Map<String, BlockPos> CONTROLLERS = new LinkedHashMap<>();
    private static final Map<String, BlockPos> MEMBERS = new LinkedHashMap<>();
    private static final List<BlockPos> REJECTED = new ArrayList<>();
    private static final BlockPos MATRIX_PATTERN = A.offset(1, 3, 5);
    private static final BlockPos MATRIX_CORE = A.offset(2, 3, 5);
    private static MinecraftServer server;
    private static Path out;
    private static Method isMember;
    private static ItemStack storedPattern = ItemStack.EMPTY;
    private static boolean forced;
    private static volatile boolean done;
    private static int phase;
    private static int ticks;
    private static ICraftingCPU omniCpu;
    private static IActionSource omniAction;
    private static Future<ICraftingPlan> planksPlan;
    private static Future<ICraftingPlan> stickPlan;
    private static long planksBefore;
    private static long sticksBefore;
    private static int planksRetries;
    private static int stickRetries;
    private static int fabricationInjectTick;

    public static void start(MinecraftServer game, Path evidence) {
        server = game;
        out = evidence.resolve("hub-omnisequence.json");
        try {
            RESULT.put("modVersion", ModList.get().getModContainerById(MOD).orElseThrow().getModInfo().getVersion().toString());
            isMember = HubStructures.class.getDeclaredMethod("member", ServerLevel.class, BlockPos.class, BlockEntity.class);
            isMember.setAccessible(true);
            var level = game.overworld();
            forced = level.setChunkForced(6, 6, true);
            level.getChunk(6, 6);
            for (int x = 0; x < 13; x++) for (int y = 0; y < 13; y++) for (int z = 0; z < 13; z++) {
                int faces = (x == 0 || x == 12 ? 1 : 0) + (y == 0 || y == 12 ? 1 : 0) + (z == 0 || z == 12 ? 1 : 0);
                var block = faces >= 2 ? ModBlocks.HUB_FRAME.get() : faces == 1 ? ModBlocks.HUB_GLASS.get() : ModBlocks.HUB_PLACEHOLDER.get();
                level.setBlockAndUpdate(A.offset(x, y, z), block.defaultBlockState());
            }
            level.setBlockAndUpdate(A.offset(1, 1, 1), AEBlocks.CONTROLLER.block().defaultBlockState());
            level.setBlockAndUpdate(A.offset(2, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            var drivePos = A.offset(3, 1, 1);
            level.setBlockAndUpdate(drivePos, AEBlocks.DRIVE.block().defaultBlockState());
            var drive = (DriveBlockEntity)level.getBlockEntity(drivePos);
            drive.getInternalInventory().setItemDirect(0, new ItemStack(ModItems.INFINITE_LOOP_STORAGE_CELL.get()));
            for (int i = 0; i < MAIN.size(); i++) {
                var position = A.offset(2 + 3 * (i % 4), 2, 3 + 4 * (i / 4));
                CONTROLLERS.put(MAIN.get(i), position);
                set(position, MAIN.get(i));
            }
            NeoForge.EVENT_BUS.addListener(HubOmniSequenceProbe::tick);
        } catch (Throwable error) {
            finish(error);
        }
    }

    public static boolean finished() {
        return done;
    }

    private static void set(BlockPos position, String path) {
        setBlock(position, MOD, path);
    }

    private static void setBlock(BlockPos position, String namespace, String path) {
        var key = ResourceLocation.fromNamespaceAndPath(namespace, path);
        if (!BuiltInRegistries.BLOCK.containsKey(key)) throw new AssertionError("Required native block is missing: " + key);
        server.overworld().setBlockAndUpdate(position, BuiltInRegistries.BLOCK.get(key).defaultBlockState());
    }

    private static void placeParts() {
        for (int i = 0; i < PARTS.size(); i++) {
            var position = A.offset(1 + i % 9, 5 + (i / 9) * 2, 9);
            MEMBERS.put(PARTS.get(i), position);
            set(position, PARTS.get(i));
        }
    }

    private static Object call(Object receiver, String method) throws ReflectiveOperationException {
        if (receiver == null) return null;
        try {
            return receiver.getClass().getMethod(method).invoke(receiver);
        } catch (NoSuchMethodException absent) {
            return null;
        }
    }

    private static IGridNode node(BlockEntity tile) {
        if (tile instanceof IGridConnectedBlockEntity listener) return listener.getMainNode().getNode();
        if (tile instanceof IInWorldGridNodeHost host) return host.getGridNode(Direction.NORTH);
        return null;
    }

    private static Map<String, Object> snapshot(Map<String, BlockPos> positions, IGrid grid) throws ReflectiveOperationException {
        var level = server.overworld();
        var result = new LinkedHashMap<String, Object>();
        for (var entry : positions.entrySet()) {
            var pos = entry.getValue();
            var be = level.getBlockEntity(pos);
            var facts = new LinkedHashMap<String, Object>();
            facts.put("pos", pos.toShortString());
            facts.put("entity", be == null ? null : be.getClass().getSimpleName());
            facts.put("admissible", isMember.invoke(null, level, pos, be));
            var real = node(be);
            facts.put("onHubGrid", real != null && grid != null && real.getGrid() == grid);
            facts.put("nodeActive", real != null && real.isActive());
            facts.put("nativeFormed", call(be, "isFormed"));
            facts.put("nativeStructureFormed", call(be, "isStructureFormed"));
            var inspection = call(be, "inspection");
            if (inspection != null) facts.put("nativeInspectionFormed", call(inspection, "formed"));
            if (entry.getKey().startsWith("matter_fabrication_") && be != null
                    && (be.getClass().getSimpleName().contains("Port") || be.getClass().getSimpleName().contains("Assembly"))) {
                Object controller = call(be, "getController");
                facts.put("nativeControllerResolved", controller == level.getBlockEntity(CONTROLLERS.get("matter_fabrication_controller"))
                        && controller != null);
            }
            if (entry.getKey().equals("star_computation_observation_port") || entry.getKey().equals("reference_star_position_anchor")) {
                var host = Class.forName("com.atir.molecularmanipulator.blockentity.StarComputationEngineCoreBlockEntity");
                Object controller = host.getMethod("findCore", net.minecraft.world.level.Level.class, BlockPos.class).invoke(null, level, pos);
                facts.put("nativeControllerResolved", controller == level.getBlockEntity(CONTROLLERS.get("star_computation_engine_core"))
                        && controller != null);
            }
            result.put(entry.getKey(), facts);
        }
        return result;
    }

    private static void tick(ServerTickEvent.Post event) {
        if (done || event.getServer() != server) return;
        try {
            if (++ticks % 145 != 0) return;
            var level = server.overworld();
            var hub = HubStructures.find(level, A);
            var grid = hub == null ? null : HubNetwork.grid(level, hub);
            var stage = new LinkedHashMap<String, Object>();
            stage.put("hubFormed", hub != null);
            stage.put("sharedGridPowered", grid != null && grid.getEnergyService().isNetworkPowered());
            stage.put("controllers", snapshot(CONTROLLERS, grid));
            stage.put("parts", snapshot(MEMBERS, grid));
            if (phase == 0) {
                RESULT.put("coresOnly", stage);
                var cpu = level.getBlockEntity(CONTROLLERS.get("omni_computation_controller"));
                check("controller without computation components stays inactive", Boolean.FALSE.equals(call(cpu, "isStructureFormed")));
                placeParts();
                set(A.offset(8, 9, 1), "molecular_center_stabilizer");
                for (int i = 0; i < 14; i++) set(crystal(i), "molecular_center_coil");
                set(A.offset(1, 8, 1), "white_hole_resource_core");
                set(A.offset(2, 8, 1), "singularity_crystal_tower");
                for (int i = 0; i < 8; i++) set(capture(i), "black_hole_capture_node");
                set(A.offset(3, 8, 1), "star_orrery_engraved_plinth");
                set(A.offset(4, 8, 1), "star_orrery_gilded_plinth");
                for (int i = 0; i < 3; i++) set(A.offset(1 + i, 8, 2), "star_computation_observation_port");
                for (int i = 0; i < 23; i++) set(anchor(i), "reference_star_position_anchor");
            } else if (phase == 1) {
                RESULT.put("allRepresentativeParts", stage);
                for (var part : MEMBERS.values()) {
                    if (!Boolean.TRUE.equals(isMember.invoke(null, level, part, level.getBlockEntity(part)))) {
                        REJECTED.add(part);
                        level.setBlockAndUpdate(part, ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                    }
                }
                RESULT.put("rejectedPositions", REJECTED.stream().map(BlockPos::toShortString).toList());
                check("allFunctionComponentsAdmitted", REJECTED.isEmpty());
                check("allComponentsHubFormed", hub != null && grid != null);
                verifyFabrication(level, true);
                verifyComputation(level, grid);
                verifyMolecular(level, true);
                writeMolecularPattern(level);
                verifyEndgame(level, true, 1);
                set(A.offset(10, 5, 9), "matter_fabrication_item_input");
            } else if (phase == 2) {
                RESULT.put("duplicateInput", stage);
                check("duplicateOnlyDisablesFabrication", hub != null && grid != null);
                verifyFabrication(level, false);
                verifyComputation(level, grid);
                verifyEndgame(level, true, 1);
                blank(level, A.offset(10, 5, 9));
                blank(level, MEMBERS.get("matter_fabrication_coil"));
                blank(level, crystal(13));
                blank(level, capture(7));
                blank(level, anchor(22));
            } else if (phase == 3) {
                RESULT.put("missingCoil", stage);
                check("missingCoreOnlyDisablesFabrication", hub != null && grid != null);
                verifyFabrication(level, false);
                verifyMolecular(level, false);
                verifyEndgame(level, false, 0);
                set(capture(7), "black_hole_capture_node");
                set(anchor(22), "reference_star_position_anchor");
                set(crystal(13), "molecular_center_coil");
                set(MEMBERS.get("matter_fabrication_coil"), "matter_fabrication_coil");
            } else if (phase == 4) {
                RESULT.put("restoredCoil", stage);
                check("fabricationRestored", hub != null && grid != null);
                verifyFabrication(level, true);
                verifyMolecular(level, true);
                verifyPattern(level);
                verifyEndgame(level, true, 1);
                level.removeBlock(A, false);
            } else if (phase == 5) {
                RESULT.put("brokenHub", stage);
                check("shellBreakUnformsHub", hub == null);
                verifyFabrication(level, false);
                verifyMolecular(level, false);
                check("star port loses controller on shell break", nativeStarOwner(level, MEMBERS.get("star_computation_observation_port")) == null);
                check("star anchor loses controller on shell break", nativeStarOwner(level, MEMBERS.get("reference_star_position_anchor")) == null);
                setBlock(MATRIX_PATTERN, "extendedae", "assembler_matrix_pattern");
                setBlock(MATRIX_CORE, MOD, "assembler_matrix_molecular_core");
                level.setBlockAndUpdate(A, ModBlocks.HUB_FRAME.get().defaultBlockState());
            } else if (phase == 6) {
                RESULT.put("reformedHub", stage);
                verifyMolecular(level, true);
                verifyPattern(level);
                verifyEndgame(level, true, 1);
                toggleCollection(level, true);
                var inPort = level.getBlockEntity(MEMBERS.get("matter_fabrication_item_input"));
                var inv = (IItemHandler) call(inPort, "getInventory");
                check("matter fabrication input accepts quartz", inv.insertItem(0, new ItemStack(Items.QUARTZ, 4), false).isEmpty());
                check("matter fabrication input accepts bone meal", inv.insertItem(1, new ItemStack(Items.BONE_MEAL, 4), false).isEmpty());
                fabricationInjectTick = ticks;
            } else if (phase == 7) {
                var machine = level.getBlockEntity(CONTROLLERS.get("event_horizon_singularity_hub"));
                var resources = (List<?>) call(machine, "collectionResources");
                long logs = grid.getStorageService().getInventory().getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG));
                RESULT.put("singularityCollectedOakLogs", logs);
                RESULT.put("singularityCollectionStatus", Map.of("active", call(machine, "collectionActive"),
                        "status", String.valueOf(call(machine, "status")), "networkOnline", call(machine, "networkOnline"),
                        "configuredResources", resources.size(), "includesOakLog", resources.contains(Items.OAK_LOG)));
                check("native singularity collection reaches real ME storage", logs > 0);
                toggleCollection(level, false);

                verifyStarUpgradeAndUi(level);

                var omniOwner = level.getBlockEntity(CONTROLLERS.get("omni_computation_controller"));
                omniAction = IActionSource.ofMachine((IGridConnectedBlockEntity) omniOwner);
                var cpus = (List<?>) call(omniOwner, "allCpus");
                check("omni cpu list non-empty", !cpus.isEmpty());
                omniCpu = (ICraftingCPU) cpus.getFirst();
                var storage = grid.getStorageService().getInventory();
                var logKey = AEItemKey.of(Items.OAK_LOG);
                if (storage.extract(logKey, 4, Actionable.SIMULATE, omniAction) < 4) {
                    storage.insert(logKey, 16, Actionable.MODULATE, omniAction);
                }
                planksBefore = storage.getAvailableStacks().get(AEItemKey.of(Items.OAK_PLANKS));
                var crafting = grid.getCraftingService();
                check("molecular pattern visible to AE2 crafting", !crafting.getCraftingFor(AEItemKey.of(Items.OAK_PLANKS)).isEmpty());
                planksPlan = crafting.beginCraftingCalculation(level, () -> omniAction, AEItemKey.of(Items.OAK_PLANKS), 4,
                        CalculationStrategy.REPORT_MISSING_ITEMS);
            } else if (phase == 8) {
                check("planks plan ready", planksPlan != null && planksPlan.isDone());
                var order = planksPlan.get();
                var storage = grid.getStorageService().getInventory();
                var logKey = AEItemKey.of(Items.OAK_LOG);
                RESULT.put("planksPlanDebug", Map.of(
                        "simulation", order.simulation(),
                        "bytes", order.bytes(),
                        "missing", order.missingItems().keySet().stream().map(k -> k + "=" + order.missingItems().get(k)).toList(),
                        "liveOakLog", storage.getAvailableStacks().get(logKey),
                        "cachedOakLog", grid.getStorageService().getCachedInventory().get(logKey),
                        "extractableOakLog", storage.extract(logKey, 4, Actionable.SIMULATE, omniAction)));
                if ((order.simulation() || !order.missingItems().isEmpty()) && planksRetries++ == 0) {
                    RESULT.put("planksFirstTransientPlan", RESULT.get("planksPlanDebug"));
                    planksPlan = grid.getCraftingService().beginCraftingCalculation(level, () -> omniAction, AEItemKey.of(Items.OAK_PLANKS), 4,
                            CalculationStrategy.REPORT_MISSING_ITEMS);
                    return;
                }
                check("planks plan valid", !order.simulation() && order.missingItems().isEmpty());
                var submit = grid.getCraftingService().submitJob(order, null, omniCpu, false, omniAction);
                check("omni cpu accepted planks job", submit.successful());

                installMatrixStickPattern(level);
            } else if (phase == 9) {
                long planksNow = grid.getStorageService().getInventory().getAvailableStacks().get(AEItemKey.of(Items.OAK_PLANKS));
                boolean planksDone = planksNow - planksBefore >= 4;
                RESULT.put("omniCpuOrderCompleted", planksDone);
                check("omni cpu completed planks order", planksDone);

                verifyMolecularMatrixCluster(level);
                var storage = grid.getStorageService().getInventory();
                var plankKey = AEItemKey.of(Items.OAK_PLANKS);
                if (storage.extract(plankKey, 2, Actionable.SIMULATE, omniAction) < 2) {
                    storage.insert(plankKey, 4, Actionable.MODULATE, omniAction);
                }
                sticksBefore = storage.getAvailableStacks().get(AEItemKey.of(Items.STICK));
                check("matrix stick pattern visible to AE2", !grid.getCraftingService().getCraftingFor(AEItemKey.of(Items.STICK)).isEmpty());
                stickPlan = grid.getCraftingService().beginCraftingCalculation(level, () -> omniAction, AEItemKey.of(Items.STICK), 4,
                        CalculationStrategy.REPORT_MISSING_ITEMS);
            } else if (phase == 10) {
                check("stick plan ready", stickPlan != null && stickPlan.isDone());
                var order = stickPlan.get();
                var storage = grid.getStorageService().getInventory();
                var plankKey = AEItemKey.of(Items.OAK_PLANKS);
                RESULT.put("stickPlanDebug", Map.of(
                        "simulation", order.simulation(),
                        "bytes", order.bytes(),
                        "missing", order.missingItems().keySet().stream().map(k -> k + "=" + order.missingItems().get(k)).toList(),
                        "livePlanks", storage.getAvailableStacks().get(plankKey),
                        "cachedPlanks", grid.getStorageService().getCachedInventory().get(plankKey),
                        "extractablePlanks", storage.extract(plankKey, 2, Actionable.SIMULATE, omniAction)));
                if ((order.simulation() || !order.missingItems().isEmpty()) && stickRetries++ == 0) {
                    RESULT.put("stickFirstTransientPlan", RESULT.get("stickPlanDebug"));
                    stickPlan = grid.getCraftingService().beginCraftingCalculation(level, () -> omniAction, AEItemKey.of(Items.STICK), 4,
                            CalculationStrategy.REPORT_MISSING_ITEMS);
                    return;
                }
                check("stick plan valid", !order.simulation() && order.missingItems().isEmpty());
                var submit = grid.getCraftingService().submitJob(order, null, omniCpu, false, omniAction);
                check("molecular matrix accepted stick job", submit.successful());
            } else {
                long sticksNow = grid.getStorageService().getInventory().getAvailableStacks().get(AEItemKey.of(Items.STICK));
                boolean sticksDone = sticksNow - sticksBefore >= 4;
                RESULT.put("molecularMatrixCoreOrderCompleted", sticksDone);
                check("molecular matrix core completed stick order", sticksDone);
                verifyMatterFabricationResult(level);
                finish(null);
            }
            phase++;
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static void blank(ServerLevel level, BlockPos position) {
        level.setBlockAndUpdate(position, ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
    }

    private static void check(String name, boolean condition) {
        if (!condition) throw new AssertionError(name);
    }

    private static void verifyComputation(ServerLevel level, IGrid grid) throws ReflectiveOperationException {
        var owner = level.getBlockEntity(CONTROLLERS.get("omni_computation_controller"));
        long bytes = ((Number) call(owner, "getStorageBytes")).longValue();
        var cpus = (List<?>) call(owner, "allCpus");
        boolean registered = cpus.stream().anyMatch(cpu -> grid.getCraftingService().getCpus().contains(cpu));
        RESULT.put("omniCpuStage" + phase, Map.of("bytes", bytes, "nativeCpus", cpus.size(), "published", registered));
        check("real Omni computation controller formed", Boolean.TRUE.equals(call(owner, "isStructureFormed")));
        check("Omni exposes its own CPU capacity", bytes > 0 && !cpus.isEmpty());
        check("Omni CPU published to AE2", registered);
    }

    private static BlockPos capture(int i) {
        return A.offset(1 + i, 8, 4);
    }

    private static BlockPos anchor(int i) {
        return A.offset(1 + i % 8, 10, 1 + i / 8);
    }

    private static Object nativeStarOwner(ServerLevel level, BlockPos pos) throws ReflectiveOperationException {
        var host = Class.forName("com.atir.molecularmanipulator.blockentity.StarComputationEngineCoreBlockEntity");
        return host.getMethod("findCore", net.minecraft.world.level.Level.class, BlockPos.class).invoke(null, level, pos);
    }

    private static void toggleCollection(ServerLevel level, boolean expected) throws ReflectiveOperationException {
        var machine = level.getBlockEntity(CONTROLLERS.get("event_horizon_singularity_hub"));
        var player = FakePlayerFactory.getMinecraft(level);
        var pos = machine.getBlockPos();
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        machine.getClass().getMethod("toggleCollection", net.minecraft.server.level.ServerPlayer.class).invoke(machine, player);
        check("native collection toggle " + expected, Boolean.valueOf(expected).equals(call(machine, "collectionActive")));
    }

    private static void verifyEndgame(ServerLevel level, boolean singularityFormed, int rings) throws ReflectiveOperationException {
        var singularity = level.getBlockEntity(CONTROLLERS.get("event_horizon_singularity_hub"));
        var star = level.getBlockEntity(CONTROLLERS.get("star_computation_engine_core"));
        check("stationary singularity native formation", Boolean.valueOf(singularityFormed).equals(call(singularity, "formed")));
        check("stationary singularity does not offer blueprint motion", "incomplete".equals(call(call(singularity, "motion"), "startBlockReason")));
        check("native star body forms", Boolean.TRUE.equals(call(star, "isFormed")));
        check("native star ring count " + rings, Integer.valueOf(rings).equals(call(star, "getLitRings")));
        var observationPort = MEMBERS.get("star_computation_observation_port");
        check("native observation port resolves", nativeStarOwner(level, observationPort) == star);
        var portState = level.getBlockState(observationPort);
        var formedProperty = (net.minecraft.world.level.block.state.properties.BooleanProperty)
                portState.getBlock().getStateDefinition().getProperty("formed");
        check("native port interaction sees formed state", portState.getValue(formedProperty));
        check("native anchor resolves iff its ring is complete", (nativeStarOwner(level, MEMBERS.get("reference_star_position_anchor")) == star) == (rings > 0));
        RESULT.put("endgameStage" + phase, Map.of("singularityFormed", singularityFormed, "litRings", rings,
                "effectiveLevel", call(star, "getEffectiveLevel")));
    }

    private static InternalInventory molecularInventory(ServerLevel level) throws ReflectiveOperationException {
        var owner = level.getBlockEntity(CONTROLLERS.get("molecular_center_controller"));
        return (InternalInventory) call(call(owner, "getLogic"), "getFullPatternInventory");
    }

    @SuppressWarnings("unchecked")
    private static void writeMolecularPattern(ServerLevel level) throws ReflectiveOperationException {
        var recipe = (RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager()
                .byKey(ResourceLocation.parse("minecraft:oak_planks")).orElseThrow();
        var inputs = new ItemStack[9];
        java.util.Arrays.fill(inputs, ItemStack.EMPTY);
        inputs[0] = new ItemStack(Items.OAK_LOG);
        storedPattern = PatternDetailsHelper.encodeCraftingPattern(recipe, inputs, new ItemStack(Items.OAK_PLANKS, 4), false, false);
        var inventory = molecularInventory(level);
        check("native molecular pattern accepted", inventory.insertItem(0, storedPattern.copy(), false).isEmpty());
        var owner = level.getBlockEntity(CONTROLLERS.get("molecular_center_controller"));
        Method save = owner.getClass().getDeclaredMethod("savePatternShards", net.minecraft.core.HolderLookup.Provider.class);
        save.setAccessible(true);
        save.invoke(owner, level.registryAccess());
        var crystal = level.getBlockEntity(crystal(0));
        check("real crystal owns native pattern data", ((net.minecraft.nbt.ListTag)call(crystal, "patterns")).size() == 1);
        verifyPattern(level);
    }

    private static void verifyPattern(ServerLevel level) throws ReflectiveOperationException {
        var inventory = molecularInventory(level);
        check("native pattern recovered once", inventory.getStackInSlot(0).getCount() == 1
                && ItemStack.isSameItemSameComponents(storedPattern, inventory.getStackInSlot(0)));
        RESULT.put("patternStage" + phase, true);
    }

    private static BlockPos crystal(int i) {
        return A.offset(1 + i % 7, 9, 1 + i / 7);
    }

    private static void verifyMolecular(ServerLevel level, boolean expected) throws ReflectiveOperationException {
        var owner = level.getBlockEntity(CONTROLLERS.get("molecular_center_controller"));
        check("molecular native formed " + expected, Boolean.valueOf(expected).equals(call(owner, "isFormed")));
        if (!expected) {
            RESULT.put("molecularStage" + phase, Map.of("formed", false));
            return;
        }
        var positionsMethod = owner.getClass().getDeclaredMethod("patternCrystalPositions");
        positionsMethod.setAccessible(true);
        var positions = (BlockPos[]) positionsMethod.invoke(owner);
        var targets = new java.util.HashSet<BlockPos>(List.of(positions));
        for (int i = 0; i < 14; i++) check("native crystal addresses " + i, targets.remove(crystal(i)));
        var present = owner.getClass().getDeclaredMethod("allPatternCrystalsPresent");
        present.setAccessible(true);
        check("native library reachable", Boolean.TRUE.equals(present.invoke(owner)));
        RESULT.put("molecularStage" + phase, Map.of("formed", true, "crystals", positions.length));
    }

    private static void verifyFabrication(ServerLevel level, boolean expected) throws ReflectiveOperationException {
        var owner = level.getBlockEntity(CONTROLLERS.get("matter_fabrication_controller"));
        check("native fabrication state expected " + expected, Boolean.valueOf(expected).equals(call(owner, "isStructureFormed")));
        Method refresh = owner.getClass().getDeclaredMethod("refreshServiceCache");
        refresh.setAccessible(true);
        refresh.invoke(owner);
        var ports = owner.getClass().getDeclaredField("servicePorts");
        var assemblies = owner.getClass().getDeclaredField("serviceAssemblies");
        ports.setAccessible(true);
        assemblies.setAccessible(true);
        if (expected) {
            check("native machine addresses four I/O ports", ((Map<?, ?>) ports.get(owner)).size() == 4);
            check("native machine addresses pattern assembly", ((List<?>) assemblies.get(owner)).size() == 1);
        }
        for (var path : List.of("item_input", "item_output", "fluid_input", "fluid_output", "pattern_assembly")) {
            var service = level.getBlockEntity(MEMBERS.get("matter_fabrication_" + path));
            check("native service addresses the well: " + path, (call(service, "getController") == owner) == expected);
        }
        RESULT.put("fabricationLifecycleStage" + phase, Map.of("formed", expected,
                "nativePorts", ((Map<?, ?>) ports.get(owner)).size(), "nativePatternAssemblies", ((List<?>) assemblies.get(owner)).size()));
    }

    private static void verifyStarUpgradeAndUi(ServerLevel level) throws ReflectiveOperationException {
        var star = level.getBlockEntity(CONTROLLERS.get("star_computation_engine_core"));
        var player = FakePlayerFactory.getMinecraft(level);
        var spos = star.getBlockPos();
        player.setPos(spos.getX() + 0.5, spos.getY(), spos.getZ() + 0.5);
        Method startUpgrade = star.getClass().getMethod("startUpgrade", int.class, net.minecraft.server.level.ServerPlayer.class);
        boolean u2 = (boolean) startUpgrade.invoke(star, 2, player);
        String s2 = String.valueOf(call(star, "getUpgradeStatus"));
        boolean u4 = (boolean) startUpgrade.invoke(star, 4, player);
        String s4 = String.valueOf(call(star, "getUpgradeStatus"));
        boolean exteriorClear = level.getBlockState(A.offset(-1, 2, 0)).isAir()
                && level.getBlockState(A.offset(13, 2, 0)).isAir();
        check("star tier 2 auto-build blocked in hub", !u2);
        check("star tier 4 reaches native condition check", !u4 && "structure".equals(s4));
        check("star upgrade keeps hub exterior clear", exteriorClear);
        RESULT.put("starUpgradeCheck", Map.of("tier2Started", u2, "tier2Status", s2,
                "tier4Started", u4, "tier4Status", s4, "exteriorClear", exteriorClear));

        Class<?> menusClass = Class.forName("com.example.ae2lightoptimizer.hub.ui.HubMemberMenus");
        Method hasMenu = menusClass.getDeclaredMethod("hasMenu", BlockEntity.class);
        hasMenu.setAccessible(true);
        Method opensUi = menusClass.getDeclaredMethod("opensUiViaUseWithoutItem", Class.class);
        opensUi.setAccessible(true);

        var ui = new LinkedHashMap<String, Object>();
        for (String role : List.of("matter_fabrication_controller", "molecular_center_controller",
                "event_horizon_singularity_hub", "star_computation_engine_core", "omni_computation_controller")) {
            var be = level.getBlockEntity(CONTROLLERS.get(role));
            boolean detected = Boolean.TRUE.equals(hasMenu.invoke(null, be));
            ui.put(role, detected);
            check("ui detection for " + role, detected);
        }
        Class<?> exAsm = Class.forName("com.glodblock.github.extendedae.common.blocks.BlockExMolecularAssembler");
        boolean exAsmDetected = Boolean.TRUE.equals(opensUi.invoke(null, exAsm));
        ui.put("extendedae_BlockExMolecularAssembler_openGui", exAsmDetected);
        check("ui detection for BlockExMolecularAssembler openGui", exAsmDetected);
        RESULT.put("uiDetection", ui);
    }

    @SuppressWarnings("unchecked")
    private static void installMatrixStickPattern(ServerLevel level) throws ReflectiveOperationException {
        var recipe = (RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager()
                .byKey(ResourceLocation.parse("minecraft:stick")).orElseThrow();
        var inputs = new ItemStack[9];
        java.util.Arrays.fill(inputs, ItemStack.EMPTY);
        inputs[0] = new ItemStack(Items.OAK_PLANKS);
        inputs[3] = new ItemStack(Items.OAK_PLANKS);
        var stickPattern = PatternDetailsHelper.encodeCraftingPattern(recipe, inputs, new ItemStack(Items.STICK, 4), false, false);
        var patternBe = level.getBlockEntity(MATRIX_PATTERN);
        var patInv = (InternalInventory) call(patternBe, "getPatternInventory");
        check("matrix pattern accepted stick card", patInv.insertItem(0, stickPattern, false).isEmpty());
        call(patternBe, "updatePatterns");
        if (patternBe instanceof IGridConnectedBlockEntity gcb && gcb.getMainNode().getNode() != null) {
            ICraftingProvider.requestUpdate(gcb.getMainNode());
        }
    }

    private static void verifyMolecularMatrixCluster(ServerLevel level) throws ReflectiveOperationException {
        var patternBe = level.getBlockEntity(MATRIX_PATTERN);
        var coreBe = level.getBlockEntity(MATRIX_CORE);
        var c1 = call(patternBe, "getCluster");
        var c2 = call(coreBe, "getCluster");
        boolean shared = c1 != null && c1 == c2;
        boolean active = shared && Boolean.FALSE.equals(call(c1, "isDestroyed")) && Boolean.FALSE.equals(call(c1, "isBusy"));
        var clusterInfo = new LinkedHashMap<String, Object>();
        clusterInfo.put("sharedCluster", shared);
        clusterInfo.put("active", active);
        clusterInfo.put("destroyed", c1 == null ? null : call(c1, "isDestroyed"));
        clusterInfo.put("busy", c1 == null ? null : call(c1, "isBusy"));
        clusterInfo.put("c1Present", c1 != null);
        clusterInfo.put("c2Present", c2 != null);
        RESULT.put("molecularMatrixCluster", clusterInfo);
        check("molecular matrix core shares hub cluster", shared);
        check("molecular matrix cluster active without native crafter", active);
    }

    private static void verifyMatterFabricationResult(ServerLevel level) throws ReflectiveOperationException {
        var mf = level.getBlockEntity(CONTROLLERS.get("matter_fabrication_controller"));
        var inPort = level.getBlockEntity(MEMBERS.get("matter_fabrication_item_input"));
        var outPort = level.getBlockEntity(MEMBERS.get("matter_fabrication_item_output"));
        var inInv = (IItemHandler) call(inPort, "getInventory");
        var outInv = (IItemHandler) call(outPort, "getInventory");
        int calciteOut = 0;
        for (int i = 0; i < outInv.getSlots(); i++) {
            ItemStack st = outInv.getStackInSlot(i);
            if (st.is(Items.CALCITE)) calciteOut += st.getCount();
        }
        int quartzIn = 0;
        for (int i = 0; i < inInv.getSlots(); i++) {
            ItemStack st = inInv.getStackInSlot(i);
            if (st.is(Items.QUARTZ)) quartzIn += st.getCount();
        }
        String state = String.valueOf(call(mf, "getProcessingState"));
        Object progress = call(mf, "getProgress");
        RESULT.put("matterFabricationResult", Map.of(
                "elapsedTicksSinceInject", ticks - fabricationInjectTick,
                "processingState", state,
                "progress", progress,
                "remainingQuartzIn", quartzIn,
                "calciteOut", calciteOut));
        if (calciteOut > 0) {
            RESULT.put("matterFabricationProcessed", true);
        } else {
            RESULT.put("matterFabricationProcessed", false);
        }
    }

    private static void finish(Throwable error) {
        try {
            RESULT.put("diagnosticCompleted", error == null);
            if (error != null) RESULT.put("error", error.toString());
            RESULT.put("ticks", ticks);
            Files.writeString(out, new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(RESULT));
        } catch (Exception failure) {
            failure.printStackTrace();
        } finally {
            if (forced) server.overworld().setChunkForced(6, 6, false);
            done = true;
        }
    }
}
