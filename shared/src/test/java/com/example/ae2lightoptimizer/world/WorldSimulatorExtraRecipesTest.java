package com.example.ae2lightoptimizer.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

final class WorldSimulatorExtraRecipesTest {
    @Test
    void rawGooOutputsGiveFourRawAndOtherOutputsKeepTheirBlock() {
        Map<String, String> raw = Map.of(
                "justdirethings:raw_ferricore_ore", "justdirethings:raw_ferricore",
                "justdirethings:raw_blazegold_ore", "justdirethings:raw_blazegold",
                "justdirethings:raw_celestigem_ore", "justdirethings:celestigem",
                "justdirethings:raw_eclipsealloy_ore", "justdirethings:raw_eclipsealloy",
                "justdirethings:raw_coal_t1_ore", "justdirethings:coal_t1",
                "justdirethings:raw_coal_t2_ore", "justdirethings:coal_t2",
                "justdirethings:raw_coal_t3_ore", "justdirethings:coal_t3",
                "justdirethings:raw_coal_t4_ore", "justdirethings:coal_t4");
        raw.forEach((block, item) -> {
            var output = WorldSimulatorExtraRecipes.gooOutput(block);
            assertEquals(item, output.itemId());
            assertEquals(4, output.count());
        });
        for (String block : List.of("justdirethings:portal_fluid_block",
                "justdirethings:refined_t2_fluid_block", "justdirethings:time_crystal_budding_block")) {
            var output = WorldSimulatorExtraRecipes.gooOutput(block);
            assertEquals(block, output.itemId());
            assertEquals(1, output.count());
        }
    }

    @Test
    void injectedGooOutputsDynamicallyResolveRegisteredRawDrops() {
        var rawIron = WorldSimulatorExtraRecipes.gooOutput("minecraft:iron_ore",
                id -> id.equals("minecraft:raw_iron"));
        assertEquals("minecraft:raw_iron", rawIron.itemId());
        assertEquals(4, rawIron.count());
        var deepslateIron = WorldSimulatorExtraRecipes.gooOutput("minecraft:deepslate_iron_ore",
                id -> id.equals("minecraft:raw_iron"));
        assertEquals("minecraft:raw_iron", deepslateIron.itemId());
        assertEquals(4, deepslateIron.count());
        var rawOreBlock = WorldSimulatorExtraRecipes.gooOutput("examplemod:raw_osmium_ore",
                id -> id.equals("examplemod:raw_osmium"));
        assertEquals("examplemod:raw_osmium", rawOreBlock.itemId());
        assertEquals(4, rawOreBlock.count());
        var rawBlock = WorldSimulatorExtraRecipes.gooOutput("examplemod:raw_osmium_block",
                id -> id.equals("examplemod:raw_osmium"));
        assertEquals("examplemod:raw_osmium", rawBlock.itemId());
        assertEquals(4, rawBlock.count());
        var plainOre = WorldSimulatorExtraRecipes.gooOutput("examplemod:osmium_ore",
                id -> id.equals("examplemod:raw_osmium"));
        assertEquals("examplemod:raw_osmium", plainOre.itemId());
        assertEquals(4, plainOre.count());
        var unknown = WorldSimulatorExtraRecipes.gooOutput("examplemod:mystery_ore", id -> false);
        assertEquals("examplemod:mystery_ore", unknown.itemId());
        assertEquals(1, unknown.count());
        // The explicit JDT table wins over generic naming for historically renamed drops.
        assertEquals("justdirethings:celestigem",
                WorldSimulatorExtraRecipes.gooOutput("justdirethings:raw_celestigem_ore", id -> false).itemId());
        assertEquals("justdirethings:coal_t3",
                WorldSimulatorExtraRecipes.gooOutput("justdirethings:raw_coal_t3_ore", id -> false).itemId());
    }

    @Test
    void recipeTypeNamesAreRecipeTypeIdsAndNotSerializerIds() {
        assertTrue(WorldSimulatorExtraRecipes.isGooSpreadType("justdirethings:goospreadrecipe"));
        assertTrue(WorldSimulatorExtraRecipes.isGooSpreadType("justdirethings:goospreadrecipe_tag"));
        assertFalse(WorldSimulatorExtraRecipes.isGooSpreadType("justdirethings:goospread"));
        assertFalse(WorldSimulatorExtraRecipes.isGooSpreadType("justdirethings:goospread_tag"));
    }

