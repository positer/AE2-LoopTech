package com.example.ae2lightoptimizer.mixin;

import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;
import com.example.ae2lightoptimizer.hub.cpu.HubCpuMemberAccess;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        cluster.writeToNBT(out);
        ae2lpt$hubCpuCheckpoint = out.buildResult();
        var member = (CraftingBlockEntity)(Object)this;
        member.setPreviousState(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), ae2lpt$hubCpuCheckpoint));
        ae2lpt$holdHubCpuCheckpoint = true;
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
            target = "Lappeng/me/cluster/implementations/CraftingCPUCluster;writeToNBT(Lnet/minecraft/world/level/storage/ValueOutput;)V"))
    private void ae2lpt$saveHubCpuInOnePlace(CraftingCPUCluster cpu, ValueOutput tag, Operation<Void> original) {
        if (!HubCpu.owns((CraftingBlockEntity)(Object)this)) {
            original.call(cpu, tag);
            return;
        }
        original.call(cpu, tag.child("ae2lpt_hub_cpu_checkpoint"));
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void ae2lpt$writeHubCheckpoint(ValueOutput tag, CallbackInfo ci) {
        if (cluster == null && ae2lpt$hubCpuCheckpoint != null) {
            tag.store("ae2lpt_hub_cpu_checkpoint", CompoundTag.CODEC, ae2lpt$hubCpuCheckpoint);
        }
    }

    @Inject(method = "loadTag", at = @At("TAIL"))
    private void ae2lpt$readHubCheckpoint(ValueInput tag, CallbackInfo ci) {
        ae2lpt$hubCpuCheckpoint = tag.read("ae2lpt_hub_cpu_checkpoint", CompoundTag.CODEC).orElse(null);
        ae2lpt$holdHubCpuCheckpoint = ae2lpt$hubCpuCheckpoint != null;
        if (ae2lpt$hubCpuCheckpoint != null) {
            ((CraftingBlockEntity)(Object)this).setPreviousState(tag.childOrEmpty("ae2lpt_hub_cpu_checkpoint"));
        }
    }
}