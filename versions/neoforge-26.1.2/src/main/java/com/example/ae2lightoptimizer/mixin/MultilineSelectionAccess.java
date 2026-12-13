package com.example.ae2lightoptimizer.mixin;

import net.minecraft.client.gui.components.MultilineTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MultilineTextField.class)
public interface MultilineSelectionAccess {
    @Accessor("selectCursor")
    int ae2lf$selectionAnchor();
}
