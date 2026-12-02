package com.example.ae2lightoptimizer.mixin;
import appeng.api.networking.IGrid;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only this grid uses the shared hub root; leave every other Thunderbolt solve untouched. */
@Pseudo @Mixin(targets="com.moakiee.thunderbolt.config.ThunderboltCommonConfig",remap=false)
abstract class HubThunderboltAllocatorMixin {
    @Inject(method="useMaxFlow(Lappeng/api/networking/IGrid;Z)Z",at=@At("HEAD"),cancellable=true,require=0)
    private static void hub$singleAllocator(IGrid grid,boolean hasControllers,CallbackInfoReturnable<Boolean> ci){
        if(HubNetwork.source(grid)!=null)ci.setReturnValue(false);
    }
}