package com.example.ae2lightoptimizer.mixin;

import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;
import com.example.ae2lightoptimizer.hub.cpu.HubCpuMemberAccess;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingBlockEntity.class, remap = false)
abstract class HubCpuMemberMixin implements HubCpuMemberAccess {
    @Shadow private CraftingCPUCluster cluster;
    @Unique private CompoundTag ae2lpt$hubCpuCheckpoint;
    @Unique private boolean ae2lpt$holdHubCpuCheckpoint;

    @Inject(method = "updateMultiBlock", at = @At("HEAD"), cancellable = true)
    private void ae2lpt$skipPhysicalGeometry(BlockPos neighbor, CallbackInfo ci) {
        if (HubCpu.owns((CraftingBlockEntity)(Object)this) || ae2lpt$holdHubCpuCheckpoint) ci.cancel();
    }

    @Override
    public void ae2lpt$checkpointHubCpu(CraftingCPUCluster cluster, ServerLevel level) {
        var tag = new CompoundTag();
        cluster.writeToNBT(tag, level.registryAccess());
        ae2lpt$retainHubCheckpoint(tag);
    }

    @Override
    public CompoundTag ae2lpt$getHubCheckpoint(){return ae2lpt$hubCpuCheckpoint;}
    @Override
    public void ae2lpt$retainHubCheckpoint(CompoundTag checkpoint){
        ae2lpt$hubCpuCheckpoint=checkpoint.copy();
        ae2lpt$holdHubCpuCheckpoint=true;
        var member=(CraftingBlockEntity)(Object)this;
        member.setPreviousState(checkpoint.copy());
        member.saveChanges();
    }

    @Override
    public void ae2lpt$detachHubCpu(CraftingCPUCluster expected) {
        if (cluster == expected) cluster = null;
    }

    @Override
    public void ae2lpt$clearHubCheckpoint() {
        ae2lpt$hubCpuCheckpoint = null;
        ae2lpt$holdHubCpuCheckpoint = false;
    }

    @Override
    public boolean ae2lpt$holdsHubCheckpoint() { return ae2lpt$holdHubCpuCheckpoint; }

    @WrapOperation(method = "saveAdditional", at = @At(value = "INVOKE",
            target = "Lappeng/me/cluster/implementations/CraftingCPUCluster;writeToNBT(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)V"))
    private void ae2lpt$saveHubCpuInOnePlace(CraftingCPUCluster cpu, CompoundTag tag, HolderLookup.Provider regs,
            Operation<Void> original) {
        if (!HubCpu.owns((CraftingBlockEntity)(Object)this)) {
            original.call(cpu, tag, regs);
            return;
        }
        var checkpoint = new CompoundTag();
        original.call(cpu, checkpoint, regs);
        tag.put("ae2lpt_hub_cpu_checkpoint", checkpoint);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void ae2lpt$writeHubCheckpoint(CompoundTag tag, HolderLookup.Provider regs, CallbackInfo ci) {
        if (ae2lpt$holdHubCpuCheckpoint && ae2lpt$hubCpuCheckpoint != null) {
            tag.put("ae2lpt_hub_cpu_checkpoint", ae2lpt$hubCpuCheckpoint);
        }
    }

    @Inject(method = "loadTag", at = @At("TAIL"))
    private void ae2lpt$readHubCheckpoint(CompoundTag tag, HolderLookup.Provider regs, CallbackInfo ci) {
        ae2lpt$holdHubCpuCheckpoint = tag.contains("ae2lpt_hub_cpu_checkpoint", 10);
        if (tag.contains("ae2lpt_hub_cpu_checkpoint", 10)) {
            ae2lpt$hubCpuCheckpoint = tag.getCompound("ae2lpt_hub_cpu_checkpoint");
            ((CraftingBlockEntity)(Object)this).setPreviousState(ae2lpt$hubCpuCheckpoint);
        }
    }
}
