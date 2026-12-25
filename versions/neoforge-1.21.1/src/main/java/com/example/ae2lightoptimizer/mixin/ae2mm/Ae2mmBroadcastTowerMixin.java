package com.example.ae2lightoptimizer.mixin.ae2mm;

import appeng.api.crafting.IPatternDetails;
import com.example.ae2lightoptimizer.block.Ae2mmBroadcastBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.tower.TowerProcessor", remap = false)
abstract class Ae2mmBroadcastTowerMixin {
    @Inject(method = "find", at = @At("RETURN"), cancellable = true, require = 0)
    private void ae2lpt$borrowTowerMatch(IPatternDetails pattern, CallbackInfoReturnable<Object> cir) {
        if (cir.getReturnValue() != null) return;
        Object matched = Ae2mmBroadcastBridge.matchBorrowedTower(pattern);
        if (matched != null) cir.setReturnValue(matched);
    }
}
