package com.example.ae2lightoptimizer.block;

import com.example.ae2lightoptimizer.hub.HubBlockEntity;
import com.example.ae2lightoptimizer.Ae2LightOptimizer;
import com.example.ae2lightoptimizer.world.WorldSimulatorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Ae2LightOptimizer.NAMESPACE);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RecipeRingSolverTerminalBlockEntity>>
            RECIPE_RING_SOLVER_TERMINAL = BLOCK_ENTITIES.register(
                    "recipe_ring_solver_terminal",
                    () -> BlockEntityType.Builder.of(
                            RecipeRingSolverTerminalBlockEntity::new,
                            ModBlocks.RECIPE_RING_SOLVER_TERMINAL.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SupercomputingCraftingOptimizerInterfaceBlockEntity>>
            SUPERCOMPUTING_CRAFTING_OPTIMIZER_INTERFACE = BLOCK_ENTITIES.register(
                    "supercomputing_crafting_optimizer_interface",
                    () -> BlockEntityType.Builder.of(
                            SupercomputingCraftingOptimizerInterfaceBlockEntity::new,
                            ModBlocks.SUPERCOMPUTING_CRAFTING_OPTIMIZER_INTERFACE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CraftingRipperBlockEntity>>
            CRAFTING_RIPPER = BLOCK_ENTITIES.register("crafting_ripper",
                    () -> BlockEntityType.Builder.of(CraftingRipperBlockEntity::new, ModBlocks.CRAFTING_RIPPER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LoopPatternProviderProviderBlockEntity>>
            LOOP_PATTERN_PROVIDER_PROVIDER = BLOCK_ENTITIES.register("loop_pattern_provider_provider",
                    () -> BlockEntityType.Builder.of(LoopPatternProviderProviderBlockEntity::new, ModBlocks.LOOP_PATTERN_PROVIDER_PROVIDER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LoopCondenserBlockEntity>>
            LOOP_CONDENSER = BLOCK_ENTITIES.register("loop_condenser",
                    () -> BlockEntityType.Builder.of(LoopCondenserBlockEntity::new,
                            ModBlocks.LOOP_CONDENSER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LoopTickerBlockEntity>>
            LOOP_TICKER = BLOCK_ENTITIES.register("loop_ticker",
                    () -> BlockEntityType.Builder.of(LoopTickerBlockEntity::new, ModBlocks.LOOP_TICKER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LoopIntegratedCpuBlockEntity>>
            LOOP_INTEGRATED_CPU = BLOCK_ENTITIES.register("loop_integrated_cpu",
                    () -> BlockEntityType.Builder.of(
                            LoopIntegratedCpuBlockEntity::new, ModBlocks.LOOP_INTEGRATED_CPU.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorldSimulatorBlockEntity>>
            WORLD_SIMULATOR = BLOCK_ENTITIES.register("loop_world_simulator", () -> BlockEntityType.Builder.of(WorldSimulatorBlockEntity::new, ModBlocks.WORLD_SIMULATOR.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorldSimulatorBlockEntity>>
            RECURRENCE_ENTROPY_RECRYSTALLIZER = BLOCK_ENTITIES.register("recurrence_entropy_recrystallizer", () -> BlockEntityType.Builder.of((pos, state) -> new WorldSimulatorBlockEntity(pos, state, true), ModBlocks.RECURRENCE_ENTROPY_RECRYSTALLIZER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HubBlockEntity>> INTEGRATION_HUB = BLOCK_ENTITIES.register("loop_integration_hub", () -> BlockEntityType.Builder.of(HubBlockEntity::new,ModBlocks.HUB_FRAME.get(), ModBlocks.HUB_GLASS.get(), ModBlocks.HUB_PLACEHOLDER.get()).build(null));

    private ModBlockEntities() {
    }
}