package com.example.ae2lightoptimizer.entropy;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.AEBaseEntityBlock;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class EntropyGeneratorBlock extends AEBaseEntityBlock<EntropyGeneratorEntity> {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private final int coreSize;

    public EntropyGeneratorBlock(Properties properties, int coreSize) {
        super(properties);
        this.coreSize = coreSize;
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    public int coreSize() { return coreSize; }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.horizontalFacing();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!EntropyContent.containsEntropy(stack)) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide() && getBlockEntity(level, pos) instanceof EntropyGeneratorEntity machine) {
            net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, machine.fuelPort());
        }
        return net.minecraft.world.ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.phys.BlockHitResult hit) {
        if (getBlockEntity(level, pos) instanceof EntropyGeneratorEntity machine) {
            if (!level.isClientSide()) {
                MenuOpener.open(EntropyGeneratorMenu.TYPE.get(), player, MenuLocators.forBlockEntity(machine));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
