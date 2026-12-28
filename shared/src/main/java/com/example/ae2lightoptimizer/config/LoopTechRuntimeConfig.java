package com.example.ae2lightoptimizer.config;

import java.util.List;
import java.util.Map;

/**
 * Pure-Java runtime configuration snapshot shared by both NeoForge generations and headless tests.
 * Defaults preserve baseline behavior except for the explicit pack-balance fixes (ancient debris
 * recrystallization yield = 1 and higher single-tick dynamic tool crafting budget).
 */
public final class LoopTechRuntimeConfig {
    public static final List<String> HUB_BYPASS_MOD_IDS = List.of(
            "extendedae",
            "advanced_ae",
            "neoecoae",
            "useless_mod",
            "ae2mm",
            "ae2ve",
            "ae2lt",
            "ae2_gvt",
            "data_energistics",
            "molecularmanipulator"
    );

    public enum DegradeMode {
        STEP_DOWN,
        CONSUME
    }

    public record LoopStorageConfig(
            int megaTierAggregateMultiplier,
            boolean megaTierUnlimitedTypes
    ) {
        public static final LoopStorageConfig DEFAULT = new LoopStorageConfig(63, true);

        public LoopStorageConfig {
            megaTierAggregateMultiplier = clamp(megaTierAggregateMultiplier, 1, 63);
        }
    }

    public record LoopComponentRecipeConfig(
            boolean enableDynamicLoopComponentRecipes,
            List<String> excludedRecipePatterns
    ) {
        public static final LoopComponentRecipeConfig DEFAULT = new LoopComponentRecipeConfig(true, List.of());

        public LoopComponentRecipeConfig {
            excludedRecipePatterns = excludedRecipePatterns == null ? List.of() : List.copyOf(excludedRecipePatterns);
        }

        public boolean isExcluded(String recipeId) {
            if (recipeId == null || recipeId.isEmpty() || excludedRecipePatterns.isEmpty()) return false;
            for (String pattern : excludedRecipePatterns) {
                if (pattern == null || pattern.isEmpty()) continue;
                if (pattern.endsWith(":*")) {
                    if (recipeId.startsWith(pattern.substring(0, pattern.length() - 1))) return true;
                } else if (pattern.equals(recipeId)) {
                    return true;
                }
            }
            return false;
        }
    }

    public record HubBoundsConfig(int minSize, int maxSize) {
        public static final HubBoundsConfig DEFAULT = new HubBoundsConfig(3, 13);

        public HubBoundsConfig {
            minSize = clamp(minSize, 3, 13);
            maxSize = clamp(maxSize, minSize, 13);
        }

        public boolean accepts(int n) {
            return n >= minSize && n <= maxSize;
        }
    }

    public record LoopTickerConfig(
            boolean enabled,
            int baseRateCap,
            int maxSpeedCards,
            boolean allowCascade,
            int cascadeWorkLimit,
            double energyPerAdvanceAe,
            int entropyPerAdvanceMb
    ) {
        public static final LoopTickerConfig DEFAULT = new LoopTickerConfig(true, 4, 4, true, 8192, 0.0, 1);

        public LoopTickerConfig {
            baseRateCap = clamp(baseRateCap, 1, 1024);
            maxSpeedCards = clamp(maxSpeedCards, 0, 4);
            cascadeWorkLimit = clamp(cascadeWorkLimit, 1, 1_048_576);
            energyPerAdvanceAe = finiteNonNegative(energyPerAdvanceAe, 1_000_000_000.0);
            entropyPerAdvanceMb = clamp(entropyPerAdvanceMb, 0, 10_000);
        }
    }

    public record EntropyGeneratorConfig(
            double outputMultiplier,
            int fuelPerTickMb,
            boolean allowLoopCardRecycling,
            int loopCardOutputDivisor
    ) {
        public static final EntropyGeneratorConfig DEFAULT = new EntropyGeneratorConfig(1.0, 2, true, 8);

        public EntropyGeneratorConfig {
            outputMultiplier = finiteNonNegative(outputMultiplier, 1_000.0);
            fuelPerTickMb = clamp(fuelPerTickMb, 1, 8000);
            loopCardOutputDivisor = clamp(loopCardOutputDivisor, 1, 1024);
        }
    }

