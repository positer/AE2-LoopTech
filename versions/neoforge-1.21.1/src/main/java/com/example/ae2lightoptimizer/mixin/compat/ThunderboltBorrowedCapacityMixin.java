package com.example.ae2lightoptimizer.mixin.compat;

import appeng.api.networking.IGrid;
import com.example.ae2lightoptimizer.integration.OptimizerChannelCapacity;
import com.example.ae2lightoptimizer.network.ChannelCapacityPolicy;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Adjust only the supply read by this solve. Other callers have no grid context. */
@Mixin(targets = "com.moakiee.thunderbolt.core.channel.BorrowedCapacityCalculator", remap = false)
public abstract class ThunderboltBorrowedCapacityMixin {
    @ModifyExpressionValue(method = "solve", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/moakiee/thunderbolt/core/channel/HighCapacityChannelSupport;supplyPerController(I)I"))
    private static int ae2lf$optimizerSupply(int supply, @Local(argsOnly = true) IGrid grid) {
        return ChannelCapacityPolicy.effective(supply, OptimizerChannelCapacity.enabled(grid));
    }
}
