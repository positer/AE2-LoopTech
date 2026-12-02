package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.eco.HubNeoEcoMultiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationBlockEntity", remap = false)
abstract class HubNeoEcoStationMixin {
    @Inject(method = "updateMultiBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$keepHubStationOnNeighbor(BlockPos changedPos, CallbackInfo ci) {
        if (HubNeoEcoMultiblock.owns((BlockEntity) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(method = "rebuildMultiblock", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$keepHubStationOnRebuild(CallbackInfo ci) {
        if (HubNeoEcoMultiblock.owns((BlockEntity) (Object) this)) {
            ci.cancel();
        }
    }
}
