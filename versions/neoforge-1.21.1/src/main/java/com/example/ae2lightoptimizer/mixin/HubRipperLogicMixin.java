package com.example.ae2lightoptimizer.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import appeng.api.crafting.PatternDetailsHelper;
import com.example.ae2lightoptimizer.block.*;
import net.minecraft.world.item.ItemStack;
@Mixin(value=CraftingRipperLogic.class,remap=false)
abstract class HubRipperLogicMixin {
 @Shadow @Final private CraftingRipperBlockEntity host;
 @Inject(method="onRipperCrafted",at=@At("TAIL"))
 private void ae2lpt$notifyBorrowedProvider(appeng.api.crafting.IPatternDetails pattern,long operations,CallbackInfo ci){
    HubCrafting.borrowedRipperCommit(host,pattern);
 }
 @Inject(method="acceptsPattern",at=@At("HEAD"),cancellable=true)
 private void ae2lpt$onlyCrafting(ItemStack s,CallbackInfoReturnable<Boolean> c) {
    if(HubCrafting.structure(host)!=null && !HubCrafting.crafting(PatternDetailsHelper.decodePattern(s,host.getLevel()))) c.setReturnValue(false);
 }
}
