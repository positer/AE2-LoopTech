package com.example.ae2lightoptimizer.hub;
import appeng.block.AEBaseEntityBlock;
import com.example.ae2lightoptimizer.hub.ui.HubUi;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Physical shells store neither members nor their items. */
public final class HubBlock extends AEBaseEntityBlock<HubBlockEntity> {
    public enum Kind { FRAME, GLASS, PLACEHOLDER }
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    public static final BooleanProperty CONTROLLER_ONLINE = BooleanProperty.create("controller_online");
    public final Kind kind;
    public HubBlock(Properties properties, Kind kind) {
        super(properties); this.kind = kind;
        registerDefaultState(HubVisualLinks.unlinked(defaultBlockState()).setValue(FORMED, false).setValue(CONTROLLER_ONLINE,false));
    }
    @Override public appeng.api.orientation.IOrientationStrategy getOrientationStrategy() { return appeng.api.orientation.OrientationStrategies.none(); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        super.createBlockStateDefinition(b); b.add(FORMED,CONTROLLER_ONLINE); HubVisualLinks.define(b);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var s = super.getStateForPlacement(context);
        return s == null ? null : HubVisualLinks.placed(s,context.getLevel(),context.getClickedPos());
    }
    @Override public BlockState updateShape(BlockState s, Direction d, BlockState adjacent, LevelAccessor level, BlockPos pos, BlockPos n) {
        return HubVisualLinks.neighbor(super.updateShape(s,d,adjacent,level,pos,n),d,adjacent);
    }
    @Override public int getLightBlock(BlockState s,BlockGetter level,BlockPos p) {return kind==Kind.GLASS ? 15 : super.getLightBlock(s,level,p);}
    @Override public boolean propagatesSkylightDown(BlockState s,BlockGetter l,BlockPos p){return kind != Kind.GLASS && super.propagatesSkylightDown(s,l,p);}
    @Override public boolean skipRendering(BlockState state, BlockState next, Direction d) {
        return kind == Kind.GLASS && next.is(this) || super.skipRendering(state,next,d);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player player, BlockHitResult hit) {
        if (!s.getValue(FORMED)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp && l.getBlockEntity(p) instanceof HubBlockEntity be)
            HubUi.open(sp,be);
        return InteractionResult.SUCCESS;
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos p,Player player,InteractionHand hand,BlockHitResult hit) {
        if (s.getValue(FORMED) && player.isShiftKeyDown() && player instanceof ServerPlayer sp
            && l.getBlockEntity(p) instanceof HubBlockEntity be && HubUi.insertUpgrades(sp,be,hand))
            return ItemInteractionResult.SUCCESS;
        return super.useItemOn(stack,s,l,p,player,hand,hit);
    }
}
