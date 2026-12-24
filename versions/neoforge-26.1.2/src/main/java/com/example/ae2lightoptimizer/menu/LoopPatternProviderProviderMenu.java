package com.example.ae2lightoptimizer.menu;

import appeng.api.inventories.InternalInventory;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.ClientActionKey;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.implementations.PatternProviderMenu;
import appeng.menu.slot.AppEngSlot;
import com.example.ae2lightoptimizer.Ae2LightOptimizer;
import com.example.ae2lightoptimizer.block.LoopPatternProviderProviderBlockEntity;
import com.example.ae2lightoptimizer.block.LoopPatternProviderProviderLogic;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.ChannelSummary;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.MemberCandidate;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.ViewportRow;
import com.google.gson.Gson;
import it.unimi.dsi.fastutil.shorts.ShortSet;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class LoopPatternProviderProviderMenu extends PatternProviderMenu implements DynamicPatternMenu {
    public static final int PICKER_PAGE_SIZE = 5;
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Ae2LightOptimizer.NAMESPACE);
    public static final DeferredHolder<MenuType<?>, MenuType<LoopPatternProviderProviderMenu>> TYPE = MENUS.register(
            "loop_pattern_provider_provider",
            () -> MenuTypeBuilder.create(LoopPatternProviderProviderMenu::new, LoopPatternProviderProviderBlockEntity.class)
                    .buildUnregistered(Identifier.fromNamespaceAndPath(
                            Ae2LightOptimizer.NAMESPACE, "loop_pattern_provider_provider")));

    private static final Gson JSON = new Gson();
    private final LoopPatternProviderProviderBlockEntity host;

    // Keep clear of fields added to PatternProviderMenu by installed addons (including 20).
    @GuiSync(100) public int totalViewportRows = 2;
    @GuiSync(101) public int firstViewportRow;
    @GuiSync(102) public int scrollAcknowledgement;
    @GuiSync(103) public boolean networkAvailable;
    @GuiSync(104) public String channelsSnapshot = "[]";
    @GuiSync(105) public int pickerChannelId;
    @GuiSync(106) public int pickerPage;
    @GuiSync(107) public int pickerTotalPages = 1;
    @GuiSync(108) public int pickerSelectedCount;
    @GuiSync(109) public int pickerOnlineCount;
    @GuiSync(110) public String pickerCandidatesSnapshot = "[]";

    private BroadcasterPatternViewport viewport;
    private int refreshTicks;
    private int requestedSequence;
    private int requestedRow;
    private boolean fullPatternSync;

    private String pickerQuery = "";
    private boolean pickerUnboundOnly;
    @GuiSync(111) public boolean managingMembers;
    @GuiSync(112) public boolean hideMembers;

    public record ScrollRequest(int row, int sequence) {}
    public record PickerRequest(int channelId, String query, boolean unboundOnly, int page, boolean manage) {}
    public record SetMemberRequest(int channelId, String encodedKey, boolean remove) {}
    public record OpenMemberRequest(int channelId, String encodedKey) {}
    public record RenameChannelRequest(int channelId, String name) {}

    private static final ClientActionKey<ScrollRequest> SCROLL = new ClientActionKey<>("broadcastScroll");
    private static final ClientActionKey<Void> HIDE_MEMBERS = new ClientActionKey<>("broadcastHideMembers");
    private static final ClientActionKey<Void> ADD_CHANNEL = new ClientActionKey<>("broadcastAddChannel");
    private static final ClientActionKey<Integer> REMOVE_CHANNEL = new ClientActionKey<>("broadcastRemoveChannel");
    private static final ClientActionKey<RenameChannelRequest> RENAME_CHANNEL = new ClientActionKey<>("broadcastRenameChannel");
    private static final ClientActionKey<PickerRequest> OPEN_PICKER = new ClientActionKey<>("broadcastOpenPicker");
    private static final ClientActionKey<SetMemberRequest> TOGGLE_MEMBER = new ClientActionKey<>("broadcastSetMember");
    private static final ClientActionKey<OpenMemberRequest> OPEN_MEMBER = new ClientActionKey<>("broadcastOpenMember");
    private static final ClientActionKey<Integer> CLEAR_MEMBERS = new ClientActionKey<>("broadcastClearMembers");

    @Override
    public InternalInventory createPatternViewport(PatternProviderLogic logic) {
        viewport = new BroadcasterPatternViewport((LoopPatternProviderProviderLogic) logic);
        return viewport;
    }

    public LoopPatternProviderProviderMenu(MenuType<? extends LoopPatternProviderProviderMenu> type, int id,
            Inventory inventory, LoopPatternProviderProviderBlockEntity host) {
        super(type, id, inventory, host);
        this.host = host;
        if (viewport == null) throw new IllegalStateException("Missing broadcaster pattern viewport adapter");
        if (isServerSide()) {
            syncChannelSnapshot();
        }
        updateVisibleSlots();
        registerClientAction(SCROLL, StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ScrollRequest::row,
                ByteBufCodecs.VAR_INT, ScrollRequest::sequence, ScrollRequest::new), this::scroll);
        registerClientAction(ADD_CHANNEL, this::addChannel);
        registerClientAction(HIDE_MEMBERS, this::toggleHideMembers);
        registerClientAction(REMOVE_CHANNEL, ByteBufCodecs.VAR_INT, this::removeChannel);
        registerClientAction(RENAME_CHANNEL, StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RenameChannelRequest::channelId,
                ByteBufCodecs.STRING_UTF8, RenameChannelRequest::name, RenameChannelRequest::new), this::handleRenameChannel);
        registerClientAction(OPEN_PICKER, StreamCodec.composite(
                ByteBufCodecs.VAR_INT, PickerRequest::channelId,
                ByteBufCodecs.STRING_UTF8, PickerRequest::query,
                ByteBufCodecs.BOOL, PickerRequest::unboundOnly,
                ByteBufCodecs.VAR_INT, PickerRequest::page,
                ByteBufCodecs.BOOL, PickerRequest::manage, PickerRequest::new), this::handlePickerRequest);
        registerClientAction(TOGGLE_MEMBER, StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SetMemberRequest::channelId,
                ByteBufCodecs.STRING_UTF8, SetMemberRequest::encodedKey,
                ByteBufCodecs.BOOL, SetMemberRequest::remove, SetMemberRequest::new), this::handleSetMember);
        registerClientAction(OPEN_MEMBER, StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OpenMemberRequest::channelId,
                ByteBufCodecs.STRING_UTF8, OpenMemberRequest::encodedKey, OpenMemberRequest::new), this::handleOpenMember);
        registerClientAction(CLEAR_MEMBERS, ByteBufCodecs.VAR_INT, this::clearChannelMembers);
        for (var slot : getSlots(SlotSemantics.STORAGE)) {
            if (slot instanceof AppEngSlot aeSlot) aeSlot.setSlotEnabled(false);
        }
    }

    public List<ChannelSummary> channelSummaries() {
        var parsed = JSON.fromJson(channelsSnapshot, ChannelSummary[].class);
        return parsed == null ? List.of() : Arrays.asList(parsed);
    }

    public List<ViewportRow> allViewportRows() {
        return PatternBroadcastChannels.buildViewportRows(channelSummaries());
    }

    public List<ViewportRow> visibleViewportRows() {
        return viewport.visibleRows();
    }

    public List<MemberCandidate> pickerCandidates() {
        var parsed = JSON.fromJson(pickerCandidatesSnapshot, MemberCandidate[].class);
        return parsed == null ? List.of() : Arrays.asList(parsed);
    }

    public void toggleHideMembers() {
        if (isClientSide()) { sendClientAction(HIDE_MEMBERS); return; }
        if (!stillValid(getPlayer())) return;
        host.getLogic().setHideMembers(!host.getLogic().hidesMembers());
        broadcastChanges();
    }

    public void addChannel() {
        if (isClientSide()) { sendClientAction(ADD_CHANNEL); return; }
        if (!stillValid(getPlayer())) return;
        int newId = host.getLogic().addChannel();
        syncChannelSnapshot();
        var rows = allViewportRows();
        int idx = PatternBroadcastChannels.firstViewportRowOfChannel(rows, newId);
        firstViewportRow = PatternBroadcastChannels.clampScroll(
                idx - (PatternBroadcastChannels.VISIBLE_ROWS - 2),
                rows.size(), PatternBroadcastChannels.VISIBLE_ROWS);
        fullPatternSync = true;
        broadcastChanges();
    }

    public void removeChannel(int channelId) {
        if (isClientSide()) { sendClientAction(REMOVE_CHANNEL, channelId); return; }
        if (!stillValid(getPlayer())) return;
        if (host.getLogic().removeChannel(channelId)) {
            if (pickerChannelId == channelId) closePickerServer();
            syncChannelSnapshot();
            firstViewportRow = PatternBroadcastChannels.clampScroll(
                    firstViewportRow, totalViewportRows, PatternBroadcastChannels.VISIBLE_ROWS);
            fullPatternSync = true;
            broadcastChanges();
        }
    }

    public void renameChannel(int channelId, String name) {
        var req = new RenameChannelRequest(channelId, name == null ? "" : name);
        if (isClientSide()) { sendClientAction(RENAME_CHANNEL, req); return; }
        handleRenameChannel(req);
    }

    private void handleRenameChannel(RenameChannelRequest req) {
        if (!isServerSide() || !stillValid(getPlayer())) return;
        if (req.channelId() <= 0 || host.getLogic().channelById(req.channelId()) == null) return;
        if (host.getLogic().renameChannel(req.channelId(), req.name())) {
            syncChannelSnapshot();
            broadcastChanges();
        }
    }

    public String channelName(int channelId) {
        for (var summary : channelSummaries()) {
            if (summary.id() == channelId) return summary.name();
        }
        return "";
    }

    public void openPicker(int channelId, String query, boolean unboundOnly, int page, boolean manage) {
        var req = new PickerRequest(channelId, query == null ? "" : query, unboundOnly, Math.max(0, page), manage);
        if (isClientSide()) { sendClientAction(OPEN_PICKER, req); return; }
        handlePickerRequest(req);
    }

    public void closePicker() {
        if (isClientSide()) { sendClientAction(OPEN_PICKER, new PickerRequest(0, "", false, 0, false)); return; }
        closePickerServer();
    }

    private void closePickerServer() {
        pickerChannelId = 0;
        pickerQuery = "";
        pickerUnboundOnly = false;
        managingMembers = false;
        pickerPage = 0;
        pickerTotalPages = 1;
        pickerSelectedCount = 0;
        pickerOnlineCount = 0;
        pickerCandidatesSnapshot = "[]";
    }

    private void handlePickerRequest(PickerRequest req) {
        if (!isServerSide() || !stillValid(getPlayer())) return;
        if (req.channelId() <= 0 || host.getLogic().channelById(req.channelId()) == null) {
            closePickerServer();
            return;
        }
        pickerChannelId = req.channelId();
        pickerQuery = req.query() == null ? "" : req.query().substring(0, Math.min(4096, req.query().length()));
        managingMembers = req.manage();
        pickerUnboundOnly = !managingMembers && req.unboundOnly();
        pickerPage = Math.max(0, req.page());
        syncPickerSnapshot();
    }

    public void setMember(int channelId, String encodedKey, boolean remove) {
        var req = new SetMemberRequest(channelId, encodedKey, remove);
        if (isClientSide()) { sendClientAction(TOGGLE_MEMBER, req); return; }
        handleSetMember(req);
    }

    public void openMemberUi(int channelId, String encodedKey) {
        var req = new OpenMemberRequest(channelId, encodedKey == null ? "" : encodedKey);
        if (isClientSide()) { sendClientAction(OPEN_MEMBER, req); return; }
        handleOpenMember(req);
    }

    private void handleOpenMember(OpenMemberRequest req) {
        if (!isServerSide() || !stillValid(getPlayer())) return;
        if (!(getPlayer() instanceof ServerPlayer actor)) return;
        if (!managingMembers || pickerChannelId != req.channelId() || req.encodedKey().isEmpty()) return;
        host.getLogic().openMemberUi(actor, req.channelId(), req.encodedKey());
    }

    private void handleSetMember(SetMemberRequest req) {
        if (!isServerSide() || !stillValid(getPlayer())) return;
        if (pickerChannelId != req.channelId() || req.remove() != managingMembers) return;
        host.getLogic().setMember(req.channelId(), req.encodedKey(), req.remove());
        syncChannelSnapshot();
        if (pickerChannelId > 0) syncPickerSnapshot();
    }

    public void clearChannelMembers(int channelId) {
        if (isClientSide()) { sendClientAction(CLEAR_MEMBERS, channelId); return; }
        if (!stillValid(getPlayer())) return;
        if (!managingMembers || pickerChannelId != channelId) return;
        host.getLogic().clearChannelMembers(channelId);
        syncChannelSnapshot();
        if (pickerChannelId > 0) syncPickerSnapshot();
    }

    public boolean isScrollPending() { return isClientSide() && scrollAcknowledgement != requestedSequence; }
    public int requestedRow() { return isScrollPending() ? requestedRow : firstViewportRow; }
    public void requestPatternRow(int row) {
        int clamped = PatternBroadcastChannels.clampScroll(row, totalViewportRows, PatternBroadcastChannels.VISIBLE_ROWS);
        if (!isClientSide() || clamped == requestedRow()) return;
        requestedRow = clamped;
        sendClientAction(SCROLL, new ScrollRequest(clamped, ++requestedSequence));
    }

    private void scroll(ScrollRequest request) {
        if (!isServerSide() || !stillValid(getPlayer())) return;
        syncChannelSnapshot();
        firstViewportRow = PatternBroadcastChannels.clampScroll(
                request.row(), totalViewportRows, PatternBroadcastChannels.VISIBLE_ROWS);
        scrollAcknowledgement = request.sequence();
        fullPatternSync = true;
        broadcastChanges();
    }

    private void syncChannelSnapshot() {
        var summaries = host.getLogic().summarizeChannels();
        String next = JSON.toJson(summaries);
        int rows = PatternBroadcastChannels.buildViewportRows(summaries).size();
        if (!next.equals(channelsSnapshot) || rows != totalViewportRows) {
            channelsSnapshot = next;
            totalViewportRows = rows;
            fullPatternSync = true;
        }
    }

    private void syncPickerSnapshot() {
        if (pickerChannelId <= 0 || host.getLogic().channelById(pickerChannelId) == null) {
            closePickerServer();
            return;
        }
        int[] counts = host.getLogic().countChannelMembers(pickerChannelId);
        pickerSelectedCount = counts[0];
        pickerOnlineCount = counts[1];
        var filtered = managingMembers ? host.getLogic().channelMembers(pickerChannelId, pickerQuery)
                : host.getLogic().discoverMemberCandidates(pickerChannelId, pickerQuery, pickerUnboundOnly);
        pickerTotalPages = Math.max(1, (filtered.size() + PICKER_PAGE_SIZE - 1) / PICKER_PAGE_SIZE);
        pickerPage = Math.max(0, Math.min(pickerPage, pickerTotalPages - 1));
        var slice = PatternBroadcastChannels.page(filtered, pickerPage, PICKER_PAGE_SIZE);
        pickerCandidatesSnapshot = JSON.toJson(slice);
    }

    private void updateVisibleSlots() {
        var allRows = allViewportRows();
        viewport.update(firstViewportRow, allRows);
        var patterns = getSlots(SlotSemantics.ENCODED_PATTERN);
        for (int i = 0; i < patterns.size(); i++) {
            ((AppEngSlot) patterns.get(i)).setSlotEnabled(viewport.isVisibleSlot(i));
        }
    }

    @Override public void onServerDataSync(ShortSet fields) {
        super.onServerDataSync(fields);
        updateVisibleSlots();
    }

    @Override public void broadcastChanges() {
        if (isServerSide()) {
            hideMembers = host.getLogic().hidesMembers();
            networkAvailable = !host.isRemoved() && host.getMainNode().isActive() && host.getMainNode().isPowered();
            syncChannelSnapshot();
            if (pickerChannelId > 0 && ++refreshTicks % 10 == 0) syncPickerSnapshot();
            int clamped = PatternBroadcastChannels.clampScroll(
                    firstViewportRow, totalViewportRows, PatternBroadcastChannels.VISIBLE_ROWS);
            if (clamped != firstViewportRow) {
                firstViewportRow = clamped;
                fullPatternSync = true;
            }
            updateVisibleSlots();
            if (fullPatternSync) {
                broadcastFullState();
                fullPatternSync = false;
            }
        }
        super.broadcastChanges();
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (isClientSide()) return ItemStack.EMPTY;
        if (index >= 0 && index < slots.size()) {
            var source = slots.get(index);
            var semantic = getSlotSemantic(source);
            if ((semantic == SlotSemantics.PLAYER_INVENTORY || semantic == SlotSemantics.PLAYER_HOTBAR)
                    && source.mayPickup(player) && host.getLogic().acceptsPattern(source.getItem())) {
                LoopPatternProviderProviderLogic.ChannelEntry target = null;
                for (var vr : viewport.visibleRows()) {
                    target = host.getLogic().channelById(vr.channelId());
                    if (target != null && target.inventory.isItemValid(0, source.getItem())) break;
                    target = null;
                }
                if (target != null) {
                    var offered = source.getItem().copy();
                    var remaining = target.inventory.addItems(offered.copy());
                    int moved = offered.getCount() - remaining.getCount();
                    if (moved > 0) source.remove(moved);
                }
                return ItemStack.EMPTY;
            }
        }
        return super.quickMoveStack(player, index);
    }
}
