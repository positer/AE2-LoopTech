package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.entropy.EntropyFluid;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FlowingFluid.class)
abstract class EntropyFlowMixin {
    @WrapOperation(method = {"spread", "getNewLiquid", "getSlopeDistance", "getSpread"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"), require = 3)
    private BlockPos ae2lpt$reverseDown(BlockPos pos, Operation<BlockPos> original) {
        return (Object) this instanceof EntropyFluid ? pos.above() : original.call(pos);
    }

    @WrapOperation(method = "getNewLiquid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"), require = 1)
    private BlockPos ae2lpt$reverseUp(BlockPos pos, Operation<BlockPos> original) {
        return (Object) this instanceof EntropyFluid ? pos.below() : original.call(pos);
    }

    @WrapOperation(method = "getFlow", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos$MutableBlockPos;below()Lnet/minecraft/core/BlockPos;"))
    private BlockPos ae2lpt$reverseCurrentDown(BlockPos.MutableBlockPos pos, Operation<BlockPos> original) {
        return (Object) this instanceof EntropyFluid ? pos.above() : original.call(pos);
    }

    @WrapOperation(method = "getFlow", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos$MutableBlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private BlockPos ae2lpt$reverseCurrentUp(BlockPos.MutableBlockPos pos, Operation<BlockPos> original) {
        return (Object) this instanceof EntropyFluid ? pos.below() : original.call(pos);
    }

    @ModifyExpressionValue(method = {"spread", "isWaterHole"}, at = @At(value = "FIELD",
            target = "Lnet/minecraft/core/Direction;DOWN:Lnet/minecraft/core/Direction;"), require = 2)
    private Direction ae2lpt$reverseDownFace(Direction original) {
        return (Object) this instanceof EntropyFluid ? Direction.UP : original;
    }

    @ModifyExpressionValue(method = {"getNewLiquid", "isSolidFace"}, at = @At(value = "FIELD",
            target = "Lnet/minecraft/core/Direction;UP:Lnet/minecraft/core/Direction;"), require = 2)
    private Direction ae2lpt$reverseUpFace(Direction original) {
        return (Object) this instanceof EntropyFluid ? Direction.DOWN : original;
    }

    @WrapOperation(method = "hasSameAbove", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"))
    private static BlockPos ae2lpt$reverseColumn(BlockPos pos, Operation<BlockPos> original, FluidState state) {
        return state.getType() instanceof EntropyFluid ? pos.below() : original.call(pos);
    }
}
