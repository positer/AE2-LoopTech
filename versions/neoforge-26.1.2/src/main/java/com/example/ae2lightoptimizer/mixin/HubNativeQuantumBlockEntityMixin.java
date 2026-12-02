package com.example.ae2lightoptimizer.mixin;

import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.me.cluster.MBCalculator;
import com.example.ae2lightoptimizer.hub.quantum.HubNativeQuantum;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=QuantumBridgeBlockEntity.class,remap=false)
abstract class HubNativeQuantumBlockEntityMixin {
    @Inject(method="updateMultiBlock",at=@At("HEAD"),cancellable=true)
    private void ae2lpt$preferPhysicalQuantumRing(BlockPos changed,CallbackInfo callback){
        var chamber=(QuantumBridgeBlockEntity)(Object)this;
        var cluster=chamber.getCluster();
        if(!HubNativeQuantum.isLoneCluster(cluster))return;
        if(!(chamber.getLevel() instanceof ServerLevel level)||MBCalculator.isModificationInProgress())return;
        if((level.hasChunkAt(changed)&&level.getBlockState(changed).is(AEBlocks.QUANTUM_RING.block()))
                ||!HubNativeQuantum.isolated(level,chamber.getBlockPos())){
            HubNativeQuantum.release(cluster,true);
            return;
        }
        // Keep the isolated lone hub chamber from being torn down by serverTick's native neighbor self-check.
        callback.cancel();
    }
}
