package com.example.ae2lightoptimizer.mixin.ae2mm;

import com.example.ae2lightoptimizer.hub.addon.ae2mm.HubAe2mmStructures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.factory.FactoryMachineTiers", remap = false)
abstract class Ae2mmHubFactoryTiersMixin {
    @Inject(method = "effective", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$managedEffectiveTier(
            @Coerce Object view, @Coerce Object formation, int paidTiers, CallbackInfoReturnable<Object> cir) {
        Object managed = HubAe2mmStructures.effectiveFactoryTier(formation, paidTiers);
        if (managed != null) cir.setReturnValue(managed);
    }
}
