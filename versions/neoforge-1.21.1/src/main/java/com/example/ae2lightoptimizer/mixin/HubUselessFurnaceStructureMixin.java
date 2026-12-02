package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.useless.HubUselessFurnace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.sorrowmist.useless.content.blocks.multiblock.OmniversalAlloyFurnaceStructure", remap = false)
abstract class HubUselessFurnaceStructureMixin {
    @Inject(method = "validate", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$validateInHub(
            LevelReader level,
            BlockPos corePos,
            Direction facing,
            CallbackInfoReturnable<Object> cir
    ) {
        Object result = HubUselessFurnace.overrideValidate(level, corePos, facing);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
