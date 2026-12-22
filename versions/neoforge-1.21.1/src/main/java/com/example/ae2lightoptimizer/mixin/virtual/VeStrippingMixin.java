package com.example.ae2lightoptimizer.mixin.virtual;

import com.example.ae2lightoptimizer.hub.addon.virtual.HubVirtualStructures;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

@Pseudo
@Mixin(targets = {"dev.ae2virtualexecutor.stripping.StrippingHubEntity"}, remap = false)
abstract class VeStrippingMixin {
    @Inject(method = "hatches", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$realHatches(CallbackInfoReturnable<List<BlockEntity>> callback) {
        var hatches = HubVirtualStructures.hatches(this);
        if (hatches != null) callback.setReturnValue(hatches);
    }

    @Inject(method = "activeModule", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$realModule(@Coerce Object role, CallbackInfoReturnable<Boolean> callback) {
        var result = HubVirtualStructures.module(this, role);
        if (result != null) callback.setReturnValue(result);
    }

    @Inject(method = "controllerForSocket", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$owner(Level level, BlockPos pos, @Coerce Object role, CallbackInfoReturnable<Object> callback) {
        var hub = HubVirtualStructures.socketOwner(level, pos, role);
        if (hub != null) callback.setReturnValue(hub);
    }

    @Inject(method = "withinMenuRange", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$atHatch(Player player, CallbackInfoReturnable<Boolean> callback) {
        var hatches = HubVirtualStructures.hatches(this);
        if (hatches == null) return;
        var host = (BlockEntity)(Object)this;
        callback.setReturnValue(player.level() == host.getLevel() && (player.distanceToSqr(host.getBlockPos().getCenter()) <= 64
                || hatches.stream().anyMatch(h -> !h.isRemoved() && player.distanceToSqr(h.getBlockPos().getCenter()) <= 64)));
    }
}
