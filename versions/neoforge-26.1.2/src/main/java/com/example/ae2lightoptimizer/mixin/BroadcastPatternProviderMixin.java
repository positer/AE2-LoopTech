package com.example.ae2lightoptimizer.mixin;

import appeng.helpers.patternprovider.PatternProviderLogic;
import com.example.ae2lightoptimizer.crafting.BroadcastDispatchContext;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Allows a broadcaster to dispatch its own pattern through a bound PatternProviderLogic member. */
@Mixin(value = PatternProviderLogic.class, remap = false)
public abstract class BroadcastPatternProviderMixin {
    @Redirect(
            method = "pushPattern",
            at = @At(value = "INVOKE", target = "Ljava/util/List;contains(Ljava/lang/Object;)Z"),
            require = 1)
    private boolean ae2lpt$allowBroadcastPattern(List<?> list, Object element) {
        return BroadcastDispatchContext.allows(this, element) || list.contains(element);
    }
}
