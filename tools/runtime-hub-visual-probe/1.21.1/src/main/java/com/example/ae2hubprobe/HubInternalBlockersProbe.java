package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.helpers.patternprovider.PatternContainer;
import appeng.me.helpers.IGridConnectedBlockEntity;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;
import com.google.gson.GsonBuilder;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Isolated real-game probe for AE2LpT 0.1.5 internal blockers (LPT-01 / LPT-02).
 * Supports AE2LPT_QA_BLOCKER_MODE=repro (against unpatched baseline JAR) and
 * verify (against patched JAR, including direct and checkpoint/resume restart modes).
 */
public final class HubInternalBlockersProbe {
    private static final String MODE = "repro".equalsIgnoreCase(System.getenv("AE2LPT_QA_BLOCKER_MODE")) ? "repro" : "verify";
    private static final AEItemKey OAK_LOG = AEItemKey.of(Items.OAK_LOG);
    private static final AEItemKey OAK_PLANKS = AEItemKey.of(Items.OAK_PLANKS);
    private static final AEItemKey BIRCH_LOG = AEItemKey.of(Items.BIRCH_LOG);
    private static final AEItemKey BIRCH_PLANKS = AEItemKey.of(Items.BIRCH_PLANKS);

    private static final BlockPos A1 = new BlockPos(288, 220, 32);
    private static final BlockPos A2 = new BlockPos(320, 220, 32);
    private static final BlockPos A3 = new BlockPos(1024, 220, 1024);
    private static final BlockPos A4 = new BlockPos(384, 220, 32);
    private static final BlockPos A5 = new BlockPos(416, 220, 32);

    private static MinecraftServer server;
    private static Path evidenceDir;
    private static volatile boolean done;
    private static int tick;
    private static final Map<String, Object> report = new LinkedHashMap<>();
    private static final List<BlockPos> forcedAnchors = new ArrayList<>();

    private static CaseLpt01Single lpt01Group1;
    private static CaseLpt01Single lpt01Group2;
    private static CaseLpt01Shared lpt01Group3;
    private static CaseLpt02Main lpt02Main;
    private static CaseLpt02Overload lpt02Overload;
    private static ReproState reproState;

    public static boolean finished() {
        return done;
    }

    public static void start(MinecraftServer srv, Path evidence) {
        if (!srv.isSameThread()) {
            srv.execute(() -> start(srv, evidence));
            return;
        }
        if (server != null) return;
        server = srv;
        evidenceDir = evidence;
        report.put("mode", MODE);
        report.put("scope", CpuRestartQa.scope());
        report.put("advanced_ae_loaded", ModList.get().isLoaded("advanced_ae"));
        report.put("ae2lt_loaded", ModList.get().isLoaded("ae2lt"));
        if (!ModList.get().isLoaded("advanced_ae") || !ModList.get().isLoaded("ae2lt")) {
            finish(new IllegalStateException("Both advanced_ae and ae2lt must be loaded"));
            return;
        }
        try {
            ServerLevel level = srv.overworld();
            if ("repro".equals(MODE)) {
                reproState = new ReproState(level);
            } else if (CpuRestartQa.resume()) {
                lpt01Group3 = new CaseLpt01Shared(level, A3, true);
            } else {
                lpt01Group1 = new CaseLpt01Single(level, A1, true);
                lpt01Group2 = new CaseLpt01Single(level, A2, false);
                lpt01Group3 = new CaseLpt01Shared(level, A3, false);
                lpt02Main = new CaseLpt02Main(level, A4);
                lpt02Overload = new CaseLpt02Overload(level, A5);
            }
            NeoForge.EVENT_BUS.addListener(HubInternalBlockersProbe::onTick);
        } catch (Throwable t) {
            finish(t);
        }
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (done || event.getServer() != server) return;
        try {
            tick++;
            if (tick % 100 == 0) {
                report.put("last_states_tick_" + tick, describeStates());
            }
            if (tick > 1800) {
                report.put("timeout_states", describeStates());
                throw new AssertionError("Timeout at tick " + tick + " state=" + describeStates());
            }
            ServerLevel level = server.overworld();
            if ("repro".equals(MODE)) {
                reproState.step(level);
                if (reproState.done) finish(null);
                return;
            }
            if (CpuRestartQa.resume()) {
                lpt01Group3.step(level);
                if (lpt01Group3.done) finish(null);
                return;
            }
            lpt01Group1.step(level);
            lpt01Group2.step(level);
            lpt01Group3.step(level);
            lpt02Main.step(level);
            lpt02Overload.step(level);
            if (lpt01Group1.done && lpt01Group2.done && lpt01Group3.done && lpt02Main.done && lpt02Overload.done) {
                finish(null);
            }
        } catch (Throwable t) {
            finish(t);
        }
    }

    private static String describeStates() {
        var list = new ArrayList<String>();
        if (reproState != null) list.add("repro:" + reproState.phase);
        if (lpt01Group1 != null) list.add("g1:" + lpt01Group1.phase + "/" + lpt01Group1.done);
        if (lpt01Group2 != null) list.add("g2:" + lpt01Group2.phase + "/" + lpt01Group2.done);
        if (lpt01Group3 != null) list.add("g3:" + lpt01Group3.phase + "/" + lpt01Group3.done);
        if (lpt02Main != null) list.add("lpt02:" + lpt02Main.phase + "/" + lpt02Main.done);
        if (lpt02Overload != null) list.add("lpt02ov:" + lpt02Overload.phase + "/" + lpt02Overload.done);
        return String.join(",", list);
    }

    private static void finish(Throwable failure) {
        if (done) return;
        report.put("ticks", tick);
        report.put("passed", failure == null);
        if (failure != null) {
            report.put("error", failure.toString());
            failure.printStackTrace();
        }
        String fileName = "repro".equals(MODE) ? "hub-internal-blockers-repro.json" : "hub-internal-blockers-verify.json";
        try {
            Files.createDirectories(evidenceDir);
            Files.writeString(evidenceDir.resolve(fileName), new GsonBuilder().setPrettyPrinting().create().toJson(report));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        } finally {
            if (server != null) {
                ServerLevel level = server.overworld();
                for (BlockPos a : forcedAnchors) {
                    forceHubChunks(level, a, false);
                }
            }
            done = true;
        }
    }

    // -------------------------------------------------------------------------
    // Shared helpers
    // -------------------------------------------------------------------------

