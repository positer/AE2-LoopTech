package com.example.ae2lightoptimizer.omni;

import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.api.util.DimensionalBlockPos;
import appeng.block.AEBaseEntityBlock;
import appeng.core.definitions.AEItems;
import appeng.util.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Full-cube omnidirectional wireless bridge core supporting six-sided ME connections and Integration Hub membership. */
public final class LoopWirelessBridgeCoreBlock extends AEBaseEntityBlock<OmniConnectorBlockEntity> {
    public LoopWirelessBridgeCoreBlock() {
        super(BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL));
    }

    @Override
    public IOrientationStrategy getOrientationStrategy() {
        return OrientationStrategies.none();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(AEItems.MEMORY_CARD.asItem())
                && level.getBlockEntity(pos) instanceof OmniConnectorBlockEntity connector) {
            if (!level.isClientSide()) {
                applyMemoryCard(stack, player, connector);
            }
            return ItemInteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof OmniConnectorBlockEntity endpoint) {
            if (!Platform.hasPermissions(new DimensionalBlockPos(level, pos), player)) {
                return InteractionResult.FAIL;
            }
            endpoint.open(player);
        }
        return InteractionResult.SUCCESS;
    }

    private static void applyMemoryCard(ItemStack stack, Player player, OmniConnectorBlockEntity connector) {
        if (player.isShiftKeyDown()) {
            OmniMemoryCard.write(stack, connector.linkId());
            player.displayClientMessage(
                    Component.translatable("message.ae2lpt.omni.link_copied", connector.linkId()), true);
            return;
        }
        String copied = OmniMemoryCard.read(stack);
        connector.selectLink(copied);
        player.displayClientMessage(
                Component.translatable("message.ae2lpt.omni.link_pasted", copied), true);
    }
}
