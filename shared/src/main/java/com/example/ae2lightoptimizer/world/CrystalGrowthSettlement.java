package com.example.ae2lightoptimizer.world;

import com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig;
import java.util.function.DoubleSupplier;

/**
 * Pure settlement math for crystal growth cycles in the World Simulator.
 * Output chance/multiplier and budding-block degradation are evaluated completely independently.
 */
public final class CrystalGrowthSettlement {
    private CrystalGrowthSettlement() {}

    /**
     * Computes how many total crystal items are yielded for {@code batches} participating budding
     * blocks, each with base yield {@code basePerBatch}.
     * Output chance and output multiplier are independent of degradation settings.
     */
    public static long rollOutputAmount(int batches, int basePerBatch,
            LoopTechRuntimeConfig.CrystalGrowthConfig cfg, DoubleSupplier unitRandom) {
        if (batches <= 0 || basePerBatch <= 0) return 0L;
        double chance = cfg.outputChance();
        double multiplier = cfg.outputMultiplier();
        if (chance <= 0.0 || multiplier <= 0.0) return 0L;
        if (chance >= 1.0 && multiplier == 1.0) {
            return (long) batches * basePerBatch;
        }
        long successes = chance >= 1.0 ? batches : countBernoulli(batches, chance, unitRandom);
        if (successes == 0L) return 0L;
        double expected = successes * (double) basePerBatch * multiplier;
        long whole = (long) Math.floor(expected);
        double frac = expected - whole;
        if (frac > 0.0 && unitRandom.getAsDouble() < frac) {
            whole++;
        }
        return whole;
    }

    /**
     * Computes how many budding blocks in a slot degrade during one settlement.
     * Flawless budding blocks never degrade unless {@code flawlessCanDegrade} is enabled.
     */
    public static int rollDegradedCount(int participating, boolean flawless,
            LoopTechRuntimeConfig.CrystalGrowthConfig cfg, DoubleSupplier unitRandom) {
        if (participating <= 0 || !cfg.degradeEnabled()) return 0;
        if (flawless && !cfg.flawlessCanDegrade()) return 0;
        double chance = cfg.degradeChance();
        if (chance <= 0.0) return 0;
        if (chance >= 1.0) return participating;
        return (int) countBernoulli(participating, chance, unitRandom);
    }

    private static long countBernoulli(int trials, double probability, DoubleSupplier unitRandom) {
        if (trials <= 0 || probability <= 0.0) return 0L;
        if (probability >= 1.0) return trials;
        long hits = 0L;
        for (int i = 0; i < trials; i++) {
            if (unitRandom.getAsDouble() < probability) hits++;
        }
        return hits;
    }
}
