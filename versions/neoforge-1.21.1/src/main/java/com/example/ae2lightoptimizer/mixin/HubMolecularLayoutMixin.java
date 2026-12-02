package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniSequence;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.blockentity.MolecularCenterStructure", remap = false)
abstract class HubMolecularLayoutMixin {
    @Inject(method = "detectLayout", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$useMembers(Level level, BlockPos pos, Direction facing, CallbackInfoReturnable<Object> callback) {
        var layout = HubOmniSequence.molecularLayout(level, pos);
        if (layout != null) callback.setReturnValue(layout);
    }
}
