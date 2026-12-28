package com.example.ae2lightoptimizer.block;

import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.AEBaseEntityBlock;
import appeng.menu.locator.MenuLocators;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** AE2-style single-block pattern broadcast machine with three visual states. */
public final class LoopPatternProviderProviderBlock extends AEBaseEntityBlock<LoopPatternProviderProviderBlockEntity> {
    public enum VisualState implements StringRepresentable {
        OFFLINE("offline", 0),
        ONLINE("online", 7),
        BROADCASTING("broadcasting", 12);

        private final String serialized;
        private final int light;

        VisualState(String serialized, int light) {
            this.serialized = serialized;
            this.light = light;
        }

        @Override public String getSerializedName() { return serialized; }
        public int lightLevel() { return light; }
    }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<VisualState> STATE = EnumProperty.create("state", VisualState.class);

    public LoopPatternProviderProviderBlock(BlockBehaviour.Properties properties) {
        super(properties.noOcclusion().lightLevel(state -> state.getValue(STATE).lightLevel()));
        registerDefaultState(defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(STATE, VisualState.OFFLINE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STATE); // AE2 registers FACING through the orientation strategy.
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(STATE, VisualState.OFFLINE);
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.horizontalFacing();
    }

    @Override
    protected BlockState updateBlockStateFromBlockEntity(BlockState state, LoopPatternProviderProviderBlockEntity host) {
        var level = host.getLevel();
        if (!host.canSyncVisuals() || level == null || level.getBlockState(host.getBlockPos()).getBlock() != this) {
            return state;
        }
        return state.setValue(STATE, host.visualState());
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos fromPos, boolean movedByPiston) {
        var host = getBlockEntity(level, pos);
        if (host != null) host.getLogic().updateRedstoneState();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof LoopPatternProviderProviderBlockEntity host) {
                host.openMenu(player, MenuLocators.forBlockEntity(host));
            }
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }
}
