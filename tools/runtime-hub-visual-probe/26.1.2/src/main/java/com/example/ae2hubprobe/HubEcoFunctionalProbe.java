package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class HubEcoFunctionalProbe {
    private static final BlockPos ANCHOR = new BlockPos(192, 190, 80);
    private static final AEItemKey LOG = AEItemKey.of(Items.OAK_LOG);
    private static final AEItemKey PLANK = AEItemKey.of(Items.OAK_PLANKS);
    private static final IActionSource SOURCE = IActionSource.empty();
    private static final Map<String, Object> RESULT = new LinkedHashMap<>();
    private static MinecraftServer server;
    private static Path evidence;
    private static boolean forced;
    private static volatile boolean done;
    private static boolean prototype;
    private static int phase;
    private static int age;
    private static int stockReady;
    private static int retries;
    private static ICraftingCPU cpu;
    private static Future<ICraftingPlan> planning;

    public static void start(MinecraftServer game, Path output) {
        server = game;
        evidence = output;
        try {
            prototype = ModList.get().isLoaded("neoecoprototype");
            RESULT.put("family", prototype ? "neoecoprototype" : "neoecoae");
            var level = game.overworld();
            forced = level.setChunkForced(12, 5, true);
            level.getChunk(12, 5);
            for (int x = 0; x < 7; x++) for (int y = 0; y < 7; y++) for (int z = 0; z < 7; z++) {
                int faces = (x == 0 || x == 6 ? 1 : 0) + (y == 0 || y == 6 ? 1 : 0) + (z == 0 || z == 6 ? 1 : 0);
                var block = faces >= 2 ? ModBlocks.HUB_FRAME.get() : faces == 1 ? ModBlocks.HUB_GLASS.get() : ModBlocks.HUB_PLACEHOLDER.get();
                level.setBlockAndUpdate(ANCHOR.offset(x, y, z), block.defaultBlockState());
            }
            level.setBlockAndUpdate(ANCHOR.offset(4, 1, 1), AEBlocks.CONTROLLER.block().defaultBlockState());
            level.setBlockAndUpdate(ANCHOR.offset(5, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            install(1, List.of(prototype ? "storage_controller" : "storage_system_l4",
                    prototype ? "storage_network_interface" : "storage_interface", "storage_vent",
                    prototype ? "drive" : "eco_drive", "storage_casing"));
            install(2, List.of(prototype ? "computation_system" : "computation_system_l4",
                    prototype ? "computation_network_interface" : "computation_network_switch", "computation_interface",
                    "computation_drive", prototype ? "computation_cooling_controller" : "computation_cooling_controller_l4",
                    prototype ? "computation_threading_core" : "computation_threading_core_l4",
                    prototype ? "computation_parallel_core" : "computation_parallel_core_l4", "computation_casing"));
            install(3, List.of(prototype ? "crafting_system" : "crafting_system_l4",
                    prototype ? "crafting_network_interface" : "crafting_network_switch", "crafting_interface",
                    "crafting_pattern_bus", "crafting_worker", "crafting_vent",
                    prototype ? "crafting_parallel_core" : "crafting_parallel_core_l4", "crafting_casing"));
            NeoForge.EVENT_BUS.addListener(HubEcoFunctionalProbe::tick);
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static BlockPos position(int family, int part) {
        return ANCHOR.offset(family, 1 + part / 5, 1 + part % 5);
    }

    private static void install(int family, List<String> parts) {
        for (int i = 0; i < parts.size(); i++) {
            String id = (prototype ? "neoecoprototype:simplify_" : "neoecoae:") + parts.get(i);
            var block = BuiltInRegistries.BLOCK.stream().filter(b -> BuiltInRegistries.BLOCK.getKey(b).toString().equals(id))
                    .findFirst().orElseThrow(() -> new IllegalStateException("Required registered block missing: " + id));
            server.overworld().setBlockAndUpdate(position(family, i), block.defaultBlockState());
        }
    }

    public static boolean finished() {
        return done;
    }

    @SuppressWarnings("unchecked")
    private static void tick(ServerTickEvent.Post event) {
        if (done || event.getServer() != server) return;
        try {
            if (++age > 1000) throw new AssertionError("timeout at phase " + phase);
            var level = server.overworld();
            var hub = HubStructures.find(level, ANCHOR);
            if (hub == null) return;
            var grid = HubNetwork.grid(level, hub);
            if (grid == null || grid.getPathingService().isNetworkBooting() || !grid.getEnergyService().isNetworkPowered()) return;
            var networkStorage = grid.getStorageService().getInventory();
            var craftingService = grid.getCraftingService();
            if (phase == 0) {
                if (age < 90) return;
                for (int family = 1; family <= 3; family++) {
                    var controller = level.getBlockEntity(position(family, 0));
                    var slotMember = level.getBlockEntity(position(family, 3));
                    var cluster = read(controller, "getCluster");
                    check("family" + family + "OwnsNativeCluster", cluster != null && read(slotMember, "getCluster") == cluster);
                    RESULT.put("family" + family + "NativeClass", cluster.getClass().getName());
                }
                installCell(level.getBlockEntity(position(1, 3)), prototype
                        ? "neoecoprototype:simplify_item_storage_cell_1k" : "neoecoae:eco_item_storage_cell_16m");
                installCell(level.getBlockEntity(position(2, 3)), prototype
                        ? "neoecoprototype:simplify_computation_cell_1m" : "neoecoae:eco_computation_cell_l4");
                var input = new ItemStack[9];
                Arrays.fill(input, ItemStack.EMPTY);
                input[0] = new ItemStack(Items.OAK_LOG);
                var recipe = (RecipeHolder<CraftingRecipe>)(Object) server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, net.minecraft.resources.Identifier.parse("minecraft:oak_planks"))).orElseThrow();
                var pattern = PatternDetailsHelper.encodeCraftingPattern(recipe, input, new ItemStack(Items.OAK_PLANKS, 4), false, false);
                var inventory = (InternalInventory) read(level.getBlockEntity(position(3, 3)), "getPatternSlotInventory");
                check("nativeBusAcceptedPattern", inventory.insertItem(0, pattern, false).isEmpty());
                phase++;
            } else if (phase == 1) {
                cpu = craftingService.getCpus().stream().filter(c -> c.getClass().getSimpleName().equals("ECOCraftingCPU")).findFirst().orElse(null);
                if (cpu == null || cpu.getAvailableStorage() <= 0 || craftingService.getCraftingFor(PLANK).isEmpty()) return;
                RESULT.put("nativeCPUBytes", cpu.getAvailableStorage());
                long inserted = networkStorage.insert(LOG, 11, Actionable.MODULATE, SOURCE);
                long pulled = networkStorage.extract(LOG, 7, Actionable.MODULATE, SOURCE);
                RESULT.put("nativeStorageRoundTrip", Map.of("inserted", inserted, "extracted", pulled));
                check("storageBalances", inserted == 11 && pulled == 7);
                stockReady = age;
                phase++;
            } else if (phase == 2) {
                if (age - stockReady < 20 || networkStorage.getAvailableStacks().get(LOG) != 4) return;
                var providerNode = (appeng.me.helpers.IGridConnectedBlockEntity) level.getBlockEntity(position(3, 1));
                var action = IActionSource.ofMachine(providerNode);
                RESULT.put("planningStock", Map.of("live", networkStorage.getAvailableStacks().get(LOG),
                        "cached", grid.getStorageService().getCachedInventory().get(LOG),
                        "extractable", networkStorage.extract(LOG, 4, Actionable.SIMULATE, action)));
                RESULT.put("candidatePatterns", craftingService.getCraftingFor(PLANK).stream()
                        .map(pattern -> Map.of("class", pattern.getClass().getName(), "definition", pattern.getDefinition().toString(),
                                "inputs", Arrays.stream(pattern.getInputs()).map(in -> Arrays.toString(in.getPossibleInputs())).toList()))
                        .toList());
                planning = craftingService.beginCraftingCalculation(level, () -> action, PLANK, 4, CalculationStrategy.REPORT_MISSING_ITEMS);
                phase++;
            } else if (phase == 3 && planning.isDone()) {
                var order = planning.get();
                RESULT.put("latestPlan", Map.of("simulation", order.simulation(), "missing", order.missingItems().keySet().stream()
                        .map(key -> key + "=" + order.missingItems().get(key)).toList()));
                if ((order.simulation() || !order.missingItems().isEmpty()) && retries++ == 0) {
                    RESULT.put("firstTransientPlan", RESULT.get("latestPlan"));
                    stockReady = age;
                    phase = 2;
                    return;
                }
                check("nativePlanHasNoMissing", !order.simulation() && order.missingItems().isEmpty());
                var result = craftingService.submitJob(order, null, cpu, false, SOURCE);
                check("nativeEcoCpuAcceptedJob", result.successful());
                phase++;
            } else if (phase == 4 && networkStorage.getAvailableStacks().get(PLANK) >= 4) {
                long logs = networkStorage.getAvailableStacks().get(LOG);
                long planks = networkStorage.getAvailableStacks().get(PLANK);
                RESULT.put("finalInventory", Map.of("logs", logs, "planks", planks));
                check("realStorageSettledExactly", logs == 3 && planks == 4);
                finish(null);
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static Object read(Object target, String method) throws ReflectiveOperationException {
        return target.getClass().getMethod(method).invoke(target);
    }

    private static void installCell(Object host, String id) throws ReflectiveOperationException {
        var item = BuiltInRegistries.ITEM.stream().filter(i -> BuiltInRegistries.ITEM.getKey(i).toString().equals(id))
                .findFirst().orElseThrow(() -> new IllegalStateException("Required registered item missing: " + id));
        host.getClass().getMethod("setCellStack", ItemStack.class).invoke(host, item.getDefaultInstance());
        check(id, !((ItemStack) read(host, "getCellStack")).isEmpty());
    }

    private static void check(String name, boolean condition) {
        RESULT.put(name, condition);
        if (!condition) throw new AssertionError(name);
    }

    private static void finish(Throwable error) {
        try {
            RESULT.put("passed", error == null);
            RESULT.put("ticks", age);
            RESULT.put("phase", phase);
            if (error != null) RESULT.put("error", error.toString());
            Files.writeString(evidence.resolve("hub-eco-functional.json"), new GsonBuilder().setPrettyPrinting().create().toJson(RESULT));
        } catch (Exception failure) {
            failure.printStackTrace();
        } finally {
            if (forced) server.overworld().setChunkForced(12, 5, false);
            done = true;
        }
    }
}
