package com.example.ae2lightoptimizer.hub.ui;

import com.example.ae2lightoptimizer.hub.HubMethodOverloads;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class HubMultiblockCompatContractTest {
    private static class FakeNeEntity {}

    private static class FakeBaseCluster {
        public void addBlockEntity(FakeNeEntity be) {}
        public void addBlockEntity(Object rawBe) {}
    }

    private static class FakeStationCluster extends FakeBaseCluster {
        @Override
        public void addBlockEntity(Object rawBe) {}
    }

    @Test
    void ecoClusterAddOverloadPrefersMoreSpecificSubclass() throws Exception {
        Method baseNe = FakeBaseCluster.class.getMethod("addBlockEntity", FakeNeEntity.class);
        Method baseRaw = FakeBaseCluster.class.getMethod("addBlockEntity", Object.class);
        assertFalse(HubMethodOverloads.shouldPreferRawAdd(baseNe, baseRaw));

        Method stationNe = FakeStationCluster.class.getMethod("addBlockEntity", FakeNeEntity.class);
        Method stationRaw = FakeStationCluster.class.getMethod("addBlockEntity", Object.class);
        assertTrue(HubMethodOverloads.shouldPreferRawAdd(stationNe, stationRaw));

        assertFalse(HubMethodOverloads.shouldPreferRawAdd(baseNe, null));
        assertTrue(HubMethodOverloads.shouldPreferRawAdd(null, baseRaw));
    }

    @Test
    void leaseStillValidDepthGuardsAgainstNegativeUnderflow() {
        try {
            assertFalse(HubMemberLease.isWithinStillValid());
            HubMemberLease.beginStillValid();
            HubMemberLease.beginStillValid();
            assertTrue(HubMemberLease.isWithinStillValid());
            HubMemberLease.endStillValid();
            assertTrue(HubMemberLease.isWithinStillValid());
            HubMemberLease.endStillValid();
            assertFalse(HubMemberLease.isWithinStillValid());
            HubMemberLease.endStillValid();
            assertFalse(HubMemberLease.isWithinStillValid());
        } finally {
            while (HubMemberLease.isWithinStillValid()) {
                HubMemberLease.endStillValid();
            }
        }
    }

    @Test
    void mixinsJsonRegistersAllHubCompatAndLeaseMixinsWithoutAnonymousInnerClasses() throws Exception {
        Set<String> registered = new HashSet<>();
        try (var in = HubMultiblockCompatContractTest.class.getResourceAsStream("/ae2lightoptimizer.mixins.json")) {
            assertNotNull(in, "ae2lightoptimizer.mixins.json missing");
            var root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            root.getAsJsonArray("mixins").forEach(e -> registered.add(e.getAsString()));
        }

        List<String> required = List.of(
                "HubNeoEcoBlockEntityMixin",
                "HubNeoEcoCalculatorMixin",
                "HubNeoEcoStationMixin",
                "HubUselessFurnaceStructureMixin",
                "HubUselessFurnaceCoreMixin",
                "HubNativeQuantumClusterMixin",
                "HubNativeQuantumBlockEntityMixin",
                "HubMemberLeaseTickMixin",
                "HubMemberLeaseDistanceMixin",
                "HubMemberLeasePlayerMixin",
                "HubLdlibBlockUiLeaseMixin",
                "HubProviderGroupMixin",
                "HubPatternSlotFilterMixin"
        );
        for (String name : required) {
            assertTrue(registered.contains(name), "Missing mixin registration: " + name);
            assertNotNull(
                    HubMultiblockCompatContractTest.class.getResource("/com/example/ae2lightoptimizer/mixin/" + name + ".class"),
                    "Missing compiled mixin class: " + name);
            assertNull(
                    HubMultiblockCompatContractTest.class.getResource("/com/example/ae2lightoptimizer/mixin/" + name + "$1.class"),
                    "Anonymous inner class is forbidden inside Mixin: " + name);
        }
    }

    @Test
    void coreHubFiltersRemainWhitelistFreeInSource() throws Exception {
        String cpuSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/cpu/HubCpu.java"));
        assertTrue(cpuSrc.contains("isVanillaPathCpuMember"));
        assertFalse(cpuSrc.contains("OmniComputation"));
        assertFalse(cpuSrc.contains("Simplify"));

        String craftingSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/crafting/HubCrafting.java"));
        assertTrue(craftingSrc.contains("isHubManagedProvider"));
        assertFalse(craftingSrc.contains("MatterFabrication"));
        assertFalse(craftingSrc.contains("MolecularManipulator"));

        String menusSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/ui/HubMemberMenus.java"));
        assertTrue(menusSrc.contains("OPENS_UI_VIA_USE_WITHOUT_ITEM"));
        assertFalse(menusSrc.contains("OmniComputationController"));
        assertFalse(menusSrc.contains("MultiblockAlloyFurnace"));

        String ecoSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/addon/eco/HubNeoEcoMultiblock.java"));
        assertTrue(ecoSrc.contains("preferRawAdd"));
        assertFalse(ecoSrc.contains("SimplifyTrinityCluster"));
        assertFalse(ecoSrc.contains("SimplifyStorageCluster"));
    }

    @Test
    void loneQuantumClusterUsesNativeQuantumClusterWithoutSubclass() throws Exception {
        assertNull(
                HubMultiblockCompatContractTest.class.getResource("/com/example/ae2lightoptimizer/hub/quantum/HubSingleQuantumCluster.class"),
                "HubSingleQuantumCluster subclass breaks NeoForge EventBus supertype checks");

        String quantumSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/quantum/HubNativeQuantum.java"));
        assertTrue(quantumSrc.contains("new QuantumCluster("));
        assertTrue(quantumSrc.contains("isLoneCluster"));
        assertFalse(quantumSrc.contains("HubSingleQuantumCluster"));

        String clusterMixinSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/mixin/HubNativeQuantumClusterMixin.java"));
        assertTrue(clusterMixinSrc.contains("getBlockEntities"));
        assertTrue(clusterMixinSrc.contains("isCorner"));
        assertTrue(clusterMixinSrc.contains("ae2lpt$loneHubCluster"));
        assertFalse(clusterMixinSrc.contains("HubSingleQuantumCluster"));
    }

    @Test
    void wirelessBridgeCoreRegistersBothRecipesAndFullBlockContract() throws Exception {
        String coreBlockSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/omni/LoopWirelessBridgeCoreBlock.java"));
        assertFalse(coreBlockSrc.contains("extends HubBlock"));
        assertTrue(coreBlockSrc.contains("OrientationStrategies.none()"));
        assertTrue(coreBlockSrc.contains("AEItems.MEMORY_CARD"));

        String entitySrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/omni/OmniConnectorBlockEntity.java"));
        assertTrue(entitySrc.contains("isBridgeCore()"));
        assertTrue(entitySrc.contains("EnumSet.allOf(Direction.class)"));

        String hubNetSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/network/HubNetwork.java"));
        assertTrue(hubNetSrc.contains("isDirectHubOmni"));
        assertTrue(hubNetSrc.contains("isHubOmniRelay"));

        var cpuC = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/ae2lpt/models/block/integration_hub/cpu_c.json"))).getAsJsonObject();
        assertEquals("ae2lpt:block/integration_hub/placeholder_cpu_grid", cpuC.getAsJsonObject("textures").get("chip").getAsString());

        var coreModel = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/ae2lpt/models/block/loop_wireless_bridge_core.json"))).getAsJsonObject();
        assertEquals("ae2lpt:block/integration_hub/bridge_core_star", coreModel.getAsJsonObject("textures").get("chip").getAsString());

        var shaped = JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/ae2lpt/recipe/loop_wireless_bridge_core.json"))).getAsJsonObject();
        assertEquals("minecraft:crafting_shaped", shaped.get("type").getAsString());
        assertEquals("FOF", shaped.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals("ae2lpt:omnidirectional_connector", shaped.getAsJsonObject("key").getAsJsonObject("O").get("item").getAsString());
        assertEquals("ae2lpt:loop_wireless_bridge_core", shaped.getAsJsonObject("result").get("id").getAsString());

        var shapeless = JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/ae2lpt/recipe/loop_wireless_bridge_core_shapeless.json"))).getAsJsonObject();
        assertEquals("minecraft:crafting_shapeless", shapeless.get("type").getAsString());
        assertEquals(2, shapeless.getAsJsonArray("ingredients").size());
        assertEquals("ae2lpt:loop_wireless_bridge_core", shapeless.getAsJsonObject("result").get("id").getAsString());
    }

    @Test
    void hubAndOmniMenusSyncChannelIndicators() throws Exception {
        String hubNetSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/network/HubNetwork.java"));
        assertTrue(hubNetSrc.contains("record ChannelStatus"));
        assertTrue(hubNetSrc.contains("channelStatus(ServerLevel"));

        String hubMenuSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/ui/HubMenu.java"));
        assertTrue(hubMenuSrc.contains("usedChannels"));
        assertTrue(hubMenuSrc.contains("totalChannels"));

        String hubScreenSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/ui/HubScreen.java"));
        assertTrue(hubScreenSrc.contains("gui.ae2lpt.hub.summary_channels"));

        String omniMenuSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/omni/OmniConnectorMenu.java"));
        assertTrue(omniMenuSrc.contains("nodeUsedChannels"));
        assertTrue(omniMenuSrc.contains("nodeMaxChannels"));

        String omniScreenSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/client/OmniConnectorScreen.java"));
        assertTrue(omniScreenSrc.contains("gui.ae2lpt.omni.selected_channels"));
        assertTrue(omniScreenSrc.contains("gui.ae2lpt.omni.entry_tooltip"));

        for (String lang : List.of("en_us.json", "zh_cn.json")) {
            var hubLang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/ae2lpt_hub/lang/" + lang))).getAsJsonObject();
            assertTrue(hubLang.has("gui.ae2lpt.hub.summary_channels"));
            var omniLang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/ae2lpt/lang/" + lang))).getAsJsonObject();
            assertTrue(omniLang.has("gui.ae2lpt.omni.selected_channels"));
            assertTrue(omniLang.has("gui.ae2lpt.omni.entry_tooltip"));
        }
    }

    @Test
    void genericUiDetectionSupportsOpenGuiAndLeaseGuardsReentry() throws Exception {
        String menusSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/ui/HubMemberMenus.java"));
        assertTrue(menusSrc.contains("\"openGui\".equals(methodName)"));
        assertTrue(menusSrc.contains("isTraceableOwner"));
        assertFalse(menusSrc.contains("StarComputationInteraction"));
        int useIdx = menusSrc.indexOf("if (opensUiViaUseWithoutItem(m))");
        int providerIdx = menusSrc.indexOf("actor.openMenu(provider");
        assertTrue(useIdx > 0 && providerIdx > useIdx, "useWithoutItem must precede MenuProvider fallback");

        String leaseSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/ui/HubMemberLease.java"));
        assertTrue(leaseSrc.contains("RESOLVING"));
        assertTrue(leaseSrc.contains("ACTIVE.containsKey(player)"));

        String addonsSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/addon/HubAddons.java"));
        assertTrue(addonsSrc.contains("TileAssemblerMatrixFunction"));
        assertFalse(addonsSrc.contains("MolecularCore"));
        assertFalse(addonsSrc.contains("OmniSequence"));

        String starMixinSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/mixin/HubStarOrreryMixin.java"));
        assertTrue(starMixinSrc.contains("target <= 3"));
        assertTrue(starMixinSrc.contains("autoBuild()Z"));
        assertNull(
                HubMultiblockCompatContractTest.class.getResource("/com/example/ae2lightoptimizer/mixin/HubStarOrreryMixin$1.class"),
                "Anonymous inner class is forbidden inside Mixin: HubStarOrreryMixin");
    }

    @Test
    void channelValidationAndMembershipOrderingRemainSafeAcrossHubs() throws Exception {
        String channelNodeMixin = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/mixin/HubChannelNodeMixin.java"));
        assertTrue(channelNodeMixin.contains("@Shadow private java.util.EnumSet<GridFlags> flags;"));
        assertTrue(channelNodeMixin.contains("!flags.contains(GridFlags.REQUIRE_CHANNEL)"));

        String hubNetSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/network/HubNetwork.java"));
        assertTrue(hubNetSrc.contains("enum ChannelHealth"));
        assertTrue(hubNetSrc.contains("hasCompetingController("));
        assertTrue(hubNetSrc.contains("IGridConnectedBlockEntity"));
        int putIdx = hubNetSrc.indexOf("joined.put(n,this);");
        int connIdx = hubNetSrc.indexOf("GridHelper.createConnection(trunk.getNode(),n)");
        assertTrue(putIdx > 0 && connIdx > putIdx, "joined.put must precede createConnection");
        assertTrue(hubNetSrc.contains("(dirty || boundChanged)"));

        String hubMenuSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/ui/HubMenu.java"));
        assertTrue(hubMenuSrc.contains("channelState"));
        String hubScreenSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/ui/HubScreen.java"));
        assertTrue(hubScreenSrc.contains("gui.ae2lpt.hub.summary_channels_conflict"));
        assertTrue(hubScreenSrc.contains("gui.ae2lpt.hub.summary_channels_offline"));

        for (String lang : List.of("en_us.json", "zh_cn.json")) {
            var hubLang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/ae2lpt_hub/lang/" + lang))).getAsJsonObject();
            assertTrue(hubLang.has("gui.ae2lpt.hub.summary_channels_conflict"));
            assertTrue(hubLang.has("gui.ae2lpt.hub.summary_channels_offline"));
        }
    }

    @Test
    void sharedCpuAndAmplifierArbitrationReplacesEarlyClassNameRejections() throws Exception {
        String quantumSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/addon/HubQuantum.java"));
        assertFalse(quantumSrc.contains("TianshuSupercomputerControllerBlockEntity"));
        assertTrue(quantumSrc.contains("HubCpu.registerExternalCandidate"));
        assertTrue(quantumSrc.contains("HubCpu.tryUpgradeExternal"));

        String tianshuSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/addon/tianshu/HubTianshu.java"));
        assertFalse(tianshuSrc.contains("AdvCraftingBlockEntity"));
        assertTrue(tianshuSrc.contains("HubCpu.registerExternalCandidate"));
        assertTrue(tianshuSrc.contains("HubLightningAmplifiers.resolve"));
        assertTrue(tianshuSrc.contains("mount.parts.componentSet.contains(pos)"));

        String matrixSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/addon/matrix/HubMatterMatrix.java"));
        assertFalse(matrixSrc.contains("hasCpuOwner"));
        assertFalse(matrixSrc.contains("TianshuSupercomputerControllerBlockEntity"));
        assertTrue(matrixSrc.contains("HubLightningAmplifiers.resolve"));

        String hubCpuSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/cpu/HubCpu.java"));
        assertTrue(hubCpuSrc.contains("HubSharedPartArbitration.resolveCpuLeaseOwner"));
        assertTrue(hubCpuSrc.contains("externalOwner("));
    }

    @Test
    void ae2mmMixinsAndMekBorrowContractsStayValid() throws Exception {
        Set<String> registered = new HashSet<>();
        try (var in = HubMultiblockCompatContractTest.class.getResourceAsStream("/ae2lightoptimizer.mixins.json")) {
            assertNotNull(in, "ae2lightoptimizer.mixins.json missing");
            var root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            root.getAsJsonArray("mixins").forEach(e -> registered.add(e.getAsString()));
        }

        List<String> ae2mmMixins = List.of(
                "ae2mm.Ae2mmHubFactoryStructuresMixin",
                "ae2mm.Ae2mmHubFactoryControllerMixin",
                "ae2mm.Ae2mmHubFactoryUpgradeCardsMixin",
                "ae2mm.Ae2mmHubFactoryProcessorMixin",
                "ae2mm.Ae2mmHubFactoryTiersMixin",
                "ae2mm.Ae2mmHubReactorStructuresMixin",
                "ae2mm.Ae2mmHubReactorUpgradeCardsMixin",
                "ae2mm.Ae2mmHubReactorProcessorMixin",
                "ae2mm.Ae2mmHubEnergyOpsMixin",
                "ae2mm.Ae2mmHubTowerOpsMixin",
                "ae2mm.Ae2mmHubMysticOpsMixin",
                "ae2mm.Ae2mmHubDisplayEntityMixin",
                "ae2mm.Ae2mmHubChunksMixin",
                "ae2mm.Ae2mmBroadcastTowerMixin",
                "ae2mm.Ae2mmBroadcastMysticMixin"
        );
        for (String name : ae2mmMixins) {
            assertTrue(registered.contains(name), "Missing AE2MM mixin registration: " + name);
            String res = "/com/example/ae2lightoptimizer/mixin/" + name.replace('.', '/') + ".class";
            assertNotNull(HubMultiblockCompatContractTest.class.getResource(res), "Missing compiled mixin class: " + name);
            assertNull(
                    HubMultiblockCompatContractTest.class.getResource(res.replace(".class", "$1.class")),
                    "Anonymous inner class is forbidden inside Mixin: " + name);
        }

        String pluginSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/compat/OptionalCompatMixinPlugin.java"));
        assertTrue(pluginSrc.contains("\"com.appliedmoremachines.\""));

        String bridgeSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/block/ExternalProviderBridge.java"));
        assertTrue(bridgeSrc.contains("tryBorrowMekSupport"));
        assertTrue(bridgeSrc.contains("isMekOutputInterface"));
        assertFalse(bridgeSrc.contains("family == BroadcastFamily.REGISTERED"));

        String logicSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/block/LoopPatternProviderProviderLogic.java"));
        assertFalse(logicSrc.contains("family == BroadcastFamily.REGISTERED"));
    }
}
