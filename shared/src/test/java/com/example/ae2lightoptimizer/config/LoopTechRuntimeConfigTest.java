package com.example.ae2lightoptimizer.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

final class LoopTechRuntimeConfigTest {
    @AfterEach
    void resetConfig() {
        LoopTechRuntimeConfig.reset();
    }

    @Test
    void defaultsMatchBalancedPackExpectations() {
        LoopTechRuntimeConfig.reset();
        assertEquals(63, LoopTechRuntimeConfig.storage().megaTierAggregateMultiplier());
        assertTrue(LoopTechRuntimeConfig.storage().megaTierUnlimitedTypes());
        assertTrue(LoopTechRuntimeConfig.componentRecipes().enableDynamicLoopComponentRecipes());
        assertEquals(3, LoopTechRuntimeConfig.hubBounds().minSize());
        assertEquals(13, LoopTechRuntimeConfig.hubBounds().maxSize());
        assertEquals(1, LoopTechRuntimeConfig.recrystallizer().ancientDebrisYield());
        assertFalse(LoopTechRuntimeConfig.recrystallizer().ancientDebrisConsumesInput());
        assertEquals(65_536, LoopTechRuntimeConfig.ripper().nativeToolOpsPerTick());
        assertEquals(0, LoopTechRuntimeConfig.ripper().nativeToolMaxTickMillis());
        assertEquals(2, LoopTechRuntimeConfig.channels().optimizerChannelMultiplier());
        assertEquals(192, LoopTechRuntimeConfig.channels().loopControllerBaseChannels());
        assertTrue(LoopTechRuntimeConfig.loot().mysteriousCubeLoopCrystalEnabled());
        assertEquals(1, LoopTechRuntimeConfig.loot().mysteriousCubeLoopCrystalCount());
        assertTrue(LoopTechRuntimeConfig.hubBypass().allowExternalBlueprintBypass());
        assertEquals(0.0, LoopTechRuntimeConfig.worldSimulator().energyPerCycleAe());
        assertEquals(1.0, LoopTechRuntimeConfig.worldSimulator().crystalGrowth().outputChance());
        assertEquals(1.0, LoopTechRuntimeConfig.worldSimulator().crystalGrowth().outputMultiplier());
        assertFalse(LoopTechRuntimeConfig.worldSimulator().crystalGrowth().degradeEnabled());
        assertEquals(0.10, LoopTechRuntimeConfig.worldSimulator().crystalGrowth().degradeChance());
        assertFalse(LoopTechRuntimeConfig.worldSimulator().crystalGrowth().flawlessCanDegrade());
        assertEquals(LoopTechRuntimeConfig.DegradeMode.STEP_DOWN,
                LoopTechRuntimeConfig.worldSimulator().crystalGrowth().degradeMode());
        assertEquals(10, LoopTechRuntimeConfig.HUB_BYPASS_MOD_IDS.size());
    }

    @Test
    void excludedRecipePatternsSupportExactAndNamespaceWildcard() {
        var cfg = new LoopTechRuntimeConfig.LoopComponentRecipeConfig(
                true, List.of("extendedae:*", "ae2:transform/foo"));
        assertTrue(cfg.isExcluded("extendedae:silicon_press"));
        assertTrue(cfg.isExcluded("extendedae:a/b/c"));
        assertFalse(cfg.isExcluded("extendedae_plus:foo"));
        assertTrue(cfg.isExcluded("ae2:transform/foo"));
        assertFalse(cfg.isExcluded("ae2:transform/bar"));
        assertFalse(cfg.isExcluded(""));
        assertFalse(cfg.isExcluded(null));
    }

    @Test
    void hubBypassGlobalAndPerModSwitchesBehaveCorrectly() {
        var perModOff = new LoopTechRuntimeConfig.HubBypassConfig(
                true, Map.of("extendedae", false, "ae2lt", true));
        assertFalse(perModOff.allows("extendedae"));
        assertTrue(perModOff.allows("ae2lt"));
        assertTrue(perModOff.allows("neoecoae"));

        var globalOff = new LoopTechRuntimeConfig.HubBypassConfig(
                false, Map.of("extendedae", true, "ae2lt", true));
        assertFalse(globalOff.allows("extendedae"));
        assertFalse(globalOff.allows("ae2lt"));
        assertFalse(globalOff.allows(""));
    }

