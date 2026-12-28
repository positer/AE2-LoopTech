package com.example.ae2lightoptimizer.world;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.util.inv.AppEngInternalInventory;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class RecurrenceEntropyRecrystallization {
    static final int INPUT_SLOT = 0;
    static final int FIRST_OUTPUT = 1;

    public enum Recipe {
        ANCIENT_DEBRIS(List.of(Items.NETHERITE_SCRAP), 10, 1, false, Items.ANCIENT_DEBRIS),
        ORES(List.of(Items.COBBLESTONE, Items.STONE), 1, 1, true, Items.DIAMOND_ORE, Items.EMERALD_ORE, Items.IRON_ORE,
                Items.COPPER_ORE, Items.REDSTONE_ORE, Items.LAPIS_ORE),
        DEEPSLATE_ORES(List.of(Items.COBBLED_DEEPSLATE, Items.DEEPSLATE), 1, 1, true, Items.DEEPSLATE_DIAMOND_ORE, Items.DEEPSLATE_EMERALD_ORE,
                Items.DEEPSLATE_IRON_ORE, Items.DEEPSLATE_COPPER_ORE, Items.DEEPSLATE_REDSTONE_ORE,
                Items.DEEPSLATE_LAPIS_ORE);

        private static final List<Recipe> ALL = List.of(values());
        private final List<Item> inputs;
        private final int entropyPerUnit;
        private final int yield;
        private final boolean consumesItem;
        private final List<ItemStack> products;

        Recipe(List<Item> inputs, int entropyPerUnit, int yield, boolean consumesItem, Item... products) {
            this.inputs = inputs;
            this.entropyPerUnit = entropyPerUnit;
            this.yield = yield;
            this.consumesItem = consumesItem;
            this.products = java.util.Arrays.stream(products).map(ItemStack::new).toList();
        }

        static Recipe forInput(ItemStack stack) {
            for (var recipe : ALL) {
                if (recipe.isEnabled() && recipe.inputs.contains(stack.getItem())) return recipe;
            }
            return null;
        }

        public boolean isEnabled() {
            var cfg = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.recrystallizer();
            if (!cfg.enabled()) return false;
            return this == ANCIENT_DEBRIS ? cfg.ancientDebrisEnabled() : cfg.oreRecrystallizationEnabled();
        }

        public List<Item> inputs() { return inputs; }
        public int entropyPerUnit() {
            var cfg = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.recrystallizer();
            return this == ANCIENT_DEBRIS ? cfg.ancientDebrisEntropyMb() : cfg.oreEntropyMb();
        }
        public int yield() {
            var cfg = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.recrystallizer();
            return this == ANCIENT_DEBRIS ? cfg.ancientDebrisYield() : yield;
        }
        public boolean consumesItem() {
            var cfg = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.recrystallizer();
            return this == ANCIENT_DEBRIS ? cfg.ancientDebrisConsumesInput() : consumesItem;
        }

        public List<ItemStack> displayProducts() {
            int y = this.yield();
            return products.stream().map(product -> product.copyWithCount(y)).toList();
        }

        int capacity(AppEngInternalInventory inventory) {
            int space = 0;
            for (int slot = FIRST_OUTPUT; slot < inventory.size(); slot++) {
                var held = inventory.getStackInSlot(slot);
                if (held.isEmpty()) {
                    // Every product is a normal 64-stack block.
                    space += inventory.getSlotLimit(slot);
                } else if (products.stream().anyMatch(product -> ItemStack.isSameItemSameComponents(product, held))) {
                    space += Math.max(0, held.getMaxStackSize() - held.getCount());
                }
            }
            return space / this.yield();
        }

        void rollBatch(List<GenericStack> output, int units, RandomSource random) {
            int y = this.yield();
            int[] amounts = new int[products.size()];
            if (products.size() == 1) {
                amounts[0] = units * y;
            } else {
                for (int i = 0; i < units; i++) amounts[random.nextInt(products.size())] += y;
            }
            for (int i = 0; i < amounts.length; i++) {
                if (amounts[i] > 0) output.add(new GenericStack(AEItemKey.of(products.get(i)), amounts[i]));
            }
        }

        void produce(AppEngInternalInventory inventory, int units, RandomSource random) {
            int y = this.yield();
            if (products.size() == 1) {
                var product = products.getFirst();
                int remaining = units * y;
                while (remaining > 0) {
                    int slot = availableSlot(inventory, product);
                    int stored = inventory.getStackInSlot(slot).getCount();
                    int amount = Math.min(remaining, product.getMaxStackSize() - stored);
                    inventory.setItemDirect(slot, product.copyWithCount(stored + amount));
                    remaining -= amount;
                }
                return;
            }

            // Existing stacks are filled before opening an empty slot. Ores with no space
            // are excluded from the roll, so a partially blocked tray still takes a full batch.
            var slots = new int[products.size()];
            var choices = new int[products.size()];
            for (int unit = 0; unit < units; unit++) {
                int size = 0;
                for (int i = 0; i < products.size(); i++) {
                    slots[i] = availableSlot(inventory, products.get(i));
                    if (slots[i] >= 0) choices[size++] = i;
                }
                int chosen = choices[random.nextInt(size)];
                int slot = slots[chosen];
                inventory.setItemDirect(slot, products.get(chosen).copyWithCount(inventory.getStackInSlot(slot).getCount() + 1));
            }
        }

        private static int availableSlot(AppEngInternalInventory inventory, ItemStack product) {
            int empty = -1;
            for (int slot = FIRST_OUTPUT; slot < inventory.size(); slot++) {
                var held = inventory.getStackInSlot(slot);
                if (held.isEmpty()) {
                    if (empty < 0) empty = slot;
                } else if (ItemStack.isSameItemSameComponents(held, product) && held.getCount() < held.getMaxStackSize()) {
                    return slot;
                }
            }
            return empty;
        }
    }

    private RecurrenceEntropyRecrystallization() {}
}
