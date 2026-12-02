package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniSequence;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"com.atir.molecularmanipulator.blockentity.MatterFabricationPortBlockEntity",
        "com.atir.molecularmanipulator.blockentity.MatterFabricationPatternAssemblyBlockEntity"}, remap = false)
abstract class HubMatterFabricationPortMixin {
    @Inject(method = "getController", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$findControllerInHub(CallbackInfoReturnable<Object> callback) {
        var service = (BlockEntity)(Object)this;
        if (HubOmniSequence.inHub(service)) callback.setReturnValue(HubOmniSequence.controller(service));
    }

    @Inject(method = "getController", at = @At("RETURN"), cancellable = true, require = 0)
    private void ae2lpt$requireSameHub(CallbackInfoReturnable<Object> callback) {
        if (callback.getReturnValue() instanceof BlockEntity controller && HubOmniSequence.inHub(controller)) {
            var service = (BlockEntity)(Object)this;
            if (HubOmniSequence.controller(service) != controller) callback.setReturnValue(null);
        }
    }
}
