package com.example.ae2lightoptimizer.mixin;

import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CraftingCPUCluster.class, remap = false)
abstract class HubCpuClusterGateMixin {
    @Inject(method = "isActive", at = @At("RETURN"), cancellable = true)
    private void ae2lpt$pauseDisconnectedHubCpu(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !HubCpu.clusterConnected((CraftingCPUCluster)(Object)this)) {
            cir.setReturnValue(false);
        }
    }
}
