package com.example.ae2lightoptimizer.menu;

import appeng.api.inventories.BaseInternalInventory;
import com.example.ae2lightoptimizer.block.LoopPatternProviderProviderLogic;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.ViewportRow;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

/**
 * Per-menu 5x9 virtual window mixing channel header rows (disabled slots) and pattern rows
 * delegated directly to each channel's own {@code RipperPatternInventory}.
 */
public final class BroadcasterPatternViewport extends BaseInternalInventory {
    private final LoopPatternProviderProviderLogic logic;
    private final boolean client;
    private final NonNullList<ItemStack> received =
            NonNullList.withSize(PatternBroadcastChannels.VISIBLE_SLOTS, ItemStack.EMPTY);
    private List<ViewportRow> visibleRows = List.of();

    public BroadcasterPatternViewport(LoopPatternProviderProviderLogic logic) {
        this.logic = logic;
        this.client = logic.isClientSide();
    }

    public void update(int firstRow, List<ViewportRow> allRows) {
        if (allRows == null || allRows.isEmpty()) {
            visibleRows = List.of();
            return;
        }
        int clamped = PatternBroadcastChannels.clampScroll(firstRow, allRows.size(), PatternBroadcastChannels.VISIBLE_ROWS);
        int end = Math.min(allRows.size(), clamped + PatternBroadcastChannels.VISIBLE_ROWS);
        visibleRows = List.copyOf(allRows.subList(clamped, end));
    }

    public List<ViewportRow> visibleRows() {
        return visibleRows;
    }

    public boolean isVisibleSlot(int slot) {
        int rowIdx = slot / PatternBroadcastChannels.SLOTS_PER_ROW;
        return rowIdx >= 0 && rowIdx < visibleRows.size() && !visibleRows.get(rowIdx).header();
    }

    private LoopPatternProviderProviderLogic.ChannelEntry resolveChannel(int slot) {
        int rowIdx = slot / PatternBroadcastChannels.SLOTS_PER_ROW;
        if (rowIdx < 0 || rowIdx >= visibleRows.size()) return null;
        ViewportRow row = visibleRows.get(rowIdx);
        if (row.header()) return null;
        return logic.channelById(row.channelId());
    }

    private int resolvePhysicalSlot(int slot) {
        int rowIdx = slot / PatternBroadcastChannels.SLOTS_PER_ROW;
        int col = slot % PatternBroadcastChannels.SLOTS_PER_ROW;
        return visibleRows.get(rowIdx).rowInChannel() * PatternBroadcastChannels.SLOTS_PER_ROW + col;
    }

    @Override public int size() {
        return PatternBroadcastChannels.VISIBLE_SLOTS;
    }

    @Override public int getSlotLimit(int slot) {
        return isVisibleSlot(slot) ? 1 : 0;
    }

    @Override public ItemStack getStackInSlot(int slot) {
        if (client) return received.get(slot);
        var channel = resolveChannel(slot);
        return channel == null ? ItemStack.EMPTY : channel.inventory.getStackInSlot(resolvePhysicalSlot(slot));
    }

    @Override public void setItemDirect(int slot, ItemStack stack) {
        if (client) {
            received.set(slot, stack);
            return;
        }
        var channel = resolveChannel(slot);
        if (channel != null) {
            channel.inventory.setItemDirect(resolvePhysicalSlot(slot), stack);
        }
    }

    @Override public boolean isItemValid(int slot, ItemStack stack) {
        if (!isVisibleSlot(slot)) return false;
        if (client) return logic.acceptsPattern(stack);
        var channel = resolveChannel(slot);
        return channel != null && channel.inventory.isItemValid(resolvePhysicalSlot(slot), stack);
    }
}
