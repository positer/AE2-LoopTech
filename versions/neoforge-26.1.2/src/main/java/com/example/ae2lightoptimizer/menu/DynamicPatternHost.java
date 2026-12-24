package com.example.ae2lightoptimizer.menu;

import appeng.api.inventories.InternalInventory;
import net.minecraft.world.item.ItemStack;

/** Marker for pattern containers backed by a dynamically growing {@link RipperPatternInventory}. */
public interface DynamicPatternHost {
    InternalInventory getDynamicPatternInv();

    boolean acceptsDynamicPattern(ItemStack stack);

    boolean isDynamicClientSide();
}
