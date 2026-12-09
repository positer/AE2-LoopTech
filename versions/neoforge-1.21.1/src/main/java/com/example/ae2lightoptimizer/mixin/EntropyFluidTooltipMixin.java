package com.example.ae2lightoptimizer.mixin;

import appeng.api.stacks.AEFluidKey;
import com.example.ae2lightoptimizer.entropy.EntropyContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "appeng.init.client.InitStackRenderHandlers$FluidKeyRenderHandler", remap = false)
abstract class EntropyFluidTooltipMixin {
    @Inject(method = "getTooltip(Lappeng/api/stacks/AEFluidKey;)Ljava/util/List;", at = @At("RETURN"), cancellable = true)
    private void ae2lpt$addEntropyLore(AEFluidKey key, CallbackInfoReturnable<List<Component>> callback) {
        if (!EntropyContent.SOURCE.get().isSame(key.getFluid())) return;
        var tooltip = new ArrayList<>(callback.getReturnValue());
        tooltip.add(EntropyContent.lore());
        callback.setReturnValue(tooltip);
    }
}