    public record RecrystallizerConfig(
            boolean enabled,
            boolean ancientDebrisEnabled,
            int ancientDebrisYield,
            int ancientDebrisEntropyMb,
            boolean ancientDebrisConsumesInput,
            boolean oreRecrystallizationEnabled,
            int oreEntropyMb,
            boolean worldSingularityImmersionEnabled,
            int worldSingularityYield
    ) {
        public static final RecrystallizerConfig DEFAULT = new RecrystallizerConfig(
                true, true, 1, 10, false, true, 1, true, 4);

        public RecrystallizerConfig {
            ancientDebrisYield = clamp(ancientDebrisYield, 1, 64);
            ancientDebrisEntropyMb = clamp(ancientDebrisEntropyMb, 1, 8000);
            oreEntropyMb = clamp(oreEntropyMb, 1, 8000);
            worldSingularityYield = clamp(worldSingularityYield, 1, 64);
        }
    }

    public record RipperConfig(
            int nativeToolOpsPerTick,
            int nativeToolMaxTickMillis,
            boolean allowLoopCardAutoCatalog,
            int entropyPerOperationMb
    ) {
        public static final RipperConfig DEFAULT = new RipperConfig(65_536, 0, true, 1);

        public RipperConfig {
            nativeToolOpsPerTick = clamp(nativeToolOpsPerTick, 0, 10_000_000);
            nativeToolMaxTickMillis = clamp(nativeToolMaxTickMillis, 0, 5_000);
            entropyPerOperationMb = clamp(entropyPerOperationMb, 0, 10_000);
        }
    }

    public record ChannelConfig(
            int optimizerChannelMultiplier,
            int loopControllerBaseChannels,
            boolean allowControllerFeRefill
    ) {
        public static final ChannelConfig DEFAULT = new ChannelConfig(2, 192, true);

        public ChannelConfig {
            optimizerChannelMultiplier = clamp(optimizerChannelMultiplier, 1, 1024);
            loopControllerBaseChannels = clamp(loopControllerBaseChannels, 0, 1_000_000);
        }
    }

    public record LootConfig(
            boolean mysteriousCubeLoopCrystalEnabled,
            int mysteriousCubeLoopCrystalCount
    ) {
        public static final LootConfig DEFAULT = new LootConfig(true, 1);

        public LootConfig {
            mysteriousCubeLoopCrystalCount = clamp(mysteriousCubeLoopCrystalCount, 0, 64);
        }
    }

    public record HubBypassConfig(
            boolean allowExternalBlueprintBypass,
            Map<String, Boolean> perMod
    ) {
        public static final HubBypassConfig DEFAULT = new HubBypassConfig(true, Map.of());

        public HubBypassConfig {
            perMod = perMod == null ? Map.of() : Map.copyOf(perMod);
        }

        public boolean allows(String modId) {
            if (!allowExternalBlueprintBypass) return false;
            if (modId == null || modId.isEmpty()) return true;
            return Boolean.TRUE.equals(perMod.getOrDefault(modId, Boolean.TRUE));
        }
    }

    public record CrystalGrowthConfig(
            double outputChance,
            double outputMultiplier,
            boolean degradeEnabled,
            double degradeChance,
            boolean flawlessCanDegrade,
            DegradeMode degradeMode
    ) {
        public static final CrystalGrowthConfig DEFAULT = new CrystalGrowthConfig(
                1.0, 1.0, false, 0.10, false, DegradeMode.STEP_DOWN);

        public CrystalGrowthConfig {
            outputChance = clampDouble(outputChance, 0.0, 1.0);
            outputMultiplier = finiteNonNegative(outputMultiplier, 64.0);
            degradeChance = clampDouble(degradeChance, 0.0, 1.0);
            degradeMode = degradeMode == null ? DegradeMode.STEP_DOWN : degradeMode;
        }
    }

