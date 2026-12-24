package com.example.ae2hubprobe;

import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.block.networking.ControllerBlock;
import appeng.blockentity.networking.ControllerBlockEntity;
import appeng.me.helpers.IGridConnectedBlockEntity;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.networktool.MachineGroup;
import appeng.menu.me.networktool.NetworkStatus;
import com.example.ae2lightoptimizer.hub.HubBlock;
import com.example.ae2lightoptimizer.hub.HubBlockEntity;
import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.example.ae2lightoptimizer.hub.ui.HubMenu;
import com.example.ae2lightoptimizer.omni.OmniConnectorBlockEntity;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Isolated copy audit probe for the user's 1.21.1 PCL save:
 * 1) Samples Hub0/Hub1/Hub2 in initial conflicted state (verifying non-channel nodes don't report missing channel).
 * 2) Unlinks Hub1's duplicate OmniLink A via OmniConnectorBlockEntity(15,75,-20).selectLink(""), waits 60 ticks,
 *    and verifies Hub2 online controller mesh, channel allocation, member pool binding, and Hub1 UNPOWERED state.
 */
public final class HubSaveChannelAuditProbe {
    private static final BlockPos HUB0 = new BlockPos(7, 72, 0);
    private static final BlockPos HUB1 = new BlockPos(12, 74, -22);
    private static final BlockPos HUB2 = new BlockPos(18, 73, -8);
    private static final BlockPos HUB1_BRIDGE = new BlockPos(15, 75, -20);
    private static final Set<String> NON_CHANNEL_IDS = Set.of(
            "ae2:controller",
            "ae2lt:overloaded_controller",
            "ae2lt:wireless_overloaded_controller",
            "ae2lt:advanced_wireless_overloaded_controller",
            "ae2:creative_energy_cell",
            "ae2lpt:loop_wireless_bridge_core"
    );

    private static HubSaveChannelAuditProbe INSTANCE;
    private final MinecraftServer server;
    private final Path out;
    private final Map<String, Object> results = new LinkedHashMap<>();
    private volatile boolean done;
    private int age;
    private int phase;
    private int phaseAt;

    public static boolean finished() {
        return INSTANCE != null && INSTANCE.done;
    }

    private HubSaveChannelAuditProbe(MinecraftServer server, Path evidenceDir) {
        this.server = server;
        Path reportsDir = evidenceDir.resolve("reports");
        this.out = reportsDir.resolve("hub-save-channel-audit.json");
    }

    public static void start(MinecraftServer server, Path evidenceDir) {
        if (!server.isSameThread()) {
            server.execute(() -> start(server, evidenceDir));
            return;
        }
        if (INSTANCE != null) return;
        INSTANCE = new HubSaveChannelAuditProbe(server, evidenceDir);
        NeoForge.EVENT_BUS.addListener(INSTANCE::tick);
    }

    private void tick(ServerTickEvent.Post event) {
        if (event.getServer() != server || done) return;
        age++;
        var level = server.overworld();
        try {
            if (phase == 0 && age >= 60) {
                Map<String, Object> before = sampleAll(level);
                results.put("stage1_before_unlink", before);
                assertStage1(before);

                var be = level.getBlockEntity(HUB1_BRIDGE);
                if (!(be instanceof OmniConnectorBlockEntity connector)) {
                    throw new IllegalStateException("Expected OmniConnectorBlockEntity at " + HUB1_BRIDGE + ", found " + be);
                }
                connector.selectLink("");
                phase = 1;
                phaseAt = age;
            } else if (phase == 1 && age - phaseAt >= 60) {
                Map<String, Object> after = sampleAll(level);
                results.put("stage2_after_unlink", after);
                assertStage2(after);

                // Stage 3: temporarily replace hub0's creative energy cell with placeholder in memory to verify UNPOWERED state while remaining formed
                BlockPos cellPos = new BlockPos(8, 73, 1);
                level.setBlockAndUpdate(cellPos, com.example.ae2lightoptimizer.block.ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                phase = 2;
                phaseAt = age;
            } else if (phase == 2 && age - phaseAt >= 60) {
                Map<String, Object> unpowered = sampleHub(level, "hub0", HUB0);
                results.put("stage3_hub0_unpowered", unpowered);
                assertStage3(unpowered);
                results.put("passed", true);
                writeAndFinish(null);
            }
        } catch (Throwable t) {
            results.put("passed", false);
            writeAndFinish(t);
        }
    }

    private Map<String, Object> sampleAll(ServerLevel level) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("hub0", sampleHub(level, "hub0", HUB0));
        map.put("hub1", sampleHub(level, "hub1", HUB1));
        map.put("hub2", sampleHub(level, "hub2", HUB2));
        return map;
    }

