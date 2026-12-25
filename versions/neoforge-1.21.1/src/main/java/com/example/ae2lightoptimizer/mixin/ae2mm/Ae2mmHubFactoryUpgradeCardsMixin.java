package com.example.ae2lightoptimizer.mixin.ae2mm;

import com.example.ae2lightoptimizer.hub.addon.ae2mm.HubAe2mmStructures;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.FactoryUpgradeCards", remap = false)
abstract class Ae2mmHubFactoryUpgradeCardsMixin {
    @Inject(method = "controllers", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$managedControllers(@Coerce Object controller, CallbackInfoReturnable<List<?>> cir) {
        List<?> managed = HubAe2mmStructures.factoryControllers(controller);
        if (managed != null) cir.setReturnValue(managed);
    }

    @Inject(method = "parallelSquared", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$managedParallelSquared(@Coerce Object controller, CallbackInfoReturnable<Boolean> cir) {
        Boolean managed = HubAe2mmStructures.factoryParallelSquared(controller);
        if (managed != null) cir.setReturnValue(managed);
    }
}
