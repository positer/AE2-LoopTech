package com.example.ae2lightoptimizer.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import com.example.ae2lightoptimizer.hub.addon.HubAddons;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixPattern",remap=false)
public abstract class HubExtendedMatrixPatternMixin {
    @Inject(method="pushPattern",at=@At("HEAD"),cancellable=true,require=0)
    private void ae2lpt$onlinePoolOnly(IPatternDetails details,KeyCounter[] in,CallbackInfoReturnable<Boolean> cir){
        if(!HubAddons.acceptsNativePattern((BlockEntity)(Object)this,details))cir.setReturnValue(false);
    }
}
