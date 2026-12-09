package com.example.ae2lightoptimizer.mixin.gravity;

import com.example.ae2lightoptimizer.hub.addon.gravity.HubGravityStructures;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.lumina.lmb.api.Multiblocks", remap = false)
abstract class HubGravityMultiblocksMixin {
    @Inject(method = "engine", at = @At("RETURN"), require = 0)
    private static void ae2lpt$rememberWorld(ServerLevel level, CallbackInfoReturnable<Object> callback) {
        HubGravityStructures.observe(level, callback.getReturnValue());
    }
}
