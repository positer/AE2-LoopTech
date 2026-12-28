package com.example.ae2lightoptimizer.mixin.compat;

import appeng.api.networking.IGrid;
import com.example.ae2lightoptimizer.integration.OptimizerChannelCapacity;
import com.example.ae2lightoptimizer.network.ChannelCapacityPolicy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep the displayed network total consistent with the optimizer on this grid. */
@Mixin(targets = "com.moakiee.thunderbolt.core.channel.HighCapacityChannelSupport", remap = false)
public abstract class ThunderboltSupplyMixin {
    @Inject(method = "calculateHighCapacityNetworkCapacity", at = @At("RETURN"), cancellable = true, require = 0)
    private static void ae2lf$doubleNetworkTotal(IGrid grid, CallbackInfoReturnable<Integer> cir) {
        if (OptimizerChannelCapacity.enabled(grid)) {
            cir.setReturnValue(ChannelCapacityPolicy.effective(cir.getReturnValue(), true));
        }
    }
}
