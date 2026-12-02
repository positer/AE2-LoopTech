package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniExtras;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.blockentity.SingularityBlockEntity", remap = false)
abstract class HubSingularityControllerMixin {
    @Inject(method = {"requestEmbedding", "requestSuspendedUpgrade"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$protectHubFromRelocation(ServerPlayer player, CallbackInfo callback) {
        if (HubOmniExtras.stationary((BlockEntity)(Object)this)) callback.cancel();
    }
}