    private Map<String, Object> sampleHub(ServerLevel level, String label, BlockPos anchor) {
        Map<String, Object> rec = new LinkedHashMap<>();
        HubStructure hub = HubStructures.find(level, anchor);
        rec.put("anchor", anchor.toShortString());
        rec.put("formed", hub != null);
        var shellState = level.getBlockState(anchor);
        boolean shellControllerOnline = shellState.hasProperty(HubBlock.CONTROLLER_ONLINE)
                && shellState.getValue(HubBlock.CONTROLLER_ONLINE);
        rec.put("shellControllerOnline", shellControllerOnline);
        if (hub == null) return rec;

        rec.put("hubNetworkControllerOnline", HubNetwork.isControllerOnline(level, hub));
        var ch = HubNetwork.channelStatus(level, hub);
        Map<String, Object> chMap = new LinkedHashMap<>();
        chMap.put("controller", ch.controller());
        chMap.put("used", ch.used());
        chMap.put("total", ch.total());
        chMap.put("health", ch.health().name());
        rec.put("channelStatus", chMap);

        IGrid grid = HubNetwork.grid(level, hub);
        if (grid != null) {
            var path = grid.getPathingService();
            rec.put("controllerState", path.getControllerState().name());
            rec.put("powered", grid.getEnergyService().isNetworkPowered());
            rec.put("booting", path.isNetworkBooting());
            rec.put("gridUsedChannels", path.getUsedChannels());

            NetworkStatus ns = NetworkStatus.fromGrid(grid);
            List<Map<String, Object>> missingGroups = new ArrayList<>();
            List<Map<String, Object>> nonChannelMissing = new ArrayList<>();
            for (MachineGroup mg : ns.getGroupedMachines()) {
                if (mg.isMissingChannel()) {
                    String iconId = mg.getDisplay().getId().toString();
                    Map<String, Object> entry = Map.of("id", iconId, "count", mg.getCount());
                    missingGroups.add(entry);
                    if (NON_CHANNEL_IDS.contains(iconId)) {
                        nonChannelMissing.add(entry);
                    }
                }
            }
            rec.put("missingChannelGroups", missingGroups);
            rec.put("nonChannelMissing", nonChannelMissing);
        }

        // Open HubMenu to verify UI sync fields
        var player = server.getPlayerList().getPlayers().getFirst();
        if (level.getBlockEntity(anchor) instanceof HubBlockEntity shell) {
            MenuOpener.open(HubMenu.TYPE.get(), player, MenuLocators.forBlockEntity(shell));
            if (player.containerMenu instanceof HubMenu hm) {
                hm.broadcastChanges();
                Map<String, Object> menuMap = new LinkedHashMap<>();
                menuMap.put("usedChannels", hm.usedChannels);
                menuMap.put("totalChannels", hm.totalChannels);
                menuMap.put("channelState", hm.channelState);
                menuMap.put("memberCount", hm.memberCount);
                rec.put("hubMenu", menuMap);
            }
            player.closeContainer();
        }

        // Member inspection
        int totalMembers = hub.members().size();
        int nodeCount = 0;
        int joinedCount = 0;
        int sameGridCount = 0;
        int activeNodeCount = 0;
        List<Map<String, Object>> unjoined = new ArrayList<>();
        List<Map<String, Object>> noNodeMembers = new ArrayList<>();
        Map<String, Integer> controllerBlockStates = new LinkedHashMap<>();
        HubNetwork.Pool sharedPool = null;

        for (BlockPos pos : hub.members()) {
            var state = level.getBlockState(pos);
            String blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
            var be = level.getBlockEntity(pos);
            if (be instanceof ControllerBlockEntity && state.hasProperty(ControllerBlock.CONTROLLER_STATE)) {
                String cs = state.getValue(ControllerBlock.CONTROLLER_STATE).name();
                controllerBlockStates.merge(cs, 1, Integer::sum);
            }
            IGridNode node = resolveNode(level, pos, be);
            if (node == null) {
                if (be instanceof IInWorldGridNodeHost || be instanceof IGridConnectedBlockEntity) {
                    noNodeMembers.add(Map.of("id", blockId, "pos", pos.toShortString(), "beClass", be.getClass().getSimpleName()));
                }
                continue;
            }
            nodeCount++;
            HubNetwork.Pool pool = HubNetwork.memberPool(node);
            if (pool != null) {
                joinedCount++;
                if (sharedPool == null) sharedPool = pool;
                else if (sharedPool != pool) {
                    unjoined.add(Map.of("id", blockId, "pos", pos.toShortString(), "reason", "different_pool"));
                }
            } else {
                unjoined.add(Map.of("id", blockId, "pos", pos.toShortString(), "reason", "null_pool"));
            }
            if (grid != null && node.getGrid() == grid) sameGridCount++;
            else unjoined.add(Map.of("id", blockId, "pos", pos.toShortString(), "reason", "different_grid"));
            if (node.isActive()) activeNodeCount++;
        }

        rec.put("totalMembers", totalMembers);
        rec.put("nodeCount", nodeCount);
        rec.put("joinedCount", joinedCount);
        rec.put("sameGridCount", sameGridCount);
        rec.put("activeNodeCount", activeNodeCount);
        rec.put("unjoinedMembers", unjoined);
        rec.put("noNodeMembers", noNodeMembers);
        rec.put("controllerBlockStates", controllerBlockStates);
        return rec;
    }

