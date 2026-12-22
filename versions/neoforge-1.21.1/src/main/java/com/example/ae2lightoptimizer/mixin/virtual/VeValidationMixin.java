package com.example.ae2lightoptimizer.mixin.virtual;

import com.example.ae2lightoptimizer.hub.addon.virtual.HubVirtualStructures;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

@Pseudo
@Mixin(targets = {"dev.ae2virtualexecutor.starweb.StarwebController",
        "dev.ae2virtualexecutor.stripping.StrippingHubEntity"}, remap = false)
abstract class VeValidationMixin {
    @Inject(method = "validate", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$useHubGeometry(CallbackInfo callback) {
        if (HubVirtualStructures.managed(this)) callback.cancel();
    }

    @Inject(method = "start", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$noBlueprintJob(CallbackInfoReturnable<Boolean> callback) {
        if (HubVirtualStructures.managed(this)) callback.setReturnValue(false);
    }
}
