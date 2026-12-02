package com.example.ae2lightoptimizer.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.crafting.execution.CraftingCpuLogic;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
@Mixin(value=CraftingCpuLogic.class,remap=false)
abstract class HubProviderDispatchMixin {
 @WrapOperation(method="executeCrafting",at=@At(value="INVOKE",target="Lappeng/api/networking/crafting/ICraftingProvider;pushPattern(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;)Z"))
 private boolean ae2lpt$route(ICraftingProvider provider, IPatternDetails plan, KeyCounter[] inputs, Operation<Boolean> original) {
   var routed=HubCrafting.dispatch(provider,plan,inputs);
   return routed!=null ? routed : original.call(provider,plan,inputs);
 }
}
