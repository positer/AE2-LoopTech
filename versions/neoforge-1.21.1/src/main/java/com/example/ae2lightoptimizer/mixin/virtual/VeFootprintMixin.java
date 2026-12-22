package com.example.ae2lightoptimizer.mixin.virtual;

import com.example.ae2lightoptimizer.hub.addon.virtual.HubVirtualStructures;
import java.util.Set;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

@Pseudo
@Mixin(targets = {"dev.ae2virtualexecutor.content.DeviceEntity",
        "dev.ae2virtualexecutor.starweb.StarwebController",
        "dev.ae2virtualexecutor.stripping.StrippingHubEntity"}, remap = false)
abstract class VeFootprintMixin {
    @Inject(method = "occupiedChunks", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$occupiedChunks(CallbackInfoReturnable<Set<ChunkPos>> callback) {
        var chunks = HubVirtualStructures.chunks(this);
        if (chunks != null) callback.setReturnValue(chunks);
    }
}
