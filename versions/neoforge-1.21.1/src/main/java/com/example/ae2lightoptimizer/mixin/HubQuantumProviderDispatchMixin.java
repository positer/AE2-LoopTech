package com.example.ae2lightoptimizer.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import appeng.api.networking.crafting.ICraftingProvider;
// AdvancedAE has its own CPU executor; native AE2 dispatch mixins do not run here.
import com.llamalad7.mixinextras.injector.wrapoperation.*;
@Pseudo
@Mixin(targets="net.pedroksl.advanced_ae.common.logic.AdvCraftingCPULogic",remap=false)
abstract class HubQuantumProviderDispatchMixin {
 @WrapOperation(method="executeCrafting",at=@At(value="INVOKE",target="Lappeng/api/networking/crafting/ICraftingProvider;pushPattern(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;)Z"),require=0)
 private boolean ae2lpt$route(ICraftingProvider provider, IPatternDetails plan, KeyCounter[] inputs, Operation<Boolean> original) {
   var routed=HubCrafting.dispatch(provider,plan,inputs);
   return routed!=null ? routed : original.call(provider,plan,inputs);
 }
}
