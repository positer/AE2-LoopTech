package com.example.ae2lightoptimizer.mixin.gravity;

import com.example.ae2lightoptimizer.hub.addon.gravity.HubGravityStructures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.lumina.lmb.core.Engine", remap = false)
abstract class HubGravityEngineMixin {
    @Inject(method = "tryForm", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$alreadyCompact(long anchor, CallbackInfoReturnable<Boolean> callback) {
        if (HubGravityStructures.compact(this, anchor) != null) callback.setReturnValue(true);
    }

    @Inject(method = "at", at = @At("RETURN"), cancellable = true, require = 0)
    private void ae2lpt$compactInstance(long anchor, CallbackInfoReturnable<Object> callback) {
        var compact = HubGravityStructures.compact(this, anchor);
        if (compact != null) {
            callback.setReturnValue(compact);
        }
    }
}
