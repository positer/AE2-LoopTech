package com.example.ae2lightoptimizer.world;

import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.AEBaseEntityBlock;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class WorldSimulatorBlock extends AEBaseEntityBlock<WorldSimulatorBlockEntity> {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public WorldSimulatorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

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
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        var probe = ItemAccess.forStack(stack.copy()).getCapability(Capabilities.Fluid.ITEM);
        if (probe == null || java.util.stream.IntStream.range(0, probe.size()).noneMatch(i -> probe.getAmountAsLong(i) > 0)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!level.isClientSide() && getBlockEntity(level, pos) instanceof WorldSimulatorBlockEntity machine) {
            var held = ItemAccess.forPlayerInteraction(player, hand).getCapability(Capabilities.Fluid.ITEM);
            if (held != null) {
                try (var transaction = Transaction.openRoot()) {
                    if (ResourceHandlerUtil.move(held, machine.fluidPort(), resource -> true,
                            machine.tankCapacity(), transaction) > 0) transaction.commit();
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.phys.BlockHitResult hit) {
        if (getBlockEntity(level, pos) instanceof WorldSimulatorBlockEntity machine) {
            if (!level.isClientSide()) {
                var menu = machine.isRecrystallizer() ? WorldSimulatorMenu.RECRYSTALLIZER_TYPE : WorldSimulatorMenu.TYPE;
                MenuOpener.open(menu.get(), player, MenuLocators.forBlockEntity(machine));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
