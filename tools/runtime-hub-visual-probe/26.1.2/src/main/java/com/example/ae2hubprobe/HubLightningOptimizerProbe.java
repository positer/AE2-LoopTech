package com.example.ae2hubprobe;

import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.pathing.ChannelMode;
import appeng.api.networking.pathing.ControllerState;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.ControllerBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.me.service.PathingService;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.example.ae2lightoptimizer.integration.OptimizerChannelCapacity;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Runs the real Lightning controller with more external channel demand than the doubled hub supply. */
public final class HubLightningOptimizerProbe {
    private static final BlockPos ANCHOR = new BlockPos(80, 190, 80);
    private static final BlockPos CONTROLLER = ANCHOR.offset(1, 1, 1);
    private static final BlockPos FIRST_OPTIMIZER = ANCHOR.offset(4, 4, 4);
    private static final BlockPos SECOND_OPTIMIZER = ANCHOR.offset(8, 8, 8);
    private static HubLightningOptimizerProbe instance;
    private static volatile boolean done;
    private final MinecraftServer server;
    private final ServerLevel level;
    private final Path evidence;
    private final List<BlockPos> cables = new ArrayList<>();
    private final List<List<IManagedGridNode>> loads = new ArrayList<>();
    private final Map<String, Object> result = new LinkedHashMap<>();
    private boolean ticket;
    private int baseline;
    private int tick;
    private int phase;
    private int phaseStart;

    private HubLightningOptimizerProbe(MinecraftServer server, Path evidence) {
        this.server = server;
        level = server.overworld();
        this.evidence = evidence;
    }

    public static boolean finished() {
        return done;
    }

    public static void start(MinecraftServer server, Path evidence) {
        if (instance != null) return;
        instance = new HubLightningOptimizerProbe(server, evidence);
        try {
            instance.build();
            NeoForge.EVENT_BUS.addListener(instance::tick);
        } catch (Throwable error) {
            instance.finish(error);
        }
    }

    private void build() throws ReflectiveOperationException {
        var controller = BuiltInRegistries.BLOCK.stream()
                .filter(block -> BuiltInRegistries.BLOCK.getKey(block).toString().equals("ae2lt:overloaded_controller"))
                .findFirst().orElseThrow(() -> new IllegalStateException("Lightning Tech overloaded controller is absent"));
        baseline = ((Number) Class.forName("com.moakiee.ae2lt.config.AE2LTCommonConfig")
                .getMethod("overloadedControllerChannelsPerController").invoke(null)).intValue();
        result.put("nativeConfiguredSupply", baseline);
        require(baseline >= 2 && baseline < 512, "configured supply outside fixture range");
        ticket = level.setChunkForced(5, 5, true);
        level.getChunk(5, 5);
        for (int x = 0; x < 13; x++) for (int y = 0; y < 13; y++) for (int z = 0; z < 13; z++) {
            int planes = (x == 0 || x == 12 ? 1 : 0) + (y == 0 || y == 12 ? 1 : 0) + (z == 0 || z == 12 ? 1 : 0);
            var block = planes >= 2 ? ModBlocks.HUB_FRAME.get() : planes == 1 ? ModBlocks.HUB_GLASS.get() : ModBlocks.HUB_PLACEHOLDER.get();
            level.setBlockAndUpdate(ANCHOR.offset(x, y, z), block.defaultBlockState());
        }
        level.setBlockAndUpdate(CONTROLLER, controller.defaultBlockState());
        level.setBlockAndUpdate(ANCHOR.offset(2, 1, 1), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        var player = server.getPlayerList().getPlayers().getFirst();
        for (int y = 1; y <= 11; y += 2) for (int z = 1; z <= 11; z += 4) {
            var pos = ANCHOR.offset(13, y, z);
            PartHelper.setPart(level, pos, null, player, AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT));
            cables.add(pos);
            loads.add(new ArrayList<>());
        }
    }

    private void connectLoads() {
        var path = (PathingService) cable(0).getGrid().getPathingService();
        path.setForcedChannelMode(ChannelMode.DEFAULT);
        for (int i = 0; i < cables.size(); i++) for (int n = 0; n < 68; n++) {
            var load = GridHelper.createManagedNode(new Object(), (owner, node) -> {})
                    .setFlags(GridFlags.REQUIRE_CHANNEL).setInWorldNode(false).setIdlePowerUsage(0);
            load.create(level, cables.get(i));
            loads.get(i).add(load);
            GridHelper.createConnection(cable(i), load.getNode());
        }
    }

    private IGridNode cable(int index) {
        return PartHelper.getPart(level, cables.get(index), null).getGridNode();
    }

    private void setOptimizer(BlockPos pos, boolean install) {
        var block = install ? ModBlocks.SUPERCOMPUTING_CRAFTING_OPTIMIZER_INTERFACE.get() : ModBlocks.HUB_PLACEHOLDER.get();
        level.setBlockAndUpdate(pos, block.defaultBlockState());
    }

