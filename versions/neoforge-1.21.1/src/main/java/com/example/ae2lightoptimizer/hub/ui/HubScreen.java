package com.example.ae2lightoptimizer.hub.ui;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.Icon;
import com.example.ae2lightoptimizer.client.FactoryIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Native AE2 style sheet, widgets and hover/focus behavior; no resource-pack-sensitive hand drawing. */
public final class HubScreen extends AEBaseScreen<HubMenu> {
    private static final int ROW_INSET = 8, ROW_TOP = 32;
    private final HubMemberRow[] rows;
    private final FactoryIconButton back, forward;
    private String lastRows = null;
    public HubScreen(HubMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, menu.windowRows == HubMenu.PAGE_SIZE ? style :
                appeng.client.gui.style.StyleManager.loadStyleDoc("/screens/ae2lpt_hub_members_"+menu.windowRows+".json"));
        this.rows = new HubMemberRow[menu.windowRows];
        widgets.add("previous", back = new FactoryIconButton(Icon.ARROW_LEFT, "gui.ae2lpt.hub.previous",
                () -> menu.pageTo(menu.page - 1)));
        widgets.add("next", forward = new FactoryIconButton(Icon.ARROW_RIGHT, "gui.ae2lpt.hub.next",
                () -> menu.pageTo(menu.page + 1)));
        for (int i = 0; i < rows.length; i++) {
            widgets.add("member" + i, rows[i] = new HubMemberRow(button ->
                    menu.select(((HubMemberRow) button).ticket())));
        }
    }
    @Override protected void updateBeforeRender() {
        super.updateBeforeRender();
        back.visible = forward.visible = menu.pages > 1;
        back.active = menu.page > 0; forward.active = menu.page + 1 < menu.pages;
        if (menu.totalChannels == 0) {
            setTextContent("summary", Component.translatable("gui.ae2lpt.hub.summary", menu.memberCount));
        } else {
            String totalText = menu.totalChannels < 0 ? "\u221e" : Integer.toString(menu.totalChannels);
            if (menu.channelState == com.example.ae2lightoptimizer.hub.network.HubNetwork.ChannelHealth.CONFLICT.ordinal()) {
                setTextContent("summary", Component.translatable("gui.ae2lpt.hub.summary_channels_conflict",
                        menu.memberCount, totalText).withStyle(net.minecraft.ChatFormatting.RED));
            } else if (menu.channelState == com.example.ae2lightoptimizer.hub.network.HubNetwork.ChannelHealth.UNPOWERED.ordinal()) {
                setTextContent("summary", Component.translatable("gui.ae2lpt.hub.summary_channels_offline",
                        menu.memberCount, totalText));
            } else {
                setTextContent("summary", Component.translatable("gui.ae2lpt.hub.summary_channels",
                        menu.memberCount, menu.usedChannels, totalText));
            }
        }
        setTextContent("hint", menu.pages > 1 ? Component.empty()
                : Component.translatable(menu.memberCount == 0 ? "gui.ae2lpt.hub.empty" : "gui.ae2lpt.hub.hint"));
        setTextContent("page", menu.pages > 1
                ? Component.translatable("gui.ae2lpt.hub.page", menu.page + 1, menu.pages) : Component.empty());
        if (menu.rows.equals(lastRows)) return;
        lastRows = menu.rows;
        var entries = menu.entries();
        for (int i=0;i<rows.length;i++) {
            var button = rows[i]; button.visible = i < entries.size();
            if (!button.visible) continue;
            var e = entries.get(i);
            button.active = e.available();
            var id = e.blockId().split(":",2);
            var name = Component.translatableWithFallback("block."+id[0]+"."+id[1].replace('/','.'),id[1]);
            button.bind(e, name);
            var tip = name.copy();
            if (!e.available()) tip.append("\n").append(Component.translatable("gui.ae2lpt.hub.unavailable"));
            button.setTooltip(Tooltip.create(tip));
        }
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        int rowStride = rows.length >= 9 ? 18 : 20;
        if (vertical != 0 && x >= leftPos + ROW_INSET && x < leftPos + imageWidth - ROW_INSET
                && y >= topPos + ROW_TOP && y < topPos + ROW_TOP + rows.length * rowStride) {
            int destination = menu.page + (vertical > 0 ? -1 : 1);
            if (destination >= 0 && destination < menu.pages) menu.pageTo(destination);
            return true;
        }
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
}

