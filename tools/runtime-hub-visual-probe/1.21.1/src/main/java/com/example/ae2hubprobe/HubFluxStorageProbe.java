package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.example.ae2lightoptimizer.item.ModItems;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class HubFluxStorageProbe {
    private static final BlockPos ANCHOR = new BlockPos(176, 190, 80);
    private static final BlockPos DRIVE = ANCHOR.offset(2, 1, 2);
    private static final AEItemKey IRON = AEItemKey.of(Items.IRON_INGOT);
    private static final IActionSource SOURCE = IActionSource.empty();
    private static final Map<String, Object> RESULT = new LinkedHashMap<>();
    private static MinecraftServer server;
    private static Path evidence;
    private static DriveBlockEntity drive;
    private static AEKey energy;
    private static boolean forced;
    private static volatile boolean done;
    private static int phase;
    private static int age;

    public static void start(MinecraftServer game, Path output) {
        server = game;
        evidence = output;
        try {
            var energyType = Class.forName("com.glodblock.github.appflux.common.me.key.type.EnergyType");
            energy = (AEKey) Class.forName("com.glodblock.github.appflux.common.me.key.FluxKey")
                    .getMethod("of", energyType).invoke(null, energyType.getField("FE").get(null));
            var level = game.overworld();
            forced = level.setChunkForced(11, 5, true);
            level.getChunk(11, 5);
            for (int x = 0; x < 5; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) {
                int faces = (x == 0 || x == 4 ? 1 : 0) + (y == 0 || y == 4 ? 1 : 0) + (z == 0 || z == 4 ? 1 : 0);
                var block = faces >= 2 ? ModBlocks.HUB_FRAME.get() : faces == 1 ? ModBlocks.HUB_GLASS.get() : ModBlocks.HUB_PLACEHOLDER.get();
                level.setBlockAndUpdate(ANCHOR.offset(x, y, z), block.defaultBlockState());
            }
            level.setBlockAndUpdate(ANCHOR.offset(1, 1, 1), AEBlocks.CONTROLLER.block().defaultBlockState());
            level.setBlockAndUpdate(ANCHOR.offset(3, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            level.setBlockAndUpdate(DRIVE, AEBlocks.DRIVE.block().defaultBlockState());
            drive = (DriveBlockEntity) level.getBlockEntity(DRIVE);
            drive.getInternalInventory().setItemDirect(0, ModItems.LOOP_STORAGE_CELL_1K.get().getDefaultInstance());
            RESULT.put("nativeEnergyKey", energy.getId().toString());
            NeoForge.EVENT_BUS.addListener(HubFluxStorageProbe::tick);
        } catch (Throwable error) {
            finish(error);
        }
    }

    public static boolean finished() {
        return done;
    }

    private static void tick(ServerTickEvent.Post event) {
        if (done || event.getServer() != server) return;
        try {
            if (++age > 700) throw new AssertionError("timeout at phase " + phase);
            var level = server.overworld();
            var hub = HubStructures.find(level, ANCHOR);
            if (phase == 1) {
                if (hub != null) return;
                check(phase, "driveStillPhysical", drive == level.getBlockEntity(DRIVE));
                check(phase, "driveReleasedFromHub", HubNetwork.memberPool(drive.getMainNode().getNode()) == null);
                level.setBlockAndUpdate(ANCHOR, ModBlocks.HUB_FRAME.get().defaultBlockState());
                phase++;
                return;
            }
            if (hub == null || !drive.getMainNode().isActive()) return;
            var grid = HubNetwork.grid(level, hub);
            if (grid == null || drive.getMainNode().getGrid() != grid || grid.getPathingService().isNetworkBooting()) return;
            var storage = grid.getStorageService().getInventory();
            if (phase == 0) {
                long insertedEnergy = storage.insert(energy, 5000, Actionable.MODULATE, SOURCE);
                long insertedIron = storage.insert(IRON, 23, Actionable.MODULATE, SOURCE);
                long extractedEnergy = storage.extract(energy, 1700, Actionable.MODULATE, SOURCE);
                RESULT.put("beforeBreak", Map.of("insertedFE", insertedEnergy, "insertedIron", insertedIron, "extractedFE", extractedEnergy));
                check(phase, "mixedNativeStorageWrite", insertedEnergy == 5000 && insertedIron == 23 && extractedEnergy == 1700);
                level.removeBlock(ANCHOR, false);
                phase++;
            } else {
                long energyBefore = storage.extract(energy, Long.MAX_VALUE, Actionable.SIMULATE, SOURCE);
                long ironBefore = storage.extract(IRON, Long.MAX_VALUE, Actionable.SIMULATE, SOURCE);
                if (energyBefore == 0 && ironBefore == 0) return;
                long energyOut = storage.extract(energy, 3300, Actionable.MODULATE, SOURCE);
                long ironOut = storage.extract(IRON, 23, Actionable.MODULATE, SOURCE);
                long energyAfter = storage.extract(energy, Long.MAX_VALUE, Actionable.SIMULATE, SOURCE);
                long ironAfter = storage.extract(IRON, Long.MAX_VALUE, Actionable.SIMULATE, SOURCE);
                RESULT.put("afterReform", Map.of("feBefore", energyBefore, "ironBefore", ironBefore, "feOut", energyOut,
                        "ironOut", ironOut, "feAfter", energyAfter, "ironAfter", ironAfter));
                check(phase, "reformedExactBalances", energyBefore == 3300 && ironBefore == 23 && energyOut == 3300
                        && ironOut == 23 && energyAfter == 0 && ironAfter == 0);
                finish(null);
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static void check(int phase, String name, boolean condition) {
        RESULT.put(name, condition);
        if (!condition) throw new AssertionError(name + " at phase " + phase);
    }

    private static void finish(Throwable error) {
        try {
            RESULT.put("passed", error == null);
            RESULT.put("ticks", age);
            if (error != null) RESULT.put("error", error.toString());
            Files.writeString(evidence.resolve("hub-flux-storage.json"), new GsonBuilder().setPrettyPrinting().create().toJson(RESULT));
        } catch (Exception failure) {
            failure.printStackTrace();
        } finally {
            if (forced) server.overworld().setChunkForced(11, 5, false);
            done = true;
        }
    }
}
