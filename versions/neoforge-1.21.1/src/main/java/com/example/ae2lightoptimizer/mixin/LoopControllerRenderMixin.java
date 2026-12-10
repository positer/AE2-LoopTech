package com.example.ae2lightoptimizer.mixin;

import appeng.block.networking.ControllerBlock;
import com.example.ae2lightoptimizer.controller.LoopControllerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ControllerBlock.class)
abstract class LoopControllerRenderMixin {
    @Inject(method = "isController", at = @At("HEAD"), cancellable = true, remap = false)
    private static void acceptLoopController(LevelAccessor level, int x, int y, int z,
            CallbackInfoReturnable<Boolean> result) {
        if (level.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof LoopControllerBlock) {
            result.setReturnValue(true);
        }
    }
}
