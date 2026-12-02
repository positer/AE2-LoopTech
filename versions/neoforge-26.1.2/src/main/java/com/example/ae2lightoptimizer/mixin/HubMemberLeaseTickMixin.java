package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.ui.HubMemberLease;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
abstract class HubMemberLeaseTickMixin {
    @WrapOperation(
            method = {"tick", "doTick"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"
            ),
            require = 2
    )
    private boolean ae2lpt$wrapHubLeaseStillValid(
            AbstractContainerMenu menu,
            Player player,
            Operation<Boolean> original
    ) {
        HubMemberLease.beginStillValid();
        try {
            return original.call(menu, player);
        } finally {
            HubMemberLease.endStillValid();
        }
    }
}
