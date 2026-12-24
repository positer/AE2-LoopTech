package com.example.ae2lightoptimizer.client;

import appeng.client.gui.style.BackgroundGenerator;
import appeng.client.gui.widgets.AE2Button;
import appeng.core.definitions.AEBlocks;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.MemberCandidate;
import com.example.ae2lightoptimizer.menu.LoopPatternProviderProviderMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

/** Native AE2 dialog previewing every pattern provider on the ME network, unbound first. */
public final class PatternBroadcastMemberScreen extends Screen {
    private static final int ROW_HEIGHT = 22;
    private final Screen parent;
    private final LoopPatternProviderProviderMenu menu;
    private final int channelId;
    private final boolean manage;
    private boolean confirmClear;
    private boolean renaming;
    private boolean pendingRenameFocus;
    private EditBox searchBox;
    private EditBox renameBox;
    private String query = "";
    private String serverQuery = "";
    private String renameDraft = "";
    private boolean unboundOnly;
    private int page;
    private String observedSnapshot = "";
    private String observedChannelsSnapshot = "";
    private int observedPage = -1;
    private int observedTotalPages = -1;
    private List<MemberCandidate> renderedRows = List.of();
    private int left, top, panelWidth, panelHeight, listTop;

    public PatternBroadcastMemberScreen(Screen parent, LoopPatternProviderProviderMenu menu, int channelId, boolean manage) {
        super(Component.translatable(manage ? "gui.ae2lpt.broadcaster.manage_title" : "gui.ae2lpt.broadcaster.picker.title",
                Component.translatable("gui.ae2lpt.broadcaster.channel_default", channelId)));
        this.parent = parent;
        this.menu = menu;
        this.channelId = channelId;
        this.manage = manage;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        super.tick();
        if (minecraft.player == null || minecraft.player.containerMenu != menu) {
            minecraft.setScreen(null);
            return;
        }
        if (pendingRenameFocus && renaming && renameBox != null) {
            pendingRenameFocus = false;
            setFocused(renameBox);
            renameBox.setFocused(true);
            int end = renameBox.getValue().length();
            renameBox.setCursorPosition(end);
            renameBox.setHighlightPos(end);
        }
        if (!observedSnapshot.equals(menu.pickerCandidatesSnapshot)
                || !observedChannelsSnapshot.equals(menu.channelsSnapshot)
                || observedPage != menu.pickerPage
                || observedTotalPages != menu.pickerTotalPages) {
            page = menu.pickerPage;
            EditBox activeBox = renaming ? renameBox : searchBox;
            boolean typing = activeBox != null && activeBox.isFocused();
            int cursor = typing ? activeBox.getCursorPosition() : 0;
            rebuildWidgets();
            EditBox nextBox = renaming ? renameBox : searchBox;
            if (typing && nextBox != null) {
                setFocused(nextBox);
                nextBox.setFocused(true);
                nextBox.setCursorPosition(cursor);
                nextBox.setHighlightPos(cursor);
            }
        }
    }