    @Test
    void valuesAreClampedAndRevisionIncrementsOnUpdates() {
        long before = LoopTechRuntimeConfig.revision();
        var clamped = new LoopTechRuntimeConfig.Snapshot(
                new LoopTechRuntimeConfig.LoopStorageConfig(999, false),
                null,
                new LoopTechRuntimeConfig.HubBoundsConfig(1, 99),
                new LoopTechRuntimeConfig.LoopTickerConfig(false, 0, 99, false, 0, Double.NaN, -5),
                new LoopTechRuntimeConfig.EntropyGeneratorConfig(-1.0, 0, false, 0),
                new LoopTechRuntimeConfig.RecrystallizerConfig(true, true, 0, 99999, true, false, 0, false, 999),
                new LoopTechRuntimeConfig.RipperConfig(-10, -2, false, -1),
                new LoopTechRuntimeConfig.ChannelConfig(0, -100, false),
                new LoopTechRuntimeConfig.LootConfig(false, -3),
                null
        );
        LoopTechRuntimeConfig.update(clamped);
        assertTrue(LoopTechRuntimeConfig.revision() > before);
        assertEquals(63, LoopTechRuntimeConfig.storage().megaTierAggregateMultiplier());
        assertEquals(3, LoopTechRuntimeConfig.hubBounds().minSize());
        assertEquals(13, LoopTechRuntimeConfig.hubBounds().maxSize());
        assertEquals(1, LoopTechRuntimeConfig.loopTicker().baseRateCap());
        assertEquals(4, LoopTechRuntimeConfig.loopTicker().maxSpeedCards());
        assertEquals(1, LoopTechRuntimeConfig.loopTicker().cascadeWorkLimit());
        assertEquals(0.0, LoopTechRuntimeConfig.loopTicker().energyPerAdvanceAe());
        assertEquals(0, LoopTechRuntimeConfig.loopTicker().entropyPerAdvanceMb());
        assertEquals(0.0, LoopTechRuntimeConfig.entropyGenerator().outputMultiplier());
        assertEquals(1, LoopTechRuntimeConfig.entropyGenerator().fuelPerTickMb());
        assertEquals(1, LoopTechRuntimeConfig.entropyGenerator().loopCardOutputDivisor());
        assertEquals(1, LoopTechRuntimeConfig.recrystallizer().ancientDebrisYield());
        assertEquals(8000, LoopTechRuntimeConfig.recrystallizer().ancientDebrisEntropyMb());
        assertEquals(64, LoopTechRuntimeConfig.recrystallizer().worldSingularityYield());
        assertEquals(0, LoopTechRuntimeConfig.ripper().nativeToolOpsPerTick());
        assertEquals(0, LoopTechRuntimeConfig.ripper().nativeToolMaxTickMillis());
        assertEquals(1, LoopTechRuntimeConfig.channels().optimizerChannelMultiplier());
        assertEquals(0, LoopTechRuntimeConfig.channels().loopControllerBaseChannels());
        assertEquals(0, LoopTechRuntimeConfig.loot().mysteriousCubeLoopCrystalCount());

        long mid = LoopTechRuntimeConfig.revision();
        LoopTechRuntimeConfig.updateWorldSimulator(new LoopTechRuntimeConfig.WorldSimulatorConfig(
                Double.POSITIVE_INFINITY,
                new LoopTechRuntimeConfig.CrystalGrowthConfig(
                        1.5, 99.0, true, -0.5, true, LoopTechRuntimeConfig.DegradeMode.CONSUME)));
        assertTrue(LoopTechRuntimeConfig.revision() > mid);
        assertEquals(0.0, LoopTechRuntimeConfig.worldSimulator().energyPerCycleAe());
        assertEquals(1.0, LoopTechRuntimeConfig.worldSimulator().crystalGrowth().outputChance());
        assertEquals(64.0, LoopTechRuntimeConfig.worldSimulator().crystalGrowth().outputMultiplier());
        assertEquals(0.0, LoopTechRuntimeConfig.worldSimulator().crystalGrowth().degradeChance());
        assertEquals(LoopTechRuntimeConfig.DegradeMode.CONSUME,
                LoopTechRuntimeConfig.worldSimulator().crystalGrowth().degradeMode());
    }
}
