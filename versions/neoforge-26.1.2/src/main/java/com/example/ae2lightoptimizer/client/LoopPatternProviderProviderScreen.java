package com.example.ae2lightoptimizer.client;

import appeng.client.Point;
import appeng.client.gui.implementations.PatternProviderScreen;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AE2Button;
import appeng.client.gui.widgets.Scrollbar;
import appeng.core.AppEng;
import appeng.menu.SlotSemantics;
import appeng.util.Icon;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.ViewportRow;
import com.example.ae2lightoptimizer.menu.LoopPatternProviderProviderMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

/** Native AE2 multi-channel pattern provider screen with inline channel headers and member buttons. */
public final class LoopPatternProviderProviderScreen extends PatternProviderScreen<LoopPatternProviderProviderMenu> {
    private static final int ROW_START_Y = 41;
    private static final int ROW_HEIGHT = 18;
    private int syncedRow = -1;
    private final Scrollbar patternScroll = new Scrollbar(Scrollbar.BIG);
    private final AE2Button addChannelButton;
    private final AE2Button hideMembersButton;
    private final AE2Button[] rowManageButtons = new AE2Button[PatternBroadcastChannels.VISIBLE_ROWS];
    private final AE2Button[] rowMemberButtons = new AE2Button[PatternBroadcastChannels.VISIBLE_ROWS];
    private final AE2Button[] rowRemoveButtons = new AE2Button[PatternBroadcastChannels.VISIBLE_ROWS];
    private final int[] rowChannelIds = new int[PatternBroadcastChannels.VISIBLE_ROWS];

    public LoopPatternProviderProviderScreen(LoopPatternProviderProviderMenu menu, Inventory inventory,
            Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
        widgets.add("patternScroll", patternScroll);
        addChannelButton = new AE2Button(0, 0, 16, 16, Component.literal("+"), btn -> menu.addChannel());
        addChannelButton.setTooltip(Tooltip.create(Component.translatable("gui.ae2lpt.broadcaster.add_channel.tooltip")));
        widgets.add("addChannel", addChannelButton);
        hideMembersButton = new AE2Button(0, 0, 86, 16, Component.empty(), btn -> menu.toggleHideMembers());
        hideMembersButton.setTooltip(Tooltip.create(Component.translatable("gui.ae2lpt.broadcaster.hide.tooltip")));
        widgets.add("hideMembers", hideMembersButton);
    }

