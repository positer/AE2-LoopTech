package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubAddons;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixBase",remap=false)
public abstract class HubExtendedMatrixShapeMixin {
    @Inject(method="updateMultiBlock",at=@At("HEAD"),cancellable=true,require=0)
    private void ae2lpt$keepMountedMatrix(BlockPos changed,CallbackInfo ci){
        if(HubAddons.owns((BlockEntity)(Object)this))ci.cancel();
    }
}
