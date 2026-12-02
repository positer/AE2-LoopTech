package com.example.ae2lightoptimizer.mixin;

import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.me.cluster.implementations.QuantumCluster;
import com.example.ae2lightoptimizer.hub.quantum.HubNativeQuantumAttachment;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Collections;
import java.util.Iterator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=QuantumCluster.class,remap=false)
abstract class HubNativeQuantumClusterMixin implements HubNativeQuantumAttachment {
    @Unique
    private boolean ae2lpt$loneHubCluster;

    @Shadow public abstract QuantumBridgeBlockEntity getCenter();
    @Shadow abstract void setCenter(QuantumBridgeBlockEntity chamber);
    @Shadow private void setRing(QuantumBridgeBlockEntity[] ring){throw new AssertionError();}

    @Override
    public boolean ae2lpt$isLoneHubQuantumCluster() {
        return this.ae2lpt$loneHubCluster;
    }

    @Override public void ae2lpt$bindLoneQuantumCenter(QuantumBridgeBlockEntity chamber){
        this.ae2lpt$loneHubCluster = true;
        setRing(new QuantumBridgeBlockEntity[0]);
        setCenter(chamber);
    }

    @Inject(method="getBlockEntities",at=@At("HEAD"),cancellable=true)
    private void ae2lpt$loneBlockEntities(CallbackInfoReturnable<Iterator<QuantumBridgeBlockEntity>> cir){
        if(!this.ae2lpt$loneHubCluster) return;
        var center=getCenter();
        cir.setReturnValue(center==null?Collections.emptyIterator():Collections.singleton(center).iterator());
    }

    @Inject(method="isCorner",at=@At("HEAD"),cancellable=true)
    private void ae2lpt$loneNotCorner(QuantumBridgeBlockEntity chamber,CallbackInfoReturnable<Boolean> cir){
        if(this.ae2lpt$loneHubCluster) cir.setReturnValue(false);
    }

    // If a genuine bridge displaced this lens during a bulk update, native cleanup must
    // still unregister the old connection without overwriting the replacement's center.
    @WrapOperation(method="destroy",at=@At(value="INVOKE",
            target="Lappeng/blockentity/qnb/QuantumBridgeBlockEntity;updateStatus(Lappeng/me/cluster/implementations/QuantumCluster;BZ)V",
            ordinal=0))
    private void ae2lpt$preserveNativeQuantumReplacement(QuantumBridgeBlockEntity bridge,QuantumCluster next,
            byte flags,boolean update,Operation<Void> original){
        if(!this.ae2lpt$loneHubCluster || (Object)bridge.getCluster()==this)
            original.call(bridge,next,flags,update);
    }
}
