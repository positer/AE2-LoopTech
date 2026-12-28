package com.example.ae2lightoptimizer.storage;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import com.example.ae2lightoptimizer.crafting.BulkPlanner;
import com.example.ae2lightoptimizer.entropy.EntropyContent;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * One server-thread snapshot. All exact balances are checked and staged before the first write.
 * Never split the order into Long.MAX_VALUE-sized network calls or feed a void card.
 */
public final class BulkStorage {
    private static final BigInteger ZERO = BigInteger.ZERO;
    private final Map<LoopStorageCellInventory, Map<AEKey, BigInteger>> before = new LinkedHashMap<>();
    private final Map<AEKey, BigInteger> stock = new LinkedHashMap<>();
    private boolean consumed;

    public BulkStorage(List<LoopStorageCellInventory> cells) {
        for (var cell : cells) {
            if (!cell.supportsBulk() || before.containsKey(cell)) continue;
            var amounts = new LinkedHashMap<AEKey, BigInteger>();
            cell.visitExact((key, count) -> {
                amounts.put(key, count);
                stock.merge(key, count, BigInteger::add);
            });
            before.put(cell, amounts);
        }
    }

    public Map<AEKey, BigInteger> stock() { return java.util.Collections.unmodifiableMap(stock); }

    public boolean commit(BulkPlanner.Plan<AEKey, ?> plan) {
        if (consumed || plan == null || plan.operations().signum() <= 0) return false;
        consumed = true;
        var credits = new LinkedHashMap<>(plan.credits());
        int perOp = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.ripper().entropyPerOperationMb();
        if (perOp > 0) {
            credits.merge(EntropyContent.key(), plan.operations().multiply(BigInteger.valueOf(perOp)), BigInteger::add);
        }
        var keys = new LinkedHashSet<>(plan.debits().keySet());
        keys.addAll(credits.keySet());
        var writes = new LinkedHashMap<LoopStorageCellInventory, Map<AEKey, BigInteger>>();
        for (var key : keys) {
            var debit = plan.debits().getOrDefault(key, ZERO);
            var credit = credits.getOrDefault(key, ZERO);
            if (debit.signum() < 0 || credit.signum() < 0 || debit.compareTo(stock.getOrDefault(key, ZERO)) > 0) return false;
            // A returned catalyst need not move, but its complete reservation must still be present.
            var remaining = credit.subtract(debit);
            for (var entry : before.entrySet()) {
                var cell = entry.getKey();
                var old = entry.getValue().getOrDefault(key, ZERO);
                if (!cell.supportsBulk() || !cell.exactAmount(key).equals(old)) return false;
                if (remaining.signum() == 0) continue;
                BigInteger change;
                if (remaining.signum() < 0) {
                    change = remaining.max(old.negate());
                } else {
                    if (cell.insert(key, 1, Actionable.SIMULATE, IActionSource.empty()) != 1) continue;
                    change = remaining.min(CellExcess.LIMIT.subtract(old));
                }
                if (change.signum() == 0) continue;
                writes.computeIfAbsent(cell, ignored -> new LinkedHashMap<>()).put(key, old.add(change));
                remaining = remaining.subtract(change);
            }
            if (remaining.signum() != 0) return false;
        }
        // Complete every balance before notifying any drive or storage watcher.
        writes.forEach((cell, updates) -> updates.forEach(cell::setExact));
        writes.keySet().forEach(LoopStorageCellInventory::saveChanges);
        return true;
    }
}
