package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.useless.HubUselessFurnace;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.sorrowmist.useless.content.blockentities.multiblock.MultiblockAlloyFurnaceCoreBlockEntity", remap = false)
abstract class HubUselessFurnaceCoreMixin {
    @Inject(method = "linkFunctionalParts", at = @At("TAIL"), require = 0)
    private void ae2lpt$linkHubParts(CallbackInfo ci) {
        HubUselessFurnace.syncLeaseLinks((BlockEntity) (Object) this);
    }

    @Inject(method = "cancelAllTasksForRemoval", at = @At("TAIL"), require = 0)
    private void ae2lpt$prepareHubHatchRemoval(CallbackInfo ci) {
        HubUselessFurnace.onCoreRemoval((BlockEntity) (Object) this);
    }
}
