package com.example.ae2lightoptimizer.mixin.ae2mm;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import com.example.ae2lightoptimizer.block.Ae2mmBroadcastBridge;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.occultism.MysticProcessor", remap = false)
abstract class Ae2mmBroadcastMysticMixin {
    @Unique
    private static final ThreadLocal<Object> AE2LPT_MYSTIC_PROCESSOR = new ThreadLocal<>();

    @Inject(
            method = "pushPattern",
            at = @At(value = "INVOKE", target = "Lappeng/api/crafting/IPatternDetails;getDefinition()Lappeng/api/stacks/AEItemKey;"),
            require = 0)
    private void ae2lpt$captureProcessor(
            IPatternDetails pattern, KeyCounter[] inputHolder, CallbackInfoReturnable<Boolean> cir) {
        AE2LPT_MYSTIC_PROCESSOR.set(this);
    }

    @Redirect(
            method = "pushPattern",
            at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"),
            require = 0)
    private Object ae2lpt$borrowMysticSelection(Map<?, ?> published, Object key) {
        Object processor = AE2LPT_MYSTIC_PROCESSOR.get();
        AE2LPT_MYSTIC_PROCESSOR.remove();
        Object found = published.get(key);
        return found != null ? found : Ae2mmBroadcastBridge.borrowedMysticSelectionForProcessor(processor, key);
    }
}
