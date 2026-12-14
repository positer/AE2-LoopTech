package com.example.ae2lightoptimizer.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import com.google.common.collect.Comparators;
import appeng.api.ids.AEComponents;
import appeng.api.stacks.GenericStack;
import appeng.api.storage.cells.ICellWorkbenchItem;
import appeng.core.AEConfig;
import appeng.core.definitions.AEItems;
import appeng.items.storage.StorageCellTooltipComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import appeng.api.storage.cells.ICellHandler;
import appeng.api.storage.cells.ISaveProvider;

/** AE2 handler for every finite and infinite cyclic storage cell. */
public final class LoopStorageCellHandler implements ICellHandler {
    public static final LoopStorageCellHandler INSTANCE = new LoopStorageCellHandler();

    private LoopStorageCellHandler() {
    }

    @Override
    public boolean isCell(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof LoopStorageTierProvider;
    }

    @Override
    @Nullable
    public LoopStorageCellInventory getCellInventory(ItemStack stack, @Nullable ISaveProvider host) {
        if (!isCell(stack)) {
            return null;
        }
        return new LoopStorageCellInventory(stack, host);
    }

    Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        if (!(stack.getItem() instanceof ICellWorkbenchItem cell)) {
            return Optional.empty();
        }
        var config = AEConfig.instance();
        var upgrades = cell.getUpgrades(stack);
        var cards = new ArrayList<ItemStack>();
        if (config.isTooltipShowCellUpgrades()) {
            upgrades.forEach(cards::add);
        }

        var content = new ArrayList<GenericStack>();
        boolean more = false;
        if (config.isTooltipShowCellContent()) {
            int limit = config.getTooltipMaxCellContentShown();
            // Read the persisted snapshot without opening another inventory or sorting an entire infinite cell.
            List<GenericStack> stored = stack.getOrDefault(AEComponents.STORAGE_CELL_INV, List.of());
            content.addAll(stored.stream()
                    .filter(entry -> entry != null && entry.amount() > 0)
                    .collect(Comparators.greatest(limit + 1, Comparator.comparingLong(GenericStack::amount))));
            if (content.size() < limit && !upgrades.isInstalled(AEItems.INVERTER_CARD)) {
                // AE2 shows missing whitelist entries with a zero amount after the stored resources.
                var partition = cell.getConfigInventory(stack);
                for (int i = 0; i < partition.size() && content.size() <= limit; i++) {
                    var key = partition.getKey(i);
                    if (key != null && content.stream().noneMatch(entry -> entry.what().equals(key))) {
                        content.add(new GenericStack(key, 0));
                    }
                }
            }
            more = content.size() > limit;
            if (more) {
                content.remove(limit);
            }
        }
        return Optional.of(new StorageCellTooltipComponent(cards, content, more, true));
    }

    public void addCellInformationToTooltip(ItemStack stack, Consumer<Component> lines) {
        LoopStorageCellInventory inventory = getCellInventory(stack, null);
        if (inventory == null) {
            return;
        }
        var tier = inventory.tier();
        if (tier.infinite()) {
            lines.accept(Component.translatable("tooltip.ae2lpt.loop_storage_cell.capacity_infinite"));
            stack.getOrDefault(CellExcess.TYPE.get(), List.<CellExcess>of()).stream().limit(4).forEach(entry -> {
                var key = entry.identity().what();
                lines.accept(Component.literal(inventory.exactAmount(key).toString() + " x ").append(key.getDisplayName()));
            });
        } else {
            lines.accept(Component.translatable(
                    "tooltip.ae2lpt.loop_storage_cell.bytes",
                    inventory.usedBytes(), tier.capacityBytes()));
        }
        if (tier.hasTypeLimit()) {
            lines.accept(Component.translatable(
                    "tooltip.ae2lpt.loop_storage_cell.types",
                    inventory.storedTypeCount(), tier.maxTypes()));
        }
    }
}
