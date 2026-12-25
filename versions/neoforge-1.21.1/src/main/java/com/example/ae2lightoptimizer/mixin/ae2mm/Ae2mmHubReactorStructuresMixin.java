package com.example.ae2lightoptimizer.mixin.ae2mm;

import com.example.ae2lightoptimizer.hub.addon.ae2mm.HubAe2mmStructures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.reactor.ReactorStructures", remap = false)
abstract class Ae2mmHubReactorStructuresMixin {
    @Inject(method = {"refreshIfDue", "refresh"}, at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$skipManagedReactorRefresh(@Coerce Object controller, CallbackInfo ci) {
        if (HubAe2mmStructures.isManagedReactor(controller)) ci.cancel();
    }
}
