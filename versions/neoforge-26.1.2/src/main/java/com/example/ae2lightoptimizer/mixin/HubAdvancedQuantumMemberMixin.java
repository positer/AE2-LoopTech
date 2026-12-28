package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubQuantum;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.pedroksl.advanced_ae.common.entities.AdvCraftingBlockEntity",remap=false)
public abstract class HubAdvancedQuantumMemberMixin {
    @Inject(method="updateMultiBlock",at=@At("HEAD"),cancellable=true,require=0)
    private void ae2lpt$preserveHubGeometry(BlockPos changed,CallbackInfo ci){
        if(HubQuantum.skipGeometry((BlockEntity)(Object)this))ci.cancel();
    }
    @Inject(method="breakCluster",at=@At("HEAD"),cancellable=true,require=0)
    private void ae2lpt$detachWithoutNativeDrops(CallbackInfo ci){
        if(HubQuantum.detaching((BlockEntity)(Object)this))ci.cancel();
    }
    @Inject(method="disconnect",at=@At("HEAD"),require=0)
    private void ae2lpt$checkpointOnNativeUnload(boolean changed,CallbackInfo ci){
        HubQuantum.disconnect((BlockEntity)(Object)this);
    }
    @Inject(method="saveAdditional",at=@At("TAIL"),require=0)
    private void ae2lpt$storeNativeActiveJobs(ValueOutput out,CallbackInfo ci){
        var cp=HubQuantum.activeCheckpoint((BlockEntity)(Object)this);
        if(cp==null)return;
        out.putBoolean("core",false);
        out.discard("cpus");
        out.discard("cpuList");
        out.discard("config");
        out.store(HubQuantum.CHECKPOINT,CompoundTag.CODEC,cp);
    }
    @Inject(method="loadTag",at=@At("TAIL"),require=0)
    private void ae2lpt$loadParkedNativeJobs(ValueInput in,CallbackInfo ci){
        in.read(HubQuantum.CHECKPOINT,CompoundTag.CODEC).ifPresent(cp->
            ((BlockEntity)(Object)this).getPersistentData().put(HubQuantum.CHECKPOINT,cp.copy()));
    }
}