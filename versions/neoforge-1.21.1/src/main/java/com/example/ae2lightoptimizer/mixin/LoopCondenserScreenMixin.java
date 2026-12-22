package com.example.ae2lightoptimizer.mixin;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.implementations.CondenserScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.menu.implementations.CondenserMenu;
import com.example.ae2lightoptimizer.block.LoopCondenserBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CondenserScreen.class, remap = false)
abstract class LoopCondenserScreenMixin extends AEBaseScreen<CondenserMenu> {
    protected LoopCondenserScreenMixin(CondenserMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ae2lpt$showLoopTitle(CondenserMenu menu, Inventory inventory, Component title,
            ScreenStyle style, CallbackInfo ci) {
        // The native screen draws a static style label. Override only this instance, preserving a custom name.
        if (menu.getBlockEntity() instanceof LoopCondenserBlockEntity host) {
            setTextContent("dialog_title", getGuiDisplayName(host.getName()));
        }
    }
}
