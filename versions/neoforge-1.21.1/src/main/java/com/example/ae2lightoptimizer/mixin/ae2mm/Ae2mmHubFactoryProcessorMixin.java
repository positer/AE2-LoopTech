package com.example.ae2lightoptimizer.mixin.ae2mm;

import com.example.ae2lightoptimizer.block.Ae2mmBroadcastBridge;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.HubAe2mmStructures;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.factory.FactoryProcessor", remap = false)
abstract class Ae2mmHubFactoryProcessorMixin {
    @Inject(method = "host", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$managedHost(@Coerce Object controller, CallbackInfoReturnable<Object> cir) {
        Object managed = HubAe2mmStructures.factoryHost(controller);
        if (managed == HubAe2mmStructures.NO_HOST) cir.setReturnValue(null);
        else if (managed != null) cir.setReturnValue(managed);
    }

    @Inject(method = "refresh", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$managedRefresh(@Coerce Object controller, CallbackInfo ci) {
        if (HubAe2mmStructures.refreshFactoryProcessor(this, controller)) ci.cancel();
    }

    @WrapOperation(
            method = "batchRecipe",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;", ordinal = 0),
            require = 0)
    private Object ae2lpt$borrowBatchPattern(Map<?, ?> available, Object key, Operation<Object> original) {
        Object found = original.call(available, key);
        return found != null ? found : Ae2mmBroadcastBridge.borrowedPatternForProcessor(this, key);
    }
}
