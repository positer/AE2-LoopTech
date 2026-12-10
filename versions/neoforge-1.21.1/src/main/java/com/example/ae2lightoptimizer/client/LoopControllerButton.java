package com.example.ae2lightoptimizer.client;

import appeng.client.gui.Icon;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.widgets.IconButton;
import com.example.ae2lightoptimizer.controller.LoopControllerMenuActions;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class LoopControllerButton extends IconButton {
    private static final String PREFIX = "gui.ae2lpt.loop_me_controller.";
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            "ae2lpt", "textures/gui/loop_controller_buttons.png");

    private final boolean wireless;
    private final LoopControllerMenuActions actions;

    private LoopControllerButton(boolean wireless, LoopControllerMenuActions actions, Runnable click) {
        super(button -> click.run());
        this.wireless = wireless;
        this.actions = actions;
    }

    public static LoopControllerButton wireless(LoopControllerMenuActions actions) {
        return new LoopControllerButton(true, actions, actions::openLoopControllerLink);
    }

    public static LoopControllerButton refill(LoopControllerMenuActions actions) {
        return new LoopControllerButton(false, actions, actions::toggleLoopControllerFeRefill);
    }

    @Override protected Icon getIcon() {
        return null;
    }

    @Override public List<Component> getTooltipMessage() {
        if (wireless) return List.of(Component.translatable(PREFIX + "wireless"));
        return List.of(Component.translatable(PREFIX + "fe_refill"),
                Component.translatable(PREFIX + (actions.loopControllerFeRefill() ? "on" : "off")));
    }

    @Override public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
        if (!visible) return;
        int ink = wireless ? 0xff3e4c66 : actions.loopControllerFeRefill() ? 0xffa26913 : 0xff5d606b;
        Blitter.texture(TEXTURE, 32, 16).src(wireless ? 0 : 16, 0, 16, 16)
                .dest(getX(), getY() + 1 + (isHovered() ? 1 : 0)).colorArgb(ink).zOffset(20).blit(graphics);
    }
}
