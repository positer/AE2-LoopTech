package com.example.ae2lightoptimizer.mixin;

import appeng.me.cluster.MBCalculator;
import com.example.ae2lightoptimizer.hub.addon.eco.HubNeoEcoMultiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Covers inherited MBCalculator entry points for Neo ECO 26.2.17+ and compatible addon calculators. */
@Mixin(value = MBCalculator.class, remap = false)
abstract class HubNeoEcoBaseCalculatorMixin {
    @Inject(method = "calculateMultiblock", at = @At("HEAD"), cancellable = true)
    private void ae2lpt$skipManagedCalculation(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        if (HubNeoEcoMultiblock.ownsTarget(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "updateMultiblockAfterNeighborChange", at = @At("HEAD"), cancellable = true)
    private void ae2lpt$skipManagedNeighborUpdate(ServerLevel level, BlockPos pos, BlockPos changedPos, CallbackInfo ci) {
        if (HubNeoEcoMultiblock.ownsTarget(this)) {
            ci.cancel();
        }
    }
}