    @Test
    void normalGooRequiresItsOwnTierFoodAndSupportsHigherTierCatalysts() {
        var tier1 = WorldSimulatorExtraRecipes.gooCatalysts(1, false);
        assertEquals(List.of(1, 2, 3, 4), tier1.stream().map(c -> c.tier()).toList());
        assertEquals(List.of("justdirethings:gooblock_tier1", "justdirethings:gooblock_tier2",
                "justdirethings:gooblock_tier3", "justdirethings:gooblock_tier4"),
                tier1.stream().map(c -> c.itemId()).toList());
        assertFalse(tier1.stream().anyMatch(c -> c.consumesEntropy()));
        assertEquals(List.of(2, 3, 4), WorldSimulatorExtraRecipes.gooCatalysts(2, false).stream().map(c -> c.tier()).toList());
        assertEquals(List.of(4), WorldSimulatorExtraRecipes.gooCatalysts(4, false).stream().map(c -> c.tier()).toList());
        assertEquals(List.of(1, 2, 3, 4), WorldSimulatorExtraRecipes.gooCatalysts(0, false).stream().map(c -> c.tier()).toList());
        assertEquals(List.of(1, 2, 3, 4), WorldSimulatorExtraRecipes.gooCatalysts(-5, false).stream().map(c -> c.tier()).toList());
        assertTrue(WorldSimulatorExtraRecipes.gooCatalysts(5, false).isEmpty());
        assertEquals("justdirethings:goo_revive_tier_1", WorldSimulatorExtraRecipes.gooFoodTag(1));
        assertEquals("justdirethings:goo_revive_tier_4", WorldSimulatorExtraRecipes.gooFoodTag(4));
        assertEquals("justdirethings:goo_revive_tier_2",
                WorldSimulatorExtraRecipes.gooFoodTag(WorldSimulatorExtraRecipes.gooCatalysts(2, false).get(0).tier()));
    }

    @Test
    void feGooReplacesFeWithTenMillibucketsAndReachesTierFive() {
        assertEquals(10, WorldSimulatorExtraRecipes.ENTROPY_PER_FE_GOO);
        var tier1 = WorldSimulatorExtraRecipes.gooCatalysts(1, true);
        assertEquals(List.of(1, 2, 3, 4, 5), tier1.stream().map(c -> c.tier()).toList());
        assertEquals(List.of("justdynathings:charged_primogel_goo", "justdynathings:charged_blazebloom_goo",
                "justdynathings:charged_voidshimmer_goo", "justdynathings:charged_shadowpulse_goo",
                "justdynathings:energized_goo"),
                tier1.stream().map(c -> c.itemId()).toList());
        assertTrue(tier1.stream().allMatch(c -> c.consumesEntropy()));
        assertEquals(List.of(5), WorldSimulatorExtraRecipes.gooCatalysts(5, true).stream().map(c -> c.tier()).toList());
        assertEquals(List.of(1, 2, 3, 4, 5), WorldSimulatorExtraRecipes.gooCatalysts(0, true).stream().map(c -> c.tier()).toList());
        assertTrue(WorldSimulatorExtraRecipes.gooCatalysts(6, true).isEmpty());
    }

    @Test
    void fairFluidBudgetsSplitSharedWaterWithoutStarvingLaterRecipes() {
        assertArrayEquals(new int[]{4000, 4000},
                WorldSimulatorExtraRecipes.fairFluidBudgets(8000, List.of(1000, 1000), List.of(8, 8)));
        assertArrayEquals(new int[]{3000, 3000, 2000},
                WorldSimulatorExtraRecipes.fairFluidBudgets(8000, List.of(1000, 1000, 1000), List.of(8, 8, 8)));
        assertArrayEquals(new int[]{1000, 4000, 3000},
                WorldSimulatorExtraRecipes.fairFluidBudgets(8000,
                        List.of(1000, 1000, 1000), List.of(1, 8, 8)));
        assertArrayEquals(new int[]{8000, 8000},
                WorldSimulatorExtraRecipes.fairFluidBudgets(20000, List.of(1000, 1000), List.of(8, 8)));
        assertArrayEquals(new int[]{0, 1000},
                WorldSimulatorExtraRecipes.fairFluidBudgets(1000, List.of(1000, 100), List.of(8, 20)));
        assertArrayEquals(new int[]{0},
                WorldSimulatorExtraRecipes.fairFluidBudgets(500, List.of(1000), List.of(8)));
        assertArrayEquals(new int[]{0}, WorldSimulatorExtraRecipes.fairFluidBudgets(0, List.of(1000), List.of(8)));
        assertTrue(WorldSimulatorExtraRecipes.fairFluidBudgets(8000, List.of(), List.of()).length == 0);
    }

