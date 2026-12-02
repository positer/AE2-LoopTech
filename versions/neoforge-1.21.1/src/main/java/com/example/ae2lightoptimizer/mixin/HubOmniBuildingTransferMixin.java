package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.building.BuildingTransfer", remap = false)
abstract class HubOmniBuildingTransferMixin {
    @Inject(method = "seal(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/block/entity/BlockEntity;)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$keepHubMembersInPlace(ServerPlayer player, BlockEntity controller, CallbackInfoReturnable<Boolean> callback) {
        if (controller != null && HubOmniSequence.ownsBlueprint(controller)) callback.setReturnValue(false);
    }
}
