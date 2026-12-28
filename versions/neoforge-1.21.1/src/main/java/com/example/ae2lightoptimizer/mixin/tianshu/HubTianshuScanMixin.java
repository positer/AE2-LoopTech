package com.example.ae2lightoptimizer.mixin.tianshu;
import com.example.ae2lightoptimizer.hub.addon.tianshu.HubTianshu;
import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.moakiee.ae2lt.logic.tianshu.TianshuMultiblockScanner",remap=false)
abstract class HubTianshuScanMixin {
    @Inject(method="scan(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Lcom/moakiee/ae2lt/logic/tianshu/TianshuMultiblockScanAttempt;",at=@At("HEAD"),cancellable=true,require=0)
    private static void hubScan(Level level,BlockPos pos,Direction facing,CallbackInfoReturnable<Object> callback){
        var attempt=HubTianshu.scanOverride(level,pos,facing);
        if(attempt!=null)callback.setReturnValue(attempt);
    }
    @Inject(method="areRequiredChunksLoaded(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z",at=@At("HEAD"),cancellable=true,require=0)
    private static void hubLoaded(Level level,BlockPos pos,Direction facing,CallbackInfoReturnable<Boolean> callback){
        var loaded=HubTianshu.loadedOverride(level,pos);
        if(loaded!=null)callback.setReturnValue(loaded);
    }
}