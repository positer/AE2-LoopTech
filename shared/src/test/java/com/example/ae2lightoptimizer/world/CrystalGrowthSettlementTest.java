package com.example.ae2lightoptimizer.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.CrystalGrowthConfig;
import com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.DegradeMode;
import org.junit.jupiter.api.Test;

final class CrystalGrowthSettlementTest {
    @Test
    void outputAndDegradationAreCompletelyDecoupled() {
        // Output 0% while degradation 100%: zero crystals, all eligible degrade.
        var zeroOutFullDeg = new CrystalGrowthConfig(0.0, 4.0, true, 1.0, false, DegradeMode.STEP_DOWN);
        assertEquals(0L, CrystalGrowthSettlement.rollOutputAmount(8, 4, zeroOutFullDeg, () -> 0.0));
        assertEquals(8, CrystalGrowthSettlement.rollDegradedCount(8, false, zeroOutFullDeg, () -> 0.99));

        // Output 100% while degradation disabled (even with degradeChance=1.0): full crystals, zero degrade.
        var fullOutNoDeg = new CrystalGrowthConfig(1.0, 2.0, false, 1.0, true, DegradeMode.CONSUME);
        assertEquals(64L, CrystalGrowthSettlement.rollOutputAmount(8, 4, fullOutNoDeg, () -> 0.99));
        assertEquals(0, CrystalGrowthSettlement.rollDegradedCount(8, false, fullOutNoDeg, () -> 0.0));
        assertEquals(0, CrystalGrowthSettlement.rollDegradedCount(8, true, fullOutNoDeg, () -> 0.0));
    }

    @Test
    void flawlessProtectionRespectsFlag() {
        var protect = new CrystalGrowthConfig(1.0, 1.0, true, 1.0, false, DegradeMode.STEP_DOWN);
        assertEquals(0, CrystalGrowthSettlement.rollDegradedCount(5, true, protect, () -> 0.0));
        assertEquals(5, CrystalGrowthSettlement.rollDegradedCount(5, false, protect, () -> 0.0));

        var allow = new CrystalGrowthConfig(1.0, 1.0, true, 1.0, true, DegradeMode.STEP_DOWN);
        assertEquals(5, CrystalGrowthSettlement.rollDegradedCount(5, true, allow, () -> 0.0));
    }

    @Test
    void fractionalMultiplierAndProbabilityUseStochasticRounding() {
        var frac = new CrystalGrowthConfig(1.0, 1.5, false, 0.0, false, DegradeMode.STEP_DOWN);
        // 1 batch * 1 base * 1.5 = 1.5 -> rng 0.4 < 0.5 => 2, rng 0.6 >= 0.5 => 1.
        assertEquals(2L, CrystalGrowthSettlement.rollOutputAmount(1, 1, frac, () -> 0.4));
        assertEquals(1L, CrystalGrowthSettlement.rollOutputAmount(1, 1, frac, () -> 0.6));

        var halfChance = new CrystalGrowthConfig(0.5, 1.0, true, 0.25, false, DegradeMode.STEP_DOWN);
        double[] seq = {0.1, 0.9, 0.49, 0.51};
        int[] idx = {0};
        assertEquals(2L, CrystalGrowthSettlement.rollOutputAmount(4, 1, halfChance, () -> seq[idx[0]++]));

        double[] degSeq = {0.24, 0.25, 0.1, 0.9};
        int[] dIdx = {0};
        assertEquals(2, CrystalGrowthSettlement.rollDegradedCount(4, false, halfChance, () -> degSeq[dIdx[0]++]));
    }
}
