package com.example.ae2lightoptimizer.mixin.ae2mm;

import com.example.ae2lightoptimizer.block.Ae2mmBroadcastBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.occultism.MysticProcessor", remap = false)
abstract class Ae2mmBroadcastMysticMixin {
    @WrapOperation(
            method = "pushPattern",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;", ordinal = 0),
            require = 0)
    private Object ae2lpt$borrowMysticSelection(Map<?, ?> published, Object key, Operation<Object> original) {
        Object found = original.call(published, key);
        return found != null ? found : Ae2mmBroadcastBridge.borrowedMysticSelectionForProcessor(this, key);
    }
}
