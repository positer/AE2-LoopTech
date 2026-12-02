package com.example.ae2lightoptimizer.hub.ui;

import appeng.client.gui.widgets.AE2Button;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The AE2 widget paints its own frame, hover/focus/press sprites and hit target.
 * The row exposes an item icon and a single left-aligned member name. */
final class HubMemberRow extends AE2Button {
    private String name = "";
    private int ticket;
    private ItemStack icon=ItemStack.EMPTY;
    HubMemberRow(Button.OnPress press) { super(Component.empty(),press); }
    int ticket() { return ticket; }
    void bind(HubMenu.Entry entry, Component title) {
        ticket = entry.ticket();
        name = title.getString();
        var key=ResourceLocation.tryParse(entry.blockId());
        icon=key==null?ItemStack.EMPTY:BuiltInRegistries.BLOCK.getOptional(key)
                .map(block -> new ItemStack(block.asItem())).orElse(ItemStack.EMPTY);
        setMessage(title);
    }
    private static String clip(Font f,String s,int width){
        return f.width(s)<=width?s:f.plainSubstrByWidth(s,Math.max(0,width-f.width("…")))+"…";
    }
    @Override protected void renderButtonText(GuiGraphics graphics,Font font,int margin,int colorA,int colorB){
        int x=getX(),y=getY(),textY=y+(getHeight()-font.lineHeight)/2+1;
        int fg=active?0xfff6f7fc:0xffd6d7de;
        if (!icon.isEmpty()) graphics.renderItem(icon,x+4,y+(getHeight()-16)/2);
        graphics.drawString(font,clip(font,name,getWidth()-33),x+25,textY,fg,false);
    }
}
