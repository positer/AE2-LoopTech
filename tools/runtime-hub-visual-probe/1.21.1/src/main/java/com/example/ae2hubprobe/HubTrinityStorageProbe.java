package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEBlocks;
import appeng.me.helpers.IGridConnectedBlockEntity;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.concurrent.Future;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class HubTrinityStorageProbe {
    private static final BlockPos A = new BlockPos(208, 193, 80);
    private static final BlockPos CORE = A.offset(1, 4, 1);
    private static final BlockPos DEPOT = A.offset(2, 2, 2);
    private static final BlockPos STORAGE = A.offset(3, 2, 2);
    private static final BlockPos PROVIDER = A.offset(4, 1, 4);
    private static final AEItemKey LOG = AEItemKey.of(Items.OAK_LOG);
    private static final AEItemKey PLANK = AEItemKey.of(Items.OAK_PLANKS);
    private static final AEItemKey ITEM = AEItemKey.of(Items.IRON_INGOT);
    private static final IActionSource SOURCE = IActionSource.empty();
    private static final Map<String, Object> RESULT = new LinkedHashMap<>();
    private static MinecraftServer server;
    private static Path evidence;
    private static boolean forced;
    private static volatile boolean done;
    private static int age;
    private static int phase;
    private static Future<ICraftingPlan> plan;

    public static void start(MinecraftServer game, Path output) {
        server = game;
        evidence = output;
        try {
            var level = game.overworld();
            forced = level.setChunkForced(13, 5, true);
            level.getChunk(13, 5);
            for (int x = 0; x < 7; x++) for (int y = 0; y < 7; y++) for (int z = 0; z < 7; z++) {
                int faces = (x == 0 || x == 6 ? 1 : 0) + (y == 0 || y == 6 ? 1 : 0) + (z == 0 || z == 6 ? 1 : 0);
                var block = faces >= 2 ? ModBlocks.HUB_FRAME.get() : faces == 1 ? ModBlocks.HUB_GLASS.get() : ModBlocks.HUB_PLACEHOLDER.get();
                level.setBlockAndUpdate(A.offset(x, y, z), block.defaultBlockState());
            }
            level.setBlockAndUpdate(A.offset(1, 1, 2), AEBlocks.CONTROLLER.block().defaultBlockState());
            level.setBlockAndUpdate(A.offset(1, 1, 3), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            level.setBlockAndUpdate(PROVIDER, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
            level.setBlockAndUpdate(PROVIDER.east(), AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
            place(CORE, "trinity_data_core");
            place(DEPOT, "trinity_information_exchange_depot");
            place(STORAGE, "me_digital_storage_core_256m");
            place(A.offset(3, 3, 2), "me_digital_merged_storage_core_256m");
            place(A.offset(4, 2, 2), "overlimit_me_digital_pattern_processing_core");
            NeoForge.EVENT_BUS.addListener(HubTrinityStorageProbe::tick);
        } catch (Throwable error) {
            finish(error);
        }
    }

    public static boolean finished() {
        return done;
    }

    private static void place(BlockPos pos, String id) {
        var block = BuiltInRegistries.BLOCK.stream().filter(b -> BuiltInRegistries.BLOCK.getKey(b).toString().equals("data_energistics:" + id))
                .findFirst().orElseThrow(() -> new IllegalStateException("Registered Trinity component absent: " + id));
        server.overworld().setBlockAndUpdate(pos, block.defaultBlockState());
    }

    private static Object call(Object receiver, String method) throws ReflectiveOperationException {
        return receiver.getClass().getMethod(method).invoke(receiver);
    }

    @SuppressWarnings("unchecked")
    private static void tick(ServerTickEvent.Post event) {
        if (done || event.getServer() != server) return;
        try {
            if (++age > 750) throw new AssertionError("timeout at phase " + phase);
            var level = server.overworld();
            var hub = HubStructures.find(level, A);
            var core = level.getBlockEntity(CORE);
            var depot = (IGridConnectedBlockEntity) level.getBlockEntity(DEPOT);
            if (phase == 1) {
                if (hub != null || Boolean.TRUE.equals(call(core, "isStructureFormed"))) return;
                check("depotReleasesHub", HubNetwork.memberPool(depot.getMainNode().getNode()) == null);
                level.setBlockAndUpdate(A, ModBlocks.HUB_FRAME.get().defaultBlockState());
                phase++;
                return;
            }
            if (hub == null || !depot.getMainNode().isActive()) return;
            var grid = HubNetwork.grid(level, hub);
            if (grid == null || grid != depot.getMainNode().getGrid() || grid.getPathingService().isNetworkBooting()
                    || !Boolean.TRUE.equals(call(core, "isStorageAvailable"))) return;
            var storage = grid.getStorageService().getInventory();
            if (phase == 0) {
                if (age < 120) return;
                long bytes = ((Number) call(core, "getCpuStorageBytes")).longValue();
                RESULT.put("nativeMainFormed", call(core, "isStructureFormed"));
                RESULT.put("nativeCraftingFormed", call(core, "isCraftingStructureFormed"));
                RESULT.put("lastNativeFailure", call(core, "getLastFailureReason"));
                RESULT.put("nativeCpuStructureFormed", call(core, "isCpuStructureFormed"));
                RESULT.put("nativeCpuFailure", call(core, "getCpuLastFailureReason"));
                RESULT.put("nativeCpuStorageBytes", bytes);
                RESULT.put("registeredCpus", grid.getCraftingService().getCpus().stream()
                        .map(cpu -> Map.of("type", cpu.getClass().getName(), "storage", cpu.getAvailableStorage())).toList());
                check("nativeStorageAndCraftingFormed", Boolean.TRUE.equals(call(core, "isStructureFormed"))
                        && Boolean.TRUE.equals(call(core, "isCraftingStructureFormed")));
                check("nativeCpuRegistersRealCapacity", bytes == 268_435_456L
                        && grid.getCraftingService().getCpus().stream().anyMatch(cpu -> cpu.getClass().getSimpleName().equals("TrinityDataCoreVirtualCpu")
                        && cpu.getAvailableStorage() > 0));
                check("depotTargetsRealCore", call(depot, "compartmentHost") == core);
                long inserted = storage.insert(ITEM, 20, Actionable.MODULATE, SOURCE);
                long extracted = storage.extract(ITEM, 7, Actionable.MODULATE, SOURCE);
                RESULT.put("nativeStorageOperations", Map.of("inserted", inserted, "extracted", extracted));
                check("trinityStorageIsOnlyMountedStorage", inserted == 20 && extracted == 7);
                level.removeBlock(A, false);
                phase++;
            } else if (phase == 2) {
                long amount = storage.extract(ITEM, 100, Actionable.SIMULATE, SOURCE);
                if (amount == 0) return;
                long removed = storage.extract(ITEM, 13, Actionable.MODULATE, SOURCE);
                RESULT.put("reformedStorage", Map.of("recovered", amount, "removed", removed,
                        "remaining", storage.extract(ITEM, 100, Actionable.SIMULATE, SOURCE)));
                check("exactRemainingPayloadRestored", amount == 13 && removed == 13
                        && storage.extract(ITEM, 100, Actionable.SIMULATE, SOURCE) == 0);
                var provider = (PatternProviderBlockEntity) level.getBlockEntity(PROVIDER);
                var recipe = (RecipeHolder<CraftingRecipe>)(Object) server.getRecipeManager()
                        .byKey(net.minecraft.resources.ResourceLocation.parse("minecraft:oak_planks")).orElseThrow();
                var input = new ItemStack[9];
                Arrays.fill(input, ItemStack.EMPTY);
                input[0] = new ItemStack(Items.OAK_LOG);
                var card = PatternDetailsHelper.encodeCraftingPattern(recipe, input, new ItemStack(Items.OAK_PLANKS, 4), false, false);
                check("vanillaProviderAcceptedNativePattern", provider.getLogic().getPatternInv().insertItem(0, card, false).isEmpty());
                check("stockedOneLogInTrinityStorage", storage.insert(LOG, 1, Actionable.MODULATE, SOURCE) == 1);
                phase++;
            } else {
                var service = grid.getCraftingService();
                var provider = (PatternProviderBlockEntity) level.getBlockEntity(PROVIDER);
                var action = IActionSource.ofMachine(provider);
                if (phase == 3) {
                    if (service.getCraftingFor(PLANK).isEmpty() || grid.getStorageService().getCachedInventory().get(LOG) < 1) return;
                    plan = service.beginCraftingCalculation(level, () -> action, PLANK, 4, CalculationStrategy.REPORT_MISSING_ITEMS);
                    phase++;
                } else if (phase == 4 && plan.isDone()) {
                    var order = plan.get();
                    check("nativePlanWithoutMissingItems", !order.simulation() && order.missingItems().isEmpty());
                    var cpu = service.getCpus().stream().filter(c -> c.getClass().getSimpleName().equals("TrinityDataCoreVirtualCpu"))
                            .findFirst().orElseThrow();
                    check("nativeTrinityCpuAcceptedOrder", service.submitJob(order, null, cpu, false, action).successful());
                    phase++;
                } else if (phase == 5 && storage.getAvailableStacks().get(PLANK) >= 4) {
                    check("nativeOrderSettledExactly", storage.getAvailableStacks().get(LOG) == 0 && storage.getAvailableStacks().get(PLANK) == 4);
                    finish(null);
                }
            }
        } catch (Throwable error) {
            finish(error);
        }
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
            Files.writeString(evidence.resolve("hub-trinity-storage.json"), new GsonBuilder().setPrettyPrinting().create().toJson(RESULT));
        } catch (Exception failure) {
            failure.printStackTrace();
        } finally {
            if (forced) server.overworld().setChunkForced(13, 5, false);
            done = true;
        }
    }
}
