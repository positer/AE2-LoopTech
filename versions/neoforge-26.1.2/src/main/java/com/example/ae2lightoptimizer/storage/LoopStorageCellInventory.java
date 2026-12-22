package com.example.ae2lightoptimizer.storage;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import it.unimi.dsi.fastutil.objects.Object2LongMaps;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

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
    private final Object2LongOpenHashMap<AEKey> storedAmounts = new Object2LongOpenHashMap<>();
    private final IPartitionList partitionList;
    private final IncludeExclude partitionMode;
    private final boolean voidUpgrade;
    private final long equalDistributionSlots;
    private final boolean portable;
    private final boolean exact;
    private boolean dirty;
    private List<GenericStack> loadedContents;
    private AEKey lastAllowedNestedKey;

    LoopStorageCellInventory(ItemStack cellStack, @Nullable ISaveProvider saveProvider) {
        this.cellStack = Objects.requireNonNull(cellStack, "cellStack");
        this.saveProvider = saveProvider;
        if (!(cellStack.getItem() instanceof LoopStorageTierProvider cellItem)) {
            throw new IllegalArgumentException("Not a loop storage cell");
        }
        this.tier = cellItem.tier();
        this.portable = cellStack.getItem() instanceof PortableLoopStorageCellItem;
        this.exact = tier.infinite() && cellStack.getItem() instanceof LoopStorageCellItem;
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
        return BigInteger.valueOf(storedAmounts.getOrDefault(key, 0L)).add(excess.getOrDefault(key, BigInteger.ZERO));
    }

    private void setExact(AEKey key, BigInteger value) {
        if (value.signum() == 0) storedAmounts.removeLong(key);
        else storedAmounts.put(key, value.min(CellExcess.WINDOW).longValueExact());
        if (value.compareTo(CellExcess.WINDOW) > 0) excess.put(key, value.subtract(CellExcess.WINDOW));
        else excess.remove(key);
    }

    boolean supportsExact() {
        return exact;
    }

    private long grow(AEKey key, long amount, Actionable mode) {
        if (excess.isEmpty() || !excess.containsKey(key)) {
            long currentLong = storedAmounts.getLong(key);
            if (amount <= Long.MAX_VALUE - currentLong) {
                if (mode == Actionable.MODULATE) {
                    storedAmounts.put(key, currentLong + amount);
                    changed();
                }
                return amount;
            }
            if (!exact) {
                long accepted = Long.MAX_VALUE - currentLong;
                if (accepted > 0 && mode == Actionable.MODULATE) {
                    storedAmounts.put(key, Long.MAX_VALUE);
                    changed();
                }
                return voidUpgrade ? amount : accepted;
            }
        }
        var current = exactAmount(key);
        long accepted = (exact ? CellExcess.LIMIT : CellExcess.WINDOW).subtract(current).max(BigInteger.ZERO)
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
        for (var key : List.copyOf(storedAmounts.keySet())) visitor.accept(key, exactAmount(key));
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
        lastAllowedNestedKey = null;
        dirty = false;
        excess.clear();
        if (tier.infinite()) {
            for (var entry : cellStack.getOrDefault(CellExcess.TYPE.get(), List.<CellExcess>of())) {
                excess.put(entry.identity().what(), new BigInteger(entry.digits()));
            }
        }
        loadedContents = cellStack.getOrDefault(AEComponents.STORAGE_CELL_INV, List.of());
        storedAmounts.clear();
        for (var stored : loadedContents) {

            if (stored != null && stored.amount() > 0 && isRegisteredKeyType(stored.what().getType())) {
                storedAmounts.mergeLong(stored.what(), stored.amount(), LoopStorageCellInventory::saturatingAdd);
            }
        }
    }

    private void refreshPortableContents() {
        // Portable menu hosts cache this inventory by ItemStack identity. The FE
        // capability and loop card replace its immutable component independently.
        if (portable
                && loadedContents != cellStack.getOrDefault(AEComponents.STORAGE_CELL_INV, List.of())) {
            load();
        }
    }

    public LoopStorageTier tier() {
        return tier;
    }

    public long storedTypeCount() {
        refreshPortableContents();
        return storedAmounts.size();
    }

    public long usedBytes() {
        refreshPortableContents();
        return usage().map(LoopStorageUsage::usedBytes).orElse(tier.capacityBytes());
    }

    @Override
    public CellState getStatus() {
        refreshPortableContents();
        if (storedAmounts.isEmpty()) {
            return CellState.EMPTY;
        }
        if (tier.infinite()) {
            return CellState.NOT_EMPTY;
        }
        var current = usage();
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
        return storedAmounts.isEmpty();
    }

    @Override
    public void persist() {
        if (!dirty) {
            return;
        }
        if (storedAmounts.isEmpty()) {
            cellStack.remove(AEComponents.STORAGE_CELL_INV);
        } else {
            var stored = new ArrayList<GenericStack>(storedAmounts.size());
            for (var entry : Object2LongMaps.fastIterable(storedAmounts)) {
                if (entry.getLongValue() > 0) {
                    stored.add(new GenericStack(entry.getKey(), entry.getLongValue()));
                }
            }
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
        if (what instanceof AEItemKey && !storedAmounts.containsKey(what) && !what.equals(lastAllowedNestedKey)) {
            if (!canStoreNestedCell(what)) {
                return 0;
            }
            lastAllowedNestedKey = what;
        }
        if (partitionList != null && !partitionList.matchesFilter(what, partitionMode)) {
            return 0;
        }

        if (tier.infinite()) return grow(what, amount, mode);
        long current = storedAmounts.getLong(what);
        if (equalDistributionSlots > 0 && !tier.infinite()) {
            long perTypeBytes = Math.max(1, tier.capacityBytes() / equalDistributionSlots);
            long perTypeCap = capAtLong(perTypeBytes, what.getType().getAmountPerByte());
            amount = Math.min(amount, Math.max(0, perTypeCap - current));
            if (amount <= 0) {
                return 0;
            }
        }
        long low = 0;
        long high = Math.min(amount, Long.MAX_VALUE - current);
        while (low < high) {
            long candidate = high - (high - low) / 2;
            if (fitsAfterInsert(what, current, candidate)) {
                low = candidate;
            } else {
                high = candidate - 1;
            }
        }
        if (low > 0 && mode == Actionable.MODULATE) {
            storedAmounts.put(what, current + low);
            changed();
        }
        return voidUpgrade ? amount : low;
    }

    @Override
    public boolean isPreferredStorageFor(AEKey what, IActionSource source) {
        // Full cells decline preference, allowing the same key type to flow into the
        // next Loop Storage Cell even for integrations that only visit preferred mounts.
        return insert(what, 1, Actionable.SIMULATE, source) == 1;
    }

    private boolean canStoreNestedCell(AEKey what) {
        if (!(what instanceof AEItemKey itemKey)) {
            return true;
        }
        var nested = StorageCells.getCellInventory(itemKey.toStack(), null);
        return nested == null || nested.canFitInsideCell();
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        refreshPortableContents();
        MEStorage.checkPreconditions(what, amount, mode, source);
        long current = storedAmounts.getLong(what);
        long extracted = Math.min(current, amount);
        if (extracted > 0 && mode == Actionable.MODULATE) {
            if (!excess.isEmpty() && excess.containsKey(what)) {
                setExact(what, exactAmount(what).subtract(BigInteger.valueOf(extracted)));
                changed();
                return extracted;
            }
            long remaining = current - extracted;
            if (remaining == 0) {
                storedAmounts.removeLong(what);
            } else {
                storedAmounts.put(what, remaining);
            }
            changed();
        }
        return extracted;
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        refreshPortableContents();
        for (var entry : Object2LongMaps.fastIterable(storedAmounts)) {
            out.add(entry.getKey(), Math.min(entry.getLongValue(), Long.MAX_VALUE - Math.max(0, out.get(entry.getKey()))));
        }
    }

    @Override
    public Component getDescription() {
        return cellStack.getHoverName();
    }

    private boolean fitsAfterInsert(AEKey what, long currentAmount, long addition) {
        try {
            long updatedAmount = Math.addExact(currentAmount, addition);
            if (currentAmount == 0) {
                storedAmounts.put(what, updatedAmount);
            } else {
                storedAmounts.replace(what, updatedAmount);
            }
            return usage()
                    .map(candidateUsage -> LoopStorageAccounting.fits(
                            tier, candidateUsage.typeCount(), candidateUsage.usedBytes()))
                    .orElse(false);
        } catch (ArithmeticException overflow) {
            return false;
        } finally {
            if (currentAmount == 0) {
                storedAmounts.removeLong(what);
            } else {
                storedAmounts.put(what, currentAmount);
            }
        }
    }

    private Optional<LoopStorageUsage> usage() {
        var entries = new ArrayList<LoopStorageKeyUsage<AEKey, AEKeyType>>(storedAmounts.size());
        for (var entry : Object2LongMaps.fastIterable(storedAmounts)) {
            AEKey what = entry.getKey();
            entries.add(new LoopStorageKeyUsage<>(
                    what, what.getType(), entry.getLongValue(), what.getType().getAmountPerByte()));
        }
        return LoopStorageAccounting.summarize(tier, entries);
    }

    private void changed() {
        dirty = true;
        if (saveProvider != null && !portable) {
            saveProvider.saveChanges();
        } else {
            persist();
            if (saveProvider != null) {
                saveProvider.saveChanges();
            }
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
