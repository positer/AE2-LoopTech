package com.example.ae2lightoptimizer.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.util.inv.AppEngInternalInventory;
import net.minecraft.world.item.ItemStack;
@Mixin(value=AppEngInternalInventory.class,remap=false)
abstract class HubPatternSlotFilterMixin {
 @Inject(method="isItemValid",at=@At("HEAD"),cancellable=true)
 private void ae2lpt$rejectProcessing(int i,ItemStack s,CallbackInfoReturnable<Boolean> c) {
    var inv=(AppEngInternalInventory)(Object)this;
    if(inv.getHost() instanceof PatternProviderLogic logic && logic.getPatternInv()==inv){
       var be=HubCrafting.owner(logic);
       if(HubCrafting.isHubManagedProvider(be) && HubCrafting.structure(be)!=null && !HubCrafting.crafting(PatternDetailsHelper.decodePattern(s,be.getLevel()))) c.setReturnValue(false);
    }
 }
}
