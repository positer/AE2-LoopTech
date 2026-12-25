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
    void hubNetworkAndCraftingSyncFixesAndPerformanceCaches() throws Exception {
        String hubNet = read("hub/network/HubNetwork.java");
        assertTrue(hubNet.contains("(!(n.getOwner() instanceof BlockEntity ownerBe) || ownerBe==be)"));
        assertTrue(hubNet.contains("claimed.add(n)"));
        assertTrue(hubNet.contains("alreadyConnected"));

        String crafting = read("hub/crafting/HubCrafting.java");
        assertTrue(crafting.contains("EXTENDED_ASSEMBLER"));
        assertTrue(crafting.contains("tickPlans"));
        assertTrue(crafting.contains("dispatchCursors"));
        assertTrue(crafting.contains("tickPlans.remove(h); dispatchCursors.remove(h);"));
        assertTrue(crafting.contains("staticTargets("));

        String adapters = read("hub/network/HubControllerAdapters.java");
        assertTrue(adapters.contains("BLOCK_IDS"));

        String hubCpu = read("hub/cpu/HubCpu.java");
        assertFalse(hubCpu.contains("existing.members().stream().allMatch"));
    }
}