    private static IGridNode resolveNode(ServerLevel level, BlockPos pos, BlockEntity be) {
        if (be == null || be.isRemoved()) return null;
        if (be instanceof appeng.api.networking.security.IActionHost ah) {
            var n = ah.getActionableNode();
            if (n != null) return n;
        }
        var host = GridHelper.getNodeHost(level, pos);
        if (host != null) {
            for (Direction d : Direction.values()) {
                var n = host.getGridNode(d);
                if (n != null) return n;
            }
        }
        if (be instanceof IGridConnectedBlockEntity g) return g.getMainNode().getNode();
        return null;
    }

    @SuppressWarnings("unchecked")
    private void assertStage1(Map<String, Object> before) {
        for (String key : List.of("hub0", "hub1", "hub2")) {
            Map<String, Object> h = (Map<String, Object>) before.get(key);
            if (!Boolean.TRUE.equals(h.get("formed"))) {
                throw new AssertionError(key + " not formed in stage 1");
            }
            List<?> nonCh = (List<?>) h.get("nonChannelMissing");
            if (nonCh != null && !nonCh.isEmpty()) {
                throw new AssertionError(key + " non-channel devices reported missing channel in stage 1: " + nonCh);
            }
            List<?> unjoined = (List<?>) h.get("unjoinedMembers");
            if (unjoined != null && !unjoined.isEmpty()) {
                throw new AssertionError(key + " has unjoined AE members in stage 1: " + unjoined);
            }
        }
        Map<String, Object> h1 = (Map<String, Object>) before.get("hub1");
        Map<String, Object> h2 = (Map<String, Object>) before.get("hub2");
        Map<String, Object> ch1 = (Map<String, Object>) h1.get("channelStatus");
        Map<String, Object> ch2 = (Map<String, Object>) h2.get("channelStatus");
        if (!"CONFLICT".equals(ch1.get("health")) || !"CONFLICT".equals(ch2.get("health"))) {
            throw new AssertionError("Expected CONFLICT in hub1 & hub2 stage 1, got " + ch1 + " / " + ch2);
        }
    }