    public record WorldSimulatorConfig(
            double energyPerCycleAe,
            CrystalGrowthConfig crystalGrowth
    ) {
        public static final WorldSimulatorConfig DEFAULT = new WorldSimulatorConfig(0.0, CrystalGrowthConfig.DEFAULT);

        public WorldSimulatorConfig {
            energyPerCycleAe = finiteNonNegative(energyPerCycleAe, 1_000_000_000.0);
            crystalGrowth = crystalGrowth == null ? CrystalGrowthConfig.DEFAULT : crystalGrowth;
        }
    }

    public record Snapshot(
            LoopStorageConfig storage,
            LoopComponentRecipeConfig componentRecipes,
            HubBoundsConfig hubBounds,
            LoopTickerConfig loopTicker,
            EntropyGeneratorConfig entropyGenerator,
            RecrystallizerConfig recrystallizer,
            RipperConfig ripper,
            ChannelConfig channels,
            LootConfig loot,
            HubBypassConfig hubBypass
    ) {
        public static final Snapshot DEFAULT = new Snapshot(
                LoopStorageConfig.DEFAULT,
                LoopComponentRecipeConfig.DEFAULT,
                HubBoundsConfig.DEFAULT,
                LoopTickerConfig.DEFAULT,
                EntropyGeneratorConfig.DEFAULT,
                RecrystallizerConfig.DEFAULT,
                RipperConfig.DEFAULT,
                ChannelConfig.DEFAULT,
                LootConfig.DEFAULT,
                HubBypassConfig.DEFAULT
        );

        public Snapshot {
            storage = storage == null ? LoopStorageConfig.DEFAULT : storage;
            componentRecipes = componentRecipes == null ? LoopComponentRecipeConfig.DEFAULT : componentRecipes;
            hubBounds = hubBounds == null ? HubBoundsConfig.DEFAULT : hubBounds;
            loopTicker = loopTicker == null ? LoopTickerConfig.DEFAULT : loopTicker;
            entropyGenerator = entropyGenerator == null ? EntropyGeneratorConfig.DEFAULT : entropyGenerator;
            recrystallizer = recrystallizer == null ? RecrystallizerConfig.DEFAULT : recrystallizer;
            ripper = ripper == null ? RipperConfig.DEFAULT : ripper;
            channels = channels == null ? ChannelConfig.DEFAULT : channels;
            loot = loot == null ? LootConfig.DEFAULT : loot;
            hubBypass = hubBypass == null ? HubBypassConfig.DEFAULT : hubBypass;
        }
    }

    private static volatile Snapshot current = Snapshot.DEFAULT;
    private static volatile WorldSimulatorConfig worldSimulator = WorldSimulatorConfig.DEFAULT;
    private static volatile long revision;

    private LoopTechRuntimeConfig() {}

    public static Snapshot get() {
        return current;
    }

    public static void update(Snapshot snapshot) {
        current = snapshot == null ? Snapshot.DEFAULT : snapshot;
        revision++;
    }

    public static void reset() {
        current = Snapshot.DEFAULT;
        worldSimulator = WorldSimulatorConfig.DEFAULT;
        revision++;
    }

    public static void updateWorldSimulator(WorldSimulatorConfig config) {
        worldSimulator = config == null ? WorldSimulatorConfig.DEFAULT : config;
        revision++;
    }

    public static long revision() {
        return revision;
    }

    public static LoopStorageConfig storage() { return current.storage(); }
    public static LoopComponentRecipeConfig componentRecipes() { return current.componentRecipes(); }
    public static HubBoundsConfig hubBounds() { return current.hubBounds(); }
    public static LoopTickerConfig loopTicker() { return current.loopTicker(); }
    public static EntropyGeneratorConfig entropyGenerator() { return current.entropyGenerator(); }
    public static RecrystallizerConfig recrystallizer() { return current.recrystallizer(); }
    public static RipperConfig ripper() { return current.ripper(); }
    public static ChannelConfig channels() { return current.channels(); }
    public static LootConfig loot() { return current.loot(); }
    public static HubBypassConfig hubBypass() { return current.hubBypass(); }
    public static WorldSimulatorConfig worldSimulator() { return worldSimulator; }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clampDouble(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }

    private static double finiteNonNegative(double value, double max) {
        return clampDouble(value, 0.0, max);
    }
}
