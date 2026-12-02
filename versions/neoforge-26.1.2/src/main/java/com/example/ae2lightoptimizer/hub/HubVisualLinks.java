package com.example.ae2lightoptimizer.hub;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Baked connected textures: only one small state update when a neighboring block changes. */
public final class HubVisualLinks {
    private HubVisualLinks() {}
    private static final Direction[] SIDES = Direction.values();
    private static BooleanProperty key(Direction side) {
        return switch (side) {
            case UP -> BlockStateProperties.UP;
            case DOWN -> BlockStateProperties.DOWN;
            case NORTH -> BlockStateProperties.NORTH;
            case SOUTH -> BlockStateProperties.SOUTH;
            case WEST -> BlockStateProperties.WEST;
            case EAST -> BlockStateProperties.EAST;
        };
    }
    public static void define(StateDefinition.Builder<Block, BlockState> builder) {
        for (Direction side : SIDES) builder.add(key(side));
    }
    public static BlockState unlinked(BlockState state) {
        for (Direction side : SIDES) state = state.setValue(key(side), false);
        return state;
    }
    public static BlockState placed(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction side : SIDES) state = neighbor(state, side, level.getBlockState(pos.relative(side)));
        return state;
    }
    /** Formed FRAME bits use real adjacency inside their own validated cube, not
     * the identity of arbitrary touching blocks. Uses the already existing six keys. */
    static BlockState paint(net.minecraft.server.level.ServerLevel level, BlockPos pos, BlockState old,
                            BlockState next, HubStructure hub) {
        if (!(next.getBlock() instanceof HubBlock frame) || frame.kind!=HubBlock.Kind.FRAME) return next;
        if (hub!=null) {
            var a=hub.anchor();int n=hub.size();
            for (Direction d:SIDES) {
                BlockPos p=pos.relative(d);
                next=next.setValue(key(d),p.getX()>=a.getX()&&p.getY()>=a.getY()&&p.getZ()>=a.getZ()
                    &&p.getX()<a.getX()+n&&p.getY()<a.getY()+n&&p.getZ()<a.getZ()+n);
            }
        } else if (old.getValue(HubBlock.FORMED)) {
            next=unlinked(next);
            for (Direction d:SIDES) {
                BlockPos p=pos.relative(d);
                if (level.hasChunkAt(p)) next=neighbor(next,d,level.getBlockState(p));
            }
        }
        return next;
    }
    public static BlockState neighbor(BlockState state, Direction side, BlockState adjacent) {
        if (state.getBlock() instanceof HubBlock frame && frame.kind==HubBlock.Kind.FRAME
                && state.getValue(HubBlock.FORMED)) return state;
        // The opaque frame alone owns the border where it meets a glass panel.
        // A free/spare glass block still has all four of its individual borders.
        boolean joins=adjacent.is(state.getBlock())
            || state.getBlock() instanceof HubBlock self && self.kind==HubBlock.Kind.GLASS
                && adjacent.getBlock() instanceof HubBlock other && other.kind==HubBlock.Kind.FRAME;
        return state.setValue(key(side),joins);
    }
}
