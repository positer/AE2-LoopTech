package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.eco.HubNeoEcoMultiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {
        "cn.dancingsnow.neoecoae.multiblock.calculator.NEFootprintCalculator",
        "cn.dancingsnow.neoecoae.multiblock.calculator.NEClusterCalculator",
        "cn.dancingsnow.neoecoae.multiblock.calculator.NEIntegratedWorkingStationClusterCalculator",
        "cn.dancingsnow.neoecoae.multiblock.calculator.NEIntegratedWorkingStationControllerCalculator"
}, remap = false)
abstract class HubNeoEcoCalculatorMixin {
    @Inject(method = "calculateMultiblock", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$skipManagedCalculation(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        if (HubNeoEcoMultiblock.ownsTarget(this)) {
            ci.cancel();
        }
    }

    @Inject(method = "updateMultiblockAfterNeighborUpdate", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$skipManagedNeighborUpdate(ServerLevel level, BlockPos pos, BlockPos changedPos, CallbackInfo ci) {
        if (HubNeoEcoMultiblock.ownsTarget(this)) {
            ci.cancel();
        }
    }
}
