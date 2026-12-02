package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniSequence;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.blockentity.OmniComputationStructure", remap = false)
abstract class HubOmniComputationStructureMixin {
    @Inject(method = "inspect", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$inspect(Level level, BlockPos controller, Direction facing, CallbackInfoReturnable<Object> callback) {
        var result = HubOmniSequence.inspectComputation(level, controller);
        if (result != null) callback.setReturnValue(result);
    }

    @Inject(method = "countDismantlableBlocks", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$omitNativeBlueprintRecovery(Level level, BlockPos controller, Direction facing,
            @Coerce Object layout, CallbackInfoReturnable<Integer> callback) {
        if (HubOmniSequence.hasComputationController(level, controller)) callback.setReturnValue(0);
    }
}
