package com.example.ae2hubprobe;

import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.networking.pathing.ControllerState;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.ControllerBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.core.localization.Tooltips;
import com.example.ae2lightoptimizer.block.LoopIntegratedCpuBlockEntity;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.item.ModItems;
import com.example.ae2lightoptimizer.hub.HubBlockEntity;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.example.ae2lightoptimizer.hub.ui.HubMenu;
import com.example.ae2lightoptimizer.hub.ui.HubUi;
import com.example.ae2lightoptimizer.omni.OmniConnectorBlockEntity;
import com.example.ae2lightoptimizer.omni.OmniConnectorMenu;
import com.example.ae2lightoptimizer.omni.OmniContent;
import com.example.ae2lightoptimizer.omni.OmniLinkSavedData;
import com.example.ae2lightoptimizer.omni.OmniNetworks;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Verifies Loop Wireless Bridge Core recipes, full Hub pool channel carry (191/192), surface Omni attachment, and cabled safety cap. */
public final class HubWirelessBridgeCoreProbe {
    private static final BlockPos EXT_CORE = new BlockPos(180, 174, 53);
    private static final BlockPos EXT_CTRL = new BlockPos(178, 174, 53);
    private static final BlockPos EXT_REM = new BlockPos(180, 174, 73);
    private static final BlockPos OUTER_A = new BlockPos(224, 173, 49);
    private static final BlockPos CORE_A1 = OUTER_A.offset(3, 3, 3);
    private static final BlockPos CTRL_A = OUTER_A.offset(1, 1, 1);
    private static final BlockPos SURFACE_OMNI = OUTER_A.offset(5, 2, 2);
    private static final BlockPos CABLED_CABLE = OUTER_A.offset(5, 2, 3);
    private static final BlockPos CABLED_OMNI = OUTER_A.offset(6, 2, 3);
    private static final BlockPos FAR_CORE = new BlockPos(290, 174, 150);
    private static final BlockPos REM_NETHER_0 = new BlockPos(290, 174, 53);
    private static final BlockPos REM_NETHER_1 = new BlockPos(290, 174, 65);
    private static final BlockPos OUTER_B = new BlockPos(350, 173, 49);
    private static final BlockPos CORE_B = OUTER_B.offset(2, 2, 1);
    private static final BlockPos HUB_B_CONFLICT_POS = OUTER_B.offset(1, 1, 1);
    private static final BlockPos INF_CPU = new BlockPos(400, 174, 49);

    private static HubWirelessBridgeCoreProbe INSTANCE;
    private final MinecraftServer server;
    private final Path out;
    private final ServerLevel world, nether;
    private final Map<String, Object> results = new LinkedHashMap<>();
    private final Set<Footprint> forced = new HashSet<>();
    private final List<BlockPos> remAnchors = new ArrayList<>();
    private final List<BlockPos> farCoreDrives = new ArrayList<>();
    private final List<BlockPos> hubBDrives = new ArrayList<>();
    private volatile boolean done;
    private int age, phase, phaseAt;
    private String linkExt = "", link1 = "", link2 = "";

    private record Footprint(ServerLevel level, int x, int z) {}

    public static boolean finished() {
        return INSTANCE != null && INSTANCE.done;
    }

    private HubWirelessBridgeCoreProbe(MinecraftServer server, Path output) {
        this.server = server;
        this.out = output.resolve("hub-wireless-bridge-core.json");
        this.world = server.overworld();
        this.nether = server.getLevel(Level.NETHER);
        for (int i = 0; i < 6; i++) {
            remAnchors.add(new BlockPos(290, 174, 53 + i * 10));
        }
    }

    public static void start(MinecraftServer server, Path path) {
        if (!server.isSameThread()) {
            server.execute(() -> start(server, path));
            return;
        }
        if (INSTANCE != null) return;
        INSTANCE = new HubWirelessBridgeCoreProbe(server, path);
        try {
            INSTANCE.setup();
            NeoForge.EVENT_BUS.addListener(INSTANCE::tick);
        } catch (Throwable e) {
            INSTANCE.finish(e);
        }
    }

    private void check(String label, boolean pass) {
        results.put(label, pass);
        if (!pass) throw new IllegalStateException(label);
    }

    private void chunk(ServerLevel l, BlockPos p) {
        int x = p.getX() >> 4, z = p.getZ() >> 4;
        var foot = new Footprint(l, x, z);
        if (forced.add(foot)) {
            l.setChunkForced(x, z, true);
            l.getChunk(x, z);
        }
    }

