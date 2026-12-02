package com.example.ae2lightoptimizer.mixin;

import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.cluster.implementations.CraftingCPUCalculator;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;
import com.example.ae2lightoptimizer.hub.cpu.HubCpuMemberAccess;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CraftingCPUCalculator.class, remap = false)
abstract class HubCpuCalculatorMixin {
    @Inject(method = "isValidBlockEntity", at = @At("HEAD"), cancellable = true)
    private void ae2lpt$keepHubMemberOutOfNativeGeometry(BlockEntity be, CallbackInfoReturnable<Boolean> cir) {
        if (be instanceof CraftingBlockEntity member
                && (HubCpu.owns(member) || ((HubCpuMemberAccess) member).ae2lpt$holdsHubCheckpoint())) {
            cir.setReturnValue(false);
        }
    }
}
