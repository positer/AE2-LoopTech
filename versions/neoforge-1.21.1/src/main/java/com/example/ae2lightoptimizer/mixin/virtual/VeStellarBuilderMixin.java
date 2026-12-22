package com.example.ae2lightoptimizer.mixin.virtual;

import com.example.ae2lightoptimizer.hub.addon.virtual.HubVirtualStructures;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

@Pseudo
@Mixin(targets = {"dev.ae2virtualexecutor.multiblock.StellarAutoBuilder"}, remap = false)
abstract class VeStellarBuilderMixin {
    @Inject(method = {"request", "requestDismantle"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$noBlueprintJob(CallbackInfo callback) {
        if (HubVirtualStructures.builderManaged(this)) callback.cancel();
    }
}
