package com.example.ae2loprobe;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.parts.IPartHost;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.crafting.inv.ListCraftingInventory;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.helpers.MachineSource;
import appeng.recipes.quartzcutting.QuartzCuttingRecipe;
import com.example.ae2lightoptimizer.block.CraftingRipperBlockEntity;
import com.example.ae2lightoptimizer.block.LoopTickerBlock;
import com.example.ae2lightoptimizer.block.LoopTickerBlockEntity;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.block.SupercomputingCraftingOptimizerInterfaceBlockEntity;
import com.example.ae2lightoptimizer.compat.LoopComponentRecipes;
import com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig;
import com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.CrystalGrowthConfig;
import com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.DegradeMode;
import com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.WorldSimulatorConfig;
import com.example.ae2lightoptimizer.controller.LoopControllerChannels;
import com.example.ae2lightoptimizer.controller.LoopControllerContent;
import com.example.ae2lightoptimizer.controller.LoopControllerEntity;
import com.example.ae2lightoptimizer.entropy.EntropyContent;
import com.example.ae2lightoptimizer.entropy.EntropyGeneratorEntity;
import com.example.ae2lightoptimizer.entropy.EntropyGenerators;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.addon.HubAddons;
import com.example.ae2lightoptimizer.integration.CraftingRipperExecutor;
import com.example.ae2lightoptimizer.integration.ScheduledCraftingJob;
import com.example.ae2lightoptimizer.item.ModItems;
import com.example.ae2lightoptimizer.part.LoopTickerPart;
import com.example.ae2lightoptimizer.storage.LoopStorageCellInventory;
import com.example.ae2lightoptimizer.storage.LoopStorageTier;
import com.example.ae2lightoptimizer.world.WorldSimulatorBlockEntity;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Isolated four-stage pack-maker acceptance fixture (1.21.1).
 * Exercises real loot tables, world simulator energy/degradation, ticker blacklist/cascade/energy,
 * recrystallizer defaults, entropy generator configs, channel scaling, hub bypass hot-reload,
 * 1024/1025/4096 enchanted-tool single-tick crafting, and 1M loop storage cell config.
 */
public final class PackAcceptanceFixture {
    public static final boolean ENABLED = "pack_acceptance".equals(System.getProperty("ae2lo.probe.chain"));

    private static final Map<String, Object> REPORT = new LinkedHashMap<>();
    private static final Map<String, Object> CHECKS = new LinkedHashMap<>();
    private static final List<Map<String, Object>> STAGE4_RUNS = new ArrayList<>();

    private static ServerLevel level;
    private static ServerPlayer player;
    private static Path output;
    private static int ticks;
    private static int phase;
    private static int phaseTicks;
    private static boolean finished;
    private static boolean passed;

    // Stage 1: world simulator
    private static final BlockPos SIM_POS = new BlockPos(0, 101, 20);
    private static final BlockPos SIM_CELL = SIM_POS.west();
    private static WorldSimulatorBlockEntity sim;
    private static EnergyCellBlockEntity simCell;
    private static double simEnergyBefore;

    // Stage 1: loop ticker
    private static final BlockPos TK_BASE = new BlockPos(20, 101, 20);
    private static LoopTickerBlockEntity tkBlast, tkSmoker, tkFurnace, tkCascadeA, tkCascadeB, tkEnergy;
    private static LoopTickerPart tkPart;
    private static BlockPos blastPos, smokerPos, furnacePos, partFurnacePos, cascadeFurnacePos;
    private static int blastBefore, smokerBefore, furnaceBefore, partFurnaceBefore, cascadeBefore;
    private static double energyTickerBefore;
    private static int energyFurnaceBefore;

    // Stage 2: recrystallizer, entropy generator, channels
    private static final BlockPos REC_POS = new BlockPos(0, 101, 40);
    private static final BlockPos GEN_POS = new BlockPos(10, 101, 40);
    private static final BlockPos CTRL_POS = new BlockPos(20, 101, 40);
    private static WorldSimulatorBlockEntity rec;
    private static EntropyGeneratorEntity gen;
    private static LoopControllerEntity ctrl;
    private static long genFeBefore;
    private static int genFuelBefore;

    // Stage 3: hub
    private static final BlockPos HUB_ANCHOR = new BlockPos(40, 101, 0);
    private static BlockPos hubPatternPos, hubCrafterPos;
    private static boolean extendedAeLoaded;

    // Stage 4: ripper enchanted tool 1024/1025/4096 + 500/tick
    private static final BlockPos RIP_CPU = new BlockPos(-10, 101, -10);
    private static final BlockPos RIP_DRIVE = RIP_CPU.west();
    private static final BlockPos RIP_POS = RIP_DRIVE.west();
    private static final BlockPos RIP_ENERGY = RIP_DRIVE.south();
    private static IGrid ripGrid;
    private static CraftingCPUCluster ripCpu;
    private static CraftingRipperBlockEntity ripper;
    private static IPatternDetails knifePattern;
    private static ItemStack plainKnife, enchantedKnife;
    private static AEItemKey knifeTarget;
    private static Future<ICraftingPlan> ripFuture;
    private static ICraftingLink ripLink;
    private static int ripRound;
    private static int ripStage;
    private static int ripStageTicks;
    private static final int[] ROUND_OPS = {1024, 1025, 4096, 1025};
    private static final int[] ROUND_LIMIT = {65536, 65536, 65536, 500};
    private static int ripCpuCalls, ripCalls, ripRemainders;
    private static long ripOpsBefore, ripCommitted, ripExecStartNanos, ripExecNanos, ripSubmitTick, ripFirstTick, ripLastTick;
    private static double ripFee;
    private static double ripEnergyBefore;
    private static boolean ripInExecute, ripCompleted, ripSawNative;
    private static Map<AEKey, Long> ripBeforeStock;
    private static final Map<AEKey, Long> ripCallbackTools = new LinkedHashMap<>();

    private PackAcceptanceFixture() {}

    public static void start(MinecraftServer server, ServerPlayer probePlayer, Path evidence) {
        if (level != null) return;
        level = server.overworld();
        player = probePlayer;
        output = evidence;
        extendedAeLoaded = ModList.get().isLoaded("extendedae");
        REPORT.put("minecraft", "1.21.1");
        REPORT.put("chain", "pack_acceptance");
        REPORT.put("world", server.getWorldData().getLevelName());
        REPORT.put("extendedAeLoaded", extendedAeLoaded);
        REPORT.put("checks", CHECKS);
        REPORT.put("stage4Runs", STAGE4_RUNS);
        for (int cx = -2; cx <= 4; cx++) for (int cz = -2; cz <= 4; cz++) level.setChunkForced(cx, cz, true);
        if (player != null) {
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.connection.teleport(0.5, 105, 0.5, 0, 20);
        }
        LoopTechRuntimeConfig.reset();
        phase = 1;
        phaseTicks = 0;
        ProbeState.phase = "pack_acceptance";
    }

    public static void tick() {
        if (level == null || finished) return;
        try {
            ticks++;
            phaseTicks++;
            if (ticks > 3600) throw new IllegalStateException("PackAcceptance timeout at phase=" + phase);
            switch (phase) {
                case 1 -> {
                    if (phaseTicks < 10) return;
                    testStage1Loot();
                    setupStage1Simulator();
                    nextPhase(2);
                }
                case 2 -> runStage1Simulator();
                case 3 -> runStage1Tickers();
                case 4 -> runStage2();
                case 5 -> runStage3Hub();
                case 6 -> runStage4Ripper();
                default -> { }
            }
        } catch (Throwable failure) {
            fail(failure);
        }
    }

    private static void nextPhase(int next) {
        phase = next;
        phaseTicks = 0;
    }

