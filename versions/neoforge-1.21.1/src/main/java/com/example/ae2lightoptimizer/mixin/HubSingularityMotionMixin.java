package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniExtras;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.blockentity.SingularityMotionState", remap = false)
abstract class HubSingularityMotionMixin {
    @Inject(method = "startBlockReason", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$requirePhysicalMotionClearance(CallbackInfoReturnable<String> callback) {
        if (HubOmniExtras.stationaryMotion(this)) callback.setReturnValue("incomplete");
    }
}
