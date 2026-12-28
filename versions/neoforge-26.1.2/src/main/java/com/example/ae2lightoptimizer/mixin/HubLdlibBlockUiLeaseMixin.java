package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.ui.HubMemberLease;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType$BlockUIHolder", remap = false)
abstract class HubLdlibBlockUiLeaseMixin {
    @WrapOperation(
            method = "isStillValid(Lnet/minecraft/world/entity/player/Player;)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/lowdragmc/lowdraglib2/gui/factory/BlockUIMenuType$BlockUI;stillValid(Lcom/lowdragmc/lowdraglib2/gui/factory/BlockUIMenuType$BlockUIHolder;)Z"
            ),
            require = 0
    )
    private boolean ae2lpt$wrapLdlibStillValid(
            @Coerce Object blockUI,
            @Coerce Object holder,
            Operation<Boolean> original,
            @Local(argsOnly = true) Player player
    ) {
        if (!(player instanceof ServerPlayer)) {
            return original.call(blockUI, holder);
        }
        HubMemberLease.beginStillValid();
        try {
            return original.call(blockUI, holder);
        } finally {
            HubMemberLease.endStillValid();
        }
    }
}