    @Test
    void concreteSolidificationCoversEveryDyeColorOneToOne() {
        var colors = WorldSimulatorExtraRecipes.CONCRETE_COLORS;
        assertEquals(16, colors.size());
        assertEquals(16, Set.copyOf(colors).size());
        assertEquals(Set.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
                "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"), Set.copyOf(colors));
        assertEquals(1000, WorldSimulatorExtraRecipes.CONCRETE_WATER_MB);
        for (String color : colors) {
            assertEquals("minecraft:" + color + "_concrete_powder", WorldSimulatorExtraRecipes.concretePowderItem(color));
            assertEquals("minecraft:" + color + "_concrete", WorldSimulatorExtraRecipes.concreteItem(color));
            assertEquals("ae2lpt:concrete_solidification/" + color, WorldSimulatorExtraRecipes.concreteRecipeId(color));
        }
        var costs = java.util.Collections.nCopies(16, 1000);
        var units = java.util.Collections.nCopies(16, 1);
        int[] budgets = WorldSimulatorExtraRecipes.fairFluidBudgets(8000, costs, units);
        for (int i = 0; i < budgets.length; i++) assertEquals(i < 8 ? 1000 : 0, budgets[i]);
    }

    @Test
    void everyCompatibilityMatrixBuddingFamilyMapsToItsMatureClusterDrop() {
        Map<String, String> expected = Map.of(
                "ae2_quartz", "ae2:certus_quartz_crystal",
                "extendedae_entro", "extendedae:entro_crystal",
                "extendedae_plus_lattra", "extendedae_plus:lattra_crystal",
                "ae2lt_overload", "ae2lt:overload_crystal",
                "neoecoae_energized", "neoecoae:energized_crystal",
                "neoecoprototype_grette", "neoecoprototype:grette_crystal",
                "molecularmanipulator_star_marrow", "molecularmanipulator:star_marrow_crystal",
                "ae2_gvt_paradox", "ae2_gvt:paradox_crystal",
                "data_energistics_data", "data_energistics:data_dust");
        assertEquals(expected, WorldSimulatorExtraRecipes.crystalFamilies().stream()
                .collect(Collectors.toMap(WorldSimulatorExtraRecipes.CrystalFamily::key,
                        WorldSimulatorExtraRecipes.CrystalFamily::outputItemId)));
        Map<String, Integer> expectedCounts = Map.of(
                "ae2_quartz", 4,
                "extendedae_entro", 4,
                "extendedae_plus_lattra", 4,
                "ae2lt_overload", 4,
                "neoecoae_energized", 4,
                "neoecoprototype_grette", 2,
                "molecularmanipulator_star_marrow", 3,
                "ae2_gvt_paradox", 1,
                "data_energistics_data", 1);
        assertEquals(expectedCounts, WorldSimulatorExtraRecipes.crystalFamilies().stream()
                .collect(Collectors.toMap(WorldSimulatorExtraRecipes.CrystalFamily::key,
                        WorldSimulatorExtraRecipes.CrystalFamily::outputCount)));
        assertTrue(WorldSimulatorExtraRecipes.crystalFamilies().stream()
                .noneMatch(family -> family.outputItemId().endsWith("_cluster")));
        assertEquals(1000, WorldSimulatorExtraRecipes.WATER_PER_CRYSTAL_GROWTH);
        List<String> budding = List.of(
                "ae2:flawless_budding_quartz", "ae2:flawed_budding_quartz",
                "ae2:chipped_budding_quartz", "ae2:damaged_budding_quartz",
                "extendedae:entro_budding_fully", "extendedae:entro_budding_mostly",
                "extendedae:entro_budding_half", "extendedae:entro_budding_hardly",
                "extendedae_plus:lattra_budding_fully", "extendedae_plus:lattra_budding_mostly",
                "extendedae_plus:lattra_budding_half", "extendedae_plus:lattra_budding_hardly",
                "ae2lt:flawless_budding_overload_crystal", "ae2lt:flawed_budding_overload_crystal",
                "ae2lt:cracked_budding_overload_crystal", "ae2lt:damaged_budding_overload_crystal",
                "neoecoae:flawless_budding_energized_crystal", "neoecoae:flawed_budding_energized_crystal",
                "neoecoae:chipped_budding_energized_crystal", "neoecoae:damaged_budding_energized_crystal",
                "neoecoprototype:flawless_budding_grette", "neoecoprototype:flawed_budding_grette",
                "neoecoprototype:chipped_budding_grette", "neoecoprototype:damaged_budding_grette",
                "molecularmanipulator:flawless_star_marrow_parent_rock",
                "molecularmanipulator:flawed_star_marrow_parent_rock",
                "molecularmanipulator:damaged_star_marrow_parent_rock",
                "molecularmanipulator:heavily_damaged_star_marrow_parent_rock",
                "ae2_gvt:almost_flawless_budding_paradox", "ae2_gvt:flawed_budding_paradox",
                "ae2_gvt:chipped_budding_paradox", "ae2_gvt:damaged_budding_paradox",
                "data_energistics:budding_data_crystal_1", "data_energistics:budding_data_crystal_2",
                "data_energistics:budding_data_crystal_3", "data_energistics:budding_data_crystal_4");
        assertEquals(36, budding.size());
        assertEquals(36, budding.stream().distinct().count());
        Set<String> found = budding.stream().map(WorldSimulatorExtraRecipes::crystalFamily)
                .peek(f -> assertNotNull(f)).map(WorldSimulatorExtraRecipes.CrystalFamily::key)
                .collect(Collectors.toSet());
        assertEquals(expected.keySet(), found);
        for (String block : budding) {
            var family = WorldSimulatorExtraRecipes.crystalFamily(block);
            assertEquals(expected.get(family.key()), family.outputItemId());
            assertEquals(expectedCounts.get(family.key()), family.outputCount());
        }
        assertNull(WorldSimulatorExtraRecipes.crystalFamily("data_energistics:budding_data_crystal_0"));
        assertNull(WorldSimulatorExtraRecipes.crystalFamily("data_energistics:deactivated_budding_data_crystal"));
        assertNull(WorldSimulatorExtraRecipes.crystalFamily("ae2:quartz_block"));
        assertNull(WorldSimulatorExtraRecipes.crystalFamily("other:flawless_budding_quartz"));
        assertNull(WorldSimulatorExtraRecipes.crystalFamily(null));
    }

    @Test
    void allNineBuddingFamiliesHaveCompleteDegradationChainsAndFlawlessSet() {
        List<String> flawless = List.of(
                "ae2:flawless_budding_quartz",
                "extendedae:entro_budding_fully",
                "extendedae_plus:lattra_budding_fully",
                "ae2lt:flawless_budding_overload_crystal",
                "neoecoae:flawless_budding_energized_crystal",
                "neoecoprototype:flawless_budding_grette",
                "molecularmanipulator:flawless_star_marrow_parent_rock",
                "ae2_gvt:almost_flawless_budding_paradox",
                "data_energistics:budding_data_crystal_4");
        for (String id : flawless) {
            assertTrue(WorldSimulatorExtraRecipes.isFlawlessBudding(id), "Expected flawless: " + id);
        }
        assertFalse(WorldSimulatorExtraRecipes.isFlawlessBudding("data_energistics:budding_data_crystal_3"));
        assertFalse(WorldSimulatorExtraRecipes.isFlawlessBudding("ae2:flawed_budding_quartz"));
        assertFalse(WorldSimulatorExtraRecipes.isFlawlessBudding(null));

        Map<String, String> terminal = Map.of(
                "ae2:flawless_budding_quartz", "ae2:quartz_block",
                "extendedae:entro_budding_fully", "extendedae:entro_block",
                "extendedae_plus:lattra_budding_fully", "extendedae_plus:lattra_crystal_block",
                "ae2lt:flawless_budding_overload_crystal", "ae2lt:overload_crystal_block",
                "neoecoae:flawless_budding_energized_crystal", "neoecoae:energized_crystal_block",
                "neoecoprototype:flawless_budding_grette", "neoecoprototype:grette_crystal_block",
                "molecularmanipulator:flawless_star_marrow_parent_rock", "molecularmanipulator:star_marrow_crystal_block",
                "ae2_gvt:almost_flawless_budding_paradox", "ae2_gvt:paradox_block",
                "data_energistics:budding_data_crystal_4", "data_energistics:budding_data_crystal_0");
        terminal.forEach((start, expectedEnd) -> {
            String cur = start;
            for (int step = 0; step < 4; step++) {
                String next = WorldSimulatorExtraRecipes.degradedBlockId(cur);
                assertNotNull(next, "Missing degradation step from " + cur);
                cur = next;
            }
            assertEquals(expectedEnd, cur, "Wrong terminal block for " + start);
            assertNull(WorldSimulatorExtraRecipes.degradedBlockId(cur), "Terminal block must stop degrading: " + cur);
            assertNull(WorldSimulatorExtraRecipes.crystalFamily(cur), "Terminal block must not be budding: " + cur);
        });
    }
}
