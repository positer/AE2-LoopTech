package com.example.ae2lightoptimizer.mixin.tianshu;
import com.example.ae2lightoptimizer.hub.addon.matrix.HubMatterMatrix;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo @Mixin(targets="com.moakiee.ae2lt.blockentity.MatrixControllerBlockEntity",remap=false)
abstract class HubMatterMatrixMixin {
 @Inject(method="scanCurrent",at=@At("HEAD"),cancellable=true,require=0)
 private void hub$scan(CallbackInfoReturnable<Object> cir){Object a=HubMatterMatrix.attempt((BlockEntity)(Object)this);if(a!=null)cir.setReturnValue(a);}
 @Inject(method="ensureStructureChunksLoaded",at=@At("HEAD"),cancellable=true,require=0)
 private void hub$chunks(CallbackInfoReturnable<Boolean> cir){var be=(BlockEntity)(Object)this;Boolean ok=HubMatterMatrix.loaded(be);if(ok!=null){if(!ok)HubMatterMatrix.suspendWhenMissing(be);cir.setReturnValue(ok);}}
 @Inject(method="setConnectedTextureFormed",at=@At("HEAD"),cancellable=true,require=0)
 private void hub$paint(BlockPos p,boolean f,CallbackInfo ci){if(HubMatterMatrix.skipPaint((BlockEntity)(Object)this,p))ci.cancel();}
}
