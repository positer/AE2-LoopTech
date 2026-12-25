package com.example.ae2lightoptimizer.mixin.ae2mm;

import com.example.ae2lightoptimizer.hub.addon.ae2mm.HubAe2mmStructures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.FactoryControllerBlockEntity", remap = false)
abstract class Ae2mmHubFactoryControllerMixin {
    @Inject(method = "isUpgradeController", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$managedUpgradeRole(CallbackInfoReturnable<Boolean> cir) {
        Boolean managed = HubAe2mmStructures.isFactoryUpgradeController(this);
        if (managed != null) cir.setReturnValue(managed);
    }
}
