package com.example.ae2lightoptimizer.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import appeng.api.crafting.IPatternDetails;
import com.example.ae2lightoptimizer.block.CraftingRipperBlockEntity;
@Mixin(value=CraftingRipperBlockEntity.class,remap=false)
abstract class HubRipperMembershipMixin {
 @Inject(method="ownsPattern",at=@At("RETURN"),cancellable=true)
 private void ae2lpt$share(IPatternDetails p,CallbackInfoReturnable<Boolean> c) {
    var self=(CraftingRipperBlockEntity)(Object)this;
    if(!c.getReturnValueZ() && HubCrafting.sharedRipperPattern(self,p)) c.setReturnValue(true);
    else if(c.getReturnValueZ() && !HubCrafting.crafting(p) && HubCrafting.structure(self)!=null) c.setReturnValue(false);
 }
}
