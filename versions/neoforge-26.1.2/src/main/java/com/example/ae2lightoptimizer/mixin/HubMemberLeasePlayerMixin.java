package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.ui.HubMemberLease;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class HubMemberLeasePlayerMixin {
    @Inject(method = "isWithinBlockInteractionRange(Lnet/minecraft/core/BlockPos;D)Z", at = @At("HEAD"), cancellable = true)
    private void ae2lpt$bypassBlockInteractionRange(BlockPos pos, double distance, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer sp && HubMemberLease.shouldBypassDistance(sp, pos)) {
            cir.setReturnValue(true);
        }
    }
}