    private static void forceHubChunks(ServerLevel level, BlockPos anchor, boolean forced) {
        if (forced && !forcedAnchors.contains(anchor)) forcedAnchors.add(anchor);
        int minCx = anchor.getX() >> 4;
        int maxCx = (anchor.getX() + 12) >> 4;
        int minCz = anchor.getZ() >> 4;
        int maxCz = (anchor.getZ() + 12) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                level.setChunkForced(cx, cz, forced);
                if (forced) level.getChunk(cx, cz);
            }
        }
    }

    private static boolean allHubChunksUnloaded(ServerLevel level, BlockPos anchor) {
        int minCx = anchor.getX() >> 4;
        int maxCx = (anchor.getX() + 12) >> 4;
        int minCz = anchor.getZ() >> 4;
        int maxCz = (anchor.getZ() + 12) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (level.hasChunk(cx, cz)) return false;
            }
        }
        return true;
    }

    private static void buildShell13(ServerLevel level, BlockPos anchor) {
        forceHubChunks(level, anchor, true);
        for (int x = 0; x < 13; x++) {
            for (int y = 0; y < 13; y++) {
                for (int z = 0; z < 13; z++) {
                    int faces = (x == 0 || x == 12 ? 1 : 0) + (y == 0 || y == 12 ? 1 : 0) + (z == 0 || z == 12 ? 1 : 0);
                    Block block = faces >= 2 ? ModBlocks.HUB_FRAME.get()
                            : faces == 1 ? ModBlocks.HUB_GLASS.get() : ModBlocks.HUB_PLACEHOLDER.get();
                    level.setBlockAndUpdate(anchor.offset(x, y, z), block.defaultBlockState());
                }
            }
        }
    }

    private static void setBlock(ServerLevel level, BlockPos pos, String fullId, Direction facing) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(fullId));
        if (block == Blocks.AIR) {
            throw new IllegalStateException("Missing block: " + fullId);
        }
        BlockState state = block.defaultBlockState();
        if (facing != null) {
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
            } else if (state.hasProperty(BlockStateProperties.FACING)) {
                state = state.setValue(BlockStateProperties.FACING, facing);
            }
        }
        level.setBlockAndUpdate(pos, state);
    }

    private static void placeCommonInfra(ServerLevel level, BlockPos anchor, boolean withAssembler, boolean withVanillaCpu) {
        level.setBlockAndUpdate(anchor.offset(1, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        level.setBlockAndUpdate(anchor.offset(1, 1, 2), AEBlocks.CONTROLLER.block().defaultBlockState());
        level.setBlockAndUpdate(anchor.offset(1, 1, 3), AEBlocks.DRIVE.block().defaultBlockState());
        ((DriveBlockEntity) level.getBlockEntity(anchor.offset(1, 1, 3))).getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        level.setBlockAndUpdate(anchor.offset(1, 1, 4), AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        if (withAssembler) {
            level.setBlockAndUpdate(anchor.offset(1, 1, 5), AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
        }
        if (withVanillaCpu) {
            level.setBlockAndUpdate(anchor.offset(2, 1, 1), AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
            level.setBlockAndUpdate(anchor.offset(2, 1, 2), AEBlocks.CRAFTING_ACCELERATOR.block().defaultBlockState());
        }
    }

    @SuppressWarnings("unchecked")
    private static ItemStack encodePlankPattern(Item input, Item output, String recipeName) {
        RecipeHolder<CraftingRecipe> recipe = (RecipeHolder<CraftingRecipe>) (Object) server.getRecipeManager()
                .byKey(ResourceLocation.parse("minecraft:" + recipeName)).orElseThrow();
        ItemStack[] arr = new ItemStack[9];
        Arrays.fill(arr, ItemStack.EMPTY);
        arr[0] = new ItemStack(input);
        return PatternDetailsHelper.encodeCraftingPattern(recipe, arr, new ItemStack(output, 4), false, false);
    }

    private static Object call(Object target, String method) {
        try {
            return target.getClass().getMethod(method).invoke(target);
        } catch (Exception e) {
            throw new RuntimeException("Failed calling " + method + " on " + target.getClass().getName(), e);
        }
    }

    private static boolean checkAllMembersOnline(ServerLevel level, HubStructure hub, IGrid grid, List<BlockPos> positions) {
        if (hub == null || grid == null) return false;
        Set<BlockPos> memberSet = new HashSet<>(hub.members());
        for (BlockPos pos : positions) {
            if (!memberSet.contains(pos)) return false;
            BlockEntity be = level.getBlockEntity(pos);
            IGridNode node = null;
            if (be instanceof IGridConnectedBlockEntity gcb) {
                node = gcb.getMainNode().getNode();
            } else if (be instanceof IActionHost host) {
                node = host.getActionableNode();
            }
            if (node == null || node.getGrid() != grid || !node.isActive()) return false;
        }
        return true;
    }

    private static String optionalExternalOwner(HubStructure hub) {
        try {
            Method m = HubCpu.class.getMethod("externalOwner", HubStructure.class);
            return (String) m.invoke(null, hub);
        } catch (NoSuchMethodException e) {
            return null;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static int matrixAmplifierCount(BlockEntity matrixCtrl) {
        List<?> units = (List<?>) call(matrixCtrl, "findCraftingUnits");
        int count = 0;
        for (Object u : units) {
            if ("AMPLIFIER".equals(String.valueOf(call(u, "kind")))) count++;
        }
        return count;
    }

    private static int tianshuAmplifierCount(BlockEntity tsCtrl) {
        Object profile = call(tsCtrl, "getCoreProfile");
        return (int) call(profile, "amplifierUnitCount");
    }

    private static long tianshuPureStorage(BlockEntity tsCtrl) throws Exception {
        Object profile = call(tsCtrl, "getCoreProfile");
        Object tier = call(profile, "mainCore");
        int s = (int) call(profile, "storageUnitCount");
        int p = (int) call(profile, "parallelUnitCount");
        int a = (int) call(profile, "amplifierUnitCount");
        Class<?> calc = Class.forName("com.moakiee.ae2lt.logic.tianshu.CpuInternalCoreCalculator");
        Object pure = calc.getMethod("calculate", tier.getClass(), int.class, int.class, int.class).invoke(null, tier, s, p, a);
        return (long) call(pure, "storageBytes");
    }

    private static int tianshuPureCoProcessors(BlockEntity tsCtrl) throws Exception {
        Object profile = call(tsCtrl, "getCoreProfile");
        Object tier = call(profile, "mainCore");
        int s = (int) call(profile, "storageUnitCount");
        int p = (int) call(profile, "parallelUnitCount");
        int a = (int) call(profile, "amplifierUnitCount");
        Class<?> calc = Class.forName("com.moakiee.ae2lt.logic.tianshu.CpuInternalCoreCalculator");
        Object pure = calc.getMethod("calculate", tier.getClass(), int.class, int.class, int.class).invoke(null, tier, s, p, a);
        return (int) call(pure, "coProcessors");
    }

    private static void check(Map<String, Object> checks, String label, String key, boolean ok) {
        checks.put(key, ok);
        if (!ok) throw new AssertionError(label + "." + key);
    }

    // -------------------------------------------------------------------------
    // Baseline repro mode (run on unpatched JAR)
    // -------------------------------------------------------------------------

    private static final class ReproState {
        int phase;
        int waitStart;
        boolean done;
        final Map<String, Object> checks = new LinkedHashMap<>();

        ReproState(ServerLevel level) {
            report.put("repro", checks);
            // Case 1: valid quantum + bare tianshu controller
            buildShell13(level, A1);
            placeCommonInfra(level, A1, true, true);
            setBlock(level, A1.offset(3, 1, 1), "advanced_ae:quantum_core", null);
            setBlock(level, A1.offset(3, 1, 2), "advanced_ae:quantum_storage_128", null);
            setBlock(level, A1.offset(3, 1, 3), "advanced_ae:quantum_accelerator", null);
            setBlock(level, A1.offset(5, 1, 1), "ae2lt:tianshu_supercomputer_controller", Direction.EAST);

            // Case 2: valid tianshu + single invalid quantum part
            buildShell13(level, A2);
            placeCommonInfra(level, A2, true, true);
            setBlock(level, A2.offset(5, 1, 1), "ae2lt:tianshu_supercomputer_controller", Direction.EAST);
            setBlock(level, A2.offset(5, 1, 2), "ae2lt:tianshu_supercomputer_port", null);
            setBlock(level, A2.offset(5, 1, 3), "ae2lt:tianshu_baseline_main_core", null);
            setBlock(level, A2.offset(5, 1, 4), "ae2lt:storage_supercomputing_unit", null);
            setBlock(level, A2.offset(5, 1, 5), "ae2lt:parallel_supercomputing_unit", null);
            setBlock(level, A2.offset(3, 1, 2), "advanced_ae:quantum_storage_128", null);

            // Case 3: valid quantum-core matter matrix with amplifier + bare tianshu controller
            buildShell13(level, A3);
            placeCommonInfra(level, A3, false, true);
            setBlock(level, A3.offset(7, 1, 1), "ae2lt:matter_warping_matrix_controller", Direction.EAST);
            setBlock(level, A3.offset(7, 1, 2), "ae2lt:matter_warping_matrix_port", null);
            setBlock(level, A3.offset(7, 1, 3), "ae2lt:matter_warping_matrix_quantum_main_core", null);
            setBlock(level, A3.offset(7, 1, 4), "ae2lt:matter_warping_matrix_thread_unit_t1", null);
            setBlock(level, A3.offset(7, 1, 5), "ae2lt:matter_warping_matrix_pattern_storage_t1", null);
            setBlock(level, A3.offset(6, 1, 1), "ae2lt:tianshu_amplifier_unit", null);
            setBlock(level, A3.offset(5, 1, 1), "ae2lt:tianshu_supercomputer_controller", Direction.EAST);
        }

        void step(ServerLevel level) {
            if (done) return;
            if (phase == 0) {
                if (HubStructures.find(level, A1) == null || HubStructures.find(level, A2) == null || HubStructures.find(level, A3) == null) {
                    return;
                }
                waitStart = tick;
                phase = 1;
                return;
            }
            if (tick - waitStart < 80) return;

            BlockEntity qCore = level.getBlockEntity(A1.offset(3, 1, 1));
            Object qCluster = call(qCore, "getCluster");
            check(checks, "repro", "lpt01_quantum_blocked_by_bare_tianshu", qCluster == null);

            BlockEntity tsCtrl = level.getBlockEntity(A2.offset(5, 1, 1));
            boolean tsFormed = (boolean) call(tsCtrl, "isFormed");
            check(checks, "repro", "lpt01_tianshu_blocked_by_single_quantum_part", !tsFormed);

            BlockEntity mxCtrl = level.getBlockEntity(A3.offset(7, 1, 1));
            boolean mxFormed = (boolean) call(mxCtrl, "isFormed");
            check(checks, "repro", "lpt02_matrix_with_amp_blocked_by_bare_tianshu", !mxFormed);

            done = true;
        }
    }

    // -------------------------------------------------------------------------
    // LPT-01 Group 1 & Group 2 (one valid + one invalid opponent)
    // -------------------------------------------------------------------------

    private static final class CaseLpt01Single {
        final String key;
        final BlockPos anchor;
        final boolean quantumValid;
        final Map<String, Object> checks = new LinkedHashMap<>();
        int phase;
        int waitTick;
        Future<ICraftingPlan> plan;
        boolean done;

        CaseLpt01Single(ServerLevel level, BlockPos anchor, boolean quantumValid) {
            this.anchor = anchor;
            this.quantumValid = quantumValid;
            this.key = quantumValid ? "lpt01_group1_quantum_with_bare_tianshu" : "lpt01_group2_tianshu_with_invalid_quantum";
            report.put(key, checks);
            buildShell13(level, anchor);
            placeCommonInfra(level, anchor, true, true);
            if (quantumValid) {
                setBlock(level, anchor.offset(3, 1, 1), "advanced_ae:quantum_core", null);
                setBlock(level, anchor.offset(3, 1, 2), "advanced_ae:quantum_storage_128", null);
                setBlock(level, anchor.offset(3, 1, 3), "advanced_ae:quantum_accelerator", null);
                setBlock(level, anchor.offset(5, 1, 1), "ae2lt:tianshu_supercomputer_controller", Direction.EAST);
            } else {
                setBlock(level, anchor.offset(5, 1, 1), "ae2lt:tianshu_supercomputer_controller", Direction.EAST);
                setBlock(level, anchor.offset(5, 1, 2), "ae2lt:tianshu_supercomputer_port", null);
                setBlock(level, anchor.offset(5, 1, 3), "ae2lt:tianshu_baseline_main_core", null);
                setBlock(level, anchor.offset(5, 1, 4), "ae2lt:storage_supercomputing_unit", null);
                setBlock(level, anchor.offset(5, 1, 5), "ae2lt:parallel_supercomputing_unit", null);
                setBlock(level, anchor.offset(3, 1, 2), "advanced_ae:quantum_storage_128", null);
            }
        }

        void step(ServerLevel level) throws Exception {
            if (done) return;
            HubStructure hub = HubStructures.find(level, anchor);
            if (hub == null) return;
            var drive = (DriveBlockEntity) level.getBlockEntity(anchor.offset(1, 1, 3));
            var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) level.getBlockEntity(anchor.offset(1, 1, 4));
            var plainStor = (CraftingBlockEntity) level.getBlockEntity(anchor.offset(2, 1, 1));
            var plainAcc = (CraftingBlockEntity) level.getBlockEntity(anchor.offset(2, 1, 2));
            IGrid grid = drive.getMainNode().getGrid();
            if (grid == null || !drive.getMainNode().isActive() || !provider.getMainNode().isActive()) return;

            if (phase == 0) {
                var cpus = grid.getCraftingService().getCpus();
                if (cpus.size() != 1) return;
                if (quantumValid) {
                    BlockEntity qCore = level.getBlockEntity(anchor.offset(3, 1, 1));
                    BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
                    Object cluster = call(qCore, "getCluster");
                    if (cluster == null || !(boolean) call(cluster, "isActive")) return;
                    check(checks, key, "bare_tianshu_unformed", !(boolean) call(tsCtrl, "isFormed"));
                    check(checks, key, "quantum_formed_with_shared_plain",
                            plainStor.getCluster() == null && plainAcc.getCluster() == null
                                    && cpus.iterator().next().getClass().getName().contains("AdvCraftingCPU"));
                    long expectedBytes = computeQuantumNativeBytes(level, anchor) + plainStor.getStorageBytes() * computeQuantumStorageMult(level, anchor);
                    int expectedCo = computeQuantumNativeCo(level, anchor) + plainAcc.getAcceleratorThreads() * computeQuantumAccelMult(level, anchor);
                    check(checks, key, "shared_plain_capacity_counted_into_quantum",
                            (long) call(cluster, "getAvailableStorage") == expectedBytes
                                    && (int) call(cluster, "getCoProcessors") == expectedCo);
                    check(checks, key, "all_other_members_online", checkAllMembersOnline(level, hub, grid,
                            List.of(anchor.offset(1, 1, 2), anchor.offset(1, 1, 3), anchor.offset(1, 1, 4), anchor.offset(1, 1, 5), anchor.offset(3, 1, 1))));
                } else {
                    BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
                    BlockEntity qInvalid = level.getBlockEntity(anchor.offset(3, 1, 2));
                    if (!(boolean) call(tsCtrl, "isFormed") || !(boolean) call(tsCtrl, "isCpuActive")) return;
                    check(checks, key, "invalid_quantum_unclustered", call(qInvalid, "getCluster") == null);
                    Object pool = call(tsCtrl, "getTimeWheelCraftingCpuPool");
                    long expectedBytes = tianshuPureStorage(tsCtrl) + plainStor.getStorageBytes();
                    int expectedCo = tianshuPureCoProcessors(tsCtrl) + plainAcc.getAcceleratorThreads();
                    Object coreProfile = call(tsCtrl, "getCoreProfile");
                    check(checks, key, "shared_plain_capacity_counted_into_tianshu",
                            plainStor.getCluster() == null && plainAcc.getCluster() == null
                                    && (long) call(pool, "getTotalStorage") == expectedBytes
                                    && (int) call(coreProfile, "coProcessors") == expectedCo);
                    check(checks, key, "all_other_members_online", checkAllMembersOnline(level, hub, grid,
                            List.of(anchor.offset(1, 1, 2), anchor.offset(1, 1, 3), anchor.offset(1, 1, 4), anchor.offset(1, 1, 5), anchor.offset(5, 1, 2))));
                }
                provider.getLogic().getPatternInv().setItemDirect(0, encodePlankPattern(Items.OAK_LOG, Items.OAK_PLANKS, "oak_planks"));
                var inv = grid.getStorageService().getInventory();
                check(checks, key, "stock_one_oak_log", inv.insert(OAK_LOG, 1, Actionable.MODULATE, IActionSource.ofMachine(provider)) == 1);
                waitTick = tick;
                phase = 1;
                return;
            }
            if (phase == 1) {
                if (tick - waitTick < 25 || !grid.getCraftingService().getCraftingFor(OAK_PLANKS).iterator().hasNext()) return;
                plan = grid.getCraftingService().beginCraftingCalculation(level, () -> IActionSource.ofMachine(provider),
                        OAK_PLANKS, 4, CalculationStrategy.REPORT_MISSING_ITEMS);
                phase = 2;
                return;
            }
            if (phase == 2 && plan.isDone()) {
                ICraftingPlan p = plan.get();
                check(checks, key, "order_plan_ready", !p.simulation() && p.missingItems().isEmpty());
                var submit = grid.getCraftingService().submitJob(p, null, null, false, IActionSource.ofMachine(provider));
                check(checks, key, "order_submitted", submit.successful());
                phase = 3;
                return;
            }
            if (phase == 3) {
                var inv = grid.getStorageService().getInventory();
                if (inv.getAvailableStacks().get(OAK_PLANKS) < 4) return;
                check(checks, key, "order_settled_exact", inv.getAvailableStacks().get(OAK_LOG) == 0
                        && inv.getAvailableStacks().get(OAK_PLANKS) == 4
                        && !grid.getCraftingService().getCpus().iterator().next().isBusy());
                done = true;
            }
        }
    }

    private static long computeQuantumNativeBytes(ServerLevel level, BlockPos anchor) {
        long sum = 0;
        for (var off : List.of(anchor.offset(3, 1, 1), anchor.offset(3, 1, 2), anchor.offset(3, 1, 3))) {
            sum += (long) call(level.getBlockEntity(off), "getStorageBytes");
        }
        return sum * computeQuantumStorageMult(level, anchor);
    }

    private static int computeQuantumStorageMult(ServerLevel level, BlockPos anchor) {
        int mult = 0;
        for (var off : List.of(anchor.offset(3, 1, 1), anchor.offset(3, 1, 2), anchor.offset(3, 1, 3))) {
            mult += (int) call(level.getBlockEntity(off), "getStorageMultiplier");
        }
        return Math.max(1, mult);
    }

    private static int computeQuantumNativeCo(ServerLevel level, BlockPos anchor) {
        int sum = 0;
        for (var off : List.of(anchor.offset(3, 1, 1), anchor.offset(3, 1, 2), anchor.offset(3, 1, 3))) {
            sum += (int) call(level.getBlockEntity(off), "getAcceleratorThreads");
        }
        return sum * computeQuantumAccelMult(level, anchor);
    }

    private static int computeQuantumAccelMult(ServerLevel level, BlockPos anchor) {
        int mult = 0;
        for (var off : List.of(anchor.offset(3, 1, 1), anchor.offset(3, 1, 2), anchor.offset(3, 1, 3))) {
            mult += (int) call(level.getBlockEntity(off), "getAccelerationMultiplier");
        }
        return Math.max(1, mult);
    }

    // -------------------------------------------------------------------------
    // LPT-01 Group 3 (both valid sharing vanilla CPU, break/restore, cross-JVM restart)
    // -------------------------------------------------------------------------

    private static final class CaseLpt01Shared {
        final String key = "lpt01_group3_both_valid_shared_cpu";
        final BlockPos anchor;
        final boolean resumeMode;
        final Map<String, Object> checks = new LinkedHashMap<>();
        int phase;
        int waitTick;
        String initialOwner;
        Future<ICraftingPlan> oakPlan, birchPlan;
        int unavailableSince = -1;
        boolean done;

        CaseLpt01Shared(ServerLevel level, BlockPos anchor, boolean resumeMode) {
            this.anchor = anchor;
            this.resumeMode = resumeMode;
            report.put(key, checks);
            if (resumeMode) {
                forceHubChunks(level, anchor, true);
                check(checks, key, "resume_starts_from_broken_shell", level.getBlockState(anchor).isAir());
                check(checks, key, "resume_no_assembler_initially", level.getBlockState(anchor.offset(1, 1, 5)).is(ModBlocks.HUB_PLACEHOLDER.get()));
                level.setBlockAndUpdate(anchor, ModBlocks.HUB_FRAME.get().defaultBlockState());
                level.setBlockAndUpdate(anchor.offset(1, 1, 5), AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
                phase = 10;
            } else {
                buildShell13(level, anchor);
                placeCommonInfra(level, anchor, true, true);
                setBlock(level, anchor.offset(3, 1, 1), "advanced_ae:quantum_core", null);
                setBlock(level, anchor.offset(3, 1, 2), "advanced_ae:quantum_storage_128", null);
                setBlock(level, anchor.offset(3, 1, 3), "advanced_ae:quantum_accelerator", null);
                setBlock(level, anchor.offset(5, 1, 1), "ae2lt:tianshu_supercomputer_controller", Direction.EAST);
                setBlock(level, anchor.offset(5, 1, 2), "ae2lt:tianshu_supercomputer_port", null);
                setBlock(level, anchor.offset(5, 1, 3), "ae2lt:tianshu_baseline_main_core", null);
                setBlock(level, anchor.offset(5, 1, 4), "ae2lt:storage_supercomputing_unit", null);
                setBlock(level, anchor.offset(5, 1, 5), "ae2lt:parallel_supercomputing_unit", null);
            }
        }

        void step(ServerLevel level) throws Exception {
            if (done) return;
            if (phase == 7) {
                BlockEntity qCore = level.getBlockEntity(anchor.offset(3, 1, 1));
                BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
                if (HubStructures.find(level, anchor) != null || (boolean) call(tsCtrl, "isCpuActive")) return;
                check(checks, key, "shell_break_saved_both_checkpoints",
                        qCore.getPersistentData().contains("ae2lpt_hub_quantum")
                                && (boolean) call(call(tsCtrl, "getTimeWheelCraftingCpuPool"), "hasPersistentState"));
                var facts = new Properties();
                facts.setProperty("uuid", String.valueOf(checks.get("checkpoint_tianshu_uuid")));
                facts.setProperty("nativeJobs", "1");
                CpuRestartQa.marker(evidenceDir, "tianshu", facts);
                server.saveEverything(false, true, true);
                forceHubChunks(level, anchor, false);
                unavailableSince = -1;
                phase = 8;
                return;
            }
            if (phase == 8) {
                // Waiting for chunks of A3 to unload cleanly before checkpoint save
                if (!allHubChunksUnloaded(level, anchor)) {
                    unavailableSince = -1;
                    return;
                }
                if (unavailableSince < 0) unavailableSince = tick;
                if (tick - unavailableSince < 20) return;
                check(checks, key, "checkpoint_chunks_unloaded", true);
                server.saveEverything(false, true, true);
                done = true;
                return;
            }

            HubStructure hub = HubStructures.find(level, anchor);
            if (hub == null) return;
            var drive = (DriveBlockEntity) level.getBlockEntity(anchor.offset(1, 1, 3));
            var provider = (appeng.blockentity.crafting.PatternProviderBlockEntity) level.getBlockEntity(anchor.offset(1, 1, 4));
            var plainStor = (CraftingBlockEntity) level.getBlockEntity(anchor.offset(2, 1, 1));
            var plainAcc = (CraftingBlockEntity) level.getBlockEntity(anchor.offset(2, 1, 2));
            BlockEntity qCore = level.getBlockEntity(anchor.offset(3, 1, 1));
            BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
            IGrid grid = drive.getMainNode().getGrid();
            if (grid == null || !drive.getMainNode().isActive() || !provider.getMainNode().isActive()) return;

            if (phase == 0) {
                Object qCluster = qCore == null ? null : call(qCore, "getCluster");
                if (qCluster == null || !(boolean) call(qCluster, "isActive")) return;
                if (tsCtrl == null || !(boolean) call(tsCtrl, "isFormed") || !(boolean) call(tsCtrl, "isCpuActive")) return;
                var cpus = grid.getCraftingService().getCpus();
                if (cpus.size() != 2) return;
                Object tsPool = call(tsCtrl, "getTimeWheelCraftingCpuPool");
                String owner = optionalExternalOwner(hub);
                check(checks, key, "unique_external_owner_present", owner != null && !owner.isBlank());
                initialOwner = owner;
                checks.put("initial_owner", initialOwner);
                check(checks, key, "shared_plain_not_third_cpu", plainStor.getCluster() == null && plainAcc.getCluster() == null);

                long qPureBytes = computeQuantumNativeBytes(level, anchor);
                int qPureCo = computeQuantumNativeCo(level, anchor);
                long qWithPlainBytes = qPureBytes + plainStor.getStorageBytes() * computeQuantumStorageMult(level, anchor);
                int qWithPlainCo = qPureCo + plainAcc.getAcceleratorThreads() * computeQuantumAccelMult(level, anchor);
                long qActualBytes = (long) call(qCluster, "getAvailableStorage");
                int qActualCo = (int) call(qCluster, "getCoProcessors");

                long tsPureBytes = tianshuPureStorage(tsCtrl);
                int tsPureCo = tianshuPureCoProcessors(tsCtrl);
                long tsActualBytes = (long) call(tsPool, "getTotalStorage");
                int tsActualCo = (int) call(call(tsCtrl, "getCoreProfile"), "coProcessors");

                boolean qOwns = "advanced_ae:quantum_computer".equals(owner);
                check(checks, key, "exclusivity_of_shared_cpu_capacity",
                        qOwns ? (qActualBytes == qWithPlainBytes && qActualCo == qWithPlainCo && tsActualBytes == tsPureBytes && tsActualCo == tsPureCo)
                                : (qActualBytes == qPureBytes && qActualCo == qPureCo && tsActualBytes == tsPureBytes + plainStor.getStorageBytes() && tsActualCo == tsPureCo + plainAcc.getAcceleratorThreads()));
                check(checks, key, "all_other_members_online_initial", checkAllMembersOnline(level, hub, grid,
                        List.of(anchor.offset(1, 1, 2), anchor.offset(1, 1, 3), anchor.offset(1, 1, 4), anchor.offset(1, 1, 5), anchor.offset(3, 1, 1), anchor.offset(5, 1, 2))));

                // Break current owner core -> remaining valid owner must take over shared plain CPU
                if (qOwns) {
                    level.setBlockAndUpdate(anchor.offset(3, 1, 1), ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                } else {
                    level.setBlockAndUpdate(anchor.offset(5, 1, 3), ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                }
                waitTick = tick;
                phase = 1;
                return;
            }
            if (phase == 1) {
                if (tick - waitTick < 30) return;
                boolean qWasOwner = "advanced_ae:quantum_computer".equals(initialOwner);
                if (qWasOwner) {
                    if (!(boolean) call(tsCtrl, "isFormed") || !(boolean) call(tsCtrl, "isCpuActive")) return;
                    Object tsPool = call(tsCtrl, "getTimeWheelCraftingCpuPool");
                    long expectedBytes = tianshuPureStorage(tsCtrl) + plainStor.getStorageBytes();
                    if ((long) call(tsPool, "getTotalStorage") != expectedBytes) return;
                    check(checks, key, "after_break_tianshu_takes_shared_cpu", "ae2lt:tianshu".equals(optionalExternalOwner(hub)));
                } else {
                    Object qCluster = call(qCore, "getCluster");
                    if (qCluster == null || !(boolean) call(qCluster, "isActive")) return;
                    long expectedBytes = computeQuantumNativeBytes(level, anchor) + plainStor.getStorageBytes() * computeQuantumStorageMult(level, anchor);
                    if ((long) call(qCluster, "getAvailableStorage") != expectedBytes) return;
                    check(checks, key, "after_break_quantum_takes_shared_cpu", "advanced_ae:quantum_computer".equals(optionalExternalOwner(hub)));
                }
                // Restore removed core
                if (qWasOwner) {
                    setBlock(level, anchor.offset(3, 1, 1), "advanced_ae:quantum_core", null);
                } else {
                    setBlock(level, anchor.offset(5, 1, 3), "ae2lt:tianshu_baseline_main_core", null);
                }
                waitTick = tick;
                phase = 2;
                return;
            }
            if (phase == 2) {
                if (tick - waitTick < 30) return;
                Object qCluster = qCore == null ? null : call(qCore, "getCluster");
                if (qCluster == null || !(boolean) call(qCluster, "isActive")) return;
                if (!(boolean) call(tsCtrl, "isFormed") || !(boolean) call(tsCtrl, "isCpuActive")) return;
                if (grid.getCraftingService().getCpus().size() != 2) return;
                String ownerAfterRestore = optionalExternalOwner(hub);
                check(checks, key, "restore_keeps_single_shared_owner", ownerAfterRestore != null && plainStor.getCluster() == null);
                check(checks, key, "all_other_members_online_after_restore", checkAllMembersOnline(level, hub, grid,
                        List.of(anchor.offset(1, 1, 2), anchor.offset(1, 1, 3), anchor.offset(1, 1, 4), anchor.offset(1, 1, 5), anchor.offset(3, 1, 1), anchor.offset(5, 1, 2))));

                // Setup two distinct orders (oak_planks for quantum, birch_planks for tianshu)
                provider.getLogic().getPatternInv().setItemDirect(0, encodePlankPattern(Items.OAK_LOG, Items.OAK_PLANKS, "oak_planks"));
                provider.getLogic().getPatternInv().setItemDirect(1, encodePlankPattern(Items.BIRCH_LOG, Items.BIRCH_PLANKS, "birch_planks"));
                var inv = grid.getStorageService().getInventory();
                var src = IActionSource.ofMachine(provider);
                check(checks, key, "stock_both_logs",
                        inv.insert(OAK_LOG, 1, Actionable.MODULATE, src) == 1
                                && inv.insert(BIRCH_LOG, 1, Actionable.MODULATE, src) == 1);
                if (CpuRestartQa.checkpoint()) {
                    // Remove assembler so both submitted jobs remain genuinely active across break/unload/restart
                    level.setBlockAndUpdate(anchor.offset(1, 1, 5), ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                }
                waitTick = tick;
                phase = 3;
                return;
            }
            if (phase == 3) {
                if (tick - waitTick < 35) return;
                Object qCluster = qCore == null ? null : call(qCore, "getCluster");
                if (qCluster == null || !(boolean) call(qCluster, "isActive")) return;
                if (tsCtrl == null || !(boolean) call(tsCtrl, "isFormed") || !(boolean) call(tsCtrl, "isCpuActive")) return;
                if (grid.getCraftingService().getCpus().size() != 2) return;
                if (!grid.getCraftingService().getCraftingFor(OAK_PLANKS).iterator().hasNext()
                        || !grid.getCraftingService().getCraftingFor(BIRCH_PLANKS).iterator().hasNext()) return;
                oakPlan = grid.getCraftingService().beginCraftingCalculation(level, () -> IActionSource.ofMachine(provider),
                        OAK_PLANKS, 4, CalculationStrategy.REPORT_MISSING_ITEMS);
                birchPlan = grid.getCraftingService().beginCraftingCalculation(level, () -> IActionSource.ofMachine(provider),
                        BIRCH_PLANKS, 4, CalculationStrategy.REPORT_MISSING_ITEMS);
                phase = 4;
                return;
            }
            if (phase == 4 && oakPlan.isDone() && birchPlan.isDone()) {
                ICraftingPlan pOak = oakPlan.get();
                ICraftingPlan pBirch = birchPlan.get();
                check(checks, key, "both_plans_ready", !pOak.simulation() && pOak.missingItems().isEmpty()
                        && !pBirch.simulation() && pBirch.missingItems().isEmpty());
                Object qCluster = call(qCore, "getCluster");
                ICraftingCPU quantumCpu = (ICraftingCPU) call(qCluster, "getRemainingCapacityCPU");
                ICraftingCPU tianshuCpu = (ICraftingCPU) call(tsCtrl, "getTimeWheelCraftingCpuPool");
                var src = IActionSource.ofMachine(provider);
                var subOak = grid.getCraftingService().submitJob(pOak, null, quantumCpu, false, src);
                var subBirch = grid.getCraftingService().submitJob(pBirch, null, tianshuCpu, false, src);
                check(checks, key, "both_jobs_submitted_to_respective_schedulers", subOak.successful() && subBirch.successful());

                if (CpuRestartQa.checkpoint()) {
                    // Wait 1 tick to observe active jobs, then break shell and checkpoint
                    waitTick = tick;
                    phase = 5;
                } else {
                    phase = 6;
                }
                return;
            }
            if (phase == 5) {
                Object qCluster = call(qCore, "getCluster");
                Object tsPool = call(tsCtrl, "getTimeWheelCraftingCpuPool");
                List<?> qActive = (List<?>) call(qCluster, "getActiveCPUs");
                Collection<?> tsActive = (Collection<?>) call(tsPool, "getActiveCpus");
                check(checks, key, "both_jobs_active_before_shell_break", qActive.size() == 1 && tsActive.size() == 1);
                String tianshuUuid = String.valueOf(call(tsCtrl, "getMachineId"));
                checks.put("checkpoint_tianshu_uuid", tianshuUuid);
                // Break one hub frame block to trigger native checkpoints
                level.setBlockAndUpdate(anchor, Blocks.AIR.defaultBlockState());
                waitTick = tick;
                phase = 7;
                return;
            }
            if (phase == 6) {
                // Direct mode settlement verification
                var inv = grid.getStorageService().getInventory();
                if (inv.getAvailableStacks().get(OAK_PLANKS) < 4 || inv.getAvailableStacks().get(BIRCH_PLANKS) < 4) return;
                check(checks, key, "direct_both_orders_settled_exact",
                        inv.getAvailableStacks().get(OAK_LOG) == 0 && inv.getAvailableStacks().get(OAK_PLANKS) == 4
                                && inv.getAvailableStacks().get(BIRCH_LOG) == 0 && inv.getAvailableStacks().get(BIRCH_PLANKS) == 4);
                done = true;
            }
            if (phase == 10) {
                // Resume mode: wait for both structures to reform, jobs to restore and settle
                Object qCluster = qCore == null ? null : call(qCore, "getCluster");
                if (qCluster == null || !(boolean) call(qCluster, "isActive")) return;
                if (tsCtrl == null || !(boolean) call(tsCtrl, "isFormed") || !(boolean) call(tsCtrl, "isCpuActive")) return;
                if (grid.getCraftingService().getCpus().size() != 2) return;
                String ownerAfterResume = optionalExternalOwner(hub);
                check(checks, key, "resume_owner_unique", ownerAfterResume != null && plainStor.getCluster() == null);
                var inv = grid.getStorageService().getInventory();
                if (inv.getAvailableStacks().get(OAK_PLANKS) < 4 || inv.getAvailableStacks().get(BIRCH_PLANKS) < 4) return;
                Object tsPool = call(tsCtrl, "getTimeWheelCraftingCpuPool");
                if (!((List<?>) call(qCluster, "getActiveCPUs")).isEmpty() || !((Collection<?>) call(tsPool, "getActiveCpus")).isEmpty()) return;
                check(checks, key, "resume_both_jobs_recovered_and_settled_exact",
                        inv.getAvailableStacks().get(OAK_LOG) == 0 && inv.getAvailableStacks().get(OAK_PLANKS) == 4
                                && inv.getAvailableStacks().get(BIRCH_LOG) == 0 && inv.getAvailableStacks().get(BIRCH_PLANKS) == 4);
                check(checks, key, "resume_all_other_members_online", checkAllMembersOnline(level, hub, grid,
                        List.of(anchor.offset(1, 1, 2), anchor.offset(1, 1, 3), anchor.offset(1, 1, 4), anchor.offset(1, 1, 5), anchor.offset(3, 1, 1), anchor.offset(5, 1, 2))));
                done = true;
            }
        }
    }

    // -------------------------------------------------------------------------
    // LPT-02 Main (Quantum matrix + amplifier -> + bare Tianshu -> + valid Tianshu -> break/restore)
    // -------------------------------------------------------------------------

    private static final class CaseLpt02Main {
        final String key = "lpt02_matrix_and_amplifier_arbitration";
        final BlockPos anchor;
        final Map<String, Object> checks = new LinkedHashMap<>();
        int phase;
        int waitTick;
        Future<ICraftingPlan> plan;
        String ampOwnerBeforeBreak;
        boolean done;

        CaseLpt02Main(ServerLevel level, BlockPos anchor) {
            this.anchor = anchor;
            report.put(key, checks);
            buildShell13(level, anchor);
            placeCommonInfra(level, anchor, false, true);
            setBlock(level, anchor.offset(7, 1, 1), "ae2lt:matter_warping_matrix_controller", Direction.EAST);
            setBlock(level, anchor.offset(7, 1, 2), "ae2lt:matter_warping_matrix_port", null);
            setBlock(level, anchor.offset(7, 1, 3), "ae2lt:matter_warping_matrix_quantum_main_core", null);
            setBlock(level, anchor.offset(7, 1, 4), "ae2lt:matter_warping_matrix_thread_unit_t1", null);
            setBlock(level, anchor.offset(7, 1, 5), "ae2lt:matter_warping_matrix_pattern_storage_t1", null);
            setBlock(level, anchor.offset(6, 1, 1), "ae2lt:tianshu_amplifier_unit", null);
        }

        void step(ServerLevel level) throws Exception {
            if (done) return;
            HubStructure hub = HubStructures.find(level, anchor);
            if (hub == null) return;
            var drive = (DriveBlockEntity) level.getBlockEntity(anchor.offset(1, 1, 3));
            BlockEntity mxCtrl = level.getBlockEntity(anchor.offset(7, 1, 1));
            BlockEntity mxPort = level.getBlockEntity(anchor.offset(7, 1, 2));
            BlockEntity mxStore = level.getBlockEntity(anchor.offset(7, 1, 5));
            IGrid grid = drive.getMainNode().getGrid();
            if (grid == null || !drive.getMainNode().isActive()) return;

            if (phase == 0) {
                if (!(boolean) call(mxCtrl, "isFormed") || !(boolean) call(mxPort, "isFormed")) return;
                if (grid.getCraftingService().getCpus().isEmpty()) return;
                check(checks, key, "stage1_matrix_formed_with_amplifier", matrixAmplifierCount(mxCtrl) == 1);
                ((PatternContainer) mxStore).getTerminalPatternInventory().insertItem(0,
                        encodePlankPattern(Items.OAK_LOG, Items.OAK_PLANKS, "oak_planks"), false);
                var inv = grid.getStorageService().getInventory();
                check(checks, key, "stage1_stock_oak_log", inv.insert(OAK_LOG, 1, Actionable.MODULATE, IActionSource.ofMachine(drive)) == 1);
                waitTick = tick;
                phase = 1;
                return;
            }
            if (phase == 1) {
                if (tick - waitTick < 25 || !grid.getCraftingService().getCraftingFor(OAK_PLANKS).iterator().hasNext()) return;
                plan = grid.getCraftingService().beginCraftingCalculation(level, () -> IActionSource.ofMachine(drive),
                        OAK_PLANKS, 4, CalculationStrategy.REPORT_MISSING_ITEMS);
                phase = 2;
                return;
            }
            if (phase == 2 && plan.isDone()) {
                ICraftingPlan p = plan.get();
                check(checks, key, "stage1_plan_ok", !p.simulation() && p.missingItems().isEmpty());
                check(checks, key, "stage1_submit_ok", grid.getCraftingService().submitJob(p, null, null, false, IActionSource.ofMachine(drive)).successful());
                phase = 3;
                return;
            }
            if (phase == 3) {
                var inv = grid.getStorageService().getInventory();
                if (inv.getAvailableStacks().get(OAK_PLANKS) < 4) return;
                check(checks, key, "stage1_matrix_order_settled",
                        inv.getAvailableStacks().get(OAK_LOG) == 0 && inv.extract(OAK_PLANKS, 4, Actionable.MODULATE, IActionSource.ofMachine(drive)) == 4);
                // Stage 2: add bare Tianshu controller (missing core and port)
                setBlock(level, anchor.offset(5, 1, 1), "ae2lt:tianshu_supercomputer_controller", Direction.EAST);
                waitTick = tick;
                phase = 4;
                return;
            }
            if (phase == 4) {
                if (tick - waitTick < 30) return;
                BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
                check(checks, key, "stage2_bare_tianshu_unformed", !(boolean) call(tsCtrl, "isFormed"));
                check(checks, key, "stage2_matrix_remains_formed_with_amp",
                        (boolean) call(mxCtrl, "isFormed") && matrixAmplifierCount(mxCtrl) == 1);
                var inv = grid.getStorageService().getInventory();
                check(checks, key, "stage2_stock_oak_log", inv.insert(OAK_LOG, 1, Actionable.MODULATE, IActionSource.ofMachine(drive)) == 1);
                waitTick = tick;
                phase = 5;
                return;
            }
            if (phase == 5) {
                if (tick - waitTick < 25 || !grid.getCraftingService().getCraftingFor(OAK_PLANKS).iterator().hasNext()) return;
                plan = grid.getCraftingService().beginCraftingCalculation(level, () -> IActionSource.ofMachine(drive),
                        OAK_PLANKS, 4, CalculationStrategy.REPORT_MISSING_ITEMS);
                phase = 6;
                return;
            }
            if (phase == 6 && plan.isDone()) {
                ICraftingPlan p = plan.get();
                check(checks, key, "stage2_plan_ok", !p.simulation() && p.missingItems().isEmpty());
                check(checks, key, "stage2_submit_ok", grid.getCraftingService().submitJob(p, null, null, false, IActionSource.ofMachine(drive)).successful());
                phase = 7;
                return;
            }
            if (phase == 7) {
                var inv = grid.getStorageService().getInventory();
                if (inv.getAvailableStacks().get(OAK_PLANKS) < 4) return;
                check(checks, key, "stage2_matrix_settled_with_bare_tianshu",
                        inv.getAvailableStacks().get(OAK_LOG) == 0 && inv.extract(OAK_PLANKS, 4, Actionable.MODULATE, IActionSource.ofMachine(drive)) == 4);
                check(checks, key, "stage2_all_members_online", checkAllMembersOnline(level, hub, grid,
                        List.of(anchor.offset(1, 1, 2), anchor.offset(1, 1, 3), anchor.offset(7, 1, 2))));

                // Stage 3: complete Tianshu with quantum main core -> real amplifier contention
                setBlock(level, anchor.offset(5, 1, 2), "ae2lt:tianshu_supercomputer_port", null);
                setBlock(level, anchor.offset(5, 1, 3), "ae2lt:tianshu_quantum_main_core", null);
                setBlock(level, anchor.offset(5, 1, 4), "ae2lt:storage_supercomputing_unit", null);
                setBlock(level, anchor.offset(5, 1, 5), "ae2lt:parallel_supercomputing_unit", null);
                waitTick = tick;
                phase = 8;
                return;
            }
            if (phase == 8) {
                if (tick - waitTick < 40) return;
                BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
                if (!(boolean) call(tsCtrl, "isFormed") || !(boolean) call(tsCtrl, "isCpuActive")) return;
                if (!(boolean) call(mxCtrl, "isFormed")) return;
                int tsAmps = tianshuAmplifierCount(tsCtrl);
                int mxAmps = matrixAmplifierCount(mxCtrl);
                check(checks, key, "stage3_unique_amplifier_ownership", tsAmps + mxAmps == 1 && (tsAmps == 1 || mxAmps == 1));
                ampOwnerBeforeBreak = tsAmps == 1 ? "tianshu" : "matrix";
                checks.put("stage3_amplifier_owner", ampOwnerBeforeBreak);
                check(checks, key, "stage3_all_members_online", checkAllMembersOnline(level, hub, grid,
                        List.of(anchor.offset(1, 1, 2), anchor.offset(1, 1, 3), anchor.offset(5, 1, 2), anchor.offset(7, 1, 2))));

                var inv = grid.getStorageService().getInventory();
                check(checks, key, "stage3_stock_oak_log", inv.insert(OAK_LOG, 1, Actionable.MODULATE, IActionSource.ofMachine(drive)) == 1);
                waitTick = tick;
                phase = 9;
                return;
            }
            if (phase == 9) {
                if (tick - waitTick < 25 || !grid.getCraftingService().getCraftingFor(OAK_PLANKS).iterator().hasNext()) return;
                plan = grid.getCraftingService().beginCraftingCalculation(level, () -> IActionSource.ofMachine(drive),
                        OAK_PLANKS, 4, CalculationStrategy.REPORT_MISSING_ITEMS);
                phase = 10;
                return;
            }
            if (phase == 10 && plan.isDone()) {
                ICraftingPlan p = plan.get();
                BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
                ICraftingCPU tsCpu = (ICraftingCPU) call(tsCtrl, "getTimeWheelCraftingCpuPool");
                check(checks, key, "stage3_plan_ok", !p.simulation() && p.missingItems().isEmpty());
                check(checks, key, "stage3_submit_ok", grid.getCraftingService().submitJob(p, null, tsCpu, false, IActionSource.ofMachine(drive)).successful());
                phase = 11;
                return;
            }
            if (phase == 11) {
                var inv = grid.getStorageService().getInventory();
                if (inv.getAvailableStacks().get(OAK_PLANKS) < 4) return;
                check(checks, key, "stage3_both_independent_functions_settled",
                        inv.getAvailableStacks().get(OAK_LOG) == 0 && inv.extract(OAK_PLANKS, 4, Actionable.MODULATE, IActionSource.ofMachine(drive)) == 4);

                // Stage 4: break core of current amplifier owner -> amplifier transfers to survivor
                if ("tianshu".equals(ampOwnerBeforeBreak)) {
                    level.setBlockAndUpdate(anchor.offset(5, 1, 3), ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                } else {
                    level.setBlockAndUpdate(anchor.offset(7, 1, 3), ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                }
                waitTick = tick;
                phase = 12;
                return;
            }
            if (phase == 12) {
                if (tick - waitTick < 40) return;
                BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
                if ("tianshu".equals(ampOwnerBeforeBreak)) {
                    if (!(boolean) call(mxCtrl, "isFormed") || matrixAmplifierCount(mxCtrl) != 1) return;
                    check(checks, key, "stage4_break_transfers_amp_to_matrix", !(boolean) call(tsCtrl, "isFormed") && matrixAmplifierCount(mxCtrl) == 1);
                    setBlock(level, anchor.offset(5, 1, 3), "ae2lt:tianshu_quantum_main_core", null);
                } else {
                    if (!(boolean) call(tsCtrl, "isFormed") || tianshuAmplifierCount(tsCtrl) != 1) return;
                    check(checks, key, "stage4_break_transfers_amp_to_tianshu", !(boolean) call(mxCtrl, "isFormed") && tianshuAmplifierCount(tsCtrl) == 1);
                    setBlock(level, anchor.offset(7, 1, 3), "ae2lt:matter_warping_matrix_quantum_main_core", null);
                }
                waitTick = tick;
                phase = 13;
                return;
            }
            if (phase == 13) {
                if (tick - waitTick < 40) return;
                BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
                if (!(boolean) call(tsCtrl, "isFormed") || !(boolean) call(tsCtrl, "isCpuActive") || !(boolean) call(mxCtrl, "isFormed")) return;
                int tsAmps = tianshuAmplifierCount(tsCtrl);
                int mxAmps = matrixAmplifierCount(mxCtrl);
                check(checks, key, "stage4_restore_keeps_unique_amplifier", tsAmps + mxAmps == 1 && (tsAmps == 1 || mxAmps == 1));
                var inv = grid.getStorageService().getInventory();
                check(checks, key, "stage4_stock_oak_log", inv.insert(OAK_LOG, 1, Actionable.MODULATE, IActionSource.ofMachine(drive)) == 1);
                waitTick = tick;
                phase = 14;
                return;
            }
            if (phase == 14) {
                if (tick - waitTick < 25 || !grid.getCraftingService().getCraftingFor(OAK_PLANKS).iterator().hasNext()) return;
                plan = grid.getCraftingService().beginCraftingCalculation(level, () -> IActionSource.ofMachine(drive),
                        OAK_PLANKS, 4, CalculationStrategy.REPORT_MISSING_ITEMS);
                phase = 15;
                return;
            }
            if (phase == 15 && plan.isDone()) {
                ICraftingPlan p = plan.get();
                BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
                ICraftingCPU tsCpu = (ICraftingCPU) call(tsCtrl, "getTimeWheelCraftingCpuPool");
                check(checks, key, "stage4_plan_ok", !p.simulation() && p.missingItems().isEmpty());
                check(checks, key, "stage4_submit_ok", grid.getCraftingService().submitJob(p, null, tsCpu, false, IActionSource.ofMachine(drive)).successful());
                phase = 16;
                return;
            }
            if (phase == 16) {
                var inv = grid.getStorageService().getInventory();
                if (inv.getAvailableStacks().get(OAK_PLANKS) < 4) return;
                check(checks, key, "stage4_restore_order_settled",
                        inv.getAvailableStacks().get(OAK_LOG) == 0 && inv.extract(OAK_PLANKS, 4, Actionable.MODULATE, IActionSource.ofMachine(drive)) == 4);
                check(checks, key, "stage4_all_members_online", checkAllMembersOnline(level, hub, grid,
                        List.of(anchor.offset(1, 1, 2), anchor.offset(1, 1, 3), anchor.offset(5, 1, 2), anchor.offset(7, 1, 2))));
                done = true;
            }
        }
    }

    // -------------------------------------------------------------------------
    // LPT-02 Overload Main Core control (overload matrix + amp + bare Tianshu)
    // -------------------------------------------------------------------------

    private static final class CaseLpt02Overload {
        final String key = "lpt02_overload_core_matrix_with_bare_tianshu";
        final BlockPos anchor;
        final Map<String, Object> checks = new LinkedHashMap<>();
        int phase;
        int waitTick;
        Future<ICraftingPlan> plan;
        boolean done;

        CaseLpt02Overload(ServerLevel level, BlockPos anchor) {
            this.anchor = anchor;
            report.put(key, checks);
            buildShell13(level, anchor);
            placeCommonInfra(level, anchor, false, true);
            setBlock(level, anchor.offset(7, 1, 1), "ae2lt:matter_warping_matrix_controller", Direction.EAST);
            setBlock(level, anchor.offset(7, 1, 2), "ae2lt:matter_warping_matrix_port", null);
            setBlock(level, anchor.offset(7, 1, 3), "ae2lt:matter_warping_matrix_overload_main_core", null);
            setBlock(level, anchor.offset(7, 1, 4), "ae2lt:matter_warping_matrix_thread_unit_t1", null);
            setBlock(level, anchor.offset(7, 1, 5), "ae2lt:matter_warping_matrix_pattern_storage_t1", null);
            setBlock(level, anchor.offset(6, 1, 1), "ae2lt:tianshu_amplifier_unit", null);
            setBlock(level, anchor.offset(5, 1, 1), "ae2lt:tianshu_supercomputer_controller", Direction.EAST);
        }

        void step(ServerLevel level) throws Exception {
            if (done) return;
            HubStructure hub = HubStructures.find(level, anchor);
            if (hub == null) return;
            var drive = (DriveBlockEntity) level.getBlockEntity(anchor.offset(1, 1, 3));
            BlockEntity mxCtrl = level.getBlockEntity(anchor.offset(7, 1, 1));
            BlockEntity mxPort = level.getBlockEntity(anchor.offset(7, 1, 2));
            BlockEntity mxStore = level.getBlockEntity(anchor.offset(7, 1, 5));
            BlockEntity tsCtrl = level.getBlockEntity(anchor.offset(5, 1, 1));
            IGrid grid = drive.getMainNode().getGrid();
            if (grid == null || !drive.getMainNode().isActive()) return;

            if (phase == 0) {
                if (!(boolean) call(mxCtrl, "isFormed") || !(boolean) call(mxPort, "isFormed")) return;
                if (grid.getCraftingService().getCpus().isEmpty()) return;
                check(checks, key, "bare_tianshu_unformed", !(boolean) call(tsCtrl, "isFormed"));
                check(checks, key, "overload_matrix_formed_with_amp", matrixAmplifierCount(mxCtrl) == 1);
                ((PatternContainer) mxStore).getTerminalPatternInventory().insertItem(0,
                        encodePlankPattern(Items.OAK_LOG, Items.OAK_PLANKS, "oak_planks"), false);
                var inv = grid.getStorageService().getInventory();
                check(checks, key, "stock_oak_log", inv.insert(OAK_LOG, 1, Actionable.MODULATE, IActionSource.ofMachine(drive)) == 1);
                waitTick = tick;
                phase = 1;
                return;
            }
            if (phase == 1) {
                if (tick - waitTick < 25 || !grid.getCraftingService().getCraftingFor(OAK_PLANKS).iterator().hasNext()) return;
                plan = grid.getCraftingService().beginCraftingCalculation(level, () -> IActionSource.ofMachine(drive),
                        OAK_PLANKS, 4, CalculationStrategy.REPORT_MISSING_ITEMS);
                phase = 2;
                return;
            }
            if (phase == 2 && plan.isDone()) {
                ICraftingPlan p = plan.get();
                check(checks, key, "plan_ok", !p.simulation() && p.missingItems().isEmpty());
                check(checks, key, "submit_ok", grid.getCraftingService().submitJob(p, null, null, false, IActionSource.ofMachine(drive)).successful());
                phase = 3;
                return;
            }
            if (phase == 3) {
                var inv = grid.getStorageService().getInventory();
                if (inv.getAvailableStacks().get(OAK_PLANKS) < 4) return;
                check(checks, key, "overload_matrix_settled_exact",
                        inv.getAvailableStacks().get(OAK_LOG) == 0 && inv.getAvailableStacks().get(OAK_PLANKS) == 4);
                check(checks, key, "all_members_online", checkAllMembersOnline(level, hub, grid,
                        List.of(anchor.offset(1, 1, 2), anchor.offset(1, 1, 3), anchor.offset(7, 1, 2))));
                done = true;
            }
        }
    }

    private HubInternalBlockersProbe() {}
}
