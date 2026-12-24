package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.google.gson.GsonBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;

/** Exercises an AE2 order on a physical network in a control JVM without LoopTech. */
final class NativePlannerCoexistenceProbe {
    private static final BlockPos DRIVE = new BlockPos(8, 180, 2);
    private static final BlockPos OMNI = DRIVE.south();
    private static final boolean WITH_OMNI = "NativePlannerWithOmniProbe".equals(System.getProperty("ae2hub.onlyProbes"));
    private static final BlockPos PROVIDER = DRIVE.east();
    private static final Map<String, Object> REPORT = new LinkedHashMap<>();
    private static MinecraftServer server;
    private static Path output;
    private static boolean forced;
    private static volatile boolean done;
    private static int ticks;
    private static boolean submitted;
    private static Future<ICraftingPlan> plan;

    static boolean finished() { return done; }

    static void start(MinecraftServer source, Path evidence) {
        if (!source.isSameThread()) {
            source.execute(() -> start(source, evidence));
            return;
        }
        if (server != null) return;
        server = source;
        output = evidence.resolve("native-planner-coexistence.json");
        try {
            boolean loopTechLoaded = ModList.get().isLoaded("ae2lpt");
            REPORT.put("loopTechLoaded", loopTechLoaded);
            require(!loopTechLoaded, "control must omit LoopTech");
            var level = server.overworld();
            forced = level.setChunkForced(0, 0, true);
            level.getChunk(DRIVE);
            level.setBlockAndUpdate(DRIVE.west(2), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            level.setBlockAndUpdate(DRIVE.west(), AEBlocks.CONTROLLER.block().defaultBlockState());
            level.setBlockAndUpdate(DRIVE, AEBlocks.DRIVE.block().defaultBlockState());
            level.setBlockAndUpdate(PROVIDER, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
            level.setBlockAndUpdate(PROVIDER.east(), AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
            level.setBlockAndUpdate(DRIVE.north(), AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
            var drive = (DriveBlockEntity) level.getBlockEntity(DRIVE);
            drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
            var provider = (PatternProviderBlockEntity) level.getBlockEntity(PROVIDER);
            var pattern = PatternDetailsHelper.encodeCraftingPattern(plankRecipe(), ingredients(),
                    new ItemStack(Items.OAK_PLANKS, 4), false, false);
            provider.getLogic().getPatternInv().setItemDirect(0, pattern);
            if (WITH_OMNI) {
                var key = ResourceLocation.parse("molecularmanipulator:transfinite_compute_nexus");
                require(BuiltInRegistries.BLOCK.containsKey(key), "native single-block Omni variant is required");
                require(level.setBlockAndUpdate(OMNI, BuiltInRegistries.BLOCK.get(key).defaultBlockState()),
                        "native single-block Omni placement failed");
                REPORT.put("nativeOmniBlock", key.toString());
            }
            NeoForge.EVENT_BUS.addListener(NativePlannerCoexistenceProbe::tick);
        } catch (Exception error) {
            finish(error);
        }
    }

    private static boolean nativeOmniReady(IGrid grid) throws ReflectiveOperationException {
        var owner = server.overworld().getBlockEntity(OMNI);
        if (owner == null) return false;
        var managed = (appeng.api.networking.IManagedGridNode) owner.getClass().getMethod("getMainNode").invoke(owner);
        boolean enabled = (boolean) owner.getClass().getMethod("isMaterialCalculationEnabled").invoke(owner);
        REPORT.put("nativeOmniPlannerActive", enabled && managed.getGrid() == grid);
        return enabled && managed.getGrid() == grid;
    }

    private static ItemStack[] ingredients() {
        var inputs = new ItemStack[9];
        Arrays.fill(inputs, ItemStack.EMPTY);
        inputs[0] = new ItemStack(Items.OAK_LOG);
        return inputs;
    }

    @SuppressWarnings("unchecked")
    private static RecipeHolder<CraftingRecipe> plankRecipe() {
        return (RecipeHolder<CraftingRecipe>) (Object) server.getRecipeManager()
                .byKey(ResourceLocation.parse("minecraft:oak_planks")).orElseThrow();
    }

    private static void tick(ServerTickEvent.Post event) {
        if (done || event.getServer() != server) return;
        try {
            require(++ticks <= 800, "native order timed out");
            if (ticks < 50) return;
            var level = server.overworld();
            var provider = (PatternProviderBlockEntity) level.getBlockEntity(PROVIDER);
            var grid = provider.getMainNode().getGrid();
            if (grid == null || !provider.getMainNode().isActive()) return;
            var crafting = grid.getCraftingService();
            var inventory = grid.getStorageService().getInventory();
            var source = IActionSource.ofMachine(provider);
            var log = AEItemKey.of(Items.OAK_LOG);
            var planks = AEItemKey.of(Items.OAK_PLANKS);
            if (plan == null) {
                if (crafting.getCpus().isEmpty() || !crafting.getCraftingFor(planks).iterator().hasNext()) return;
                if (WITH_OMNI && !nativeOmniReady(grid)) return;
                require(inventory.insert(log, 1, Actionable.MODULATE, source) == 1, "native drive rejected seed");
                REPORT.put("nativeNetworkReady", true);
                plan = crafting.beginCraftingCalculation(level, () -> source, planks, 4,
                        CalculationStrategy.REPORT_MISSING_ITEMS);
            } else if (!submitted && plan.isDone()) {
                var result = plan.get();
                require(!result.simulation() && result.missingItems().isEmpty(), "real native plan required");
                require(crafting.submitJob(result, null, null, false, source).successful(), "native CPU rejected order");
                submitted = true;
            } else if (submitted && inventory.getAvailableStacks().get(planks) >= 4) {
                require(inventory.getAvailableStacks().get(log) == 0
                        && inventory.getAvailableStacks().get(planks) == 4, "one log must produce exactly four planks");
                REPORT.put("exactOrderSettled", true);
                finish(null);
            }
        } catch (Exception error) {
            finish(error);
        }
    }

    private static void require(boolean condition, String problem) {
        if (!condition) throw new IllegalStateException(problem);
    }

    private static void finish(Exception error) {
        REPORT.put("passed", error == null);
        REPORT.put("ticks", ticks);
        if (error != null) {
            var chain = new java.util.ArrayList<String>();
            for (Throwable cause = error; cause != null; cause = cause.getCause()) chain.add(cause.toString());
            REPORT.put("errors", List.copyOf(chain));
            error.printStackTrace();
        }
        try {
            Files.writeString(output, new GsonBuilder().setPrettyPrinting().create().toJson(REPORT));
        } catch (Exception io) {
            throw new IllegalStateException(io);
        } finally {
            if (forced) server.overworld().setChunkForced(0, 0, false);
            done = true;
        }
    }
}
