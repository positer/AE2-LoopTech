package com.example.ae2lightoptimizer.block;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.inv.ListCraftingInventory;
import com.example.ae2lightoptimizer.crafting.BulkPlanner;
import com.example.ae2lightoptimizer.integration.CraftingRipperPatterns;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.level.Level;

/** Only patterns published by active rippers are eligible. Resolve and validate real AE2 keys lazily. */
final class BulkRipperPatterns {
    record Source(CraftingRipperBlockEntity host, IPatternDetails pattern) {
        boolean ready(BulkOrder.Context context) {
            return BulkOrder.online(host, context.grid()) && !host.getLogic().isBusy()
                    && host.getLogic().getAvailablePatterns().contains(pattern);
        }
    }

    private final Map<AEKey, List<Source>> sources = new LinkedHashMap<>();
    private final Map<Source, BulkPlanner.Recipe<AEKey>> recipes = new HashMap<>();
    private final ListCraftingInventory templates = new ListCraftingInventory(ignored -> {});
    private final Map<AEKey, BigInteger> stock;

    BulkRipperPatterns(List<CraftingRipperBlockEntity> rippers, Map<AEKey, BigInteger> stock) {
        this.stock = stock;
        for (var host : rippers) {
            for (var pattern : host.getLogic().getAvailablePatterns()) {
                if (pattern.getOutputs().size() != 1) continue;
                sources.computeIfAbsent(pattern.getPrimaryOutput().what(), ignored -> new ArrayList<>())
                        .add(new Source(host, pattern));
            }
        }
        // The AE2 helper only discovers identities here. Quantities stay in the exact private ledger.
        for (var key : stock.keySet()) templates.insert(key, 1, Actionable.MODULATE);
        for (var key : sources.keySet()) if (!stock.containsKey(key)) templates.insert(key, 1, Actionable.MODULATE);
    }

    BulkPlanner<AEKey, Source> planner() {
        return new BulkPlanner<>(stock, k -> sources.getOrDefault(k, List.of()),
                this::recipe, BulkRipperPatterns::validate);
    }

    private BulkPlanner.Recipe<AEKey> recipe(Source source) {
        if (recipes.containsKey(source)) return recipes.get(source);
        BulkPlanner.Recipe<AEKey> result;
        try {
            result = decode(source.pattern(), source.host().getLevel());
        } catch (RuntimeException invalidPattern) {
            result = null;
        }
        recipes.put(source, result);
        return result;
    }

    private BulkPlanner.Recipe<AEKey> decode(IPatternDetails pattern, Level level) {
        if (!CraftingRipperPatterns.supportsPattern(pattern, level)
                || CraftingRipperPatterns.requiresNativeExecution(pattern, level)) return null;
        var inputs = new ArrayList<BulkPlanner.Input<AEKey>>();
        for (var input : pattern.getInputs()) {
            var candidates = new LinkedHashMap<AEKey, Long>();
            for (var stack : input.getPossibleInputs()) candidates.putIfAbsent(stack.what(), stack.amount());
            for (var candidate : CraftingCpuHelper.getValidItemTemplates(templates, input, level)) {
                candidates.putIfAbsent(candidate.key(), candidate.amount());
            }
            var options = new ArrayList<BulkPlanner.Choice<AEKey>>();
            for (var entry : candidates.entrySet()) {
                var key = entry.getKey();
                if (!input.isValid(key, level)
                        || CraftingRipperPatterns.requiresNativeExecution(pattern, List.of(key), level)) continue;
                var remaining = input.getRemainingKey(key);
                // A changing tool cannot be multiplied as though it returned unchanged.
                if (key instanceof AEItemKey item && remaining instanceof AEItemKey after
                        && item.getItem() == after.getItem() && !key.equals(after)) continue;
                options.add(new BulkPlanner.Choice<>(key, entry.getValue(), remaining));
            }
            if (options.isEmpty()) return null;
            inputs.add(new BulkPlanner.Input<>(Math.toIntExact(input.getMultiplier()), options));
        }
        var result = pattern.getPrimaryOutput();
        return new BulkPlanner.Recipe<>(result.what(), result.amount(), inputs);
    }

    private static boolean validate(Source source, List<Map<AEKey, Long>> grid) {
        var counters = new KeyCounter[grid.size()];
        for (int i = 0; i < counters.length; i++) {
            var slot = new KeyCounter();
            grid.get(i).forEach(slot::add);
            counters[i] = slot;
        }
        return CraftingRipperPatterns.validateInputs(source.pattern(), counters, source.host().getLevel());
    }
}
