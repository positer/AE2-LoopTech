package com.example.ae2lightoptimizer.world;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Pure recipe rules shared by both NeoForge generations for optional-mod world interactions
 * that have no portable registered recipe API (crystal budding blocks) or are defined by
 * optional mods (Just Dire Things goo spreading and Just Dyna Things FE goo).
 */
public final class WorldSimulatorExtraRecipes {
    public static final String GOO_SPREAD_TYPE = "justdirethings:goospreadrecipe";
    public static final String GOO_SPREAD_TAG_TYPE = "justdirethings:goospreadrecipe_tag";
    public static final String CRYSTAL_GROWTH_TYPE = "ae2lpt:crystal_growth";
    public static final String CONCRETE_SOLIDIFICATION_TYPE = "ae2lpt:concrete_solidification";
    public static final String LAVA_RENEWAL_TYPE = "ae2lpt:lava_renewal";
    public static final String LAVA_RENEWAL_ID = "ae2lpt:lava_renewal";
    public static final int LAVA_RENEWAL_INPUT_MB = 1000;
    public static final int LAVA_RENEWAL_OUTPUT_MB = 1250;
    public static final int CONCRETE_WATER_MB = 1000;
    public static final List<String> CONCRETE_COLORS = List.of(
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    public static final int GOO_RAW_OUTPUT_COUNT = 4;
    public static final int GOO_BLOCK_OUTPUT_COUNT = 1;
    public static final int ENTROPY_PER_FE_GOO = 10;
    public static final int WATER_PER_CRYSTAL_GROWTH = 1000;
    public static final int MAX_JDT_GOO_TIER = 4;
    /** Existing adapters keep precedence when inputs could satisfy both recipes. */
    public static final int RECIPE_PRIORITY = -1;

    private WorldSimulatorExtraRecipes() {}

    public record Output(String itemId, int count) {}

    private static final Map<String, String> GOO_RAW_DROPS = Map.ofEntries(
            Map.entry("justdirethings:raw_ferricore_ore", "justdirethings:raw_ferricore"),
            Map.entry("justdirethings:raw_blazegold_ore", "justdirethings:raw_blazegold"),
            Map.entry("justdirethings:raw_celestigem_ore", "justdirethings:celestigem"),
            Map.entry("justdirethings:raw_eclipsealloy_ore", "justdirethings:raw_eclipsealloy"),
            Map.entry("justdirethings:raw_coal_t1_ore", "justdirethings:coal_t1"),
            Map.entry("justdirethings:raw_coal_t2_ore", "justdirethings:coal_t2"),
            Map.entry("justdirethings:raw_coal_t3_ore", "justdirethings:coal_t3"),
            Map.entry("justdirethings:raw_coal_t4_ore", "justdirethings:coal_t4"));

    /** Raw ore blocks yield four raw items; other goo outputs keep their block item one-to-one. */
    public static Output gooOutput(String outputBlockId) {
        return gooOutput(outputBlockId, itemId -> false);
    }

    /**
     * Resolve the live output for a goo recipe. Datapack/KubeJS overrides can point a recipe at
     * another ore block, so after the known JDT table fall back to common raw-ore item naming
     * and only use it when that item is actually registered.
     */
    public static Output gooOutput(String outputBlockId, Predicate<String> itemExists) {
        String raw = GOO_RAW_DROPS.get(outputBlockId);
        if (raw != null) return new Output(raw, GOO_RAW_OUTPUT_COUNT);
        String inferred = inferredRawDrop(outputBlockId);
        if (inferred != null && itemExists.test(inferred)) return new Output(inferred, GOO_RAW_OUTPUT_COUNT);
        return new Output(outputBlockId, GOO_BLOCK_OUTPUT_COUNT);
    }

    /** Candidate raw item inferred from an injected ore/raw-block output name; null if not ore-like. */
    public static String inferredRawDrop(String outputBlockId) {
        if (outputBlockId == null) return null;
        int colon = outputBlockId.indexOf(':');
        if (colon <= 0 || colon == outputBlockId.length() - 1) return null;
        String namespace = outputBlockId.substring(0, colon);
        String path = outputBlockId.substring(colon + 1);
        if (path.startsWith("raw_") && path.endsWith("_block")) {
            String name = path.substring(4, path.length() - 6);
            return name.isEmpty() ? null : namespace + ":raw_" + name;
        }
        if (path.startsWith("raw_") && path.endsWith("_ore")) {
            String name = path.substring(4, path.length() - 4);
            return name.isEmpty() ? null : namespace + ":raw_" + name;
        }
        if (path.endsWith("_ore")) {
            String base = path.substring(0, path.length() - 4);
            for (String prefix : List.of("deepslate_", "nether_", "end_", "abyssal_", "netherrack_")) {
                if (base.startsWith(prefix) && base.length() > prefix.length()) {
                    base = base.substring(prefix.length());
                    break;
                }
            }
            return base.isEmpty() ? null : namespace + ":raw_" + base;
        }
        return null;
    }

    public static boolean isGooSpreadType(String type) {
        return GOO_SPREAD_TYPE.equals(type) || GOO_SPREAD_TAG_TYPE.equals(type);
    }

    public static String gooFoodTag(int gooTier) {
        return "justdirethings:goo_revive_tier_" + gooTier;
    }

    public static String concretePowderItem(String color) {
        return "minecraft:" + color + "_concrete_powder";
    }

    public static String concreteItem(String color) {
        return "minecraft:" + color + "_concrete";
    }

    public static String concreteRecipeId(String color) {
        return "ae2lpt:concrete_solidification/" + color;
    }

    public record GooCatalyst(int tier, String itemId, boolean consumesEntropy) {}

    private static final List<GooCatalyst> JDT_GOO = List.of(
            new GooCatalyst(1, "justdirethings:gooblock_tier1", false),
            new GooCatalyst(2, "justdirethings:gooblock_tier2", false),
            new GooCatalyst(3, "justdirethings:gooblock_tier3", false),
            new GooCatalyst(4, "justdirethings:gooblock_tier4", false));

    // Just Dyna Things FE-powered goo: charged tiers 1-4 and energized tier 5 (default config).
    private static final List<GooCatalyst> FE_GOO = List.of(
            new GooCatalyst(1, "justdynathings:charged_primogel_goo", true),
            new GooCatalyst(2, "justdynathings:charged_blazebloom_goo", true),
            new GooCatalyst(3, "justdynathings:charged_voidshimmer_goo", true),
            new GooCatalyst(4, "justdynathings:charged_shadowpulse_goo", true),
            new GooCatalyst(5, "justdynathings:energized_goo", true));

    /** Higher-tier goo can run lower-tier recipes; FE goo variants are considered separately. */
    public static List<GooCatalyst> gooCatalysts(int recipeTier, boolean entropy) {
        int minimum = Math.max(1, recipeTier);
        return (entropy ? FE_GOO : JDT_GOO).stream().filter(catalyst -> catalyst.tier() >= minimum).toList();
    }

    /**
     * Fairly split one shared input-fluid tank between candidate plans. Each plan has a cost
     * per batch and an individually feasible maximum; max-min fluid sharing prevents an early
     * sorted recipe from consuming the whole tank while other recipes can also run.
     * Returns the per-plan fluid budget in the input order (0 means this cycle's quota is zero).
     */
    public static int[] fairFluidBudgets(int total, List<Integer> costs, List<Integer> maxBatches) {
        int n = costs.size();
        int[] budgets = new int[n];
        if (n == 0 || maxBatches.size() != n || total <= 0) return budgets;
        long totalDemand = 0;
        for (int i = 0; i < n; i++) {
            if (costs.get(i) > 0 && maxBatches.get(i) > 0) totalDemand += (long) costs.get(i) * maxBatches.get(i);
        }
        if (totalDemand <= total) {
            for (int i = 0; i < n; i++) {
                if (costs.get(i) > 0 && maxBatches.get(i) > 0) budgets[i] = costs.get(i) * maxBatches.get(i);
            }
            return budgets;
        }
        boolean[] active = new boolean[n];
        int activeCount = 0;
        for (int i = 0; i < n; i++) {
            if (costs.get(i) > 0 && maxBatches.get(i) > 0) {
                active[i] = true;
                activeCount++;
            }
        }
        long remaining = total;
        while (activeCount > 0) {
            long share = remaining / activeCount;
            int completed = -1;
            for (int i = 0; i < n; i++) {
                if (active[i] && (long) costs.get(i) * maxBatches.get(i) <= share) { completed = i; break; }
            }
            if (completed >= 0) {
                budgets[completed] = costs.get(completed) * maxBatches.get(completed);
                remaining -= budgets[completed];
                active[completed] = false;
                activeCount--;
                continue;
            }
            long used = 0;
            for (int i = 0; i < n; i++) {
                if (!active[i]) continue;
                int batches = (int) Math.min((long) maxBatches.get(i), share / costs.get(i));
                budgets[i] = batches * costs.get(i);
                used += budgets[i];
            }
            remaining -= used;
            boolean progress = true;
            while (remaining > 0 && progress) {
                progress = false;
                for (int i = 0; i < n; i++) {
                    if (active[i] && budgets[i] / costs.get(i) < maxBatches.get(i) && remaining >= costs.get(i)) {
                        budgets[i] += costs.get(i);
                        remaining -= costs.get(i);
                        progress = true;
                    }
                }
            }
            break;
        }
        return budgets;
    }

    public record CrystalFamily(String key, String outputItemId, int outputCount, String namespace, Pattern blockPattern) {
        public boolean matches(String blockNamespace, String blockPath) {
            return namespace.equals(blockNamespace) && blockPattern.matcher(blockPath).matches();
        }
    }

    // Base drops from breaking a mature cluster (without Silk Touch or Fortune) for every budding block family.
    private static final List<CrystalFamily> CRYSTAL_FAMILIES = List.of(
            family("ae2_quartz", "ae2:certus_quartz_crystal", 4, "ae2",
                    "(?:flawless|flawed|chipped|damaged)_budding_quartz"),
            family("extendedae_entro", "extendedae:entro_crystal", 4, "extendedae",
                    "entro_budding_(?:fully|mostly|half|hardly)"),
            family("extendedae_plus_lattra", "extendedae_plus:lattra_crystal", 4, "extendedae_plus",
                    "lattra_budding_(?:fully|mostly|half|hardly)"),
            family("ae2lt_overload", "ae2lt:overload_crystal", 4, "ae2lt",
                    "(?:flawless|flawed|cracked|damaged)_budding_overload_crystal"),
            family("neoecoae_energized", "neoecoae:energized_crystal", 4, "neoecoae",
                    "(?:flawless|flawed|chipped|damaged)_budding_energized_crystal"),
            // The cluster loot table rolls a uniform 2-4 grette crystals; use the guaranteed minimum 2.
            family("neoecoprototype_grette", "neoecoprototype:grette_crystal", 2, "neoecoprototype",
                    "(?:flawless|flawed|chipped|damaged)_budding_grette"),
            family("molecularmanipulator_star_marrow", "molecularmanipulator:star_marrow_crystal", 3,
                    "molecularmanipulator",
                    "(?:flawless|flawed|damaged|heavily_damaged)_star_marrow_parent_rock"),
            family("ae2_gvt_paradox", "ae2_gvt:paradox_crystal", 1, "ae2_gvt",
                    "(?:almost_flawless|flawed|chipped|damaged)_budding_paradox"),
            family("data_energistics_data", "data_energistics:data_dust", 1, "data_energistics",
                    "budding_data_crystal_[1-4]"));

    private static CrystalFamily family(String key, String outputItemId, int outputCount, String namespace, String pattern) {
        return new CrystalFamily(key, outputItemId, outputCount, namespace, Pattern.compile(pattern));
    }

    public static List<CrystalFamily> crystalFamilies() {
        return CRYSTAL_FAMILIES;
    }

    public static CrystalFamily crystalFamily(String blockId) {
        if (blockId == null) return null;
        int colon = blockId.indexOf(':');
        if (colon <= 0 || colon == blockId.length() - 1) return null;
        String namespace = blockId.substring(0, colon);
        String path = blockId.substring(colon + 1);
        for (var family : CRYSTAL_FAMILIES) {
            if (family.matches(namespace, path)) return family;
        }
        return null;
    }

    private static final java.util.Set<String> FLAWLESS_BUDDING_BLOCKS = java.util.Set.of(
            "ae2:flawless_budding_quartz",
            "extendedae:entro_budding_fully",
            "extendedae_plus:lattra_budding_fully",
            "ae2lt:flawless_budding_overload_crystal",
            "neoecoae:flawless_budding_energized_crystal",
            "neoecoprototype:flawless_budding_grette",
            "molecularmanipulator:flawless_star_marrow_parent_rock",
            "ae2_gvt:almost_flawless_budding_paradox",
            "data_energistics:budding_data_crystal_4");

    private static final Map<String, String> DEGRADATION_CHAIN = Map.ofEntries(
            // AE2
            Map.entry("ae2:flawless_budding_quartz", "ae2:flawed_budding_quartz"),
            Map.entry("ae2:flawed_budding_quartz", "ae2:chipped_budding_quartz"),
            Map.entry("ae2:chipped_budding_quartz", "ae2:damaged_budding_quartz"),
            Map.entry("ae2:damaged_budding_quartz", "ae2:quartz_block"),
            // ExtendedAE
            Map.entry("extendedae:entro_budding_fully", "extendedae:entro_budding_mostly"),
            Map.entry("extendedae:entro_budding_mostly", "extendedae:entro_budding_half"),
            Map.entry("extendedae:entro_budding_half", "extendedae:entro_budding_hardly"),
            Map.entry("extendedae:entro_budding_hardly", "extendedae:entro_block"),
            // ExtendedAE Plus
            Map.entry("extendedae_plus:lattra_budding_fully", "extendedae_plus:lattra_budding_mostly"),
            Map.entry("extendedae_plus:lattra_budding_mostly", "extendedae_plus:lattra_budding_half"),
            Map.entry("extendedae_plus:lattra_budding_half", "extendedae_plus:lattra_budding_hardly"),
            Map.entry("extendedae_plus:lattra_budding_hardly", "extendedae_plus:lattra_crystal_block"),
            // Lightning Tech (ae2lt)
            Map.entry("ae2lt:flawless_budding_overload_crystal", "ae2lt:flawed_budding_overload_crystal"),
            Map.entry("ae2lt:flawed_budding_overload_crystal", "ae2lt:cracked_budding_overload_crystal"),
            Map.entry("ae2lt:cracked_budding_overload_crystal", "ae2lt:damaged_budding_overload_crystal"),
            Map.entry("ae2lt:damaged_budding_overload_crystal", "ae2lt:overload_crystal_block"),
            // Neo ECO
            Map.entry("neoecoae:flawless_budding_energized_crystal", "neoecoae:flawed_budding_energized_crystal"),
            Map.entry("neoecoae:flawed_budding_energized_crystal", "neoecoae:chipped_budding_energized_crystal"),
            Map.entry("neoecoae:chipped_budding_energized_crystal", "neoecoae:damaged_budding_energized_crystal"),
            Map.entry("neoecoae:damaged_budding_energized_crystal", "neoecoae:energized_crystal_block"),
            // Neo ECO Prototype
            Map.entry("neoecoprototype:flawless_budding_grette", "neoecoprototype:flawed_budding_grette"),
            Map.entry("neoecoprototype:flawed_budding_grette", "neoecoprototype:chipped_budding_grette"),
            Map.entry("neoecoprototype:chipped_budding_grette", "neoecoprototype:damaged_budding_grette"),
            Map.entry("neoecoprototype:damaged_budding_grette", "neoecoprototype:grette_crystal_block"),
            // OmniSequence (molecularmanipulator)
            Map.entry("molecularmanipulator:flawless_star_marrow_parent_rock", "molecularmanipulator:flawed_star_marrow_parent_rock"),
            Map.entry("molecularmanipulator:flawed_star_marrow_parent_rock", "molecularmanipulator:damaged_star_marrow_parent_rock"),
            Map.entry("molecularmanipulator:damaged_star_marrow_parent_rock", "molecularmanipulator:heavily_damaged_star_marrow_parent_rock"),
            Map.entry("molecularmanipulator:heavily_damaged_star_marrow_parent_rock", "molecularmanipulator:star_marrow_crystal_block"),
            // Gravity Tech (ae2_gvt)
            Map.entry("ae2_gvt:almost_flawless_budding_paradox", "ae2_gvt:flawed_budding_paradox"),
            Map.entry("ae2_gvt:flawed_budding_paradox", "ae2_gvt:chipped_budding_paradox"),
            Map.entry("ae2_gvt:chipped_budding_paradox", "ae2_gvt:damaged_budding_paradox"),
            Map.entry("ae2_gvt:damaged_budding_paradox", "ae2_gvt:paradox_block"),
            // Data Energistics (verified via DataCrystalBuddingBlock#tryDecay: 4 is flawless, 3->2->1->0)
            Map.entry("data_energistics:budding_data_crystal_4", "data_energistics:budding_data_crystal_3"),
            Map.entry("data_energistics:budding_data_crystal_3", "data_energistics:budding_data_crystal_2"),
            Map.entry("data_energistics:budding_data_crystal_2", "data_energistics:budding_data_crystal_1"),
            Map.entry("data_energistics:budding_data_crystal_1", "data_energistics:budding_data_crystal_0"));

    /** True for the highest-tier / flawless budding block of any supported crystal family. */
    public static boolean isFlawlessBudding(String blockId) {
        return blockId != null && FLAWLESS_BUDDING_BLOCKS.contains(blockId);
    }

    /** Returns the next degraded/depleted block id in the family's chain, or null if consumed directly. */
    public static String degradedBlockId(String blockId) {
        return blockId == null ? null : DEGRADATION_CHAIN.get(blockId);
    }
}
