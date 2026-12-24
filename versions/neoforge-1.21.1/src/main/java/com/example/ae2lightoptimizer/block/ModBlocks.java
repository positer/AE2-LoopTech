package com.example.ae2lightoptimizer.block;

import com.example.ae2lightoptimizer.hub.HubBlock;
import com.example.ae2lightoptimizer.Ae2LightOptimizer;
import com.example.ae2lightoptimizer.world.WorldSimulatorBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(Ae2LightOptimizer.NAMESPACE);

    public static final DeferredBlock<Block> RECIPE_RING_SOLVER_TERMINAL = BLOCKS.register(
            "recipe_ring_solver_terminal",
            () -> new RecipeRingSolverTerminalBlock(BlockBehaviour.Properties.of()
                    .strength(3.5F)
                    .sound(SoundType.METAL)));

    public static final DeferredBlock<Block> SUPERCOMPUTING_CRAFTING_OPTIMIZER_INTERFACE = BLOCKS.register(
            "supercomputing_crafting_optimizer_interface",
            () -> new SupercomputingCraftingOptimizerInterfaceBlock(BlockBehaviour.Properties.of()
                    .strength(3.5F)
                    .sound(SoundType.METAL)));

    public static final DeferredBlock<CraftingRipperBlock> CRAFTING_RIPPER = BLOCKS.register(
            "crafting_ripper", () -> new CraftingRipperBlock(
                    BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL)));

    public static final DeferredBlock<LoopPatternProviderProviderBlock> LOOP_PATTERN_PROVIDER_PROVIDER = BLOCKS.register(
            "loop_pattern_provider_provider", () -> new LoopPatternProviderProviderBlock(
                    BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL)));

    public static final DeferredBlock<LoopCondenserBlock> LOOP_CONDENSER = BLOCKS.register(
            "loop_condenser", LoopCondenserBlock::new);

    public static final DeferredBlock<LoopTickerBlock> LOOP_TICKER = BLOCKS.register("loop_ticker",
            () -> new LoopTickerBlock(BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL)));

    public static final DeferredBlock<Block> LOOP_CRYSTAL_BLOCK = BLOCKS.register("loop_crystal_block",
            () -> new Block(BlockBehaviour.Properties.of().strength(1.5F).sound(SoundType.GLASS).lightLevel(s -> 3)));
    public static final DeferredBlock<LoopIntegratedCpuBlock> LOOP_INTEGRATED_CPU = BLOCKS.register(
            "loop_integrated_cpu", () -> new LoopIntegratedCpuBlock(
                    BlockBehaviour.Properties.of().strength(2.2F).sound(SoundType.METAL)));

    public static final DeferredBlock<WorldSimulatorBlock> WORLD_SIMULATOR = BLOCKS.register(
            "loop_world_simulator", () -> new WorldSimulatorBlock(
                    BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL).noOcclusion()));

    public static final DeferredBlock<WorldSimulatorBlock> RECURRENCE_ENTROPY_RECRYSTALLIZER = BLOCKS.register(
            "recurrence_entropy_recrystallizer", () -> new WorldSimulatorBlock(
                    BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL).noOcclusion()));

    public static final DeferredBlock<HubBlock> HUB_FRAME = BLOCKS.register("loop_integration_hub_frame", () -> new HubBlock(BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL), HubBlock.Kind.FRAME));
    public static final DeferredBlock<HubBlock> HUB_GLASS = BLOCKS.register("loop_integration_hub_glass", () -> new HubBlock(BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.GLASS).noOcclusion(), HubBlock.Kind.GLASS));
    public static final DeferredBlock<HubBlock> HUB_PLACEHOLDER = BLOCKS.register("loop_integration_hub_placeholder", () -> new HubBlock(BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL), HubBlock.Kind.PLACEHOLDER));

    private ModBlocks() {
    }
}