    private OmniConnectorBlockEntity connector(ServerLevel l, BlockPos p) {
        return (OmniConnectorBlockEntity) l.getBlockEntity(p);
    }

    private static List<BlockPos> receiverDrives(BlockPos anchor, int dirSign, int count) {
        var list = new ArrayList<BlockPos>(count);
        for (int dx = 1; dx <= 20 && list.size() < count; dx++) {
            list.add(anchor.offset(dx * dirSign, 0, -1));
            if (list.size() < count) list.add(anchor.offset(dx * dirSign, 1, 0));
        }
        return list;
    }

    private void buildReceiver(ServerLevel l, BlockPos anchor, int driveCount) {
        chunk(l, anchor);
        l.setBlockAndUpdate(anchor, OmniContent.BLOCK.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        var player = server.getPlayerList().getPlayers().getFirst();
        int maxDx = Math.max(12, (driveCount + 1) / 2 + 2);
        for (int dx = 1; dx <= maxDx; dx++) {
            var pos = anchor.east(dx);
            chunk(l, pos);
            PartHelper.setPart(l, pos, null, player, AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT));
            if (PartHelper.getPart(l, pos, null) == null) {
                throw new IllegalStateException("Dense cable placement failed at " + pos);
            }
        }
        for (var pos : receiverDrives(anchor, 1, driveCount)) {
            chunk(l, pos);
            l.setBlockAndUpdate(pos, AEBlocks.DRIVE.block().defaultBlockState());
        }
    }

