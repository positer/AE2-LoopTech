package com.example.ae2lightoptimizer.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import java.util.List;
@Mixin(targets="appeng.me.service.helpers.NetworkCraftingProviders$ProviderState",remap=false)
abstract class HubProviderCatalogMixin {
 @WrapOperation(method="<init>",at=@At(value="INVOKE",target="Lappeng/api/networking/crafting/ICraftingProvider;getAvailablePatterns()Ljava/util/List;"))
 private List<IPatternDetails> ae2lpt$filter(ICraftingProvider p,Operation<List<IPatternDetails>> original) {
   return HubCrafting.catalog(p,original.call(p));
 }
}
