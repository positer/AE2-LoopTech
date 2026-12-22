package com.example.ae2lightoptimizer.mixin.virtual;

import com.example.ae2lightoptimizer.hub.addon.virtual.HubVirtualStructures;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

@Pseudo
@Mixin(targets = {"dev.ae2virtualexecutor.starweb.StarwebT2ControllerEntity"}, remap = false)
abstract class VeCelestialMixin {
    @Inject(method = "envelopedTier1Pos", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$realInnerWeb(CallbackInfoReturnable<BlockPos> callback) {
        var pos = HubVirtualStructures.innerWeb(this);
        if (pos != null) callback.setReturnValue(pos);
    }

    @Inject(method = "domainCenter", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$localCenter(CallbackInfoReturnable<BlockPos> callback) {
        var pos = HubVirtualStructures.center(this);
        if (pos != null) callback.setReturnValue(pos);
    }
}
