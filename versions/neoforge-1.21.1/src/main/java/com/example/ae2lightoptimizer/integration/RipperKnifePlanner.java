package com.example.ae2lightoptimizer.integration;

import appeng.api.config.Actionable;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.crafting.CraftingCalculation;
import appeng.crafting.execution.CraftingCpuHelper;
import appeng.crafting.inv.ChildCraftingSimulationState;
import appeng.crafting.inv.CraftingSimulationState;
import appeng.crafting.inv.NetworkCraftingSimulationState;
import appeng.crafting.pattern.AECraftingPattern;
import com.example.ae2lightoptimizer.integration.Ae2GlobalCraftingOptimizer.OptimizationAttempt;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.ObjLongConsumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

/**
 * Bound the stock for an isolated AE2 quartz cutting order without rolling Unbreaking
 * in the simulation. The native input predicate owns all substitution decisions.
 * Unused knives remain in the CPU and are returned by normal settlement.
 */
final class RipperKnifePlanner {
    private RipperKnifePlanner() {}

    static OptimizationAttempt plan(IGrid grid, NetworkCraftingSimulationState stock, CraftingCalculation calculation,
            AEKey target, long requested, boolean simulate, ObjLongConsumer<AEKey> missing, Consumer<Boolean> simulation) {
        if (!CraftingRipperExecutor.hasActiveRipper(grid)) return OptimizationAttempt.notHandled();
        var patterns = grid.getCraftingService().getCraftingFor(target);
        if (patterns.size() != 1 || !(patterns.iterator().next() instanceof AECraftingPattern pattern)
                || pattern.getInputs().length != 2 || !target.equals(pattern.getPrimaryOutput().what())) {
            return OptimizationAttempt.notHandled();
        }
        var encoded = pattern.getDefinition().get(appeng.api.ids.AEComponents.ENCODED_CRAFTING_PATTERN);
        if (encoded == null || encoded.inputs().stream().noneMatch(item -> item.is(appeng.datagen.providers.tags.ConventionTags.QUARTZ_KNIFE))) {
            return OptimizationAttempt.notHandled();
        }
        var level = grid.getPivot().getLevel();
        var recipe = level.getRecipeManager().byKey(encoded.recipeId()).orElse(null);
        if (recipe == null || !(recipe.value() instanceof appeng.recipes.quartzcutting.QuartzCuttingRecipe)
                || !CraftingRipperExecutor.ownsAny(grid, Map.of(pattern, 1L))) return OptimizationAttempt.notHandled();
        IPatternDetails.IInput knife = null, material = null;
        for (var input : pattern.getInputs()) {
            var choices = input.getPossibleInputs();
            if (input.getMultiplier() != 1 || choices.length == 0
                    || !(choices[0].what() instanceof AEItemKey first)) return OptimizationAttempt.notHandled();
            for (var choice : choices) if (choice.amount() != 1) return OptimizationAttempt.notHandled();
            if (first.toStack().is(appeng.datagen.providers.tags.ConventionTags.QUARTZ_KNIFE)) knife = input;
            else material = input;
        }
        if (knife == null || material == null) return OptimizationAttempt.notHandled();

        var tools = candidates(stock, knife, level);
        if (!CraftingRipperPatterns.requiresNativeExecution(pattern, tools, level)) return OptimizationAttempt.notHandled();
        long count = 1 + (requested - 1) / pattern.getPrimaryOutput().amount();
        var inventory = new ChildCraftingSimulationState(stock);
        inventory.ignore(target);
        inventory.addStackBytes(target, 1, requested);
        long raw = count;
        for (var key : candidates(stock, material, level)) {
            if (raw == 0) break;
            if (key.toStack().is(appeng.datagen.providers.tags.ConventionTags.QUARTZ_KNIFE)) return OptimizationAttempt.notHandled();
            long taken = inventory.extract(key, raw, Actionable.MODULATE);
            if (taken > 0) inventory.addStackBytes(key, taken, 1);
            raw -= taken;
        }
        // A missing non-tool ingredient might itself need crafting. Leave the chain to AE2.
        if (raw != 0) return OptimizationAttempt.notHandled();
        long cuts = count;
        for (var key : tools) {
            if (cuts == 0) break;
            if (!key.toStack().is(appeng.datagen.providers.tags.ConventionTags.QUARTZ_KNIFE)) return OptimizationAttempt.notHandled();
            long capacity = safeCuts(key, knife, pattern.canSubstitute(), level);
            long needed = 1 + (cuts - 1) / capacity;
            long taken = inventory.extract(key, needed, Actionable.MODULATE);
            if (taken > 0) inventory.addStackBytes(key, taken, 1);
            cuts = taken == needed ? 0 : cuts - taken * capacity;
        }
        if (cuts > 0) {
            var key = (AEItemKey) knife.getPossibleInputs()[0].what();
            if (grid.getCraftingService().isCraftable(key) || grid.getCraftingService().canEmitFor(key)) {
                return OptimizationAttempt.notHandled();
            }
            if (!simulate) return OptimizationAttempt.handled(null);
            missing.accept(key, 1 + (cuts - 1) / safeCuts(key, knife, pattern.canSubstitute(), level));
        }
        simulation.accept(simulate);
        inventory.addCrafting(pattern, count);
        inventory.addBytes(count);
        return OptimizationAttempt.handled(CraftingSimulationState.buildCraftingPlan(inventory, calculation, requested));
    }

    private static LinkedHashSet<AEItemKey> candidates(NetworkCraftingSimulationState stock,
            IPatternDetails.IInput input, Level level) {
        var keys = new LinkedHashSet<AEItemKey>();
        for (var candidate : CraftingCpuHelper.getValidItemTemplates(stock, input, level)) {
            if (candidate.key() instanceof AEItemKey item && candidate.amount() == 1
                    && stock.extract(item, 1, Actionable.SIMULATE) == 1) keys.add(item);
        }
        return keys;
    }

    private static long safeCuts(AEItemKey key, IPatternDetails.IInput input, boolean substitute, Level level) {
        var tool = key.toStack();
        if (!tool.isDamageableItem()) return tool.has(DataComponents.UNBREAKABLE) ? Long.MAX_VALUE : 1;
        if (!substitute) return 1;
        for (var enchantment : tool.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet()) {
            if (!enchantment.getKey().is(Enchantments.UNBREAKING)) return 1;
        }
        int uses = tool.getMaxDamage() - tool.getDamageValue();
        if (uses < 2) return 1;
        tool.setDamageValue(tool.getMaxDamage() - 1);
        return input.isValid(AEItemKey.of(tool), level) ? uses : 1;
    }
}
