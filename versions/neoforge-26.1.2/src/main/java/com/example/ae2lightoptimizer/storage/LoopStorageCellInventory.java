package com.example.ae2lightoptimizer.storage;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import appeng.api.config.Actionable;
import appeng.api.config.IncludeExclude;
import appeng.api.ids.AEComponents;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEKeyTypes;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageCells;
import appeng.api.storage.MEStorage;
import appeng.api.storage.cells.CellState;
import appeng.api.storage.cells.ICellWorkbenchItem;
import appeng.api.storage.cells.ISaveProvider;
import appeng.api.storage.cells.StorageCell;
import appeng.core.definitions.AEItems;
import appeng.util.prioritylist.IPartitionList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class LoopStorageCellInventory implements StorageCell {
    private final ItemStack cellStack;
    @Nullable
    private final ISaveProvider saveProvider;
    private final LoopStorageTier tier;
    private final Map<AEKey, Long> amounts = new LinkedHashMap<>();
    private final IPartitionList partitionList;
    private final IncludeExclude partitionMode;
    private final boolean voidUpgrade;
    private final long equalDistributionSlots;
    private boolean dirty;
    private List<GenericStack> loadedContents;

    LoopStorageCellInventory(ItemStack cellStack, @Nullable ISaveProvider saveProvider) {
        this.cellStack = Objects.requireNonNull(cellStack, "cellStack");
        this.saveProvider = saveProvider;
        if (!(cellStack.getItem() instanceof LoopStorageTierProvider cellItem)) {
            throw new IllegalArgumentException("Not a loop storage cell");
        }
        this.tier = cellItem.tier();
        this.partitionList = createPartitionList(cellStack);
        this.partitionMode = isInstalled(cellStack, AEItems.INVERTER_CARD)
                ? IncludeExclude.BLACKLIST : IncludeExclude.WHITELIST;
        this.voidUpgrade = isInstalled(cellStack, AEItems.VOID_CARD);
        this.equalDistributionSlots = isInstalled(cellStack, AEItems.EQUAL_DISTRIBUTION_CARD)
                ? configTypeSlots(cellStack) : 0;
        load();
    }

    private final java.util.Map<AEKey, BigInteger> excess = new java.util.LinkedHashMap<>();

    public BigInteger exactAmount(AEKey key) {
        refreshPortableContents();
        return BigInteger.valueOf(amounts.getOrDefault(key, 0L)).add(excess.getOrDefault(key, BigInteger.ZERO));
    }

    private void setExact(AEKey key, BigInteger value) {
        if (value.signum() == 0) amounts.remove(key);
        else amounts.put(key, value.min(CellExcess.WINDOW).longValueExact());
        if (value.compareTo(CellExcess.WINDOW) > 0) excess.put(key, value.subtract(CellExcess.WINDOW));
        else excess.remove(key);
    }

    boolean supportsExact() {
        return tier.infinite() && cellStack.getItem() instanceof LoopStorageCellItem;
    }

    private long grow(AEKey key, long amount, Actionable mode) {
        var current = exactAmount(key);
        long accepted = (supportsExact() ? CellExcess.LIMIT : CellExcess.WINDOW).subtract(current).max(BigInteger.ZERO)
                .min(BigInteger.valueOf(amount)).longValueExact();
        if (accepted > 0 && mode == Actionable.MODULATE) {
            setExact(key, current.add(BigInteger.valueOf(accepted)));
            changed();
        }
        return voidUpgrade ? amount : accepted;
    }

    /** Server thread only. Validate all balances before one persist and one drive notification. */
    public boolean exchange(AEKey from, BigInteger cost, AEKey to, BigInteger result, BigInteger entropy) {
        if (!supportsExact() || voidUpgrade || from.equals(to) || !(from instanceof AEItemKey)
                || !(to instanceof AEItemKey) || cost.signum() <= 0 || result.signum() <= 0
                || entropy.signum() <= 0) return false;
        var fluid = com.example.ae2lightoptimizer.entropy.EntropyContent.key();
        var source = IActionSource.empty();
        if (insert(to, 1, Actionable.SIMULATE, source) != 1
                || insert(fluid, 1, Actionable.SIMULATE, source) != 1) return false;
        var left = exactAmount(from).subtract(cost);
        var stock = exactAmount(to).add(result);
        var byproduct = exactAmount(fluid).add(entropy);
        if (left.signum() < 0 || stock.compareTo(CellExcess.LIMIT) > 0
                || byproduct.compareTo(CellExcess.LIMIT) > 0) return false;
        setExact(from, left);
        setExact(to, stock);
        setExact(fluid, byproduct);
        changed();
        return true;
    }

    void visitExact(java.util.function.BiConsumer<AEKey, BigInteger> visitor) {
        refreshPortableContents();
        for (var key : List.copyOf(amounts.keySet())) visitor.accept(key, exactAmount(key));
    }

    BigInteger transferBig(AEKey key, BigInteger amount, boolean simulate, boolean adding) {
        if (!supportsExact() || amount.signum() <= 0) return BigInteger.ZERO;
        if (adding && insert(key, 1, Actionable.SIMULATE, IActionSource.empty()) != 1) return BigInteger.ZERO;
        var current = exactAmount(key);
        var moved = amount.min(adding ? CellExcess.LIMIT.subtract(current).max(BigInteger.ZERO) : current);
        if (!simulate && moved.signum() > 0) {
            setExact(key, adding ? current.add(moved) : current.subtract(moved));
            changed();
        }
        return moved;
    }


    private void load() {
        excess.clear();
        if (tier.infinite()) {
            for (var entry : cellStack.getOrDefault(CellExcess.TYPE.get(), List.<CellExcess>of())) {
                excess.put(entry.identity().what(), new BigInteger(entry.digits()));
            }
        }
        loadedContents = cellStack.getOrDefault(AEComponents.STORAGE_CELL_INV, List.of());
        amounts.clear();
        for (var stored : loadedContents) {

            if (stored != null && stored.amount() > 0 && isRegisteredKeyType(stored.what().getType())) {
                amounts.merge(stored.what(), stored.amount(), LoopStorageCellInventory::saturatingAdd);
            }
        }
    }

    private void refreshPortableContents() {
        // Portable menu hosts cache this inventory by ItemStack identity. The FE
        // capability and loop card replace its immutable component independently.
        if (cellStack.getItem() instanceof PortableLoopStorageCellItem
                && loadedContents != cellStack.getOrDefault(AEComponents.STORAGE_CELL_INV, List.of())) {
            load();
        }
    }

    public LoopStorageTier tier() {
        return tier;
    }

    public long storedTypeCount() {
        refreshPortableContents();
        return amounts.size();
    }

    public long usedBytes() {
        refreshPortableContents();
        return usage(amounts).map(LoopStorageUsage::usedBytes).orElse(tier.capacityBytes());
    }

    @Override
    public CellState getStatus() {
        refreshPortableContents();
        if (amounts.isEmpty()) {
            return CellState.EMPTY;
        }
        if (tier.infinite()) {
            return CellState.NOT_EMPTY;
        }
        var current = usage(amounts);
        if (current.isEmpty()) {
            return CellState.FULL;
        }
        var validUsage = current.get();
        if (LoopStorageAccounting.canAddNewType(tier, validUsage)) {
            return CellState.NOT_EMPTY;
        }
        if (LoopStorageAccounting.canGrowExistingType(tier, validUsage)) {
            return CellState.TYPES_FULL;
        }
        return CellState.FULL;
    }

    @Override
    public double getIdleDrain() {
        return tier.idleDrain();
    }

    @Override
    public boolean canFitInsideCell() {
        refreshPortableContents();
        return amounts.isEmpty();
    }

    @Override
    public void persist() {
        if (!dirty) {
            return;
        }
        if (amounts.isEmpty()) {
            cellStack.remove(AEComponents.STORAGE_CELL_INV);
        } else {
            var stored = new ArrayList<GenericStack>(amounts.size());
            amounts.forEach((what, amount) -> {
                if (amount > 0) {
                    stored.add(new GenericStack(what, amount));
                }
            });
            cellStack.set(AEComponents.STORAGE_CELL_INV, List.copyOf(stored));
        }
        if (excess.isEmpty()) cellStack.remove(CellExcess.TYPE.get());
        else cellStack.set(CellExcess.TYPE.get(), excess.entrySet().stream()
                .map(e -> new CellExcess(new GenericStack(e.getKey(), 1), e.getValue().toString())).toList());
        loadedContents = cellStack.getOrDefault(AEComponents.STORAGE_CELL_INV, List.of());
        dirty = false;
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        refreshPortableContents();
        MEStorage.checkPreconditions(what, amount, mode, source);
        if (amount == 0 || !isRegisteredKeyType(what.getType())) {
            return 0;
        }
        if (what instanceof AEItemKey itemKey) {
            var nested = StorageCells.getCellInventory(itemKey.toStack(), null);
            if (nested != null && !nested.canFitInsideCell()) {
                return 0;
            }
        }
        if (partitionList != null && !partitionList.matchesFilter(what, partitionMode)) {
            return 0;
        }

        long current = amounts.getOrDefault(what, 0L);
        if (equalDistributionSlots > 0 && !tier.infinite()) {
            long perTypeBytes = Math.max(1, tier.capacityBytes() / equalDistributionSlots);
            long perTypeCap = capAtLong(perTypeBytes, what.getType().getAmountPerByte());
            amount = Math.min(amount, Math.max(0, perTypeCap - current));
            if (amount <= 0) {
                return 0;
            }
        }
        if (tier.infinite()) return grow(what, amount, mode);
        long low = 0;
        long high = Math.min(amount, Long.MAX_VALUE - current);
        while (low < high) {
            long candidate = high - (high - low) / 2;
            if (fitsAfterInsert(what, current + candidate)) {
                low = candidate;
            } else {
                high = candidate - 1;
            }
        }
        if (low > 0 && mode == Actionable.MODULATE) {
            amounts.put(what, current + low);
            changed();
        }
        return voidUpgrade ? amount : low;
    }

    @Override
    public boolean isPreferredStorageFor(AEKey what, IActionSource source) {
        if (!isRegisteredKeyType(what.getType())) {
            return false;
        }
        if (what instanceof AEItemKey itemKey) {
            var nested = StorageCells.getCellInventory(itemKey.toStack(), null);
            if (nested != null && !nested.canFitInsideCell()) {
                return false;
            }
        }
        // Full cells decline preference, allowing the same key type to flow into the
        // next Loop Storage Cell even for integrations that only visit preferred mounts.
        return insert(what, 1, Actionable.SIMULATE, source) == 1;
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        refreshPortableContents();
        MEStorage.checkPreconditions(what, amount, mode, source);
        long current = amounts.getOrDefault(what, 0L);
        long extracted = Math.min(current, amount);
        if (extracted > 0 && mode == Actionable.MODULATE) {
            if (excess.containsKey(what)) {
                setExact(what, exactAmount(what).subtract(BigInteger.valueOf(extracted)));
                changed();
                return extracted;
            }
            long remaining = current - extracted;
            if (remaining == 0) {
                amounts.remove(what);
            } else {
                amounts.put(what, remaining);
            }
            changed();
        }
        return extracted;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        refreshPortableContents();
        amounts.forEach((key, n) -> out.add(key, Math.min(n, Long.MAX_VALUE - Math.max(0, out.get(key)))));
    }

    @Override
    public Component getDescription() {
        return cellStack.getHoverName();
    }

    private boolean fitsAfterInsert(AEKey what, long newAmount) {
        var candidate = new LinkedHashMap<>(amounts);
        candidate.put(what, newAmount);
        return usage(candidate)
                .map(candidateUsage -> LoopStorageAccounting.fits(
                        tier, candidateUsage.typeCount(), candidateUsage.usedBytes()))
                .orElse(false);
    }

    private Optional<LoopStorageUsage> usage(Map<AEKey, Long> contents) {
        var entries = new ArrayList<LoopStorageKeyUsage<AEKey, AEKeyType>>(contents.size());
        contents.forEach((what, amount) -> entries.add(new LoopStorageKeyUsage<>(
                what, what.getType(), amount, what.getType().getAmountPerByte())));
        return LoopStorageAccounting.summarize(tier, entries);
    }

    private void changed() {
        dirty = true;
        persist();
        if (saveProvider != null) {
            saveProvider.saveChanges();
        }
    }

    private static boolean isRegisteredKeyType(AEKeyType keyType) {
        return AEKeyTypes.getAll().contains(keyType) && keyType.getAmountPerByte() > 0;
    }

    private static IPartitionList createPartitionList(ItemStack stack) {
        if (!(stack.getItem() instanceof ICellWorkbenchItem workbench)) {
            return null;
        }
        var builder = IPartitionList.builder();
        builder.fuzzyMode(workbench.getFuzzyMode(stack));
        builder.addAll(workbench.getConfigInventory(stack).keySet());
        return builder.build();
    }

    private static boolean isInstalled(ItemStack stack, net.minecraft.world.level.ItemLike card) {
        if (!(stack.getItem() instanceof ICellWorkbenchItem workbench)) {
            return false;
        }
        return workbench.getUpgrades(stack).isInstalled(card);
    }

    private static long configTypeSlots(ItemStack stack) {
        if (!(stack.getItem() instanceof ICellWorkbenchItem workbench)) {
            return 63;
        }
        var config = workbench.getConfigInventory(stack);
        if (!config.keySet().isEmpty() && !workbench.getUpgrades(stack).isInstalled(AEItems.FUZZY_CARD)) {
            return config.keySet().size();
        }
        return 63;
    }

    private static long capAtLong(long left, long right) {
        if (left <= 0 || right <= 0) {
            return Long.MAX_VALUE;
        }
        return left > Long.MAX_VALUE / right ? Long.MAX_VALUE : left * right;
    }

    private static long saturatingAdd(long left, long right) {
        if (right <= 0) {
            return left;
        }
        return left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right;
    }
}
