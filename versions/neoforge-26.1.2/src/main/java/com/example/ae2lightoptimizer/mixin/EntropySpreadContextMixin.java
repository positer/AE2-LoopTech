package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.entropy.EntropyFluid;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.FlowingFluid;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.level.material.FlowingFluid$SpreadContext")
abstract class EntropySpreadContextMixin {
    @Shadow @Final private FlowingFluid this$0;

    @WrapOperation(method = "lambda$isHole$0", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private BlockPos ae2lpt$reverseSlope(BlockPos pos, Operation<BlockPos> original) {
        return this$0 instanceof EntropyFluid ? pos.above() : original.call(pos);
    }
}
