package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.ui.HubMemberLease;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType$BlockUIHolder", remap = false)
abstract class HubLdlibBlockUiLeaseMixin {
    @Inject(method = "isStillValid(Lnet/minecraft/world/entity/player/Player;)Z", at = @At("HEAD"), require = 0)
    private void ae2lpt$enterLdlibStillValid(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player instanceof ServerPlayer) {
            HubMemberLease.beginStillValid();
        }
    }

    @Inject(method = "isStillValid(Lnet/minecraft/world/entity/player/Player;)Z", at = @At("RETURN"), require = 0)
    private void ae2lpt$exitLdlibStillValid(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player instanceof ServerPlayer) {
            HubMemberLease.endStillValid();
        }
    }
}
