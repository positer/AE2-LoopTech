package com.example.ae2lightoptimizer.world;

import appeng.api.AECapabilities;
import appeng.api.upgrades.Upgrades;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.core.definitions.AEItems;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import com.example.ae2lightoptimizer.block.ModBlockEntities;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.item.ModItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WorldSimulatorContent {
    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, "ae2lpt");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> RECRYSTALLIZATION_PARTICLE =
            PARTICLES.register("recrystallization", () -> new SimpleParticleType(false) {});

    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue AUTO;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ALLOW;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> DENY;
    private static final ModConfigSpec.DoubleValue ENERGY_PER_CYCLE_AE;
    private static final ModConfigSpec.DoubleValue CRYSTAL_OUTPUT_CHANCE;
    private static final ModConfigSpec.DoubleValue CRYSTAL_OUTPUT_MULTIPLIER;
    private static final ModConfigSpec.BooleanValue CRYSTAL_DEGRADE_ENABLED;
    private static final ModConfigSpec.DoubleValue CRYSTAL_DEGRADE_CHANCE;
    private static final ModConfigSpec.BooleanValue CRYSTAL_FLAWLESS_CAN_DEGRADE;
    private static final ModConfigSpec.EnumValue<com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.DegradeMode> CRYSTAL_DEGRADE_MODE;
    private static volatile long configRevision;

    static {
        var builder = new ModConfigSpec.Builder();
        AUTO = builder.comment("Import all supported world recipes when the allow list is empty.")
                .define("automatic", true);
        ALLOW = builder.comment("Exact recipe IDs or namespace wildcards, e.g. ae2:*.")
                .defineListAllowEmpty("allow", java.util.List.of(), WorldSimulatorContent::validPattern);
        DENY = builder.comment("Exact recipe IDs or namespace wildcards. Deny overrides allow.")
                .defineListAllowEmpty("deny", java.util.List.of(), WorldSimulatorContent::validPattern);
        ENERGY_PER_CYCLE_AE = builder.comment("AE energy consumed per world simulator settlement cycle (0 = free). At 4 speed cards (1 tick/cycle) this equals AE/t.")
                .defineInRange("energy_per_cycle_ae", 0.0, 0.0, 1_000_000_000.0);
        builder.push("crystal_growth");
        CRYSTAL_OUTPUT_CHANCE = builder.comment("Independent probability (0..1) that each participating budding block produces crystals in a cycle.")
                .defineInRange("output_chance", 1.0, 0.0, 1.0);
        CRYSTAL_OUTPUT_MULTIPLIER = builder.comment("Multiplier applied to base mature cluster crystal drops (0..64). Fractional expected values round stochastically.")
                .defineInRange("output_multiplier", 1.0, 0.0, 64.0);
        CRYSTAL_DEGRADE_ENABLED = builder.comment("Whether budding blocks can degrade or be consumed during simulated crystal growth.")
                .define("degrade_enabled", false);
        CRYSTAL_DEGRADE_CHANCE = builder.comment("Independent probability (0..1) that each eligible budding block degrades in a cycle (decoupled from output_chance).")
                .defineInRange("degrade_chance", 0.10, 0.0, 1.0);
        CRYSTAL_FLAWLESS_CAN_DEGRADE = builder.comment("Allow flawless / highest-tier budding blocks to degrade when degrade_enabled is true.")
                .define("flawless_can_degrade", false);
        CRYSTAL_DEGRADE_MODE = builder.comment("STEP_DOWN lowers the budding block along its mod's degradation chain until its depleted block; CONSUME removes it.")
                .defineEnum("degrade_mode", com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.DegradeMode.STEP_DOWN);
        builder.pop();
        SPEC = builder.build();
    }

    private WorldSimulatorContent() {}

    public static void register(IEventBus bus, ModContainer container) {
        WorldSimulatorMenu.MENUS.register(bus);
        PARTICLES.register(bus);
        bus.addListener((RegisterCapabilitiesEvent event) -> {
            registerCapabilities(event, ModBlockEntities.WORLD_SIMULATOR.get());
            registerCapabilities(event, ModBlockEntities.RECURRENCE_ENTROPY_RECRYSTALLIZER.get());
        });
        bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            registerMachine(ModBlocks.WORLD_SIMULATOR.get(), ModBlockEntities.WORLD_SIMULATOR.get(),
                    ModItems.WORLD_SIMULATOR.get());
            registerMachine(ModBlocks.RECURRENCE_ENTROPY_RECRYSTALLIZER.get(), ModBlockEntities.RECURRENCE_ENTROPY_RECRYSTALLIZER.get(),
                    ModItems.RECURRENCE_ENTROPY_RECRYSTALLIZER.get());
            Upgrades.add(AEItems.CAPACITY_CARD, ModBlocks.WORLD_SIMULATOR.get(), WorldSimulatorBlockEntity.UPGRADE_SLOTS);
        }));
        bus.addListener((ModConfigEvent.Loading event) -> configChanged(event));
        bus.addListener((ModConfigEvent.Reloading event) -> configChanged(event));
        bus.addListener((ModConfigEvent.Unloading event) -> {
            if (event.getConfig().getSpec() == SPEC) {
                com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.updateWorldSimulator(
                        com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.WorldSimulatorConfig.DEFAULT);
                configRevision++;
            }
        });
        NeoForge.EVENT_BUS.addListener(WorldRecipeCatalog::invalidate);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.OnDatapackSyncEvent event) -> {
            for (var type : WorldRecipeCatalog.supportedTypes()) {
                event.sendRecipes(type);
            }
        });
        container.registerConfig(ModConfig.Type.SERVER, SPEC, "ae2lpt-world-simulator.toml");
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event,
            BlockEntityType<WorldSimulatorBlockEntity> type) {
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, type, (machine, side) -> machine);
        event.registerBlockEntity(Capabilities.Item.BLOCK, type, WorldSimulatorBlockEntity::getExposedItemHandler);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, type, WorldSimulatorBlockEntity::fluidPort);
    }

    private static void registerMachine(WorldSimulatorBlock block, BlockEntityType<WorldSimulatorBlockEntity> type,
            BlockItem item) {
        block.setBlockEntity(WorldSimulatorBlockEntity.class, type, null, WorldSimulatorBlockEntity::tick);
        Upgrades.add(AEItems.SPEED_CARD, block, WorldSimulatorBlockEntity.UPGRADE_SLOTS);
        Upgrades.add(AEItems.CRAFTING_CARD, block, 1);
        AEBaseBlockEntity.registerBlockEntityItem(type, item);
    }

    private static void configChanged(ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC) {
            applyConfig();
            configRevision++;
        }
    }

    public static void applyConfig() {
        if (!SPEC.isLoaded()) return;
        var crystal = new com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.CrystalGrowthConfig(
                CRYSTAL_OUTPUT_CHANCE.get(),
                CRYSTAL_OUTPUT_MULTIPLIER.get(),
                CRYSTAL_DEGRADE_ENABLED.get(),
                CRYSTAL_DEGRADE_CHANCE.get(),
                CRYSTAL_FLAWLESS_CAN_DEGRADE.get(),
                CRYSTAL_DEGRADE_MODE.get());
        com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.updateWorldSimulator(
                new com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.WorldSimulatorConfig(
                        ENERGY_PER_CYCLE_AE.get(), crystal));
    }

    static long configRevision() {
        return configRevision;
    }

    static boolean permits(String id, String type) {
        if (!SPEC.isLoaded()) {
            return true;
        }
        return DENY.get().stream().noneMatch(pattern -> matches(pattern, id, type))
                && ((AUTO.get() && ALLOW.get().isEmpty())
                    || ALLOW.get().stream().anyMatch(pattern -> matches(pattern, id, type)));
    }

    private static boolean validPattern(Object value) {
        return value instanceof String pattern
                && pattern.matches("[a-z0-9_.-]+:(?:[a-z0-9_./-]+|\\*)");
    }

    private static boolean matches(String pattern, String id, String type) {
        if (pattern.endsWith(":*")) {
            return id.startsWith(pattern.substring(0, pattern.length() - 1));
        }
        return pattern.equals(id) || pattern.equals(type);
    }
}
