package com.example.ae2lightoptimizer.factory;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import net.minecraft.world.level.Level;
import java.util.List;

public record FactoryPatternDetails(AEItemKey definition, FactoryPatternData data,
        IPatternDetails delegate) implements IPatternDetails {
    public static FactoryPatternDetails decode(AEItemKey key, Level level) {
        var data = key.get(FactoryPatternData.TYPE.get());
        if (data == null || !data.hasRecipe() || data.factoryId().isBlank()) return null;
        // Only native AE2 encoded recipes can be wrapped; nested factories are invalid.
        if (!data.recipe().getItem().getClass().getName().startsWith("appeng.")) return null;
        var delegate = PatternDetailsHelper.decodePattern(data.recipe(), level);
        if (delegate == null) return null;
        FactoryCompiler.compile(data.code(), true, delegate.getInputs().length,delegate.getOutputs().size());
        return new FactoryPatternDetails(key, data, delegate);
    }
    /** Check exactly one operation without consuming the CPU's counters or changing their keys. */
    boolean acceptsInputs(KeyCounter[] supplied, Level level) {
        var ingredients = delegate.getInputs();
        if (supplied == null || supplied.length != ingredients.length) return false;
        for (int i = 0; i < ingredients.length; i++) {
            var input = ingredients[i];
            var templates = input.getPossibleInputs();
            long needed = input.getMultiplier();
            if (supplied[i] == null || templates.length == 0 || needed <= 0) return false;
            for (var entry : supplied[i]) {
                long amount = entry.getLongValue();
                if (amount == 0) continue;
                var key = entry.getKey();
                if (amount < 0 || !input.isValid(key, level)) return false;
                // Native processing uses one unit per multiplier. Crafting substitutions
                // may instead consume e.g. 1000 mB for one bucket.
                long unit = -1;
                for (var template : templates) {
                    if (key.equals(template.what())) {
                        unit = template.amount();
                        break;
                    }
                    if (unit < 0 && key.getPrimaryKey().equals(template.what().getPrimaryKey())) {
                        unit = template.amount();
                    }
                }
                if (unit < 0) {
                    unit = templates[0].amount();
                    for (var template : templates) if (template.amount() != unit) return false;
                }
                if (unit <= 0 || amount % unit != 0 || amount / unit > needed) return false;
                needed -= amount / unit;
            }
            if (needed != 0) return false;
        }
        return true;
    }
    @Override public AEItemKey getDefinition() { return definition; }
    @Override public IInput[] getInputs() { return delegate.getInputs(); }
    @Override public List<GenericStack> getOutputs() { return delegate.getOutputs(); }
}