    private void sample(String name, int count) {
        var hub = HubStructures.find(level, ANCHOR);
        var grid = cable(0).getGrid();
        var path = grid.getPathingService();
        var controller = (ControllerBlockEntity) level.getBlockEntity(CONTROLLER);
        var controllerNode = controller.getMainNode().getNode();
        var source = HubNetwork.source(grid);
        int max = (count == 0 ? 1 : 2) * baseline;
        int cableMax = count == 0 ? 32 : 64;
        int powered = 0;
        int correctlyRouted = 0;
        for (int i = 0; i < cables.size(); i++) {
            int active = (int) loads.get(i).stream().filter(IManagedGridNode::isActive).count();
            powered += active;
            var cable = cable(i);
            if (cable.getGrid() == grid && cable.getMaxChannels() == cableMax
                    && cable.getUsedChannels() == active && active <= cableMax) correctlyRouted++;
        }
        int attached = 0;
        for (var pos : List.of(FIRST_OPTIMIZER, SECOND_OPTIMIZER)) {
            if (level.getBlockEntity(pos) instanceof com.example.ae2lightoptimizer.block.SupercomputingCraftingOptimizerInterfaceBlockEntity optimizer) {
                var node = optimizer.getGridNode(net.minecraft.core.Direction.EAST);
                if (node != null && node.getGrid() == grid && node.isActive() && !node.hasFlag(GridFlags.REQUIRE_CHANNEL)) attached++;
            }
        }
        int supply = source == null ? -1 : source.capacity(grid);
        boolean formed = hub != null && hub.sizeX() == 13 && hub.sizeY() == 13 && hub.sizeZ() == 13 && HubNetwork.grid(level, hub) == grid;
        result.put(name, Map.of("formed", formed, "capacity", supply, "externalLoadsActive", powered,
                "networkUsed", path.getUsedChannels(), "denseCableMax", cable(0).getMaxChannels(),
                "correctlyRoutedBranches", correctlyRouted, "activeInternalOptimizers", attached,
                "controller", path.getControllerState().toString()));
        require(formed && controllerNode.getGrid() == grid && controllerNode.isActive()
                && path.getControllerState() == ControllerState.CONTROLLER_ONLINE && grid.getEnergyService().isNetworkPowered()
                && supply == max && source.demand().getMaxChannels() == max
                && powered == max - 1 && path.getUsedChannels() == max
                && attached == count && correctlyRouted == cables.size()
                && OptimizerChannelCapacity.enabled(grid) == (count > 0), name);
    }

    private void tick(ServerTickEvent.Post event) {
        if (done || event.getServer() != server) return;
        try {
            tick++;
            if (phase == 0) {
                if (HubStructures.find(level, ANCHOR) == null) {
                    require(tick < 400, "13-cube did not form");
                    return;
                }
                connectLoads();
            } else {
                if (tick - phaseStart < 110) return;
                switch (phase) {
                    case 1 -> { sample("baseline", 0); setOptimizer(FIRST_OPTIMIZER, true); }
                    case 2 -> { sample("one_optimizer", 1); setOptimizer(SECOND_OPTIMIZER, true); }
                    case 3 -> { sample("two_optimizers", 2); setOptimizer(FIRST_OPTIMIZER, false); }
                    case 4 -> { sample("one_remaining", 1); level.removeBlock(ANCHOR, false); }
                    case 5 -> {
                        int active = loads.stream().mapToInt(group -> (int) group.stream().filter(IManagedGridNode::isActive).count()).sum();
                        boolean hubAbsent = HubStructures.find(level, ANCHOR) == null;
                        result.put("broken_shell", Map.of("hubAbsent", hubAbsent, "externalLoadsActive", active));
                        require(hubAbsent && active == 0, "broken shell still supplied external channels");
                        level.setBlockAndUpdate(ANCHOR, ModBlocks.HUB_FRAME.get().defaultBlockState());
                    }
                    case 6 -> { sample("reformed_with_optimizer", 1); setOptimizer(SECOND_OPTIMIZER, false); }
                    case 7 -> { sample("removed_last_optimizer", 0); finish(null); }
                    default -> throw new IllegalStateException("Unexpected phase " + phase);
                }
            }
            phase++;
            phaseStart = tick;
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private void finish(Throwable error) {
        try {
            result.put("passed", error == null);
            result.put("ticks", tick);
            if (error != null) result.put("error", error.toString());
            Files.writeString(evidence.resolve("lightning-optimizer-hub.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(result));
        } catch (Exception failure) {
            failure.printStackTrace();
        } finally {
            for (var branch : loads) for (var load : branch) load.destroy();
            if (ticket) level.setChunkForced(5, 5, false);
            done = true;
        }
    }
}
