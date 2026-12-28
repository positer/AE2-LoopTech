package com.example.ae2lightoptimizer.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Core server configuration ({@code ae2lpt-server.toml}) for pack makers.
 * Pushes validated immutable snapshots into {@link LoopTechRuntimeConfig}.
 */
public final class LoopTechConfig {
    private static final ModConfigSpec SPEC;

    // Storage
    private static final ModConfigSpec.IntValue MEGA_MULTIPLIER;
    private static final ModConfigSpec.BooleanValue MEGA_UNLIMITED_TYPES;

    // Dynamic Loop Component Recipes
    private static final ModConfigSpec.BooleanValue DYNAMIC_COMPONENT_RECIPES;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_COMPONENT_RECIPES;

    // Integration Hub Bounds & External Blueprint Bypass
    private static final ModConfigSpec.IntValue HUB_MIN_SIZE;
    private static final ModConfigSpec.IntValue HUB_MAX_SIZE;
    private static final ModConfigSpec.BooleanValue HUB_ALLOW_EXTERNAL_BYPASS;
    private static final Map<String, ModConfigSpec.BooleanValue> HUB_BYPASS_PER_MOD = new LinkedHashMap<>();

    // Loop Ticker
    private static final ModConfigSpec.BooleanValue TICKER_ENABLED;
    private static final ModConfigSpec.IntValue TICKER_BASE_RATE_CAP;
    private static final ModConfigSpec.IntValue TICKER_MAX_SPEED_CARDS;
    private static final ModConfigSpec.BooleanValue TICKER_ALLOW_CASCADE;
    private static final ModConfigSpec.IntValue TICKER_CASCADE_LIMIT;
    private static final ModConfigSpec.DoubleValue TICKER_ENERGY_PER_ADVANCE;
    private static final ModConfigSpec.IntValue TICKER_ENTROPY_PER_ADVANCE;

    // Entropy Generator
    private static final ModConfigSpec.DoubleValue GEN_OUTPUT_MULTIPLIER;
    private static final ModConfigSpec.IntValue GEN_FUEL_PER_TICK;
    private static final ModConfigSpec.BooleanValue GEN_ALLOW_LOOP_CARD_RECYCLING;
    private static final ModConfigSpec.IntValue GEN_LOOP_CARD_DIVISOR;

    // Recrystallizer & World Singularity Immersion
    private static final ModConfigSpec.BooleanValue RECRYST_ENABLED;
    private static final ModConfigSpec.BooleanValue RECRYST_DEBRIS_ENABLED;
    private static final ModConfigSpec.IntValue RECRYST_DEBRIS_YIELD;
    private static final ModConfigSpec.IntValue RECRYST_DEBRIS_ENTROPY;
    private static final ModConfigSpec.BooleanValue RECRYST_DEBRIS_CONSUMES;
    private static final ModConfigSpec.BooleanValue RECRYST_ORES_ENABLED;
    private static final ModConfigSpec.IntValue RECRYST_ORES_ENTROPY;
    private static final ModConfigSpec.BooleanValue WORLD_SINGULARITY_ENABLED;
    private static final ModConfigSpec.IntValue WORLD_SINGULARITY_YIELD;

    // Crafting Ripper
    private static final ModConfigSpec.IntValue RIPPER_NATIVE_TOOL_OPS_PER_TICK;
    private static final ModConfigSpec.IntValue RIPPER_NATIVE_TOOL_MAX_TICK_MS;
    private static final ModConfigSpec.BooleanValue RIPPER_ALLOW_AUTO_CATALOG;
    private static final ModConfigSpec.IntValue RIPPER_ENTROPY_PER_OP;

    // Channels & Loop Controller
    private static final ModConfigSpec.IntValue CHANNEL_OPTIMIZER_MULTIPLIER;
    private static final ModConfigSpec.IntValue CONTROLLER_BASE_CHANNELS;
    private static final ModConfigSpec.BooleanValue CONTROLLER_ALLOW_FE_REFILL;

    // Mysterious Cube Loot
    private static final ModConfigSpec.BooleanValue LOOT_MYSTERIOUS_CUBE_ENABLED;
    private static final ModConfigSpec.IntValue LOOT_MYSTERIOUS_CUBE_COUNT;

