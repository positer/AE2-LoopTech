package com.example.ae2lightoptimizer.mixin;

import appeng.client.gui.widgets.ConfirmableTextField;
import appeng.client.gui.widgets.NumberEntryWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import java.math.BigDecimal;
import java.util.Optional;

@Mixin(value = NumberEntryWidget.class, remap = false)
public interface BulkNumberAccessor {
    @Invoker("getValueInternal") Optional<BigDecimal> ae2lpt$decimal();
    @Accessor("textField") ConfirmableTextField ae2lpt$field();
}
