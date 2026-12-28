package com.example.ae2lightoptimizer.mixin.tianshu;
import com.example.ae2lightoptimizer.hub.addon.tianshu.HubTianshu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets="com.moakiee.ae2lt.blockentity.TianshuSupercomputerControllerBlockEntity",remap=false)
abstract class HubTianshuPaintMixin {
    @Inject(method="setMemberFormed",at=@At("HEAD"),cancellable=true,require=0)
    private void avoidForeignBlockState(BlockPos position,boolean formed,CallbackInfo callback){
        if(HubTianshu.skipNativePaint((BlockEntity)(Object)this,position))callback.cancel();
    }
}