    static {
        var b = new ModConfigSpec.Builder();

        b.push("storage");
        MEGA_MULTIPLIER = b.comment("Capacity multiplier for 1M-256M loop storage cells (default 63).")
                .defineInRange("mega_tier_aggregate_multiplier", 63, 1, 63);
        MEGA_UNLIMITED_TYPES = b.comment("Allow unlimited types with zero type overhead on 1M-256M loop storage cells.")
                .define("mega_tier_unlimited_types", true);
        b.pop();

        b.push("component_recipes");
        DYNAMIC_COMPONENT_RECIPES = b.comment("Automatically rewrite third-party engineering processor recipes and derive loop processor variants on reload.")
                .define("enable_dynamic_loop_component_recipes", true);
        EXCLUDED_COMPONENT_RECIPES = b.comment("Exact recipe IDs or namespace wildcards (e.g. extendedae:*) excluded from dynamic loop component rewriting/derivation.")
                .defineListAllowEmpty("excluded_recipe_patterns", List.of(), LoopTechConfig::validPattern);
        b.pop();

        b.push("integration_hub");
        HUB_MIN_SIZE = b.comment("Minimum outer edge length for the Loop Integration Hub (3..13).")
                .defineInRange("min_size", 3, 3, 13);
        HUB_MAX_SIZE = b.comment("Maximum outer edge length for the Loop Integration Hub (3..13).")
                .defineInRange("max_size", 13, 3, 13);
        HUB_ALLOW_EXTERNAL_BYPASS = b.comment("Allow the Loop Integration Hub to form external addon multiblocks without their original blueprint casing. Disabling still allows normal AE grid members inside the hub.")
                .define("allow_external_blueprint_bypass", true);
        b.push("external_blueprint_bypass_per_mod");
        for (String modId : LoopTechRuntimeConfig.HUB_BYPASS_MOD_IDS) {
            HUB_BYPASS_PER_MOD.put(modId, b.comment("Allow blueprint-free formation inside the hub for mod '" + modId + "'.")
                    .define(modId, true));
        }
        b.pop();
        b.pop();

        b.push("loop_ticker");
        TICKER_ENABLED = b.comment("Enable Loop Ticker block and cable part acceleration.")
                .define("enabled", true);
        TICKER_BASE_RATE_CAP = b.comment("Base extra ticks per server tick before speed cards.")
                .defineInRange("base_rate_cap", 4, 1, 1024);
        TICKER_MAX_SPEED_CARDS = b.comment("Maximum number of speed cards counted by the Loop Ticker.")
                .defineInRange("max_speed_cards", 4, 0, 4);
        TICKER_ALLOW_CASCADE = b.comment("Allow Loop Tickers to accelerate other Loop Tickers.")
                .define("allow_cascade", true);
        TICKER_CASCADE_LIMIT = b.comment("Maximum total steps per cascade invocation.")
                .defineInRange("cascade_work_limit", 8192, 1, 1_048_576);
        TICKER_ENERGY_PER_ADVANCE = b.comment("Additional AE energy consumed per extra tick advance (0 = free).")
                .defineInRange("energy_per_advance_ae", 0.0, 0.0, 1_000_000_000.0);
        TICKER_ENTROPY_PER_ADVANCE = b.comment("Poincare recurrence entropy (mB) inserted into the ME network per extra tick advance.")
                .defineInRange("entropy_per_advance_mb", 1, 0, 10_000);
        b.pop();

        b.push("entropy_generator");
        GEN_OUTPUT_MULTIPLIER = b.comment("Global FE/t output multiplier for all Entropy Recovery Generators.")
                .defineInRange("output_multiplier", 1.0, 0.0, 1_000.0);
        GEN_FUEL_PER_TICK = b.comment("Poincare recurrence entropy (mB) consumed per active tick.")
                .defineInRange("fuel_per_tick_mb", 2, 1, 8000);
        GEN_ALLOW_LOOP_CARD_RECYCLING = b.comment("Allow Loop Card to recycle entropy for zero net fuel consumption.")
                .define("allow_loop_card_recycling", true);
        GEN_LOOP_CARD_DIVISOR = b.comment("Output divisor applied when Loop Card recycling is active.")
                .defineInRange("loop_card_output_divisor", 8, 1, 1024);
        b.pop();

        b.push("recrystallizer");
        RECRYST_ENABLED = b.comment("Enable Recurrence Entropy Recrystallizer recipes.")
                .define("enabled", true);
        RECRYST_DEBRIS_ENABLED = b.comment("Enable Netherite Scrap -> Ancient Debris recrystallization.")
                .define("ancient_debris_enabled", true);
        RECRYST_DEBRIS_YIELD = b.comment("Ancient Debris yielded per Netherite Scrap operation (default 1).")
                .defineInRange("ancient_debris_yield", 1, 1, 64);
        RECRYST_DEBRIS_ENTROPY = b.comment("Entropy (mB) consumed per Ancient Debris operation.")
                .defineInRange("ancient_debris_entropy_mb", 10, 1, 8000);
        RECRYST_DEBRIS_CONSUMES = b.comment("Consume the Netherite Scrap input item instead of retaining it as a catalyst.")
                .define("ancient_debris_consumes_input", false);
        RECRYST_ORES_ENABLED = b.comment("Enable stone/deepslate -> ore recrystallization.")
                .define("ore_recrystallization_enabled", true);
        RECRYST_ORES_ENTROPY = b.comment("Entropy (mB) consumed per ore recrystallization operation.")
                .defineInRange("ore_entropy_mb", 1, 1, 8000);
        WORLD_SINGULARITY_ENABLED = b.comment("Allow dropping a Matter Ball into Poincare recurrence entropy source (and world simulator recipe) to create singularities.")
                .define("world_singularity_immersion_enabled", true);
        WORLD_SINGULARITY_YIELD = b.comment("Number of singularities produced per Matter Ball immersion.")
                .defineInRange("world_singularity_yield", 4, 1, 64);
        b.pop();

        b.push("crafting_ripper");
        RIPPER_NATIVE_TOOL_OPS_PER_TICK = b.comment("Maximum dynamic/enchanted single-pattern crafting operations executed per server tick (0 = unlimited).")
                .defineInRange("native_tool_ops_per_tick", 65_536, 0, 10_000_000);
        RIPPER_NATIVE_TOOL_MAX_TICK_MS = b.comment("Soft wall-clock budget in milliseconds per server tick for dynamic/enchanted crafting continuation (0 = unlimited, default; e.g. set 40 to spread heavy batches across ticks).")
                .defineInRange("native_tool_max_tick_millis", 0, 0, 5_000);
        RIPPER_ALLOW_AUTO_CATALOG = b.comment("Allow Loop Card to auto-enumerate recipes in the Crafting Ripper.")
                .define("allow_loop_card_auto_catalog", true);
        RIPPER_ENTROPY_PER_OP = b.comment("Entropy (mB) generated per crafting operation executed by the Crafting Ripper.")
                .defineInRange("entropy_per_operation_mb", 1, 0, 10_000);
        b.pop();

        b.push("channels");
        CHANNEL_OPTIMIZER_MULTIPLIER = b.comment("Channel capacity multiplier granted by the Supercomputing Crafting Optimizer Interface (1 disables scaling).")
                .defineInRange("optimizer_channel_multiplier", 2, 1, 1024);
        CONTROLLER_BASE_CHANNELS = b.comment("Base channel capacity per Loop ME Controller face.")
                .defineInRange("loop_controller_base_channels", 192, 0, 1_000_000);
        CONTROLLER_ALLOW_FE_REFILL = b.comment("Allow Loop ME Controller to refill internal AE power from FE stored in ME (requires Applied Flux).")
                .define("allow_controller_fe_refill", true);
        b.pop();

        b.push("loot");
        LOOT_MYSTERIOUS_CUBE_ENABLED = b.comment("Add Loop Crystal drop to AE2 mysterious cube (never triggers with Silk Touch).")
                .define("mysterious_cube_loop_crystal_enabled", true);
        LOOT_MYSTERIOUS_CUBE_COUNT = b.comment("Number of Loop Crystals dropped by AE2 mysterious cube when broken without Silk Touch.")
                .defineInRange("mysterious_cube_loop_crystal_count", 1, 0, 64);
        b.pop();

        SPEC = b.build();
    }