    // ---- Stage 1.1: Mysterious cube loot (GLM + Silk Touch + Explosion + Config) ----
    private static void testStage1Loot() {
        var cube = AEBlocks.MYSTERIOUS_CUBE.block();
        var state = cube.defaultBlockState();
        var key = cube.getLootTable();
        var table = level.getServer().reloadableRegistries().getLootTable(key);
        var origin = Vec3.atCenterOf(new BlockPos(0, 101, 0));
        var loopCrystal = ModItems.LOOP_CRYSTAL.get();

        // Normal diamond pickaxe
        var normalPick = new ItemStack(Items.DIAMOND_PICKAXE);
        var normalDrops = table.getRandomItems(new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, origin)
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, normalPick)
                .create(LootContextParamSets.BLOCK));
        int normalCrystal = countItem(normalDrops, loopCrystal);
        int normalCube = countItem(normalDrops, cube.asItem());
        check("stage1_loot_normal_has_1_crystal", normalCrystal == 1 && normalCube == 0,
                "normalCrystal=" + normalCrystal + " normalCube=" + normalCube);

        // Silk Touch diamond pickaxe
        var silkPick = new ItemStack(Items.DIAMOND_PICKAXE);
        silkPick.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        var silkDrops = table.getRandomItems(new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, origin)
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, silkPick)
                .create(LootContextParamSets.BLOCK));
        int silkCrystal = countItem(silkDrops, loopCrystal);
        int silkCube = countItem(silkDrops, cube.asItem());
        check("stage1_loot_silk_touch_blocks_crystal", silkCrystal == 0 && silkCube == 1,
                "silkCrystal=" + silkCrystal + " silkCube=" + silkCube);

        // Huge explosion radius: survives_explosion fails -> 0 loop crystals
        int expCrystals = 0;
        for (int i = 0; i < 10; i++) {
            var expDrops = table.getRandomItems(new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, origin)
                    .withParameter(LootContextParams.BLOCK_STATE, state)
                    .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                    .withParameter(LootContextParams.EXPLOSION_RADIUS, 10000.0f)
                    .create(LootContextParamSets.BLOCK));
            expCrystals += countItem(expDrops, loopCrystal);
        }
        check("stage1_loot_explosion_no_crystal", expCrystals == 0, "expCrystals=" + expCrystals);

        // Config disabled
        setLootConfig(false, 1);
        var disabledDrops = table.getRandomItems(new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, origin)
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, normalPick)
                .create(LootContextParamSets.BLOCK));
        check("stage1_loot_config_disabled", countItem(disabledDrops, loopCrystal) == 0,
                "disabled=" + countItem(disabledDrops, loopCrystal));

        // Config count = 3
        setLootConfig(true, 3);
        var count3Drops = table.getRandomItems(new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, origin)
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, normalPick)
                .create(LootContextParamSets.BLOCK));
        check("stage1_loot_config_count_3", countItem(count3Drops, loopCrystal) == 3,
                "count3=" + countItem(count3Drops, loopCrystal));

        LoopTechRuntimeConfig.reset();
    }

    // ---- Stage 1.2: World Simulator (energy + degradation + decoupling) ----
    private static void setupStage1Simulator() {
        level.setBlockAndUpdate(SIM_POS.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(SIM_CELL.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(SIM_CELL, AEBlocks.DENSE_ENERGY_CELL.block().defaultBlockState());
        level.setBlockAndUpdate(SIM_POS, ModBlocks.WORLD_SIMULATOR.get().defaultBlockState());
        simCell = (EnergyCellBlockEntity) level.getBlockEntity(SIM_CELL);
        sim = (WorldSimulatorBlockEntity) level.getBlockEntity(SIM_POS);
        for (int i = 0; i < 4; i++) sim.upgrades().setItemDirect(i, AEItems.SPEED_CARD.stack());
    }

    private static void clearSim() {
        for (int i = 0; i < sim.getInternalInventory().size(); i++) sim.getInternalInventory().setItemDirect(i, ItemStack.EMPTY);
        sim.clearTank(0);
        sim.clearTank(1);
    }

    private static void fillSimWater(int mb) {
        sim.fluidPort().fill(new FluidStack(Fluids.WATER, mb), IFluidHandler.FluidAction.EXECUTE);
    }

    private static void runStage1Simulator() {
        if (phaseTicks == 1) {
            // Wait for cell + sim node merge
            if (sim.getMainNode().getGrid() == null || simCell.getMainNode().getGrid() != sim.getMainNode().getGrid()) {
                phaseTicks = 0;
                return;
            }
            // Sub-test A: default (0 AE, no degrade, 1.0x)
            LoopTechRuntimeConfig.reset();
            clearSim();
            sim.getInternalInventory().setItemDirect(0, AEBlocks.FLAWED_BUDDING_QUARTZ.stack(1));
            fillSimWater(1000);
            simCell.injectAEPower(10000, Actionable.MODULATE);
            simEnergyBefore = simCell.getAECurrentPower();
        } else if (phaseTicks == 3) {
            var out = sim.getInternalInventory().getStackInSlot(9);
            var in = sim.getInternalInventory().getStackInSlot(0);
            double spent = simEnergyBefore - simCell.getAECurrentPower();
            check("stage1_sim_default_free_no_degrade",
                    out.is(AEItems.CERTUS_QUARTZ_CRYSTAL.asItem()) && out.getCount() == 4
                    && in.is(AEBlocks.FLAWED_BUDDING_QUARTZ.asItem()) && in.getCount() == 1
                    && Math.abs(spent) < 0.01,
                    "out=" + out.getCount() + " in=" + in + " spentAE=" + spent);

            // Sub-test B: energy_per_cycle_ae=500 with NO power -> stalled
            LoopTechRuntimeConfig.updateWorldSimulator(new WorldSimulatorConfig(500.0, CrystalGrowthConfig.DEFAULT));
            simCell.extractAEPower(simCell.getAECurrentPower(), Actionable.MODULATE, PowerMultiplier.ONE);
            clearSim();
            sim.getInternalInventory().setItemDirect(0, AEBlocks.FLAWED_BUDDING_QUARTZ.stack(1));
            fillSimWater(1000);
        } else if (phaseTicks == 6) {
            check("stage1_sim_no_power_stalls",
                    sim.getInternalInventory().getStackInSlot(9).isEmpty(),
                    "out=" + sim.getInternalInventory().getStackInSlot(9));
            // Give 5000 AE -> should run and deduct exactly 500 AE
            simCell.injectAEPower(5000.0, Actionable.MODULATE);
            simEnergyBefore = simCell.getAECurrentPower();
        } else if (phaseTicks == 9) {
            var out = sim.getInternalInventory().getStackInSlot(9);
            double spent = simEnergyBefore - simCell.getAECurrentPower();
            check("stage1_sim_energy_deducted_500",
                    out.is(AEItems.CERTUS_QUARTZ_CRYSTAL.asItem()) && out.getCount() == 4
                    && Math.abs(spent - 500.0) < 0.01,
                    "out=" + out.getCount() + " spentAE=" + spent);

            // Sub-test C: STEP_DOWN degradation with flawless protected
            LoopTechRuntimeConfig.updateWorldSimulator(new WorldSimulatorConfig(0.0,
                    new CrystalGrowthConfig(1.0, 1.0, true, 1.0, false, DegradeMode.STEP_DOWN)));
            clearSim();
            sim.getInternalInventory().setItemDirect(0, AEBlocks.FLAWLESS_BUDDING_QUARTZ.stack(1));
            sim.getInternalInventory().setItemDirect(1, AEBlocks.FLAWED_BUDDING_QUARTZ.stack(1));
            fillSimWater(1000);
        } else if (phaseTicks == 11) {
            check("stage1_sim_stepdown_flawed_to_chipped_flawless_safe",
                    sim.getInternalInventory().getStackInSlot(0).is(AEBlocks.FLAWLESS_BUDDING_QUARTZ.asItem())
                    && sim.getInternalInventory().getStackInSlot(1).is(AEBlocks.CHIPPED_BUDDING_QUARTZ.asItem()),
                    "s0=" + sim.getInternalInventory().getStackInSlot(0) + " s1=" + sim.getInternalInventory().getStackInSlot(1));
            sim.getInternalInventory().setItemDirect(9, ItemStack.EMPTY);
            fillSimWater(1000);
        } else if (phaseTicks == 13) {
            check("stage1_sim_stepdown_chipped_to_damaged",
                    sim.getInternalInventory().getStackInSlot(0).is(AEBlocks.FLAWLESS_BUDDING_QUARTZ.asItem())
                    && sim.getInternalInventory().getStackInSlot(1).is(AEBlocks.DAMAGED_BUDDING_QUARTZ.asItem()),
                    "s0=" + sim.getInternalInventory().getStackInSlot(0) + " s1=" + sim.getInternalInventory().getStackInSlot(1));
            // Isolate damaged -> quartz_block delivery (output_chance=0.0 avoids certus crystal occupying slot 9)
            LoopTechRuntimeConfig.updateWorldSimulator(new WorldSimulatorConfig(0.0,
                    new CrystalGrowthConfig(0.0, 1.0, true, 1.0, false, DegradeMode.STEP_DOWN)));
            sim.getInternalInventory().setItemDirect(0, ItemStack.EMPTY);
            sim.getInternalInventory().setItemDirect(9, ItemStack.EMPTY);
            fillSimWater(1000);
        } else if (phaseTicks == 15) {
            check("stage1_sim_stepdown_damaged_to_quartz_block",
                    sim.getInternalInventory().getStackInSlot(1).isEmpty()
                    && sim.getInternalInventory().getStackInSlot(9).is(AEBlocks.QUARTZ_BLOCK.asItem()),
                    "s1=" + sim.getInternalInventory().getStackInSlot(1) + " out=" + sim.getInternalInventory().getStackInSlot(9));

            // Sub-test D: flawless_can_degrade = true
            LoopTechRuntimeConfig.updateWorldSimulator(new WorldSimulatorConfig(0.0,
                    new CrystalGrowthConfig(1.0, 1.0, true, 1.0, true, DegradeMode.STEP_DOWN)));
            clearSim();
            sim.getInternalInventory().setItemDirect(0, AEBlocks.FLAWLESS_BUDDING_QUARTZ.stack(1));
            fillSimWater(1000);
        } else if (phaseTicks == 17) {
            check("stage1_sim_flawless_degrades_when_enabled",
                    sim.getInternalInventory().getStackInSlot(0).is(AEBlocks.FLAWED_BUDDING_QUARTZ.asItem()),
                    "s0=" + sim.getInternalInventory().getStackInSlot(0));

            // Sub-test E: decoupling -> output=0%, degrade=100% CONSUME
            LoopTechRuntimeConfig.updateWorldSimulator(new WorldSimulatorConfig(0.0,
                    new CrystalGrowthConfig(0.0, 2.0, true, 1.0, false, DegradeMode.CONSUME)));
            clearSim();
            sim.getInternalInventory().setItemDirect(0, AEBlocks.FLAWED_BUDDING_QUARTZ.stack(1));
            fillSimWater(1000);
        } else if (phaseTicks == 19) {
            check("stage1_sim_decoupled_zero_out_full_consume",
                    sim.getInternalInventory().getStackInSlot(0).isEmpty()
                    && sim.getInternalInventory().getStackInSlot(9).isEmpty(),
                    "s0=" + sim.getInternalInventory().getStackInSlot(0) + " out=" + sim.getInternalInventory().getStackInSlot(9));

            // Sub-test F: decoupling -> output=100% x2, degradeDisabled even with degradeChance=1.0
            LoopTechRuntimeConfig.updateWorldSimulator(new WorldSimulatorConfig(0.0,
                    new CrystalGrowthConfig(1.0, 2.0, false, 1.0, true, DegradeMode.CONSUME)));
            clearSim();
            sim.getInternalInventory().setItemDirect(0, AEBlocks.FLAWED_BUDDING_QUARTZ.stack(1));
            fillSimWater(1000);
        } else if (phaseTicks == 21) {
            var out = sim.getInternalInventory().getStackInSlot(9);
            var in = sim.getInternalInventory().getStackInSlot(0);
            check("stage1_sim_decoupled_double_out_no_degrade",
                    out.is(AEItems.CERTUS_QUARTZ_CRYSTAL.asItem()) && out.getCount() == 8
                    && in.is(AEBlocks.FLAWED_BUDDING_QUARTZ.asItem()),
                    "out=" + out.getCount() + " in=" + in);
            LoopTechRuntimeConfig.reset();
            setupStage1Tickers();
            nextPhase(3);
        }
    }

    // ---- Stage 1.3: Loop Ticker (block/BE blacklist, cascade, energy) ----
    private static void setupStage1Tickers() {
        var drivePos = TK_BASE.west();
        var cellPos = drivePos.west();
        level.setBlockAndUpdate(cellPos, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        level.setBlockAndUpdate(drivePos, AEBlocks.DRIVE.block().defaultBlockState());
        ((DriveBlockEntity) level.getBlockEntity(drivePos)).getInternalInventory()
                .setItemDirect(0, ModItems.INFINITE_LOOP_STORAGE_CELL.get().getDefaultInstance());

        // Row along +X connected by smart cables/buses
        tkBlast = placeTicker(TK_BASE, Direction.SOUTH);
        blastPos = TK_BASE.south();
        level.setBlockAndUpdate(blastPos, Blocks.BLAST_FURNACE.defaultBlockState());
        fillFurnace(blastPos, Items.RAW_IRON);

        tkSmoker = placeTicker(TK_BASE.east(), Direction.SOUTH);
        smokerPos = TK_BASE.east().south();
        level.setBlockAndUpdate(smokerPos, Blocks.SMOKER.defaultBlockState());
        fillFurnace(smokerPos, Items.BEEF);

        tkFurnace = placeTicker(TK_BASE.east(2), Direction.SOUTH);
        furnacePos = TK_BASE.east(2).south();
        level.setBlockAndUpdate(furnacePos, Blocks.FURNACE.defaultBlockState());
        fillFurnace(furnacePos, Items.RAW_IRON);

        // Part ticker facing a regular furnace (center cable uses null side so SOUTH stays free)
        var partPos = TK_BASE.east(3);
        level.setBlockAndUpdate(partPos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var host = (IPartHost) level.getBlockEntity(partPos);
        host.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT), null, null);
        host.addPart(ModItems.LOOP_TICKER_PART.get(), Direction.SOUTH, null);
        tkPart = (LoopTickerPart) host.getPart(Direction.SOUTH);
        partFurnacePos = partPos.south();
        level.setBlockAndUpdate(partFurnacePos, Blocks.FURNACE.defaultBlockState());
        fillFurnace(partFurnacePos, Items.RAW_IRON);

        // Cascade pair: tkCascadeA (east 4) -> tkCascadeB (east 5) -> cascadeFurnace (east 6)
        tkCascadeA = placeTicker(TK_BASE.east(4), Direction.EAST);
        tkCascadeB = placeTicker(TK_BASE.east(5), Direction.EAST);
        cascadeFurnacePos = TK_BASE.east(6);
        level.setBlockAndUpdate(cascadeFurnacePos, Blocks.FURNACE.defaultBlockState());
        fillFurnace(cascadeFurnacePos, Items.RAW_IRON);

        // Add a controller so the ticker network exceeds the 8-channel ad-hoc cap.
        level.setBlockAndUpdate(cellPos.above(), AEBlocks.CONTROLLER.block().defaultBlockState());
        for (int dx = -1; dx <= 5; dx++) {
            placeCable(TK_BASE.offset(dx, 1, 0));
        }

        // Separate finite energy ticker island
        var eBase = TK_BASE.south(8);
        level.setBlockAndUpdate(eBase.west(), AEBlocks.DENSE_ENERGY_CELL.block().defaultBlockState());
        ((EnergyCellBlockEntity) level.getBlockEntity(eBase.west())).injectAEPower(10000.0, Actionable.MODULATE);
        level.setBlockAndUpdate(eBase.west().north(), AEBlocks.DRIVE.block().defaultBlockState());
        ((DriveBlockEntity) level.getBlockEntity(eBase.west().north())).getInternalInventory()
                .setItemDirect(0, ModItems.INFINITE_LOOP_STORAGE_CELL.get().getDefaultInstance());
        tkEnergy = placeTicker(eBase, Direction.EAST);
        level.setBlockAndUpdate(eBase.east(), Blocks.FURNACE.defaultBlockState());
        fillFurnace(eBase.east(), Items.RAW_IRON);
    }

    private static void placeCable(BlockPos pos) {
        level.setBlockAndUpdate(pos, AEBlocks.CABLE_BUS.block().defaultBlockState());
        var host = (IPartHost) level.getBlockEntity(pos);
        host.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT), null, null);
    }

    private static LoopTickerBlockEntity placeTicker(BlockPos pos, Direction facing) {
        var block = ModBlocks.LOOP_TICKER.get();
        level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(LoopTickerBlock.FACING, facing));
        return (LoopTickerBlockEntity) level.getBlockEntity(pos);
    }

    private static void fillFurnace(BlockPos pos, net.minecraft.world.item.Item input) {
        var f = (AbstractFurnaceBlockEntity) level.getBlockEntity(pos);
        f.setItem(0, new ItemStack(input, 64));
        f.setItem(1, new ItemStack(Items.COAL, 64));
    }

    private static int furnaceProgress(BlockPos pos) throws ReflectiveOperationException {
        var furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(pos);
        var field = AbstractFurnaceBlockEntity.class.getDeclaredField("dataAccess");
        field.setAccessible(true);
        var data = (ContainerData) field.get(furnace);
        int total = Math.max(1, data.get(AbstractFurnaceBlockEntity.DATA_COOKING_TOTAL_TIME));
        return furnace.getItem(2).getCount() * total + data.get(AbstractFurnaceBlockEntity.DATA_COOKING_PROGRESS);
    }

    private static void setTickerConfig(boolean enabled, boolean allowCascade, double energyPerAdvance) {
        var cur = LoopTechRuntimeConfig.get();
        LoopTechRuntimeConfig.update(new LoopTechRuntimeConfig.Snapshot(
                cur.storage(), cur.componentRecipes(), cur.hubBounds(),
                new LoopTechRuntimeConfig.LoopTickerConfig(enabled, 4, 4, allowCascade, 8192, energyPerAdvance, 1),
                cur.entropyGenerator(), cur.recrystallizer(), cur.ripper(), cur.channels(), cur.loot(), cur.hubBypass()));
    }

    private static void runStage1Tickers() throws ReflectiveOperationException {
        if (phaseTicks == 1) {
            if (!tkBlast.getMainNode().isActive() || !tkSmoker.getMainNode().isActive()
                    || !tkFurnace.getMainNode().isActive() || !tkPart.getMainNode().isActive()
                    || !tkCascadeA.getMainNode().isActive() || !tkCascadeB.getMainNode().isActive()
                    || !tkEnergy.getMainNode().isActive()) {
                phaseTicks = 0;
                return;
            }
            setTickerConfig(true, false, 0.0);
            blastBefore = furnaceProgress(blastPos);
            smokerBefore = furnaceProgress(smokerPos);
            furnaceBefore = furnaceProgress(furnacePos);
            partFurnaceBefore = furnaceProgress(partFurnacePos);
            cascadeBefore = furnaceProgress(cascadeFurnacePos);
        } else if (phaseTicks == 11) {
            int blastDelta = furnaceProgress(blastPos) - blastBefore;
            int smokerDelta = furnaceProgress(smokerPos) - smokerBefore;
            int furnaceDelta = furnaceProgress(furnacePos) - furnaceBefore;
            int partDelta = furnaceProgress(partFurnacePos) - partFurnaceBefore;
            int cascadeOffDelta = furnaceProgress(cascadeFurnacePos) - cascadeBefore;
            check("stage1_ticker_block_blacklist_blast_furnace", blastDelta == 10, "delta=" + blastDelta);
            check("stage1_ticker_be_blacklist_smoker", smokerDelta == 10, "delta=" + smokerDelta);
            check("stage1_ticker_whitelisted_furnace_accelerated", furnaceDelta > 10, "delta=" + furnaceDelta);
            check("stage1_ticker_part_whitelisted_furnace_accelerated", partDelta > 10, "delta=" + partDelta);
            check("stage1_ticker_cascade_disabled_blocks_chain", cascadeOffDelta == 50, "delta=" + cascadeOffDelta);

            setTickerConfig(true, true, 0.0);
            cascadeBefore = furnaceProgress(cascadeFurnacePos);
        } else if (phaseTicks == 21) {
            int cascadeOnDelta = furnaceProgress(cascadeFurnacePos) - cascadeBefore;
            check("stage1_ticker_cascade_enabled_amplifies", cascadeOnDelta > 50, "delta=" + cascadeOnDelta);

            // Finite energy test: leave 250 AE (100 AE/advance + small drive idle draw) -> exactly 2 extra advances
            var eCell = (EnergyCellBlockEntity) level.getBlockEntity(TK_BASE.south(8).west());
            double toDrain = Math.max(0.0, eCell.getAECurrentPower() - 250.0);
            if (toDrain > 0.0) eCell.extractAEPower(toDrain, Actionable.MODULATE, PowerMultiplier.ONE);
            energyTickerBefore = eCell.getAECurrentPower();
            energyFurnaceBefore = furnaceProgress(TK_BASE.south(8).east());
            setTickerConfig(true, false, 100.0);
        } else if (phaseTicks == 24) {
            var eCell = (EnergyCellBlockEntity) level.getBlockEntity(TK_BASE.south(8).west());
            double spent = energyTickerBefore - eCell.getAECurrentPower();
            int fDelta = furnaceProgress(TK_BASE.south(8).east()) - energyFurnaceBefore;
            check("stage1_ticker_energy_deducted_exact_200",
                    spent >= 200.0 && spent < 240.0 && eCell.getAECurrentPower() < 60.0 && fDelta == 5,
                    "spent=" + spent + " left=" + eCell.getAECurrentPower() + " fDelta=" + fDelta);
            LoopTechRuntimeConfig.reset();
            setupStage2();
            nextPhase(4);
        }
    }

    // ---- Stage 2: Recrystallizer + Entropy Generator + Channels + LoopComponentRecipes ----
    private static void setupStage2() {
        level.setBlockAndUpdate(REC_POS, ModBlocks.RECURRENCE_ENTROPY_RECRYSTALLIZER.get().defaultBlockState());
        rec = (WorldSimulatorBlockEntity) level.getBlockEntity(REC_POS);
        for (int i = 0; i < 4; i++) rec.upgrades().setItemDirect(i, AEItems.SPEED_CARD.stack());

        level.setBlockAndUpdate(GEN_POS, EntropyGenerators.BLOCKS.getFirst().get().defaultBlockState());
        gen = (EntropyGeneratorEntity) level.getBlockEntity(GEN_POS);

        level.setBlockAndUpdate(CTRL_POS, LoopControllerContent.BLOCK.get().defaultBlockState());
        ctrl = (LoopControllerEntity) level.getBlockEntity(CTRL_POS);
    }

    private static void setRecrystConfig(boolean debrisEnabled, boolean consumes) {
        var cur = LoopTechRuntimeConfig.get();
        LoopTechRuntimeConfig.update(new LoopTechRuntimeConfig.Snapshot(
                cur.storage(), cur.componentRecipes(), cur.hubBounds(), cur.loopTicker(), cur.entropyGenerator(),
                new LoopTechRuntimeConfig.RecrystallizerConfig(true, debrisEnabled, 1, 10, consumes, true, 1, true, 4),
                cur.ripper(), cur.channels(), cur.loot(), cur.hubBypass()));
    }

    private static void setGenConfig(double mult, boolean recycling) {
        var cur = LoopTechRuntimeConfig.get();
        LoopTechRuntimeConfig.update(new LoopTechRuntimeConfig.Snapshot(
                cur.storage(), cur.componentRecipes(), cur.hubBounds(), cur.loopTicker(),
                new LoopTechRuntimeConfig.EntropyGeneratorConfig(mult, 2, recycling, 8),
                cur.recrystallizer(), cur.ripper(), cur.channels(), cur.loot(), cur.hubBypass()));
    }

    private static void setChannelConfig(int optMult, int baseChannels) {
        var cur = LoopTechRuntimeConfig.get();
        LoopTechRuntimeConfig.update(new LoopTechRuntimeConfig.Snapshot(
                cur.storage(), cur.componentRecipes(), cur.hubBounds(), cur.loopTicker(), cur.entropyGenerator(),
                cur.recrystallizer(), cur.ripper(),
                new LoopTechRuntimeConfig.ChannelConfig(optMult, baseChannels, true),
                cur.loot(), cur.hubBypass()));
        LoopControllerEntity.repathAll();
    }

    private static void runStage2() {
        if (phaseTicks == 1) {
            // 2.1a: Recrystallizer default (1 scrap -> 1 debris, retained)
            LoopTechRuntimeConfig.reset();
            rec.getInternalInventory().setItemDirect(0, new ItemStack(Items.NETHERITE_SCRAP, 1));
            rec.getInternalInventory().setItemDirect(1, ItemStack.EMPTY);
            rec.clearTank(0);
            rec.fluidPort().fill(new FluidStack(EntropyContent.SOURCE.get(), 10), IFluidHandler.FluidAction.EXECUTE);
        } else if (phaseTicks == 3) {
            check("stage2_recryst_default_yield_1_retains_scrap",
                    rec.getInternalInventory().getStackInSlot(1).is(Items.ANCIENT_DEBRIS)
                    && rec.getInternalInventory().getStackInSlot(1).getCount() == 1
                    && rec.getInternalInventory().getStackInSlot(0).is(Items.NETHERITE_SCRAP)
                    && rec.getInternalInventory().getStackInSlot(0).getCount() == 1
                    && rec.fluidPort().getFluidInTank(0).getAmount() == 0,
                    "out=" + rec.getInternalInventory().getStackInSlot(1) + " in=" + rec.getInternalInventory().getStackInSlot(0)
                    + " fluid=" + rec.fluidPort().getFluidInTank(0).getAmount());
            // 2.1b: consumesInput = true
            setRecrystConfig(true, true);
            rec.getInternalInventory().setItemDirect(1, ItemStack.EMPTY);
            rec.clearTank(0);
            rec.fluidPort().fill(new FluidStack(EntropyContent.SOURCE.get(), 10), IFluidHandler.FluidAction.EXECUTE);
        } else if (phaseTicks == 5) {
            check("stage2_recryst_consumes_input_true",
                    rec.getInternalInventory().getStackInSlot(1).getCount() == 1
                    && rec.getInternalInventory().getStackInSlot(0).isEmpty(),
                    "out=" + rec.getInternalInventory().getStackInSlot(1) + " in=" + rec.getInternalInventory().getStackInSlot(0));
            // 2.1c: debris disabled
            setRecrystConfig(false, false);
            rec.getInternalInventory().setItemDirect(0, new ItemStack(Items.NETHERITE_SCRAP, 1));
            rec.getInternalInventory().setItemDirect(1, ItemStack.EMPTY);
            rec.clearTank(0);
            rec.fluidPort().fill(new FluidStack(EntropyContent.SOURCE.get(), 10), IFluidHandler.FluidAction.EXECUTE);
        } else if (phaseTicks == 8) {
            check("stage2_recryst_debris_disabled_stalls",
                    rec.getInternalInventory().getStackInSlot(1).isEmpty(),
                    "out=" + rec.getInternalInventory().getStackInSlot(1));

            // 2.2a: Entropy generator default 1.0x (1k core -> 4096 FE/t, 2 mB/t)
            LoopTechRuntimeConfig.reset();
            gen.fuelPort().fill(new FluidStack(EntropyContent.SOURCE.get(), 8000), IFluidHandler.FluidAction.EXECUTE);
            genFeBefore = gen.storedFe();
            genFuelBefore = gen.fuelPort().getFluidInTank(0).getAmount();
        } else if (phaseTicks == 9) {
            long dFe = gen.storedFe() - genFeBefore;
            int dFuel = genFuelBefore - gen.fuelPort().getFluidInTank(0).getAmount();
            check("stage2_gen_default_4096_fe_2mb", dFe == 4096 && dFuel == 2, "dFe=" + dFe + " dFuel=" + dFuel);
            // 2.2b: 0.5x multiplier
            setGenConfig(0.5, true);
            genFeBefore = gen.storedFe();
            genFuelBefore = gen.fuelPort().getFluidInTank(0).getAmount();
        } else if (phaseTicks == 10) {
            long dFe = gen.storedFe() - genFeBefore;
            int dFuel = genFuelBefore - gen.fuelPort().getFluidInTank(0).getAmount();
            check("stage2_gen_half_multiplier_2048_fe", dFe == 2048 && dFuel == 2, "dFe=" + dFe + " dFuel=" + dFuel);
            // 2.2c: Loop card recycling enabled (4096 / 8 = 512 FE, 0 net fuel)
            setGenConfig(1.0, true);
            gen.upgrades().setItemDirect(0, ModItems.LOOP_CARD.get().getDefaultInstance());
            genFeBefore = gen.storedFe();
            genFuelBefore = gen.fuelPort().getFluidInTank(0).getAmount();
        } else if (phaseTicks == 11) {
            long dFe = gen.storedFe() - genFeBefore;
            int dFuel = genFuelBefore - gen.fuelPort().getFluidInTank(0).getAmount();
            check("stage2_gen_loop_card_recycle_512_fe_zero_fuel", dFe == 512 && dFuel == 0, "dFe=" + dFe + " dFuel=" + dFuel);
            // 2.2d: Loop card recycling disabled (still installed -> 4096 FE, consumes 2 mB)
            setGenConfig(1.0, false);
            genFeBefore = gen.storedFe();
            genFuelBefore = gen.fuelPort().getFluidInTank(0).getAmount();
        } else if (phaseTicks == 12) {
            long dFe = gen.storedFe() - genFeBefore;
            int dFuel = genFuelBefore - gen.fuelPort().getFluidInTank(0).getAmount();
            check("stage2_gen_loop_card_disabled_4096_fe_2mb", dFe == 4096 && dFuel == 2, "dFe=" + dFe + " dFuel=" + dFuel);

            // 2.3: Channel config (base=192 -> 64, optimizer x2/x3/x1)
            LoopTechRuntimeConfig.reset();
        } else if (phaseTicks == 16) {
            var cGrid = ctrl.getMainNode().getGrid();
            if (cGrid == null) { phaseTicks = 15; return; }
            int capDefault = LoopControllerChannels.clusterCapacity(cGrid);
            setChannelConfig(2, 64);
            int cap64 = LoopControllerChannels.clusterCapacity(cGrid);
            check("stage2_controller_base_channels_192_to_64", capDefault == 192 && cap64 == 64,
                    "default=" + capDefault + " cfg64=" + cap64);

            // Add optimizer + power so it activates
            level.setBlockAndUpdate(CTRL_POS.above(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            level.setBlockAndUpdate(CTRL_POS.east(), ModBlocks.SUPERCOMPUTING_CRAFTING_OPTIMIZER_INTERFACE.get().defaultBlockState());
        } else if (phaseTicks >= 24) {
            var cGrid = ctrl.getMainNode().getGrid();
            if (!com.example.ae2lightoptimizer.integration.OptimizerChannelCapacity.enabled(cGrid) && phaseTicks < 70) {
                return;
            }
            setChannelConfig(2, 192);
            int capX2 = LoopControllerChannels.clusterCapacity(cGrid);
            setChannelConfig(3, 192);
            int capX3 = LoopControllerChannels.clusterCapacity(cGrid);
            setChannelConfig(1, 192);
            int capX1 = LoopControllerChannels.clusterCapacity(cGrid);
            check("stage2_optimizer_channel_multiplier_2_3_1",
                    capX2 == 384 && capX3 == 576 && capX1 == 192,
                    "opt=" + com.example.ae2lightoptimizer.integration.OptimizerChannelCapacity.enabled(cGrid)
                    + " waitTicks=" + (phaseTicks - 16) + " x2=" + capX2 + " x3=" + capX3 + " x1=" + capX1);

            // 2.4: LoopComponentRecipes disable & wildcard exclude
            testLoopComponentRecipesConfig();
            LoopTechRuntimeConfig.reset();
            setupStage3Hub();
            nextPhase(5);
        }
    }

    private static void testLoopComponentRecipesConfig() {
        var sample = new LinkedHashMap<String, JsonElement>();
        sample.put("exttest:proc", makeProcRecipe());
        sample.put("otherns:proc", makeProcRecipe());

        var cur = LoopTechRuntimeConfig.get();
        LoopTechRuntimeConfig.update(new LoopTechRuntimeConfig.Snapshot(
                cur.storage(),
                new LoopTechRuntimeConfig.LoopComponentRecipeConfig(false, List.of()),
                cur.hubBounds(), cur.loopTicker(), cur.entropyGenerator(), cur.recrystallizer(),
                cur.ripper(), cur.channels(), cur.loot(), cur.hubBypass()));
        var disabledMap = new LinkedHashMap<>(sample);
        LoopComponentRecipes.extend(disabledMap, id -> id);
        check("stage2_component_recipes_disabled_no_mutation", disabledMap.size() == 2, "size=" + disabledMap.size());

        LoopTechRuntimeConfig.update(new LoopTechRuntimeConfig.Snapshot(
                cur.storage(),
                new LoopTechRuntimeConfig.LoopComponentRecipeConfig(true, List.of("exttest:*")),
                cur.hubBounds(), cur.loopTicker(), cur.entropyGenerator(), cur.recrystallizer(),
                cur.ripper(), cur.channels(), cur.loot(), cur.hubBypass()));
        var filteredMap = new LinkedHashMap<>(sample);
        LoopComponentRecipes.extend(filteredMap, id -> id);
        boolean hasExttestDerived = filteredMap.keySet().stream().anyMatch(k -> k.contains("exttest") && !k.equals("exttest:proc"));
        boolean hasOtherDerived = filteredMap.keySet().stream().anyMatch(k -> k.contains("otherns") && !k.equals("otherns:proc"));
        check("stage2_component_recipes_wildcard_excludes_exttest",
                !hasExttestDerived && hasOtherDerived,
                "keys=" + filteredMap.keySet());
    }

    private static JsonObject makeProcRecipe() {
        var obj = new JsonObject();
        obj.addProperty("type", "minecraft:crafting_shapeless");
        var arr = new com.google.gson.JsonArray();
        var in = new JsonObject();
        in.addProperty("item", "minecraft:diamond");
        arr.add(in);
        obj.add("ingredients", arr);
        var res = new JsonObject();
        res.addProperty("id", "ae2:engineering_processor");
        res.addProperty("count", 1);
        obj.add("result", res);
        return obj;
    }

    // ---- Stage 3: Integration Hub external blueprint bypass toggles ----
    private static void setupStage3Hub() {
        var frame = ModBlocks.HUB_FRAME.get().defaultBlockState();
        var glass = ModBlocks.HUB_GLASS.get().defaultBlockState();
        var placeholder = ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState();
        for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) {
            int planes = (x == 0 || x == 2 ? 1 : 0) + (y == 0 || y == 2 ? 1 : 0) + (z == 0 || z == 2 ? 1 : 0);
            var st = planes >= 2 ? frame : planes == 1 ? glass : placeholder;
            level.setBlockAndUpdate(HUB_ANCHOR.offset(x, y, z), st);
        }
        if (extendedAeLoaded) {
            hubPatternPos = HUB_ANCHOR.offset(1, 1, 0);
            hubCrafterPos = HUB_ANCHOR.offset(1, 1, 2);
            var patternBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("extendedae:assembler_matrix_pattern"));
            var crafterBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("extendedae:assembler_matrix_crafter"));
            level.setBlockAndUpdate(hubPatternPos, patternBlock.defaultBlockState());
            level.setBlockAndUpdate(hubCrafterPos, crafterBlock.defaultBlockState());
        }
        LoopTechRuntimeConfig.reset();
        HubStructures.onConfigReloaded();
    }

    private static void setHubBypass(boolean global, Map<String, Boolean> perMod) {
        var cur = LoopTechRuntimeConfig.get();
        LoopTechRuntimeConfig.update(new LoopTechRuntimeConfig.Snapshot(
                cur.storage(), cur.componentRecipes(), cur.hubBounds(), cur.loopTicker(), cur.entropyGenerator(),
                cur.recrystallizer(), cur.ripper(), cur.channels(), cur.loot(),
                new LoopTechRuntimeConfig.HubBypassConfig(global, perMod)));
        HubStructures.onConfigReloaded();
    }

    private static void runStage3Hub() {
        if (!extendedAeLoaded) {
            if (phaseTicks == 30) {
                check("stage3_hub_base_formed_without_extendedae",
                        HubStructures.find(level, HUB_ANCHOR) != null, "anchor=" + HUB_ANCHOR);
                LoopTechRuntimeConfig.reset();
                setupStage4();
                nextPhase(6);
            }
            return;
        }
        if (phaseTicks == 30) {
            var h = HubStructures.find(level, HUB_ANCHOR);
            var pBe = level.getBlockEntity(hubPatternPos);
            var cBe = level.getBlockEntity(hubCrafterPos);
            check("stage3_hub_default_extendedae_formed",
                    h != null && pBe != null && cBe != null && HubAddons.owns(pBe) && HubAddons.owns(cBe),
                    "hub=" + (h != null) + " ownsP=" + (pBe != null && HubAddons.owns(pBe))
                    + " ownsC=" + (cBe != null && HubAddons.owns(cBe)));
            setHubBypass(true, Map.of("extendedae", false));
        } else if (phaseTicks == 65) {
            var h = HubStructures.find(level, HUB_ANCHOR);
            var pBe = level.getBlockEntity(hubPatternPos);
            check("stage3_hub_per_mod_off_keeps_hub_disables_bypass",
                    h != null && pBe != null && !HubAddons.owns(pBe),
                    "hub=" + (h != null) + " ownsP=" + (pBe != null && HubAddons.owns(pBe)));
            setHubBypass(false, Map.of("extendedae", true));
        } else if (phaseTicks == 100) {
            var h = HubStructures.find(level, HUB_ANCHOR);
            var pBe = level.getBlockEntity(hubPatternPos);
            check("stage3_hub_global_off_keeps_hub_disables_bypass",
                    h != null && pBe != null && !HubAddons.owns(pBe),
                    "hub=" + (h != null) + " ownsP=" + (pBe != null && HubAddons.owns(pBe)));
            setHubBypass(true, Map.of());
        } else if (phaseTicks == 135) {
            var h = HubStructures.find(level, HUB_ANCHOR);
            var pBe = level.getBlockEntity(hubPatternPos);
            check("stage3_hub_re_enabled_reforms_extendedae",
                    h != null && pBe != null && HubAddons.owns(pBe),
                    "hub=" + (h != null) + " ownsP=" + (pBe != null && HubAddons.owns(pBe)));
            LoopTechRuntimeConfig.reset();
            setupStage4();
            nextPhase(6);
        }
    }

    // ---- Stage 4: Dynamic enchanted tool 1024/1025/4096 single-tick + 500/tick + 1M cell config ----
    private static void setupStage4() {
        for (int x = 0; x < 4; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 4; z++) {
            level.setBlockAndUpdate(RIP_CPU.offset(x, y, z), AEBlocks.CRAFTING_STORAGE_256K.block().defaultBlockState());
        }
        level.setBlockAndUpdate(RIP_DRIVE, AEBlocks.DRIVE.block().defaultBlockState());
        level.setBlockAndUpdate(RIP_POS, ModBlocks.CRAFTING_RIPPER.get().defaultBlockState());
        level.setBlockAndUpdate(RIP_ENERGY, AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        var drive = (DriveBlockEntity) level.getBlockEntity(RIP_DRIVE);
        drive.getInternalInventory().setItemDirect(0, ModItems.INFINITE_LOOP_STORAGE_CELL.get().getDefaultInstance());
        ripper = (CraftingRipperBlockEntity) level.getBlockEntity(RIP_POS);

        plainKnife = AEItems.CERTUS_QUARTZ_KNIFE.stack();
        enchantedKnife = plainKnife.copy();
        enchantedKnife.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 3);
        var frame = new ItemStack[9];
        Arrays.fill(frame, ItemStack.EMPTY);
        frame[0] = plainKnife.copy();
        frame[1] = new ItemStack(Items.IRON_INGOT);
        var input = CraftingInput.of(3, 3, Arrays.asList(frame));
        var holder = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        if (!(holder.value() instanceof QuartzCuttingRecipe)) throw new IllegalStateException("Expected QuartzCuttingRecipe");
        var assembled = holder.value().assemble(input, level.registryAccess());
        knifeTarget = AEItemKey.of(assembled);
        var encoded = PatternDetailsHelper.encodeCraftingPattern(holder, frame, assembled, true, false);
        knifePattern = PatternDetailsHelper.decodePattern(encoded, level);
        ripper.getLogic().getPatternInv().setItemDirect(0, encoded);
        ripRound = 0;
        ripStage = 0;
        ripStageTicks = 0;
    }

    private static void setRipperOpsLimit(int limit) {
        var cur = LoopTechRuntimeConfig.get();
        LoopTechRuntimeConfig.update(new LoopTechRuntimeConfig.Snapshot(
                cur.storage(), cur.componentRecipes(), cur.hubBounds(), cur.loopTicker(), cur.entropyGenerator(),
                cur.recrystallizer(),
                new LoopTechRuntimeConfig.RipperConfig(limit, 0, true, 1),
                cur.channels(), cur.loot(), cur.hubBypass()));
    }

    private static void runStage4Ripper() {
        ripStageTicks++;
        if (ripStage == 0) {
            var drive = (DriveBlockEntity) level.getBlockEntity(RIP_DRIVE);
            var cb = (CraftingBlockEntity) level.getBlockEntity(RIP_CPU);
            var node = drive.getMainNode().getNode();
            if (node == null || cb.getCluster() == null || !cb.getCluster().isActive() || !ripper.getMainNode().isActive()) return;
            ripGrid = node.getGrid();
            ripCpu = cb.getCluster();
            ripStage = 1;
            ripStageTicks = 0;
        } else if (ripStage == 1) {
            // Prepare stock for current round
            var inv = ripGrid.getStorageService().getInventory();
            var src = new MachineSource(ripper);
            for (var entry : inv.getAvailableStacks()) {
                var k = entry.getKey();
                if (k.equals(knifeTarget) || isKnife(k) || k.equals(AEItemKey.of(Items.IRON_INGOT))) {
                    inv.extract(k, entry.getLongValue(), Actionable.MODULATE, src);
                }
            }
            int ops = ROUND_OPS[ripRound];
            setRipperOpsLimit(ROUND_LIMIT[ripRound]);
            inv.insert(AEItemKey.of(enchantedKnife), ops, Actionable.MODULATE, src);
            inv.insert(AEItemKey.of(Items.IRON_INGOT), ops, Actionable.MODULATE, src);
            ripStage = 2;
            ripStageTicks = 0;
        } else if (ripStage == 2 && ripStageTicks >= 20) {
            int ops = ROUND_OPS[ripRound];
            long order = Math.multiplyExact((long) ops, knifePattern.getPrimaryOutput().amount());
            ripFuture = ripGrid.getCraftingService().beginCraftingCalculation(level, () -> new MachineSource(ripper),
                    knifeTarget, order, CalculationStrategy.REPORT_MISSING_ITEMS);
            ripStage = 3;
            ripStageTicks = 0;
        } else if (ripStage == 3 && ripFuture.isDone()) {
            try {
                var plan = ripFuture.get();
                if (plan == null || plan.simulation() || !plan.missingItems().isEmpty()) {
                    throw new IllegalStateException("Stage 4 plan failed round=" + ripRound);
                }
                ripBeforeStock = stockOf(ripGrid);
                ripCpuCalls = 0;
                ripCalls = 0;
                ripRemainders = 0;
                ripCommitted = 0;
                ripExecNanos = 0;
                ripFee = 0;
                ripCompleted = false;
                ripSawNative = false;
                ripFirstTick = Long.MIN_VALUE;
                ripLastTick = Long.MIN_VALUE;
                ripCallbackTools.clear();
                ripCallbackTools.put(AEItemKey.of(enchantedKnife), (long) ROUND_OPS[ripRound]);
                ripSubmitTick = level.getGameTime();
                ripStage = 4;
                ripStageTicks = 0;
                var submitted = ripGrid.getCraftingService().submitJob(plan, null, ripCpu, false, new MachineSource(ripper));
                if (!submitted.successful()) throw new IllegalStateException("Submit failed: " + submitted.errorCode());
                ripLink = ripCpu.craftingLogic.getLastLink();
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        } else if (ripStage == 4) {
            if (!ripCpu.craftingLogic.hasJob() && !ripCpu.isBusy() && (ripLink.isStandalone() || ripLink.isDone())) {
                ripStage = 5;
                ripStageTicks = 0;
            } else if (ripStageTicks > 400) {
                throw new IllegalStateException("Stage 4 order timeout round=" + ripRound);
            }
        } else if (ripStage == 5 && ripStageTicks >= 5) {
            verifyStage4Round();
            if (++ripRound < ROUND_OPS.length) {
                ripStage = 1;
                ripStageTicks = 0;
            } else {
                testStage4StorageConfig();
                LoopTechRuntimeConfig.reset();
                passed = CHECKS.values().stream().allMatch(Boolean.TRUE::equals);
                finished = true;
                ProbeState.phase = passed ? "passed" : "failed";
                writeReport();
                ProbeState.finished = true;
            }
        }
    }

    private static void verifyStage4Round() {
        int ops = ROUND_OPS[ripRound];
        int limit = ROUND_LIMIT[ripRound];
        var after = stockOf(ripGrid);
        long knivesTotal = 0;
        var knivesMap = new LinkedHashMap<AEKey, Long>();
        for (var e : after.entrySet()) {
            if (isKnife(e.getKey())) {
                knivesTotal += e.getValue();
                knivesMap.put(e.getKey(), e.getValue());
            }
        }
        long expectedOut = Math.multiplyExact((long) ops, knifePattern.getPrimaryOutput().amount());
        long actualOut = after.getOrDefault(knifeTarget, 0L);
        int expectedTicks = limit == 500 ? 3 : 1;
        long expectedKnives = ripCallbackTools.values().stream().mapToLong(Long::longValue).sum();
        boolean ok = ripCompleted && ripSawNative && ripCommitted == ops
                && ripRemainders == ops && knivesTotal == expectedKnives && actualOut == expectedOut
                && knivesMap.equals(ripCallbackTools)
                && ripCpuCalls == expectedTicks;
        var row = new LinkedHashMap<String, Object>();
        row.put("round", ripRound + 1);
        row.put("operations", ops);
        row.put("opsLimit", limit);
        row.put("expectedTicks", expectedTicks);
        row.put("actualCpuCalls", ripCpuCalls);
        row.put("actualRipCalls", ripCalls);
        row.put("firstTick", ripFirstTick);
        row.put("lastTick", ripLastTick);
        row.put("sameTick", ripFirstTick == ripLastTick);
        row.put("executeMillis", ripExecNanos / 1_000_000.0);
        row.put("committedOperations", ripCommitted);
        row.put("remainderCallbacks", ripRemainders);
        row.put("outputCount", actualOut);
        row.put("knivesTotal", knivesTotal);
        row.put("knivesConserved", knivesMap.equals(ripCallbackTools));
        row.put("passed", ok);
        STAGE4_RUNS.add(row);
        check("stage4_enchanted_" + ops + "_limit_" + limit, ok, row.toString());
    }

    private static void testStage4StorageConfig() {
        var tier = LoopStorageTier.SIZE_1M;
        var stack1 = new ItemStack(ModItems.LOOP_STORAGE_CELL_1M.get());
        LoopTechRuntimeConfig.reset();
        var inv1 = new LoopStorageCellInventory(stack1, null);
        int acceptedDefault = 0;
        var allItems = new ArrayList<net.minecraft.world.item.Item>();
        for (var item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR && allItems.size() < 70) allItems.add(item);
        }
        var src = new MachineSource(ripper);
        for (int i = 0; i < 64; i++) {
            acceptedDefault += (int) inv1.insert(AEItemKey.of(allItems.get(i)), 1, Actionable.MODULATE, src);
        }
        check("stage4_1m_cell_default_63x_unlimited_types",
                tier.capacityBytes() == 66_060_288L && !tier.hasTypeLimit() && tier.bytesPerType() == 0
                && acceptedDefault == 64 && inv1.storedTypeCount() == 64,
                "cap=" + tier.capacityBytes() + " accepted=" + acceptedDefault);

        var cur = LoopTechRuntimeConfig.get();
        LoopTechRuntimeConfig.update(new LoopTechRuntimeConfig.Snapshot(
                new LoopTechRuntimeConfig.LoopStorageConfig(1, false),
                cur.componentRecipes(), cur.hubBounds(), cur.loopTicker(), cur.entropyGenerator(),
                cur.recrystallizer(), cur.ripper(), cur.channels(), cur.loot(), cur.hubBypass()));
        var stack2 = new ItemStack(ModItems.LOOP_STORAGE_CELL_1M.get());
        var inv2 = new LoopStorageCellInventory(stack2, null);
        int acceptedLimited = 0;
        for (int i = 0; i < 64; i++) {
            acceptedLimited += (int) inv2.insert(AEItemKey.of(allItems.get(i)), 1, Actionable.MODULATE, src);
        }
        check("stage4_1m_cell_1x_63_types_enforced",
                tier.capacityBytes() == 1_048_576L && tier.maxTypes() == 63 && tier.bytesPerType() == 8192
                && acceptedLimited == 63 && inv2.storedTypeCount() == 63,
                "cap=" + tier.capacityBytes() + " bytesPerType=" + tier.bytesPerType() + " accepted=" + acceptedLimited);
    }

    // ---- Mixin observer hooks (gated by ENABLED & phase == 6 & ripStage == 4) ----
    public static void onCpuTick(CraftingCpuLogic logic) {
        if (ENABLED && phase == 6 && ripStage == 4 && ripCpu != null && logic == ripCpu.craftingLogic && logic.hasJob()) {
            ripCpuCalls++;
        }
    }

    public static void beforeRipper(IGrid executingGrid, IEnergyService energy, ScheduledCraftingJob job, Level world) {
        if (!ENABLED || phase != 6 || ripStage != 4 || executingGrid != ripGrid) return;
        ripInExecute = true;
        ripCalls++;
        ripEnergyBefore = energy.extractAEPower(1_000_000_000, Actionable.SIMULATE, PowerMultiplier.ONE);
        long now = world.getGameTime();
        if (ripFirstTick == Long.MIN_VALUE) ripFirstTick = now;
        ripLastTick = now;
        var st = job.ae2lightoptimizer$getNativeState();
        ripOpsBefore = st == null ? 0 : st.committedOperations();
        ripExecStartNanos = System.nanoTime();
    }

    public static void afterRipper(IGrid executingGrid, IEnergyService energy, ListCraftingInventory inventory,
            ScheduledCraftingJob job, Level world, CraftingRipperExecutor.Result result) {
        if (!ENABLED || !ripInExecute || executingGrid != ripGrid) return;
        ripInExecute = false;
        ripExecNanos += System.nanoTime() - ripExecStartNanos;
        ripFee += ripEnergyBefore - energy.extractAEPower(1_000_000_000, Actionable.SIMULATE, PowerMultiplier.ONE);
        ripSawNative |= job.ae2lightoptimizer$isNativeRipperJob();
        var st = job.ae2lightoptimizer$getNativeState();
        if (st != null) ripCommitted = st.committedOperations();
        ripCompleted |= result == CraftingRipperExecutor.Result.COMPLETED;
    }

    public static void observeRemainder(CraftingInput input, List<ItemStack> remainders) {
        if (!ENABLED || !ripInExecute || level == null || finished) return;
        for (int slot = 0; slot < input.size(); slot++) {
            var knife = input.getItem(slot);
            if (!knife.is(plainKnife.getItem()) || !knife.isEnchanted()) continue;
            var rem = remainders.get(slot);
            ripRemainders++;
            add(ripCallbackTools, AEItemKey.of(knife), -1);
            if (!rem.isEmpty()) add(ripCallbackTools, AEItemKey.of(rem), 1);
            break;
        }
    }

    private static void setLootConfig(boolean enabled, int count) {
        var cur = LoopTechRuntimeConfig.get();
        LoopTechRuntimeConfig.update(new LoopTechRuntimeConfig.Snapshot(
                cur.storage(), cur.componentRecipes(), cur.hubBounds(), cur.loopTicker(), cur.entropyGenerator(),
                cur.recrystallizer(), cur.ripper(), cur.channels(),
                new LoopTechRuntimeConfig.LootConfig(enabled, count), cur.hubBypass()));
    }

    private static int countItem(List<ItemStack> drops, net.minecraft.world.item.Item item) {
        int total = 0;
        for (var s : drops) if (s.is(item)) total += s.getCount();
        return total;
    }

    private static boolean isKnife(AEKey key) {
        return key instanceof AEItemKey item && plainKnife != null && item.toStack().is(plainKnife.getItem());
    }

    private static void add(Map<AEKey, Long> m, AEKey k, long d) {
        long v = m.getOrDefault(k, 0L) + d;
        if (v == 0) m.remove(k);
        else m.put(k, v);
    }

    private static Map<AEKey, Long> stockOf(IGrid g) {
        var res = new LinkedHashMap<AEKey, Long>();
        for (var e : g.getStorageService().getInventory().getAvailableStacks()) {
            if (e.getLongValue() > 0) res.put(e.getKey(), e.getLongValue());
        }
        return res;
    }

    private static void check(String name, boolean ok, String detail) {
        CHECKS.put(name, ok);
        if (!ok) {
            REPORT.put("failedCheck", name);
            REPORT.put("failedDetail", detail);
            throw new IllegalStateException("Check failed [" + name + "]: " + detail);
        }
        REPORT.put("detail_" + name, detail);
    }

    private static void fail(Throwable failure) {
        finished = true;
        passed = false;
        REPORT.put("passed", false);
        REPORT.put("failure", failure.toString());
        REPORT.put("stack", Arrays.toString(failure.getStackTrace()));
        LoopTechRuntimeConfig.reset();
        writeReport();
        ProbeState.phase = "failed";
        ProbeState.status = "pack_acceptance_failed: " + failure;
        ProbeState.finished = true;
    }

    private static void writeReport() {
        try {
            REPORT.put("passed", passed);
            REPORT.put("finished", finished);
            Files.createDirectories(output);
            var json = new GsonBuilder().setPrettyPrinting().create().toJson(REPORT);
            Files.writeString(output.resolve("pack-acceptance-report.json"), json);
            Files.writeString(output.resolve("report.json"), json);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
