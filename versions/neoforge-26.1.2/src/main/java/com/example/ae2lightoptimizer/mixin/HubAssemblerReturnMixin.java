package com.example.ae2lightoptimizer.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
@Mixin(value=MolecularAssemblerBlockEntity.class,remap=false)
abstract class HubAssemblerReturnMixin {
 @Shadow @Final private appeng.util.inv.AppEngInternalInventory patternInv;
 @Inject(method="pushPattern",at=@At("RETURN"))
 private void ae2lpt$bind(IPatternDetails p,KeyCounter[] k,Direction s,CallbackInfoReturnable<Boolean> ci){
   if(!ci.getReturnValueZ()) return;
   var self=(MolecularAssemblerBlockEntity)(Object)this;
   var src=HubCrafting.sender();
   if(src==null)self.getPersistentData().remove(HubCrafting.RETURN_TO);
   else self.getPersistentData().putLong(HubCrafting.RETURN_TO,src.asLong());
   self.setChanged();
 }
 @Inject(method="pushTo",at=@At("HEAD"),cancellable=true)
 private void ae2lpt$return(ItemStack stack,Direction side,CallbackInfoReturnable<ItemStack> ci){
   var self=(MolecularAssemblerBlockEntity)(Object)this; var data=self.getPersistentData();
   if(patternInv.isEmpty() && data.contains(HubCrafting.RETURN_TO)) ci.setReturnValue(HubCrafting.returnTo(self,
       data.getLongOr(HubCrafting.RETURN_TO,0L),stack));
 }
}

