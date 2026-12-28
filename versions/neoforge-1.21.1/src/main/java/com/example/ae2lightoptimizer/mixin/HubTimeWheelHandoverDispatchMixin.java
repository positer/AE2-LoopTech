package com.example.ae2lightoptimizer.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

// AE2LT 2.2+ routes ordinary physical providers through ProviderHandover.push -> NeoEcoIntegration.push.
@Pseudo
@Mixin(targets = "com.moakiee.ae2lt.crafting.timewheel.ProviderHandover", remap = false)
abstract class HubTimeWheelHandoverDispatchMixin {
    @WrapOperation(
            method = "push",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/moakiee/ae2lt/integration/neoeco/NeoEcoIntegration;push(Lappeng/api/networking/crafting/ICraftingProvider;Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;Ljava/util/UUID;)Z"
            ),
            require = 0
    )
    private static boolean ae2lpt$route(
            ICraftingProvider provider,
            IPatternDetails plan,
            KeyCounter[] inputs,
            UUID jobId,
            Operation<Boolean> original
    ) {
        var routed = HubCrafting.dispatch(provider, plan, inputs);
        return routed != null ? routed : original.call(provider, plan, inputs, jobId);
    }
}
