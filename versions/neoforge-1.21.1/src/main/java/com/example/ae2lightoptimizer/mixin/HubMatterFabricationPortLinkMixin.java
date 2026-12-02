package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniSequence;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.blockentity.MatterFabricationPortBlockEntity", remap = false)
abstract class HubMatterFabricationPortLinkMixin {
    @Inject(method = "isLinkedTo", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$checkHubLink(BlockPos pos, CallbackInfoReturnable<Boolean> callback) {
        var service = (BlockEntity)(Object)this;
        if (HubOmniSequence.inHub(service)) {
            var owner = HubOmniSequence.controller(service);
            callback.setReturnValue(owner != null && owner.getBlockPos().equals(pos));
        }
    }
}
