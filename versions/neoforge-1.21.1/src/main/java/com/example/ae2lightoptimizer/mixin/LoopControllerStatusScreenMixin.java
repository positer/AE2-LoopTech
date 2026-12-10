package com.example.ae2lightoptimizer.mixin;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.me.networktool.NetworkStatusScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.me.networktool.NetworkStatusMenu;
import com.example.ae2lightoptimizer.client.LoopControllerButton;
import com.example.ae2lightoptimizer.controller.LoopControllerMenuActions;
import com.example.ae2lightoptimizer.entropy.EntropyContent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = NetworkStatusScreen.class, remap = false)
abstract class LoopControllerStatusScreenMixin extends AEBaseScreen<NetworkStatusMenu> {
    protected LoopControllerStatusScreenMixin(NetworkStatusMenu menu, Inventory inventory,
            Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void addControllerSettings(NetworkStatusMenu menu, Inventory inventory,
            Component title, ScreenStyle style, CallbackInfo ci) {
        var actions = (LoopControllerMenuActions) menu;
        if (!actions.loopController()) return;
        addToLeftToolbar(LoopControllerButton.wireless(actions));
        if (EntropyContent.forgeEnergyKey() != null) addToLeftToolbar(LoopControllerButton.refill(actions));
    }
}
