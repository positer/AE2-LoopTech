package com.example.ae2lightoptimizer.mixin.ae2mm;

import com.example.ae2lightoptimizer.hub.addon.ae2mm.HubAe2mmStructures;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.MultiblockDisplayBlockEntity", remap = false)
abstract class Ae2mmHubDisplayEntityMixin {
    @Inject(method = "energyUpgradeScreen", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$energyUpgradeScreen(CallbackInfoReturnable<Object> cir) {
        if (HubAe2mmStructures.isManagedDisplay(this)) {
            cir.setReturnValue(HubAe2mmStructures.energyUpgradeScreen(this));
        }
    }

    @Inject(method = "energyController", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$energyController(CallbackInfoReturnable<Object> cir) {
        if (HubAe2mmStructures.isManagedDisplay(this)) {
            cir.setReturnValue(HubAe2mmStructures.energyController(this));
        }
    }

    @Inject(method = "immersiveTowerAssemblies", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$towerAssemblies(CallbackInfoReturnable<List<?>> cir) {
        if (HubAe2mmStructures.isManagedDisplay(this)) {
            List<?> managed = HubAe2mmStructures.towerAssemblies(this);
            cir.setReturnValue(managed == null ? List.of() : managed);
        }
    }

    @Inject(method = "leftMysticController", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$leftMysticController(CallbackInfoReturnable<Object> cir) {
        if (HubAe2mmStructures.isManagedDisplay(this)) {
            cir.setReturnValue(HubAe2mmStructures.mysticLeftController(this));
        }
    }

    @Inject(method = "mysticSupplies", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$mysticSupplies(CallbackInfoReturnable<Container> cir) {
        if (HubAe2mmStructures.isManagedDisplay(this)) {
            cir.setReturnValue(HubAe2mmStructures.mysticSupplies(this));
        }
    }

    @Inject(method = "mysticAssemblies", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$mysticAssemblies(CallbackInfoReturnable<List<?>> cir) {
        if (HubAe2mmStructures.isManagedDisplay(this)) {
            List<?> managed = HubAe2mmStructures.mysticAssemblies(this);
            cir.setReturnValue(managed == null ? List.of() : managed);
        }
    }

    @Inject(method = "projectionMetrics", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$projectionMetrics(CallbackInfoReturnable<Object> cir) {
        Object metrics = HubAe2mmStructures.mysticProjectionMetrics(this);
        if (metrics != null) cir.setReturnValue(metrics);
    }

    @Inject(method = "toggleSetupProjection", at = @At("TAIL"), require = 0)
    private void ae2lpt$onDisplaySelectionChanged(@Coerce Object structure, UUID owner, CallbackInfo ci) {
        HubAe2mmStructures.onDisplaySelectionChanged(this);
    }
}
