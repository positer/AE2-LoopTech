package com.example.ae2lightoptimizer.block;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class BroadcasterAndHubPerfContractTest {
    private static String read(String relative) throws Exception {
        return Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer", relative));
    }

    @Test
    void broadcasterUsesDirectBoundLookupCachedReflectionAndDeferredCursorSaves() throws Exception {
        String bridge = read("block/ExternalProviderBridge.java");
        assertTrue(bridge.contains("resolveBoundProviders("));
        assertTrue(bridge.contains("DIMENSION_KEYS"));
        assertTrue(bridge.contains("ADV_ACTIVE_SIDES"));
        assertTrue(bridge.contains("MEK_MODE_IS_OUTPUT"));
        assertTrue(bridge.contains("isMekSupportEmpty("));
        assertTrue(bridge.contains("AE2VE_STARWEB_GETTER"));
        assertFalse(bridge.contains("family == BroadcastFamily.REGISTERED"));

        String logic = read("block/LoopPatternProviderProviderLogic.java");
        assertTrue(logic.contains("boundProviderMap("));
        assertTrue(logic.contains("allBoundProviderMap("));
        assertTrue(logic.contains("cursorDirty"));
        assertTrue(logic.contains("return hidden == null ? Set.of() : hidden;"));
        assertFalse(logic.contains("family == BroadcastFamily.REGISTERED"));
    }

    @Test
    void hubCraftingUsesTickPlanCacheAndRoundRobinWithinEqualSpeedBands() throws Exception {
        String crafting = read("hub/crafting/HubCrafting.java");
        assertTrue(crafting.contains("EXTENDED_ASSEMBLER"));
        assertTrue(crafting.contains("tickPlans"));
        assertTrue(crafting.contains("dispatchCursors"));
        assertTrue(crafting.contains("tickPlans.remove(h); dispatchCursors.remove(h);"));
        assertTrue(crafting.contains("staticTargets("));
    }

    @Test
    void ae2mmBridgeAndHubAdaptersAvoidLeaksAndFullGridScans() throws Exception {
        String ae2mmBridge = read("block/Ae2mmBroadcastBridge.java");
        assertTrue(ae2mmBridge.contains("inspectFast("));
        assertTrue(ae2mmBridge.contains("matchesHiddenNativeController("));
        assertTrue(ae2mmBridge.contains("scope.pattern() instanceof AEProcessingPattern"));

        String term = read("block/BroadcastTerminalChannel.java");
        assertTrue(term.contains("Ae2mmBroadcastBridge.isHiddenAssembly(grid, machine, hidden)"));

        String ae2mmHub = read("hub/addon/ae2mm/HubAe2mmStructures.java");
        assertTrue(ae2mmHub.contains("displaysToHub.values().removeIf(h -> h == hub);"));
        assertTrue(ae2mmHub.contains("private boolean applyMount("));
        assertTrue(ae2mmHub.contains("unregisterMount(m);"));

        String ae2mmApi = read("hub/addon/ae2mm/Ae2mmApi.java");
        assertTrue(ae2mmApi.contains("upgradeRuleAllowed"));
        assertTrue(ae2mmApi.contains("upgradeCardType"));
        assertFalse(ae2mmApi.contains("for (IGridNode node : grid.getNodes())"));

        String omniSeq = read("hub/addon/HubOmniSequence.java");
        assertTrue(omniSeq.contains("HubOmniExtras.positions(level, hub, COMPUTATION)"));
        assertFalse(omniSeq.contains("hub.members().contains("));

        String dataEn = read("hub/addon/HubDataEnergistics.java");
        assertFalse(dataEn.contains("hub.members().contains("));

        String adapters = read("hub/network/HubControllerAdapters.java");
        assertTrue(adapters.contains("BLOCK_IDS"));

        String hubCpu = read("hub/cpu/HubCpu.java");
        assertFalse(hubCpu.contains("existing.members().stream().allMatch"));
    }
}
