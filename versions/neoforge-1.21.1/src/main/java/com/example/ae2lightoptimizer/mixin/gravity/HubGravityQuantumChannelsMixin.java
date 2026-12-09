package com.example.ae2lightoptimizer.mixin.gravity;

import appeng.api.networking.IGrid;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.lumina.ae2_gvt.quantum.QuantumChannels", remap = false)
abstract class HubGravityQuantumChannelsMixin {
    @Inject(method = "left", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$sharedBudget(IGrid grid, CallbackInfoReturnable<Integer> callback) {
        Integer maximum = HubNetwork.wirelessPanelMaximum(grid);
        if (maximum == null) return;
        callback.setReturnValue(maximum == -1 ? -2 : Math.max(0, maximum - grid.getPathingService().getUsedChannels()));
    }
}