    private LoopTechConfig() {}

    public static void register(IEventBus modEventBus, ModContainer container) {
        modEventBus.addListener(LoopTechConfig::onConfigLoading);
        modEventBus.addListener(LoopTechConfig::onConfigReloading);
        modEventBus.addListener(LoopTechConfig::onConfigUnloading);
        container.registerConfig(ModConfig.Type.SERVER, SPEC, "ae2lpt-server.toml");
    }

    private static void onConfigLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SPEC) apply();
    }

    private static void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SPEC) apply();
    }

    private static void onConfigUnloading(ModConfigEvent.Unloading event) {
        if (event.getConfig().getSpec() == SPEC) {
            LoopTechRuntimeConfig.update(LoopTechRuntimeConfig.Snapshot.DEFAULT);
            com.example.ae2lightoptimizer.integration.LoopTickerTarget.refreshCascadeLimit();
            com.example.ae2lightoptimizer.hub.HubStructures.onConfigReloaded();
            com.example.ae2lightoptimizer.controller.LoopControllerEntity.repathAll();
        }
    }

    public static void apply() {
        if (!SPEC.isLoaded()) return;
        int min = HUB_MIN_SIZE.get();
        int max = Math.max(min, HUB_MAX_SIZE.get());
        var perMod = new LinkedHashMap<String, Boolean>();
        for (var entry : HUB_BYPASS_PER_MOD.entrySet()) {
            perMod.put(entry.getKey(), entry.getValue().get());
        }
        var excluded = EXCLUDED_COMPONENT_RECIPES.get().stream().map(String::valueOf).toList();
        var snapshot = new LoopTechRuntimeConfig.Snapshot(
                new LoopTechRuntimeConfig.LoopStorageConfig(MEGA_MULTIPLIER.get(), MEGA_UNLIMITED_TYPES.get()),
                new LoopTechRuntimeConfig.LoopComponentRecipeConfig(DYNAMIC_COMPONENT_RECIPES.get(), excluded),
                new LoopTechRuntimeConfig.HubBoundsConfig(min, max),
                new LoopTechRuntimeConfig.LoopTickerConfig(
                        TICKER_ENABLED.get(),
                        TICKER_BASE_RATE_CAP.get(),
                        TICKER_MAX_SPEED_CARDS.get(),
                        TICKER_ALLOW_CASCADE.get(),
                        TICKER_CASCADE_LIMIT.get(),
                        TICKER_ENERGY_PER_ADVANCE.get(),
                        TICKER_ENTROPY_PER_ADVANCE.get()),
                new LoopTechRuntimeConfig.EntropyGeneratorConfig(
                        GEN_OUTPUT_MULTIPLIER.get(),
                        GEN_FUEL_PER_TICK.get(),
                        GEN_ALLOW_LOOP_CARD_RECYCLING.get(),
                        GEN_LOOP_CARD_DIVISOR.get()),
                new LoopTechRuntimeConfig.RecrystallizerConfig(
                        RECRYST_ENABLED.get(),
                        RECRYST_DEBRIS_ENABLED.get(),
                        RECRYST_DEBRIS_YIELD.get(),
                        RECRYST_DEBRIS_ENTROPY.get(),
                        RECRYST_DEBRIS_CONSUMES.get(),
                        RECRYST_ORES_ENABLED.get(),
                        RECRYST_ORES_ENTROPY.get(),
                        WORLD_SINGULARITY_ENABLED.get(),
                        WORLD_SINGULARITY_YIELD.get()),
                new LoopTechRuntimeConfig.RipperConfig(
                        RIPPER_NATIVE_TOOL_OPS_PER_TICK.get(),
                        RIPPER_NATIVE_TOOL_MAX_TICK_MS.get(),
                        RIPPER_ALLOW_AUTO_CATALOG.get(),
                        RIPPER_ENTROPY_PER_OP.get()),
                new LoopTechRuntimeConfig.ChannelConfig(
                        CHANNEL_OPTIMIZER_MULTIPLIER.get(),
                        CONTROLLER_BASE_CHANNELS.get(),
                        CONTROLLER_ALLOW_FE_REFILL.get()),
                new LoopTechRuntimeConfig.LootConfig(
                        LOOT_MYSTERIOUS_CUBE_ENABLED.get(),
                        LOOT_MYSTERIOUS_CUBE_COUNT.get()),
                new LoopTechRuntimeConfig.HubBypassConfig(
                        HUB_ALLOW_EXTERNAL_BYPASS.get(),
                        perMod)
        );
        LoopTechRuntimeConfig.update(snapshot);
        com.example.ae2lightoptimizer.integration.LoopTickerTarget.refreshCascadeLimit();
        com.example.ae2lightoptimizer.hub.HubStructures.onConfigReloaded();
        com.example.ae2lightoptimizer.controller.LoopControllerEntity.repathAll();
    }

    private static boolean validPattern(Object value) {
        return value instanceof String pattern && pattern.matches("[a-z0-9_.-]+:(?:[a-z0-9_./-]+|\\*)");
    }
}
