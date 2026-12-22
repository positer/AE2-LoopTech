package com.example.ae2lightoptimizer.mixin.virtual;

import com.example.ae2lightoptimizer.hub.addon.virtual.HubVirtualStructures;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

@Pseudo
@Mixin(targets = {"dev.ae2virtualexecutor.content.DeviceEntity"}, remap = false)
abstract class VeStellarMixin {
    @Inject(method = {"checkStructure", "refreshPorts"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$useHubPorts(CallbackInfo callback) {
        if (HubVirtualStructures.managed(this)) callback.cancel();
    }

    @Inject(method = "structureFormed", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$stellarActive(CallbackInfoReturnable<Boolean> callback) {
        if (HubVirtualStructures.managed(this)) callback.setReturnValue(true);
    }
}
