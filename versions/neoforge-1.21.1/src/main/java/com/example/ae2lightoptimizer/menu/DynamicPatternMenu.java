package com.example.ae2lightoptimizer.menu;

import appeng.api.inventories.InternalInventory;
import appeng.helpers.patternprovider.PatternProviderLogic;

/** Implemented by menus that rebind AE2's native pattern slots to a scrollable viewport. */
public interface DynamicPatternMenu {
    InternalInventory createPatternViewport(PatternProviderLogic logic);
}
