package com.example.ae2lightoptimizer.factory;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Dispatches native server-side clicks while keeping the simulated player's inventory isolated. */
public final class FactoryBlockInteraction {
    private static final GameProfile PROFILE = new GameProfile(
            UUID.fromString("818665fa-00f7-4e1d-9bb4-fa19917dc156"), "[AE2LpT Factory]");

    private FactoryBlockInteraction() {}

    /** Extra keys (for example C) are available to server-side interaction handlers. */
    public static Set<String> heldKeys(Player player) {
        return player instanceof Actor actor ? actor.keys : Set.of();
    }

    static void execute(ServerLevel level, FactoryInteraction interaction, List<BlockPos> targets,
            List<BlockPos> containers, Predicate<ItemStack> filter) {
        var face = Direction.valueOf(interaction.face().toUpperCase(Locale.ROOT));
        for (var target : targets) {
            if (!level.hasChunkAt(target) || level.getBlockState(target).isAir()) continue;
            var actor = new Actor(level, interaction.keys());
            var normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
            var contact = Vec3.atCenterOf(target).add(normal.scale(0.5));
            var eye = contact.add(normal);
            actor.setPos(eye.x, eye.y - actor.getEyeHeight(), eye.z);
            actor.lookAt(Anchor.EYES, contact);
            if (!level.mayInteract(actor, target)) continue;

            var borrowed = filter == null ? null : borrow(level, containers, filter);
            if (filter != null && borrowed == null) return;
            if (borrowed != null) actor.setItemInHand(InteractionHand.MAIN_HAND, borrowed.stack());
            try {
                if (interaction.leftClick()) {
                    // A tap starts vanilla's attack, but there is no player ticking to hold mining down.
                    actor.gameMode.handleBlockBreakAction(target, Action.START_DESTROY_BLOCK,
                            face, level.getMaxBuildHeight(), 0);
                } else {
                    var hand = InteractionHand.MAIN_HAND;
                    var hit = new BlockHitResult(contact, face, target, false);
                    var result = actor.gameMode.useItemOn(actor, level, actor.getItemInHand(hand), hand, hit);
                    if (result == InteractionResult.PASS && !actor.getItemInHand(hand).isEmpty()) {
                        actor.gameMode.useItem(actor, level, actor.getItemInHand(hand), hand);
                    }
                }
            } finally {
                if (interaction.leftClick()) level.destroyBlockProgress(actor.getId(), target, -1);
                returnInventory(level, target, actor, borrowed);
            }
        }
    }

    private static Borrowed borrow(ServerLevel level, List<BlockPos> containers, Predicate<ItemStack> matches) {
        for (var pos : containers) {
            if (!level.hasChunkAt(pos)) continue;
            var borrowed = take(level, pos, null, matches);
            if (borrowed != null) return borrowed;
            for (var face : Direction.values()) {
                borrowed = take(level, pos, face, matches);
                if (borrowed != null) return borrowed;
            }
        }
        return null;
    }

    private static Borrowed take(ServerLevel level, BlockPos pos, Direction face, Predicate<ItemStack> matches) {
        var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face);
        if (handler == null) return null;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            var stack = handler.getStackInSlot(slot);
            if (stack.isEmpty() || !matches.test(stack)) continue;
            var extracted = handler.extractItem(slot, 1, false);
            if (!extracted.isEmpty()) return new Borrowed(pos, face, slot, extracted);
        }
        return null;
    }

    private static void returnInventory(ServerLevel level, BlockPos target, Actor actor, Borrowed borrowed) {
        var inventory = actor.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var result = inventory.removeItemNoUpdate(slot);
            if (result.isEmpty()) continue;
            if (borrowed != null) result = borrowed.putBack(level, result);
            if (!result.isEmpty()) {
                var pos = borrowed != null && level.hasChunkAt(borrowed.pos()) ? borrowed.pos() : target;
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, result));
            }
        }
    }

    private record Borrowed(BlockPos pos, Direction face, int slot, ItemStack stack) {
        private ItemStack putBack(ServerLevel level, ItemStack remainder) {
            if (!level.hasChunkAt(pos)) return remainder;
            var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, face);
            if (handler == null) return remainder;
            if (slot < handler.getSlots()) remainder = handler.insertItem(slot, remainder, false);
            for (int i = 0; i < handler.getSlots() && !remainder.isEmpty(); i++) {
                if (i != slot) remainder = handler.insertItem(i, remainder, false);
            }
            return remainder;
        }
    }

    private static final class Actor extends FakePlayer {
        private final Set<String> keys;

        private Actor(ServerLevel level, Set<String> keys) {
            super(level, PROFILE);
            this.keys = keys;
            boolean shift = keys.contains("shift") || keys.contains("left_shift") || keys.contains("right_shift");
            setShiftKeyDown(shift);
        }
    }
}
