package com.example.ae2lightoptimizer.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import appeng.blockentity.AEBaseBlockEntity;
@Pseudo @Mixin(targets="com.glodblock.github.extendedae.common.me.CraftingThread",remap=false)
abstract class HubExtendedAssemblerThreadMixin {
 @Shadow @Final protected AEBaseBlockEntity host;
 @Shadow private ItemStack myPattern;
 @Unique private net.minecraft.core.BlockPos ae2lpt$source;
 @Inject(method="acceptJob",at=@At("RETURN"),require=0)
 private void ae2lpt$bind(IPatternDetails p,KeyCounter[] k,Direction s,CallbackInfoReturnable<Boolean> ci){
    if(ci.getReturnValueZ()) ae2lpt$source=HubCrafting.sender();
 }
 @Inject(method="pushTo",at=@At("HEAD"),cancellable=true,require=0)
 private void ae2lpt$return(ItemStack stack,Direction side,CallbackInfoReturnable<ItemStack> ci){
    if(myPattern.isEmpty() && ae2lpt$source!=null) ci.setReturnValue(HubCrafting.returnTo(host,ae2lpt$source.asLong(),stack));
 }
 @Inject(method="writeNBT",at=@At("RETURN"),require=0)
 private void ae2lpt$write(net.minecraft.core.HolderLookup.Provider registries,CallbackInfoReturnable<net.minecraft.nbt.CompoundTag> ci) {
    if(ae2lpt$source!=null)ci.getReturnValue().putLong(HubCrafting.RETURN_TO,ae2lpt$source.asLong());
 }
 @Inject(method="readNBT",at=@At("RETURN"),require=0)
 private void ae2lpt$read(net.minecraft.nbt.CompoundTag tag,net.minecraft.core.HolderLookup.Provider registries,CallbackInfo ci) {
    ae2lpt$source=tag.contains(HubCrafting.RETURN_TO)?net.minecraft.core.BlockPos.of(tag.getLong(HubCrafting.RETURN_TO)):null;
 }
}