    @SuppressWarnings("unchecked")
    private void assertStage2(Map<String, Object> after) {
        Map<String, Object> h0 = (Map<String, Object>) after.get("hub0");
        Map<String, Object> h1 = (Map<String, Object>) after.get("hub1");
        Map<String, Object> h2 = (Map<String, Object>) after.get("hub2");

        if (!Boolean.TRUE.equals(h0.get("shellControllerOnline"))) {
            throw new AssertionError("hub0 expected shellControllerOnline=true in stage 2");
        }
        Map<String, Object> ch1 = (Map<String, Object>) h1.get("channelStatus");
        if (!"ONLINE".equals(ch1.get("health"))
                || !Boolean.TRUE.equals(h1.get("shellControllerOnline"))
                || !"CONTROLLER_ONLINE".equals(h1.get("controllerState"))) {
            throw new AssertionError("hub1 expected independent ONLINE after unlink, got " + h1);
        }
        List<?> h1Missing = (List<?>) h1.get("missingChannelGroups");
        if (h1Missing != null && !h1Missing.isEmpty()) {
            throw new AssertionError("hub1 NetworkStatus still reports missing channels after unlink: " + h1Missing);
        }
        if (!Boolean.TRUE.equals(h2.get("shellControllerOnline"))
                || !Boolean.TRUE.equals(h2.get("hubNetworkControllerOnline"))) {
            throw new AssertionError("hub2 failed to activate controller mesh after unlink: " + h2);
        }
        Map<String, Object> ch2 = (Map<String, Object>) h2.get("channelStatus");
        if (!"ONLINE".equals(ch2.get("health"))
                || ((Number) ch2.get("used")).intValue() < 1
                || ((Number) ch2.get("total")).intValue() <= 0) {
            throw new AssertionError("hub2 channelStatus invalid after unlink: " + ch2);
        }
        if (!"CONTROLLER_ONLINE".equals(h2.get("controllerState"))) {
            throw new AssertionError("hub2 controllerState invalid: " + h2.get("controllerState"));
        }
        Map<String, Object> cStates = (Map<String, Object>) h2.get("controllerBlockStates");
        if (cStates.containsKey("conflicted") || cStates.containsKey("offline") || ((Number) cStates.getOrDefault("online", 0)).intValue() <= 0) {
            throw new AssertionError("hub2 internal controller block states unexpected: " + cStates);
        }
        List<?> unjoined = (List<?>) h2.get("unjoinedMembers");
        if (unjoined != null && !unjoined.isEmpty()) {
            throw new AssertionError("hub2 has unjoined AE members after unlink: " + unjoined);
        }
        List<?> missing = (List<?>) h2.get("missingChannelGroups");
        if (missing != null && !missing.isEmpty()) {
            throw new AssertionError("hub2 NetworkStatus still reports missing channels after unlink: " + missing);
        }
        Map<String, Object> menu2 = (Map<String, Object>) h2.get("hubMenu");
        if (menu2 == null || ((Number) menu2.get("channelState")).intValue() != HubNetwork.ChannelHealth.ONLINE.ordinal()
                || ((Number) menu2.get("usedChannels")).intValue() < 1) {
            throw new AssertionError("hub2 HubMenu sync invalid after unlink: " + menu2);
        }
    }

    @SuppressWarnings("unchecked")
    private void assertStage3(Map<String, Object> hub0Unpowered) {
        Map<String, Object> ch0 = (Map<String, Object>) hub0Unpowered.get("channelStatus");
        if (Boolean.TRUE.equals(hub0Unpowered.get("shellControllerOnline"))
                || !"UNPOWERED".equals(ch0.get("health"))
                || ((Number) ch0.get("used")).intValue() != 0
                || ((Number) ch0.get("total")).intValue() <= 0) {
            throw new AssertionError("hub0 expected UNPOWERED after removing energy cell, got " + hub0Unpowered);
        }
        List<?> nonCh = (List<?>) hub0Unpowered.get("nonChannelMissing");
        if (nonCh != null && !nonCh.isEmpty()) {
            throw new AssertionError("hub0 non-channel devices reported missing channel when UNPOWERED: " + nonCh);
        }
    }

    private void writeAndFinish(Throwable error) {
        if (error != null) {
            results.put("error", error.toString());
        }
        try {
            Files.createDirectories(out.getParent());
            Files.writeString(out, new GsonBuilder().setPrettyPrinting().create().toJson(results));
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            done = true;
        }
    }
}