    @Override protected void init() {
        observedSnapshot = menu.pickerCandidatesSnapshot;
        observedChannelsSnapshot = menu.channelsSnapshot;
        observedPage = menu.pickerPage;
        observedTotalPages = menu.pickerTotalPages;
        panelWidth = Math.min(340, width - 16);
        panelHeight = Math.min(242, height - 16);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        listTop = top + 72;

        int bw = (panelWidth - 24) / 3;
        int rightW = (panelWidth - 16) - (bw * 2 + 8);
        if (manage && renaming) {
            searchBox = null;
            confirmClear = false;
            renameBox = new EditBox(font, left + 8, top + 24, panelWidth - 16, 16,
                    Component.translatable("gui.ae2lpt.broadcaster.rename"));
            renameBox.setHint(Component.translatable("gui.ae2lpt.broadcaster.rename.placeholder"));
            renameBox.setMaxLength(PatternBroadcastChannels.MAX_CHANNEL_NAME_LENGTH);
            renameBox.setValue(renameDraft);
            renameBox.setResponder(text -> renameDraft = text);
            addRenderableWidget(renameBox);
            setInitialFocus(renameBox);
            setFocused(renameBox);
            renameBox.setFocused(true);

            addRenderableWidget(new AE2Button(left + 8, top + 45, bw, 20,
                    Component.translatable("gui.ae2lpt.broadcaster.rename.save"),
                    clicked -> commitRename()));
            var resetBtn = new AE2Button(left + 12 + bw, top + 45, bw, 20,
                    Component.translatable("gui.ae2lpt.broadcaster.rename.reset"),
                    clicked -> {
                        menu.renameChannel(channelId, "");
                        renaming = false;
                        pendingRenameFocus = false;
                        renameDraft = "";
                        rebuildWidgets();
                    });
            resetBtn.active = !menu.channelName(channelId).isEmpty() || !renameDraft.isBlank();
            addRenderableWidget(resetBtn);
            addRenderableWidget(new AE2Button(left + 16 + bw * 2, top + 45, rightW, 20,
                    Component.translatable("gui.ae2lpt.broadcaster.rename.cancel"),
                    clicked -> {
                        renaming = false;
                        pendingRenameFocus = false;
                        rebuildWidgets();
                    }));
        } else {
            renameBox = null;
            searchBox = new EditBox(font, left + 8, top + 24, panelWidth - 16, 16,
                    Component.translatable("gui.ae2lpt.broadcaster.picker.search"));
            searchBox.setHint(Component.translatable("gui.ae2lpt.broadcaster.picker.search"));
            searchBox.setMaxLength(64);
            searchBox.setValue(query);
            searchBox.setResponder(text -> {
                if (!text.equals(query)) {
                    query = text;
                    serverQuery = localizedQuery(text);
                    page = 0;
                    menu.openPicker(channelId, serverQuery, unboundOnly, 0, manage);
                }
            });
            addRenderableWidget(searchBox);

            if (!manage) {
                var filterBtn = new AE2Button(left + 8, top + 45, bw * 2 + 4, 20,
                        Component.translatable(unboundOnly
                                ? "gui.ae2lpt.broadcaster.filter.unbound_only"
                                : "gui.ae2lpt.broadcaster.filter.all"),
                        clicked -> {
                            unboundOnly = !unboundOnly;
                            page = 0;
                            menu.openPicker(channelId, serverQuery, unboundOnly, 0, manage);
                            rebuildWidgets();
                        });
                addRenderableWidget(filterBtn);
            } else {
                var renameBtn = new AE2Button(left + 8, top + 45, bw, 20,
                        Component.translatable("gui.ae2lpt.broadcaster.rename"),
                        clicked -> {
                            confirmClear = false;
                            renameDraft = menu.channelName(channelId);
                            renaming = true;
                            pendingRenameFocus = true;
                            rebuildWidgets();
                        });
                renameBtn.setTooltip(Tooltip.create(Component.translatable("gui.ae2lpt.broadcaster.rename.tooltip")));
                addRenderableWidget(renameBtn);

                var clearBtn = new AE2Button(left + 12 + bw, top + 45, bw, 20,
                        Component.translatable("gui.ae2lpt.broadcaster.clear"), clicked -> {
                            if (confirmClear) {
                                confirmClear = false;
                                menu.clearChannelMembers(channelId);
                                clicked.setMessage(Component.translatable("gui.ae2lpt.broadcaster.clear"));
                            } else {
                                confirmClear = true;
                                clicked.setMessage(Component.translatable("gui.ae2lpt.broadcaster.confirm_clear"));
                            }
                        });
                confirmClear = false;
                clearBtn.active = menu.pickerSelectedCount > 0;
                addRenderableWidget(clearBtn);
            }

            addRenderableWidget(new AE2Button(left + 16 + bw * 2, top + 45, rightW, 20,
                    Component.translatable("gui.ae2lpt.factory.back"),
                    clicked -> onClose()));
        }

        renderedRows = menu.pickerChannelId == channelId && manage == menu.managingMembers
                ? menu.pickerCandidates() : List.of();
        for (int i = 0; i < renderedRows.size() && i < LoopPatternProviderProviderMenu.PICKER_PAGE_SIZE; i++) {
            var row = renderedRows.get(i);
            var btn = new AE2Button(left + 8, listTop + i * ROW_HEIGHT, panelWidth - 16, 20,
                    Component.empty(), clicked -> {
                        if (manage && !renaming) menu.openMemberUi(channelId, row.encodedKey());
                        else menu.setMember(channelId, row.encodedKey(), manage);
                    });
            btn.active = manage || (row.compatible() && row.bindingScope() != PatternBroadcastChannels.CURRENT_CHANNEL);
            String family = Component.translatable("gui.ae2lpt.broadcaster.family." + row.family()).getString();
            String reason = row.compatible() ? "" : "\n" + Component.translatable(
                    "gui.ae2lpt.broadcaster.incompatible").getString();
            btn.setTooltip(Tooltip.create(Component.literal(
                    (manage ? Component.translatable("gui.ae2lpt.broadcaster.unbind").getString() + "\n" : "")
                    + family + reason + "\n" +
                    scopeBadge(row) + " " + machineLabel(row) + "\n"
                            + row.dimension() + " · " + row.coords() + " ("
                            + Component.translatable(row.online()
                                    ? "gui.ae2lpt.broadcaster.status.online"
                                    : "gui.ae2lpt.broadcaster.status.offline").getString() + ")")));
            addRenderableWidget(btn);
        }
        if (renderedRows.isEmpty()) {
            var empty = new AE2Button(left + 8, listTop, panelWidth - 16, 20,
                    Component.translatable("gui.ae2lpt.broadcaster.empty"), clicked -> {});
            empty.active = false;
            addRenderableWidget(empty);
        }

        int totalPages = Math.max(1, menu.pickerTotalPages);
        var prev = new AE2Button(left + 8, top + panelHeight - 28, bw, 20,
                Component.translatable("gui.ae2lpt.broadcaster.prev"), clicked -> {
                    page = Math.max(0, page - 1);
                    menu.openPicker(channelId, serverQuery, unboundOnly, page, manage);
                });
        prev.active = page > 0;
        addRenderableWidget(prev);

        var next = new AE2Button(left + 16 + bw * 2, top + panelHeight - 28, rightW, 20,
                Component.translatable("gui.ae2lpt.broadcaster.next"), clicked -> {
                    page = Math.min(totalPages - 1, page + 1);
                    menu.openPicker(channelId, serverQuery, unboundOnly, page, manage);
                });
        next.active = page + 1 < totalPages;
        addRenderableWidget(next);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (manage && !renaming && event.button() == 0 && removeBadgeAt(event.x(), event.y())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    /** The visible [Remove] badge keeps its existing unbind action; the rest of a member row opens its UI. */
    private boolean removeBadgeAt(double mouseX, double mouseY) {
        if (mouseX < left + 28 || mouseY < listTop) return false;
        String remove = Component.translatable("gui.ae2lpt.broadcaster.remove").getString();
        if (mouseX > left + 30 + font.width(remove) + 4) return false;
        int index = (int) ((mouseY - listTop) / ROW_HEIGHT);
        if (index < 0 || index >= renderedRows.size() || index >= LoopPatternProviderProviderMenu.PICKER_PAGE_SIZE) return false;
        if (mouseY >= listTop + index * ROW_HEIGHT + 20) return false;
        if (mouseX >= left + panelWidth - 8) return false;
        menu.setMember(channelId, renderedRows.get(index).encodedKey(), true);
        return true;
    }

    private void commitRename() {
        menu.renameChannel(channelId, renameDraft);
        renaming = false;
        pendingRenameFocus = false;
        rebuildWidgets();
    }

    private Component channelDisplayName() {
        String custom = menu.channelName(channelId);
        return custom.isEmpty()
                ? Component.translatable("gui.ae2lpt.broadcaster.channel_default", channelId)
                : Component.literal(custom);
    }

    private Component panelTitle() {
        return Component.translatable(
                manage ? "gui.ae2lpt.broadcaster.manage_title" : "gui.ae2lpt.broadcaster.picker.title",
                channelDisplayName());
    }

    private String localizedQuery(String text) {
        if (text.isBlank() || text.chars().allMatch(c -> c < 128)) return text;
        var request = new StringBuilder(text);
        int count = 0;
        for (var block : BuiltInRegistries.BLOCK) {
            if (block.asItem() == Items.AIR || !block.getName().getString().contains(text)) continue;
            request.append('\n').append(BuiltInRegistries.ITEM.getKey(block.asItem()));
            if (++count == 64 || request.length() > 3000) break;
        }
        return request.toString();
    }

    private String machineLabel(MemberCandidate row) {
        if (row.machineName().isBlank() || row.machineName().equals(row.displayName())) return row.displayName();
        String target = row.machineName();
        if (!row.machineIds().isBlank()) {
            var localized = new java.util.LinkedHashSet<String>();
            for (var rawId : row.machineIds().trim().split("\\s+")) {
                var id = Identifier.tryParse(rawId);
                if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                    var item = BuiltInRegistries.ITEM.getValue(id);
                    if (item != null && item != Items.AIR) {
                        localized.add(item.getDefaultInstance().getHoverName().getString());
                    }
                }
            }
            if (!localized.isEmpty()) target = String.join(" / ", localized);
        }
        return row.displayName() + " → " + target;
    }

    private String scopeBadge(MemberCandidate row) {
        return switch (row.bindingScope()) {
            case PatternBroadcastChannels.UNBOUND ->
                    Component.translatable("gui.ae2lpt.broadcaster.scope.unbound").getString();
            case PatternBroadcastChannels.CURRENT_CHANNEL ->
                    Component.translatable("gui.ae2lpt.broadcaster.scope.current").getString();
            case PatternBroadcastChannels.SELF_OTHER_CHANNEL ->
                    Component.translatable("gui.ae2lpt.broadcaster.scope.other_channel", row.boundChannelId()).getString();
            default ->
                    Component.translatable("gui.ae2lpt.broadcaster.scope.other_broadcaster").getString();
        };
    }

    private int scopeColor(MemberCandidate row) {
        return switch (row.bindingScope()) {
            case PatternBroadcastChannels.UNBOUND -> 0xff1f6f50;
            case PatternBroadcastChannels.CURRENT_CHANNEL -> 0xff1a5fb4;
            case PatternBroadcastChannels.SELF_OTHER_CHANNEL -> 0xff7a5a18;
            default -> 0xff8a3030;
        };
    }

    private ItemStack iconFor(MemberCandidate row) {
        if (!row.iconItemId().isEmpty()) {
            var id = Identifier.tryParse(row.iconItemId());
            if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                var item = BuiltInRegistries.ITEM.getValue(id);
                if (item != Items.AIR) return new ItemStack(item);
            }
        }
        return AEBlocks.PATTERN_PROVIDER.stack();
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractBackground(g, mx, my, delta);
        BackgroundGenerator.draw(panelWidth, panelHeight, g, left, top);
        String summary = Component.translatable("gui.ae2lpt.broadcaster.targets.summary",
                menu.pickerSelectedCount, menu.pickerOnlineCount).getString();
        int summaryX = left + panelWidth - 8 - font.width(summary);
        int maxTitleW = Math.max(40, summaryX - (left + 8) - 6);
        g.text(font, font.plainSubstrByWidth(panelTitle().getString(), maxTitleW), left + 8, top + 8, 0xff404040, false);
        g.text(font, summary, summaryX, top + 8, 0xff606060, false);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        for (int i = 0; i < renderedRows.size() && i < LoopPatternProviderProviderMenu.PICKER_PAGE_SIZE; i++) {
            var row = renderedRows.get(i);
            int ry = listTop + i * ROW_HEIGHT;
            g.item(iconFor(row), left + 11, ry + 2);
            String badge = manage ? Component.translatable("gui.ae2lpt.broadcaster.remove").getString()
                    : row.compatible() ? scopeBadge(row)
                    : Component.translatable("gui.ae2lpt.broadcaster.blocked").getString();
            int bx = left + 30;
            int badgeColor = manage ? 0xff0e4280
                    : row.compatible() ? scopeColor(row)
                    : 0xffffc0b4;
            g.text(font, badge, bx, ry + 6, badgeColor, false);
            int tx = bx + font.width(badge) + 4;
            String onlineMark = "\u25cf";
            int dotW = font.width(onlineMark) + 4;
            int maxW = Math.max(20, (left + panelWidth - 12 - dotW) - tx);
            String text = machineLabel(row) + " · " + row.coords();
            g.text(font, font.plainSubstrByWidth(text, maxW), tx, ry + 6, 0xff2f2f2f, false);
            g.text(font, onlineMark, left + panelWidth - 12 - font.width(onlineMark), ry + 6,
                    row.online() ? 0xff2d8a3e : 0xff777777, false);
        }
        int totalPages = Math.max(1, menu.pickerTotalPages);
        String pageLabel = Component.translatable("gui.ae2lpt.broadcaster.page", page + 1, totalPages).getString();
        g.text(font, pageLabel, left + (panelWidth - font.width(pageLabel)) / 2, top + panelHeight - 22, 0xff404040, false);
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        int totalPages = Math.max(1, menu.pickerTotalPages);
        if (totalPages > 1) {
            int next = dy > 0 ? Math.max(0, page - 1) : Math.min(totalPages - 1, page + 1);
            if (next != page) {
                page = next;
                menu.openPicker(channelId, serverQuery, unboundOnly, page, manage);
                return true;
            }
        }
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (renaming) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
                commitRename();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                renaming = false;
                pendingRenameFocus = false;
                rebuildWidgets();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override public void onClose() {
        menu.closePicker();
        minecraft.setScreen(parent);
    }
}