    @Override protected void init() {
        super.init();
        for (int r = 0; r < PatternBroadcastChannels.VISIBLE_ROWS; r++) {
            final int row = r;
            var memberBtn = new AE2Button(leftPos + 154, topPos + ROW_START_Y + r * ROW_HEIGHT + 1, 14, 14,
                    Component.literal("+"), btn -> {
                        int chId = rowChannelIds[row];
                        if (chId > 0) {
                            menu.openPicker(chId, "", false, 0, false);
                            minecraft.setScreen(new PatternBroadcastMemberScreen(this, menu, chId, false));
                        }
                    });
            memberBtn.setTooltip(Tooltip.create(Component.translatable("gui.ae2lpt.broadcaster.add_member.tooltip")));
            memberBtn.visible = false;
            rowMemberButtons[r] = addRenderableWidget(memberBtn);

            var manageBtn = new AE2Button(leftPos + 138, topPos + ROW_START_Y + r * ROW_HEIGHT + 1, 14, 14,
                    Component.empty(), btn -> {
                        int id = rowChannelIds[row];
                        if (id > 0) {
                            menu.openPicker(id, "", false, 0, true);
                            minecraft.setScreen(new PatternBroadcastMemberScreen(this, menu, id, true));
                        }
                    }) {
                @Override public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                    super.extractContents(graphics, mouseX, mouseY, partialTick);
                    Blitter.icon(Icon.COG).dest(getX() + 1, getY() + 1, 12, 12).blit(graphics);
                }
            };
            manageBtn.setTooltip(Tooltip.create(Component.translatable("gui.ae2lpt.broadcaster.manage")));
            manageBtn.visible = false;
            rowManageButtons[r] = addRenderableWidget(manageBtn);

            var removeBtn = new AE2Button(leftPos + 122, topPos + ROW_START_Y + r * ROW_HEIGHT + 1, 14, 14,
                    Component.literal("\u00d7"), btn -> {
                        int chId = rowChannelIds[row];
                        if (chId > 0) menu.removeChannel(chId);
                    });
            removeBtn.setTooltip(Tooltip.create(Component.translatable("gui.ae2lpt.broadcaster.remove_channel.tooltip")));
            removeBtn.visible = false;
            rowRemoveButtons[r] = addRenderableWidget(removeBtn);
        }
    }

    @Override public void drawBG(GuiGraphicsExtractor graphics, int offsetX, int offsetY,
            int mouseX, int mouseY, float partialTicks) {
        super.drawBG(graphics, offsetX, offsetY, mouseX, mouseY, partialTicks);
        var track = Blitter.texture(AppEng.makeId("textures/guis/patternaccessterminal.png"));
        track.src(178, 17, 6, 3).dest(offsetX + 178, offsetY + 40, 6, 3).blit(graphics);
        track.src(178, 53, 6, 1).dest(offsetX + 178, offsetY + 43, 6, 86).blit(graphics);
        track.src(178, 106, 6, 1).dest(offsetX + 178, offsetY + 129, 6, 1).blit(graphics);

        List<ViewportRow> visible = menu.visibleViewportRows();
        for (int r = 0; r < visible.size() && r < PatternBroadcastChannels.VISIBLE_ROWS; r++) {
            ViewportRow row = visible.get(r);
            if (!row.header()) continue;
            int bx = offsetX + 8;
            int by = offsetY + ROW_START_Y + r * ROW_HEIGHT;
            int bw = 162;
            int bh = 16;
            // Native AE2 inset header bar.
            graphics.fill(bx, by, bx + bw, by + bh, 0xff8b8b8b);
            graphics.fill(bx + 1, by + 1, bx + bw, by + bh, 0xffffffff);
            graphics.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, 0xffcfcfcf);

            String title = row.channelName().isEmpty()
                    ? Component.translatable("gui.ae2lpt.broadcaster.channel_default", row.channelId()).getString()
                    : row.channelName();
            String label = Component.translatable("gui.ae2lpt.broadcaster.channel_header",
                    title, row.onlineMemberCount(), row.memberCount()).getString();
            int maxTextW = row.removable() ? 108 : 124;
            graphics.text(font, font.plainSubstrByWidth(label, maxTextW), bx + 4, by + 4, 0xff404040, false);
        }

        for (var semantic : List.of(SlotSemantics.ENCODED_PATTERN,
                SlotSemantics.PLAYER_INVENTORY, SlotSemantics.PLAYER_HOTBAR)) {
            for (var slot : menu.getSlots(semantic)) {
                if (slot.isActive()) {
                    Blitter.icon(Icon.SLOT_BACKGROUND)
                            .dest(offsetX + slot.x - 1, offsetY + slot.y - 1)
                            .blit(graphics);
                }
            }
        }
    }

    @Override protected void updateBeforeRender() {
        super.updateBeforeRender();
        hideMembersButton.setMessage(Component.translatable(menu.hideMembers
                ? "gui.ae2lpt.broadcaster.hide.on" : "gui.ae2lpt.broadcaster.hide.off"));
        patternScroll.setRange(0, Math.max(0, menu.totalViewportRows - PatternBroadcastChannels.VISIBLE_ROWS), 1);
        if (!menu.isScrollPending() && syncedRow != menu.firstViewportRow) {
            syncedRow = menu.firstViewportRow;
            patternScroll.setCurrentScroll(syncedRow);
        }
        if (patternScroll.getCurrentScroll() != menu.requestedRow()) {
            menu.requestPatternRow(patternScroll.getCurrentScroll());
        }
        List<ViewportRow> visible = menu.visibleViewportRows();
        for (int r = 0; r < PatternBroadcastChannels.VISIBLE_ROWS; r++) {
            var memberBtn = rowMemberButtons[r];
            var removeBtn = rowRemoveButtons[r];
            if (memberBtn == null || removeBtn == null) continue;
            if (r < visible.size() && visible.get(r).header()) {
                ViewportRow row = visible.get(r);
                rowChannelIds[r] = row.channelId();
                rowManageButtons[r].visible = true;
                memberBtn.visible = true;
                memberBtn.active = true;
                removeBtn.visible = row.removable();
                removeBtn.active = row.removable();
            } else {
                rowChannelIds[r] = 0;
                rowManageButtons[r].visible = false;
                memberBtn.visible = false;
                removeBtn.visible = false;
            }
        }
    }

    private boolean overPatterns(double x, double y) {
        return x >= leftPos + 7 && x < leftPos + 170 && y >= topPos + ROW_START_Y - 1 && y < topPos + ROW_START_Y + PatternBroadcastChannels.VISIBLE_ROWS * ROW_HEIGHT + 1;
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (overPatterns(x, y)) {
            boolean moved = patternScroll.onMouseWheel(new Point((int) x, (int) y), dy);
            if (moved) menu.requestPatternRow(patternScroll.getCurrentScroll());
            return moved;
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (overPatterns(event.x(), event.y())) {
            if (patternScroll.getCurrentScroll() != menu.requestedRow()) {
                menu.requestPatternRow(patternScroll.getCurrentScroll());
            }
            if (menu.isScrollPending()) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        return (menu.isScrollPending() && event.key() != GLFW.GLFW_KEY_ESCAPE) || super.keyPressed(event);
    }
}
