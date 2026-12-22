package com.example.ae2lightoptimizer.mixin.virtual;

import com.example.ae2lightoptimizer.hub.addon.virtual.HubVirtualStructures;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

@Pseudo
@Mixin(targets = {"dev.ae2virtualexecutor.content.StellarPortEntity",
        "dev.ae2virtualexecutor.content.DimensionalModuleEntity",
        "dev.ae2virtualexecutor.content.ConfluenceCoreEntity"}, remap = false)
abstract class VeStellarOwnerMixin {
    @Inject(method = "controller", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$stellarOwner(CallbackInfoReturnable<Object> callback) {
        var host = HubVirtualStructures.portOwner(this);
        if (host != null) callback.setReturnValue(HubVirtualStructures.celestial(host) ? null : host);
    }
}
