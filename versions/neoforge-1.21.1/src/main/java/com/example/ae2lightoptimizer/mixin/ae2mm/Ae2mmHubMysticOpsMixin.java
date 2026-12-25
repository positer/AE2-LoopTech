package com.example.ae2lightoptimizer.mixin.ae2mm;

import com.example.ae2lightoptimizer.hub.addon.ae2mm.HubAe2mmStructures;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.MysticProjectionOperations", remap = false)
abstract class Ae2mmHubMysticOpsMixin {
    @Inject(method = "refresh", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$managedRefresh(
            ServerLevel level, @Coerce Object display, CallbackInfo ci) {
        if (HubAe2mmStructures.isManagedDisplay(display)) ci.cancel();
    }

    @Inject(method = "confirmWork", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$managedConfirmWork(
            @Coerce Object display, CallbackInfoReturnable<Boolean> cir) {
        if (HubAe2mmStructures.isManagedDisplay(display)) cir.setReturnValue(true);
    }
}
