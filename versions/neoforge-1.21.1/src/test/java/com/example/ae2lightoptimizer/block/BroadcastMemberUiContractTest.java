package com.example.ae2lightoptimizer.block;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class BroadcastMemberUiContractTest {
    private static String read(String relative) throws Exception {
        return Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer", relative));
    }

    @Test
    void manageScreenOpensMemberUiAndKeepsVisibleRemoveBadge() throws Exception {
        String screen = read("client/PatternBroadcastMemberScreen.java");
        assertTrue(screen.contains("if (manage && !renaming) menu.openMemberUi(channelId, row.encodedKey());"));
        assertTrue(screen.contains("private boolean removeBadgeAt(double mouseX, double mouseY)"));
        assertTrue(screen.contains("gui.ae2lpt.broadcaster.remove"));
        assertTrue(screen.contains("menu.setMember(channelId, renderedRows.get(index).encodedKey(), true);"));
        assertFalse(screen.contains("openMemberUi" + "(" + "channelId, row.encodedKey(), true)"), "stale signature");
    }

    @Test
    void menuRoutesOpenMemberActionOnlyForTheActiveManagePicker() throws Exception {
        String menu = read("menu/LoopPatternProviderProviderMenu.java");
        assertTrue(menu.contains("broadcastOpenMember"));
        assertTrue(menu.contains("OpenMemberRequest"));
        assertTrue(menu.contains("public void openMemberUi(int channelId, String encodedKey)"));
        assertTrue(menu.contains("if (!managingMembers || pickerChannelId != req.channelId() || req.encodedKey().isEmpty()) return;"));
        assertTrue(menu.contains("getPlayer() instanceof ServerPlayer actor"));
        assertTrue(menu.contains("host.getLogic().openMemberUi(actor, req.channelId(), req.encodedKey())"));
    }

    @Test
    void logicRevalidatesMembershipAndUsesNativeMemberMenuOpenerWithLease() throws Exception {
        String logic = read("block/LoopPatternProviderProviderLogic.java");
        int start = logic.indexOf("public boolean openMemberUi(");
        int end = logic.indexOf("public List<MemberCandidate> channelMembers(", start);
        assertTrue(start >= 0 && end > start);
        String method = logic.substring(start, end);
        assertTrue(method.contains("channel.members.contains(key)"));
        assertTrue(method.contains("ExternalProviderBridge.discoverProviders(grid, host)"));
        assertTrue(method.contains("ExternalProviderBridge.resolveBlockEntity(target.owner())"));
        assertTrue(method.contains("HubMemberMenus.hasMenu(member)"));
        assertTrue(method.contains("HubMemberMenus.open(actor, host, member)"));
        assertTrue(method.contains("HubMemberLease.begin(actor, host, member)"));
        assertTrue(logic.contains("static EndpointKey address(Object owner)") || read("block/ExternalProviderBridge.java").contains("static EndpointKey address(Object owner)"));
    }

    @Test
    void leaseAndOpenerSupportNonHubAnchorWithoutChangingScreenLayout() throws Exception {
        String lease = read("hub/ui/HubMemberLease.java");
        assertTrue(lease.contains("private record Access(BlockEntity anchor, BlockEntity member, int menuId)"));
        assertTrue(lease.contains("public static void begin(ServerPlayer actor, BlockEntity anchor, BlockEntity member)"));
        assertTrue(lease.contains("validateAnchorAndMember"));
        assertTrue(lease.contains("anchor instanceof HubBlockEntity"));
        assertTrue(lease.contains("isWithinShellReach(actor.getX(), actor.getY(), actor.getZ(), lease.anchor().getBlockPos())"));
        String menus = read("hub/ui/HubMemberMenus.java");
        assertTrue(menus.contains("public final class HubMemberMenus"));
        assertTrue(menus.contains("public static boolean open(ServerPlayer actor, BlockEntity anchor, BlockEntity m)"));
        assertTrue(menus.contains("public static boolean hasMenu(BlockEntity m)"));
        String bridge = read("block/ExternalProviderBridge.java");
        assertTrue(bridge.contains("static BlockEntity resolveBlockEntity(Object owner)"));
    }
}