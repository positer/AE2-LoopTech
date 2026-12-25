package com.example.ae2lightoptimizer.crafting;

import static com.example.ae2lightoptimizer.crafting.BroadcastFamily.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class BroadcastFamilyTest {
    @Test void rejectsEveryCrossFamilyBindingEvenWithNoPatterns() {
        for (var first : values()) for (var next : values()) {
            assertEquals(first == next && first != UNKNOWN, next.canJoin(first, false, -1));
        }
    }

    @Test void patternFirstAndMemberFirstAreSymmetric() {
        var advanced = recipe("net.pedroksl.advanced_ae.common.patterns.AdvProcessingPattern");
        var factory = recipe("com.example.ae2lightoptimizer.factory.FactoryPatternDetails");
        assertTrue(ADVANCED.canJoin(UNKNOWN, true, candidates(advanced)));
        assertTrue(ADVANCED.accepts(Recipe.CRAFT));
        assertTrue(ADVANCED.accepts(Recipe.ASSEMBLY));
        assertTrue(ADVANCED.accepts(Recipe.PROCESS));
        assertTrue(ADVANCED.accepts(Recipe.ADVANCED));
        assertFalse(ADVANCED.accepts(Recipe.FACTORY));
        assertFalse(ADVANCED.accepts(Recipe.VIRTUAL));
        assertFalse(ADVANCED.accepts(Recipe.UNKNOWN));
        assertFalse(FACTORY.canJoin(UNKNOWN, true, candidates(advanced)));
        assertFalse(ADVANCED.canJoin(UNKNOWN, true, candidates(factory)));
        assertFalse(STANDARD.canJoin(ADVANCED, false, candidates(Recipe.PROCESS)));
        assertFalse(ADVANCED.canJoin(STANDARD, false, candidates(Recipe.PROCESS)));
        assertFalse(ADVANCED.canJoin(FACTORY, false, -1));
        assertFalse(FACTORY.canJoin(ADVANCED, false, -1));
        assertEquals(0, candidates(advanced) & candidates(factory));
        assertFalse(ADVANCED.accepts(factory));
        assertFalse(FACTORY.accepts(advanced));
        assertEquals(0, candidates(recipe("unknown.Custom")));
    }

    @Test void lockSurvivesOfflineAndReleaseRequiresEmptyMembership() {
        assertFalse(ADVANCED.canJoin(saved("FACTORY"), false, -1));
        assertFalse(STANDARD.canJoin(saved("future"), false, -1));
        assertTrue(STANDARD.canJoin(FACTORY, true, -1));
        assertFalse(STANDARD.canJoin(FACTORY, true, candidates(Recipe.FACTORY)));
        assertTrue(FACTORY.canJoin(saved("FACTORY"), false, candidates(Recipe.FACTORY)));
    }

    @Test void overlappingPatternSupportDoesNotMakeProvidersInterchangeable() {
        int craft = candidates(Recipe.CRAFT);
        assertTrue(STARWEB.canJoin(UNKNOWN, true, craft));
        assertFalse(STARWEB.canJoin(ASSEMBLER, false, craft));
        assertFalse(ASSEMBLER.canJoin(UNKNOWN, true, craft & candidates(Recipe.PROCESS)));
        assertTrue(STANDARD.canJoin(UNKNOWN, true, craft & candidates(Recipe.PROCESS)));
        assertFalse(VIRTUAL.accepts(Recipe.CRAFT));
    }

    @Test void exposesOnlyUnanimousAndCompleteMachineGroups() {
        assertEquals("furnace", PatternBroadcastChannels.unanimousTarget(List.of("furnace", "furnace")));
        assertNull(PatternBroadcastChannels.unanimousTarget(List.of("furnace", "press")));
        assertNull(PatternBroadcastChannels.unanimousTarget(Arrays.asList("press", null)));
        assertNull(PatternBroadcastChannels.unanimousTarget(List.of()));
    }

    @Test void searchIncludesMachineNameAndRegistryId() {
        var row = new PatternBroadcastChannels.MemberCandidate("k", "Provider", "0,0,0", "overworld",
                "", "ae2:pattern_provider", true, 0, 0, "standard", true, "熔炉", "minecraft:furnace");
        for (String query : List.of("熔炉", "FURNACE", "Provider")) {
            assertEquals(List.of(row), PatternBroadcastChannels.filterAndSort(List.of(row), query, true));
        }
    }

    @Test void localizedSearchMatchesServerMachineIds() {
        var row = new PatternBroadcastChannels.MemberCandidate("k", "Provider", "0,0,0", "overworld",
                "", "ae2:pattern_provider", true, 0, 0, "standard", true, "Furnace", "minecraft:furnace");
        assertEquals(List.of(row), PatternBroadcastChannels.filterAndSort(List.of(row), "熔炉\nminecraft:furnace", false));
    }

    @Test void builtInMachinesRequireProcessingAndSpecificModel() {
        for (var family : List.of(EMBEDDED, REGISTERED, DEDICATED)) {
            assertTrue(family.needsMachineId());
            for (var recipe : Recipe.values()) assertEquals(recipe == Recipe.PROCESS, family.accepts(recipe));
        }
        assertTrue(DEDICATED.allowsBorrow());
        assertTrue(EMBEDDED.allowsBorrow());
        assertTrue(ADVANCED.allowsBorrow());
        assertTrue(REGISTERED.allowsBorrow());
        assertFalse(UNKNOWN.allowsBorrow());
        assertEquals(DEDICATED, provider("com.appliedmoremachines.FactoryControllerBlockEntity"));
        assertEquals(DEDICATED, provider("com.appliedmoremachines.ReactorControllerBlockEntity"));
        assertEquals(DEDICATED, provider("com.appliedmoremachines.factory.FactoryCraftingProvider"));
        assertEquals(DEDICATED, provider("com.appliedmoremachines.reactor.ReactorCraftingProvider"));
        assertEquals(ADVANCED, provider("net.pedroksl.advanced_ae.common.entities.SmallAdvPatternProviderEntity"));
        assertEquals(FACTORY, provider("com.example.ae2lightoptimizer.factory.FactoryBlockEntity"));
        assertEquals(ASSEMBLER, provider("com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixPattern"));
        assertEquals(STANDARD, provider("io.github.lounode.ae2cs.common.block.entity.MirrorPatternProviderBlockEntity"));
        assertEquals(STANDARD, provider("io.github.lounode.ae2cs.common.me.part.MirrorPatternProviderPart"));
        assertEquals(STANDARD, provider("io.github.lounode.ae2cs.common.block.entity.IntegratedInterfaceBlockEntity"));
        assertEquals(STANDARD, provider("io.github.lounode.ae2cs.common.me.part.IntegratedInterfacePart"));
        assertEquals(STANDARD, provider("com.extendedae_plus.content.ae2.MirrorPatternProviderBlockEntity"));
        assertEquals(STANDARD, provider("com.fish_dan_.data_energistics.common.blockentity.patternprovider.DigitalPackagedPatternProviderBlockEntity"));
        assertEquals(STANDARD, provider("cn.dancingsnow.neoecoprototype.blockentity.trinity.SimplifyTrinityCraftingModuleBlockEntity"));
        assertEquals(STANDARD, provider("com.atir.molecularmanipulator.blockentity.MolecularAutoCrafterBlockEntity"));
        assertEquals(ASSEMBLER, provider("com.atir.molecularmanipulator.blockentity.MolecularCenterBlockEntity"));
        assertEquals(ASSEMBLER, provider("com.atir.molecularmanipulator.blockentity.MolecularManipulatorBlockEntity"));
        assertEquals(DEDICATED, provider("cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationInterfaceBlockEntity"));
        assertEquals(DEDICATED, provider("com.atir.molecularmanipulator.blockentity.MatterFabricationPatternAssemblyBlockEntity"));
        assertEquals(UNKNOWN, provider("com.lumina.ae2_gvt.blockentities.cpu.TwinStarHostBlockEntity"));
        assertEquals(UNKNOWN, provider("com.lumina.ae2_gvt.hub.TwinStarHubBlockEntity"));
        assertEquals(UNKNOWN, provider("com.lumina.ae2_gvt.blockentities.cpu.DummyTwinStarCPUBlockEntity"));
        assertEquals(Recipe.CRAFT, recipe("com.extendedae_plus.api.crafting.ScaledMolecularAssemblerPattern"));
        assertEquals(Recipe.CRAFT, recipe("com.extendedae_plus.util.crafting.StrictMolecularAssemblerPattern"));
        assertEquals(Recipe.PROCESS, recipe("cn.dancingsnow.neoecoae.crafting.ECOComponentInsensitiveProcessingPattern"));
        assertEquals(Recipe.PROCESS, recipe("cn.dancingsnow.neoecoae.grid.crafting.pattern.ECOComponentInsensitiveProcessingPattern"));
        assertEquals(Recipe.ADVANCED, recipe("com.extendedae_plus.api.crafting.ScaledProcessingPatternAdv"));
        assertEquals(Recipe.ADVANCED, recipe("cn.dancingsnow.neoecoae.integration.advanced_ae.ECOAdvancedAEPatternScaling$ScaledAdvancedPattern"));
        assertEquals(Recipe.ADVANCED, recipe("cn.dancingsnow.neoecoae.compat.advanced_ae.ECOAdvancedAEPatternScaling$ScaledAdvancedPattern"));
    }

    @Test void scopedDispatchNeverLeaksToOtherMembers() {
        Object a = new Object(), b = new Object(), pattern = new Object();
        try (var ignored = BroadcastDispatchContext.enter(a, pattern)) {
            assertTrue(BroadcastDispatchContext.allows(a, pattern));
            assertFalse(BroadcastDispatchContext.allows(b, pattern));
        }
        assertFalse(BroadcastDispatchContext.allows(a, pattern));
    }
}