    private void buildFarCore64() {
        farCoreDrives.clear();
        chunk(world, FAR_CORE);
        world.setBlockAndUpdate(FAR_CORE, OmniContent.BRIDGE_CORE_BLOCK.get().defaultBlockState());
        var player = server.getPlayerList().getPlayers().getFirst();
        for (int dirSign : new int[]{1, -1}) {
            for (int dx = 1; dx <= 18; dx++) {
                var pos = FAR_CORE.offset(dx * dirSign, 0, 0);
                chunk(world, pos);
                PartHelper.setPart(world, pos, null, player, AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT));
            }
            for (var dPos : receiverDrives(FAR_CORE, dirSign, 32)) {
                chunk(world, dPos);
                world.setBlockAndUpdate(dPos, AEBlocks.DRIVE.block().defaultBlockState());
                farCoreDrives.add(dPos);
            }
        }
        check("far_core_64_physical_drives_placed", farCoreDrives.size() == 64);
    }

    private void buildExterior() {
        for (int dx = -4; dx <= 2; dx++) chunk(world, EXT_CORE.east(dx));
        world.setBlockAndUpdate(EXT_CTRL.west(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        world.setBlockAndUpdate(EXT_CTRL, AEBlocks.CONTROLLER.block().defaultBlockState());
        var player = server.getPlayerList().getPlayers().getFirst();
        PartHelper.setPart(world, EXT_CORE.west(), null, player, AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT));
        world.setBlockAndUpdate(EXT_CORE, OmniContent.BRIDGE_CORE_BLOCK.get().defaultBlockState());
        for (Direction dir : Direction.values()) {
            if (dir == Direction.WEST) continue;
            if (dir == Direction.SOUTH) {
                for (int dz = 1; dz <= 2; dz++) {
                    var cpos = EXT_CORE.south(dz);
                    chunk(world, cpos);
                    PartHelper.setPart(world, cpos, null, player, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
                }
                var dpos = EXT_CORE.south(2).above();
                chunk(world, dpos);
                world.setBlockAndUpdate(dpos, AEBlocks.DRIVE.block().defaultBlockState());
                continue;
            }
            var dpos = EXT_CORE.relative(dir);
            chunk(world, dpos);
            world.setBlockAndUpdate(dpos, AEBlocks.DRIVE.block().defaultBlockState());
        }
        buildReceiver(world, EXT_REM, 10);
    }

    private void buildHubA() {
        var tpA = OUTER_A.west(2);
        chunk(world, tpA.below());
        world.setBlockAndUpdate(tpA.below(), Blocks.STONE.defaultBlockState());
        for (int x = 0; x < 5; x++) {
            for (int y = 0; y < 5; y++) {
                for (int z = 0; z < 5; z++) {
                    var pos = OUTER_A.offset(x, y, z);
                    chunk(world, pos);
                    int k = (x == 0 || x == 4 ? 1 : 0) + (y == 0 || y == 4 ? 1 : 0) + (z == 0 || z == 4 ? 1 : 0);
                    Block b = k >= 2 ? ModBlocks.HUB_FRAME.get() : k == 1 ? ModBlocks.HUB_GLASS.get() : ModBlocks.HUB_PLACEHOLDER.get();
                    if (pos.equals(CORE_A1)) b = OmniContent.BRIDGE_CORE_BLOCK.get();
                    if (pos.equals(CTRL_A)) b = AEBlocks.CONTROLLER.block();
                    if (pos.equals(OUTER_A.offset(1, 2, 1))) b = AEBlocks.CREATIVE_ENERGY_CELL.block();
                    world.setBlockAndUpdate(pos, b.defaultBlockState());
                }
            }
        }
    }

    private void buildHubBControllerless() {
        var tpB = OUTER_B.west(2);
        chunk(world, tpB.below());
        world.setBlockAndUpdate(tpB.below(), Blocks.STONE.defaultBlockState());
        hubBDrives.clear();
        for (int x = 0; x < 5; x++) {
            for (int y = 0; y < 5; y++) {
                for (int z = 0; z < 5; z++) {
                    var pos = OUTER_B.offset(x, y, z);
                    chunk(world, pos);
                    int k = (x == 0 || x == 4 ? 1 : 0) + (y == 0 || y == 4 ? 1 : 0) + (z == 0 || z == 4 ? 1 : 0);
                    Block b = k >= 2 ? ModBlocks.HUB_FRAME.get() : k == 1 ? ModBlocks.HUB_GLASS.get() : ModBlocks.HUB_PLACEHOLDER.get();
                    if (pos.equals(CORE_B)) {
                        b = OmniContent.BRIDGE_CORE_BLOCK.get();
                    } else if (pos.equals(OUTER_B.offset(1, 2, 1))) {
                        b = AEBlocks.CREATIVE_ENERGY_CELL.block();
                    } else if (k == 0 && !pos.equals(HUB_B_CONFLICT_POS) && hubBDrives.size() < 10) {
                        b = AEBlocks.DRIVE.block();
                        hubBDrives.add(pos);
                    }
                    world.setBlockAndUpdate(pos, b.defaultBlockState());
                }
            }
        }
        check("hubB_10_physical_drives_placed", hubBDrives.size() == 10);
    }

    private void verifyRecipes() {
        var iron = new ItemStack(Items.IRON_INGOT);
        var frag = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ae2lpt", "loop_crystal_fragment")));
        var omni = new ItemStack(OmniContent.ITEM.get());
        var ph = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ae2lpt", "loop_integration_hub_placeholder")));
        var expected = OmniContent.BRIDGE_CORE_ITEM.get();

        var shapedInput = CraftingInput.of(3, 3, List.of(
                iron, frag, iron,
                frag, omni, frag,
                iron, frag, iron));
        var shapedHolder = server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, shapedInput, world).orElseThrow();
        var shapedOut = shapedHolder.value().assemble(shapedInput, world.registryAccess());
        check("shaped_recipe_matches_loop_wireless_bridge_core",
                shapedOut.is(expected) && shapedOut.getCount() == 1
                        && shapedHolder.id().toString().contains("ae2lpt:loop_wireless_bridge_core"));

        var shapelessInput = CraftingInput.of(2, 1, List.of(ph, omni));
        var shapelessHolder = server.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, shapelessInput, world).orElseThrow();
        var shapelessOut = shapelessHolder.value().assemble(shapelessInput, world.registryAccess());
        check("shapeless_recipe_matches_loop_wireless_bridge_core",
                shapelessOut.is(expected) && shapelessOut.getCount() == 1
                        && shapelessHolder.id().toString().contains("ae2lpt:loop_wireless_bridge_core"));
    }

    private int hubEdgeChannels(OmniConnectorBlockEntity be, String id) {
        var self = be.getMainNode().getNode();
        var hubNode = OmniNetworks.get(server).hubNode(id);
        if (self == null || hubNode == null) return -1;
        for (IGridConnection c : self.getConnections()) {
            if ((c.a() == self && c.b() == hubNode) || (c.a() == hubNode && c.b() == self)) {
                return c.getUsedChannels();
            }
        }
        return -1;
    }

    private int activeDrives(ServerLevel l, List<BlockPos> positions, IGridNode refNode) {
        int count = 0;
        for (var p : positions) {
            if (l.getBlockEntity(p) instanceof DriveBlockEntity d) {
                var n = d.getGridNode();
                if (n != null && refNode != null && n.getGrid() == refNode.getGrid() && n.isActive()) {
                    count++;
                }
            }
        }
        return count;
    }

    private int totalOverworldRemActive(IGridNode refNode) {
        int sum = 0;
        for (int i = 0; i < remAnchors.size(); i++) {
            int cnt = i == 0 ? 33 : 32;
            sum += activeDrives(world, receiverDrives(remAnchors.get(i), 1, cnt), refNode);
        }
        return sum;
    }

    private void setup() {
        check("nether_exists", nether != null);
        verifyRecipes();
        var dir = OmniLinkSavedData.get(server);
        linkExt = dir.create("WBC-EXT").id();
        link1 = dir.create("WBC-FULL-191").id();
        link2 = dir.create("WBC-64").id();

        buildExterior();
        buildHubA();
        for (int i = 0; i < remAnchors.size(); i++) {
            buildReceiver(world, remAnchors.get(i), i == 0 ? 33 : 32);
        }
    }

    private void proceed() {
        phase++;
        phaseAt = age;
    }

    private void tick(ServerTickEvent.Post event) {
        if (done || event.getServer() != server) return;
        age++;
        try {
            if (age == 5) {
                var tpA = OUTER_A.offset(2, 5, 2);
                server.getPlayerList().getPlayers().getFirst().connection.teleport(
                        tpA.getX() + 0.5, tpA.getY(), tpA.getZ() + 0.5, 0, 0);
                connector(world, EXT_CORE).selectLink(linkExt);
                connector(world, EXT_REM).selectLink(linkExt);
                connector(world, CORE_A1).selectLink(link1);
                for (var anchor : remAnchors) {
                    connector(world, anchor).selectLink(link1);
                }
            }
            if (age - phaseAt < 85) return;
            if (age - phaseAt > 280) {
                throw new IllegalStateException("Timeout in phase " + phase);
            }
            switch (phase) {
                case 0 -> {
                    var ext = connector(world, EXT_CORE);
                    var sides = ext.getGridConnectableSides(ext.getOrientation());
                    check("exterior_is_bridge_core_and_not_factory", ext.isBridgeCore() && !ext.factoryLinked());
                    check("exterior_all_6_sides_connectable", sides.equals(EnumSet.allOf(Direction.class)));
                    var extNode = ext.getMainNode().getNode();
                    var directDrives = new ArrayList<BlockPos>();
                    for (Direction d : Direction.values()) if (d != Direction.WEST) directDrives.add(d == Direction.SOUTH ? EXT_CORE.south(2).above() : EXT_CORE.relative(d));
                    int activeDirect = activeDrives(world, directDrives, extNode);
                    int activeExtRem = activeDrives(world, receiverDrives(EXT_REM, 1, 10), extNode);
                    int extEdge = hubEdgeChannels(ext, linkExt);
                    if (activeDirect != 5 || activeExtRem != 10 || extEdge != 10) return;
                    check("exterior_6_faces_and_remote_online", true);
                    results.put("exterior_direct_drives", activeDirect);
                    results.put("exterior_remote_drives", activeExtRem);

                    var hubA = HubStructures.find(world, OUTER_A);
                    if (hubA == null) return;
                    var a1 = connector(world, CORE_A1);
                    if (!hubA.members().contains(CORE_A1)) throw new IllegalStateException("CORE_A1 missing from Hub members");
                    int total191 = totalOverworldRemActive(a1.getMainNode().getNode());
                    int group0Active = activeDrives(world, receiverDrives(remAnchors.get(0), 1, 33), a1.getMainNode().getNode());
                    int edge191 = hubEdgeChannels(a1, link1);
                    if (total191 != 191 || edge191 != 191) return;
                    check("single_dense_cable_still_capped_at_32", group0Active <= 32);
                    results.put("hubA_bridge_core_active_drives", total191);
                    results.put("hubA_bridge_core_edge_channels", edge191);
                    results.put("hubA_rem0_of_33_active", group0Active);

                    var player = server.getPlayerList().getPlayers().getFirst();
                    var shell = (HubBlockEntity) world.getBlockEntity(OUTER_A);
                    HubUi.open(player, shell);
                    check("hub_ui_opens_hub_menu_for_multi_member_hub", player.containerMenu instanceof HubMenu);
                    var hm = (HubMenu) player.containerMenu;
                    hm.broadcastChanges();
                    check("hub_ui_channels_full_load_192_of_192", hm.totalChannels == 192 && hm.usedChannels == 192);
                    results.put("hub_ui_channels_full_load", hm.usedChannels + "/" + hm.totalChannels);
                    player.closeContainer();

                    a1.open(player);
                    check("omni_ui_opens_on_hub_core", player.containerMenu instanceof OmniConnectorMenu);
                    var om = (OmniConnectorMenu) player.containerMenu;
                    om.broadcastChanges();
                    check("omni_ui_hub_core_191_of_192", om.nodeUsedChannels == 191 && om.nodeMaxChannels == 192);
                    var entry1 = om.entries().stream().filter(e -> e.id().equals(link1)).findFirst().orElseThrow();
                    var entryExt = om.entries().stream().filter(e -> e.id().equals(linkExt)).findFirst().orElseThrow();
                    check("omni_ui_entries_show_191_192_and_10_32",
                            entry1.usedChannels() == 191 && entry1.maxChannels() == 192
                                    && entryExt.usedChannels() == 10 && entryExt.maxChannels() == 32);
                    results.put("omni_ui_hub_core_channels", om.nodeUsedChannels + "/" + om.nodeMaxChannels);
                    results.put("omni_ui_list_ext_channels", entryExt.usedChannels() + "/" + entryExt.maxChannels());
                    player.closeContainer();

                    // Unlink CORE_A1 and attach ordinary OmniConnector directly to Hub A East glass face
                    a1.selectLink("");
                    chunk(world, SURFACE_OMNI);
                    world.setBlockAndUpdate(SURFACE_OMNI, OmniContent.BLOCK.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
                    connector(world, SURFACE_OMNI).selectLink(link1);
                    proceed();
                }
                case 1 -> {
                    var surf = connector(world, SURFACE_OMNI);
                    var nSurf = surf.getMainNode().getNode();
                    var nA1 = connector(world, CORE_A1).getMainNode().getNode();
                    if (nSurf == null || nA1 == null || nSurf.getGrid() != nA1.getGrid()) return;
                    int total191 = totalOverworldRemActive(nSurf);
                    int edgeSurf = hubEdgeChannels(surf, link1);
                    if (total191 != 191 || edgeSurf != 191) return;
                    results.put("surface_omni_active_drives", total191);
                    results.put("surface_omni_edge_channels", edgeSurf);

                    var player = server.getPlayerList().getPlayers().getFirst();
                    surf.open(player);
                    check("omni_ui_opens_on_surface_omni", player.containerMenu instanceof OmniConnectorMenu);
                    var om = (OmniConnectorMenu) player.containerMenu;
                    om.broadcastChanges();
                    check("omni_ui_surface_191_of_192", om.nodeUsedChannels == 191 && om.nodeMaxChannels == 192);
                    results.put("omni_ui_surface_channels", om.nodeUsedChannels + "/" + om.nodeMaxChannels);
                    player.closeContainer();

                    // Remove surface Omni and test negative boundary: cabled Omni separated by 1 dense cable stays capped at 32
                    surf.selectLink("");
                    world.setBlockAndUpdate(SURFACE_OMNI, Blocks.AIR.defaultBlockState());
                    chunk(world, CABLED_CABLE);
                    PartHelper.setPart(world, CABLED_CABLE, null, player, AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT));
                    chunk(world, CABLED_OMNI);
                    world.setBlockAndUpdate(CABLED_OMNI, OmniContent.BLOCK.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
                    connector(world, CABLED_OMNI).selectLink(link1);
                    proceed();
                }
                case 2 -> {
                    var cabled = connector(world, CABLED_OMNI);
                    var nCab = cabled.getMainNode().getNode();
                    var nA1 = connector(world, CORE_A1).getMainNode().getNode();
                    if (nCab == null || nA1 == null || nCab.getGrid() != nA1.getGrid()) return;
                    int total32 = totalOverworldRemActive(nCab);
                    int edgeCab = hubEdgeChannels(cabled, link1);
                    if (total32 != 32 || edgeCab != 32) return;
                    check("cabled_omni_strictly_capped_at_32", true);
                    results.put("cabled_omni_active_drives", total32);
                    results.put("cabled_omni_edge_channels", edgeCab);

                    var player = server.getPlayerList().getPlayers().getFirst();
                    cabled.open(player);
                    check("omni_ui_opens_on_cabled_omni", player.containerMenu instanceof OmniConnectorMenu);
                    var om = (OmniConnectorMenu) player.containerMenu;
                    om.broadcastChanges();
                    check("omni_ui_cabled_32_of_32", om.nodeUsedChannels == 32 && om.nodeMaxChannels == 32);
                    results.put("omni_ui_cabled_channels", om.nodeUsedChannels + "/" + om.nodeMaxChannels);
                    player.closeContainer();

                    // Tear down cabled test and REM_0..5, then test single exterior FAR_CORE pulling 64 across 2 sides
                    cabled.selectLink("");
                    world.setBlockAndUpdate(CABLED_OMNI, Blocks.AIR.defaultBlockState());
                    world.setBlockAndUpdate(CABLED_CABLE, Blocks.AIR.defaultBlockState());
                    for (var anchor : remAnchors) connector(world, anchor).selectLink("");
                    buildFarCore64();
                    connector(world, CORE_A1).selectLink(link2);
                    connector(world, FAR_CORE).selectLink(link2);
                    proceed();
                }
                case 3 -> {
                    var far = connector(world, FAR_CORE);
                    var nFar = far.getMainNode().getNode();
                    var a1 = connector(world, CORE_A1);
                    if (nFar == null || a1.getMainNode().getNode() == null || nFar.getGrid() != a1.getMainNode().getNode().getGrid()) return;
                    int far64 = activeDrives(world, farCoreDrives, nFar);
                    int edge64 = hubEdgeChannels(far, link2);
                    if (far64 != 64 || edge64 != 64) return;
                    results.put("far_bridge_core_2_sides_active_drives", far64);
                    results.put("far_bridge_core_edge_channels", edge64);

                    var player = server.getPlayerList().getPlayers().getFirst();
                    var shell = (HubBlockEntity) world.getBlockEntity(OUTER_A);
                    HubUi.open(player, shell);
                    check("hub_ui_opens_hub_menu_64_load", player.containerMenu instanceof HubMenu);
                    var hm = (HubMenu) player.containerMenu;
                    hm.broadcastChanges();
                    check("hub_ui_channels_64_load_65_of_192", hm.totalChannels == 192 && hm.usedChannels == 65);
                    results.put("hub_ui_channels_64_load", hm.usedChannels + "/" + hm.totalChannels);
                    player.closeContainer();

                    // Move link2 consumer to two Nether dense branches (total 64 channels cross-dimension)
                    far.selectLink("");
                    buildReceiver(nether, REM_NETHER_0, 32);
                    buildReceiver(nether, REM_NETHER_1, 32);
                    connector(nether, REM_NETHER_0).selectLink(link2);
                    connector(nether, REM_NETHER_1).selectLink(link2);
                    proceed();
                }
                case 4 -> {
                    var a1 = connector(world, CORE_A1);
                    var n1 = a1.getMainNode().getNode();
                    int netherActive = activeDrives(nether, receiverDrives(REM_NETHER_0, 1, 32), n1)
                            + activeDrives(nether, receiverDrives(REM_NETHER_1, 1, 32), n1);
                    int edge64 = hubEdgeChannels(a1, link2);
                    if (netherActive != 64 || edge64 != 64) return;
                    check("cross_dimension_nether_64_channels", world.dimension() != nether.dimension());
                    results.put("nether_active_drives", netherActive);
                    results.put("nether_edge_channels", edge64);

                    connector(nether, REM_NETHER_0).selectLink("");
                    connector(nether, REM_NETHER_1).selectLink("");
                    buildHubBControllerless();
                    proceed();
                }
                case 5 -> {
                    var hubB = HubStructures.find(world, OUTER_B);
                    if (hubB == null || !hubB.members().contains(CORE_B)) return;
                    var cb = connector(world, CORE_B);
                    var nb = cb.getMainNode().getNode();
                    var na = connector(world, CORE_A1).getMainNode().getNode();
                    if (nb == null || na == null) return;
                    check("hubB_unlinked_different_grid", nb.getGrid() != na.getGrid());
                    if (nb.getGrid().getPathingService().getControllerState() != ControllerState.NO_CONTROLLER) return;
                    int unlinkedActive = activeDrives(world, hubBDrives, nb);
                    int unlinkedUsed = nb.getGrid().getPathingService().getUsedChannels();
                    if (unlinkedActive != 10 || unlinkedUsed != 1) return;
                    check("hubB_controllerless_unlinked_trunk_1_channel", true);
                    results.put("hubB_unlinked_active_drives", unlinkedActive);
                    results.put("hubB_unlinked_used_channels", unlinkedUsed);

                    cb.selectLink(link2);
                    proceed();
                }
                case 6 -> {
                    var a1 = connector(world, CORE_A1);
                    var cb = connector(world, CORE_B);
                    var na = a1.getMainNode().getNode();
                    var nb = cb.getMainNode().getNode();
                    if (na == null || nb == null || na.getGrid() != nb.getGrid()) return;
                    int bActive = activeDrives(world, hubBDrives, na);
                    int edgeB = hubEdgeChannels(cb, link2);
                    if (bActive != 10 || edgeB != 1 || nb.getGrid().getPathingService().getControllerState() != ControllerState.CONTROLLER_ONLINE) return;
                    results.put("hubA_to_hubB_active_drives", bActive);
                    results.put("hubA_to_hubB_edge_channels", edgeB);

                    world.setBlockAndUpdate(OUTER_A, Blocks.AIR.defaultBlockState());
                    proceed();
                }
                case 7 -> {
                    if (HubStructures.find(world, OUTER_A) != null) return;
                    var na = connector(world, CORE_A1).getMainNode().getNode();
                    var ctrlNode = ((ControllerBlockEntity) world.getBlockEntity(CTRL_A)).getGridNode();
                    var nb = connector(world, CORE_B).getMainNode().getNode();
                    if (na == null || nb == null || ctrlNode == null || nb.getGrid() == ctrlNode.getGrid()) return;
                    check("hubA_break_disconnects_hubB_from_controller", true);

                    world.setBlockAndUpdate(OUTER_A, ModBlocks.HUB_FRAME.get().defaultBlockState());
                    proceed();
                }
                case 8 -> {
                    if (HubStructures.find(world, OUTER_A) == null) return;
                    var na = connector(world, CORE_A1).getMainNode().getNode();
                    var cb = connector(world, CORE_B);
                    var nb = cb.getMainNode().getNode();
                    var ctrlNode = ((ControllerBlockEntity) world.getBlockEntity(CTRL_A)).getGridNode();
                    if (na == null || nb == null || ctrlNode == null || nb.getGrid() != ctrlNode.getGrid()) return;
                    int bActive = activeDrives(world, hubBDrives, na);
                    int edgeB = hubEdgeChannels(cb, link2);
                    if (bActive != 10 || edgeB != 1) return;
                    results.put("hubA_reform_restored_drives", bActive);

                    world.setBlockAndUpdate(HUB_B_CONFLICT_POS, AEBlocks.CONTROLLER.block().defaultBlockState());
                    proceed();
                }
                case 9 -> {
                    var nb = connector(world, CORE_B).getMainNode().getNode();
                    if (nb == null || nb.getGrid().getPathingService().getControllerState() != ControllerState.CONTROLLER_CONFLICT) return;
                    results.put("controller_conflict_detected", true);

                    var player = server.getPlayerList().getPlayers().getFirst();
                    var shell = (HubBlockEntity) world.getBlockEntity(OUTER_A);
                    HubUi.open(player, shell);
                    check("hub_ui_opens_hub_menu_conflict", player.containerMenu instanceof HubMenu);
                    var hm = (HubMenu) player.containerMenu;
                    hm.broadcastChanges();
                    check("hub_ui_channels_conflict_0_of_192", hm.totalChannels == 192 && hm.usedChannels == 0);
                    results.put("hub_ui_channels_conflict", hm.usedChannels + "/" + hm.totalChannels);
                    player.closeContainer();

                    world.setBlockAndUpdate(HUB_B_CONFLICT_POS, ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                    proceed();
                }
                case 10 -> {
                    var cb = connector(world, CORE_B);
                    var nb = cb.getMainNode().getNode();
                    if (nb == null || nb.getGrid().getPathingService().getControllerState() != ControllerState.CONTROLLER_ONLINE) return;
                    int bActive = activeDrives(world, hubBDrives, nb);
                    int edgeB = hubEdgeChannels(cb, link2);
                    if (bActive != 10 || edgeB != 1) return;
                    results.put("controller_conflict_recovered_drives", bActive);
                    for (var dPos : hubBDrives) {
                        world.setBlockAndUpdate(dPos, ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                    }
                    var tpB = OUTER_B.west(2);
                    server.getPlayerList().getPlayers().getFirst().connection.teleport(
                            tpB.getX() + 0.5, tpB.getY(), tpB.getZ() + 0.5, 0, 0);
                    proceed();
                }
                case 11 -> {
                    var hubB = HubStructures.find(world, OUTER_B);
                    if (hubB == null || hubB.members().size() != 2) return;
                    var statusB = HubNetwork.channelStatus(world, hubB);
                    check("hubB_controllerless_channel_status_hidden", !statusB.controller() && statusB.total() == 0);
                    results.put("hub_ui_channels_controllerless_hidden", true);
                    var player = server.getPlayerList().getPlayers().getFirst();
                    var shellB = (HubBlockEntity) world.getBlockEntity(OUTER_B);
                    HubUi.open(player, shellB);
                    check("hub_ui_opens_omni_connector_menu_when_sole_openable_member",
                            player.containerMenu instanceof OmniConnectorMenu);
                    var om = (OmniConnectorMenu) player.containerMenu;
                    om.broadcastChanges();
                    check("omni_ui_hubB_core_1_of_192", om.nodeUsedChannels == 1 && om.nodeMaxChannels == 192);
                    results.put("omni_ui_hubB_core_channels", om.nodeUsedChannels + "/" + om.nodeMaxChannels);
                    player.closeContainer();
                    chunk(world, INF_CPU);
                    chunk(world, INF_CPU.east());
                    world.setBlockAndUpdate(INF_CPU.east(), AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
                    world.setBlockAndUpdate(INF_CPU, ModBlocks.LOOP_INTEGRATED_CPU.get().defaultBlockState());
                    var infCpu = (LoopIntegratedCpuBlockEntity) world.getBlockEntity(INF_CPU);
                    if (infCpu == null) throw new IllegalStateException("Missing LoopIntegratedCpuBlockEntity");
                    for (int s = 0; s < LoopIntegratedCpuBlockEntity.CELL_SLOTS; s++) {
                        infCpu.cells().insertItem(s, new ItemStack(ModItems.INFINITE_LOOP_STORAGE_CELL.get()), false);
                    }
                    proceed();
                }
                case 12 -> {
                    var infCpu = (LoopIntegratedCpuBlockEntity) world.getBlockEntity(INF_CPU);
                    if (infCpu == null || infCpu.getCluster() == null || !infCpu.isActive()) return;
                    var cluster = infCpu.getCluster();
                    long storage = cluster.getAvailableStorage();
                    int coProcs = cluster.getCoProcessors();
                    check("infinite_cpu_storage_saturated_long_max", storage == Long.MAX_VALUE);
                    check("infinite_cpu_coprocessors_clamped", coProcs == Integer.MAX_VALUE - 1);
                    var amount = Tooltips.getByteAmount(storage);
                    String bytesText = Tooltips.ofBytes(storage).getString();
                    var thousandT = Tooltips.getByteAmount(1000L * (1L << 40));
                    String coProcText = Tooltips.ofNumber(coProcs).getString();
                    boolean infinity = "∞".equals(amount.digit()) && amount.unit().isEmpty();
                    boolean exbibytes = "8".equals(amount.digit()) && "E".equals(amount.unit());
                    results.put("infinite_cpu_tooltip_bytes", amount.digit() + amount.unit());
                    results.put("infinite_cpu_tooltip_1000t", thousandT.digit() + thousandT.unit());
                    results.put("infinite_cpu_tooltip_rendered_bytes", bytesText);
                    results.put("infinite_cpu_tooltip_rendered_coprocessors", coProcText);

                    // Addons can render the saturated storage sentinel as an infinity marker.
                    check("infinite_cpu_tooltip_saturated_storage_display",
                            (infinity && bytesText.contains("∞"))
                                    || (exbibytes && bytesText.replace(" ", "").contains("8E")));
                    check("infinite_cpu_tooltip_finite_quantities_remain_readable",
                            "P".equals(thousandT.unit()) && !thousandT.digit().isBlank()
                                    && !thousandT.digit().contains("∞")
                                    && !coProcText.isBlank() && !coProcText.contains("∞"));
                    finish(null);
                }
                default -> throw new IllegalStateException("Unexpected phase " + phase);
            }
        } catch (Throwable e) {
            finish(e);
        }
    }

    private void finish(Throwable failure) {
        if (done) return;
        results.put("phase", phase);
        results.put("ticks", age);
        results.put("passed", failure == null);
        if (failure != null) {
            results.put("failure", failure.toString());
            failure.printStackTrace();
        }
        try {
            Files.writeString(out, new GsonBuilder().setPrettyPrinting().create().toJson(results));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        } finally {
            for (var f : forced) f.level.setChunkForced(f.x, f.z, false);
            done = true;
        }
    }
}
