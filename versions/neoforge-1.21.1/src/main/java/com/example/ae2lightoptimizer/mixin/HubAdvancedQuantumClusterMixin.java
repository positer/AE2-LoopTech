package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubQuantum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.pedroksl.advanced_ae.common.cluster.AdvCraftingCPUCluster",remap=false)
public abstract class HubAdvancedQuantumClusterMixin {
    @Inject(method="isActive",at=@At("HEAD"),cancellable=true,require=0)
    private void ae2lpt$checkAllHubPartsConnected(CallbackInfoReturnable<Boolean> ci){
        if(!HubQuantum.matchesOnlinePool(this))ci.setReturnValue(false);
    }
    @Inject(method="getCoProcessors",at=@At("RETURN"),cancellable=true,require=0)
    private void ae2lpt$fluidDiskParallel(CallbackInfoReturnable<Integer> cir){
        int base=cir.getReturnValueI(), adjusted=HubQuantum.nativeCoWithDisks(this,base);
        if(base!=adjusted)cir.setReturnValue(adjusted);
    }
    @Inject(method="getAvailableStorage",at=@At("RETURN"),cancellable=true,require=0)
    private void ae2lpt$nonnegativeAdmission(CallbackInfoReturnable<Long> cir){
        long base=cir.getReturnValueJ(),adjusted=HubQuantum.usableStorage(this,base);
        if(base!=adjusted)cir.setReturnValue(adjusted);
    }
    @Inject(method="getActiveCPUs",at=@At("HEAD"),cancellable=true,require=0)
    private void ae2lpt$doNotAdvertiseRetiredJobs(CallbackInfoReturnable<java.util.List<?>> ci){
        if(HubQuantum.retired(this))ci.setReturnValue(java.util.List.of());
    }
}