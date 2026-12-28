package com.example.ae2lightoptimizer.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import appeng.api.networking.crafting.ICraftingProvider;
// Lightning time-wheel has separate deferred and ordinary paths: only ordinary physical providers use this hook.
import com.llamalad7.mixinextras.injector.wrapoperation.*;
@Pseudo
@Mixin(targets="com.moakiee.ae2lt.crafting.timewheel.Ae2LtTimeWheelCraftingCpuLogic",remap=false)
abstract class HubTimeWheelProviderDispatchMixin {
 @WrapOperation(method="tryPushPattern",at=@At(value="INVOKE",target="Lappeng/api/networking/crafting/ICraftingProvider;pushPattern(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;)Z"),require=0)
 private boolean ae2lpt$route(ICraftingProvider provider, IPatternDetails plan, KeyCounter[] inputs, Operation<Boolean> original) {
   var routed=HubCrafting.dispatch(provider,plan,inputs);
   return routed!=null ? routed : original.call(provider,plan,inputs);
 }
}
