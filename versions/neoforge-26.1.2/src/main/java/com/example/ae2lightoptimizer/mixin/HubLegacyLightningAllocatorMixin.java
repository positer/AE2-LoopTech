package com.example.ae2lightoptimizer.mixin;
import appeng.api.networking.*;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The alpha-era allocator has no preference hook. Suppress its second set of roots ONLY in its
 * pathing constructor; keep actual controllers visible for frequency discovery, wireless GUI and power. */
@Pseudo @Mixin(targets="com.moakiee.ae2lt.grid.OverloadedChannelOwnerHelper",remap=false)
abstract class HubLegacyLightningAllocatorMixin {
    @Inject(method="getAllControllerNodes(Lappeng/api/networking/IGrid;)Ljava/util/List;",at=@At("HEAD"),cancellable=true,require=0)
    private static void hub$singleLegacyAllocator(IGrid grid,CallbackInfoReturnable<List<IGridNode>> ci){
        if(HubNetwork.source(grid)==null)return;
        boolean allocating=StackWalker.getInstance().walk(s->s.limit(12).anyMatch(f->
                f.getClassName().equals("appeng.me.pathfinding.PathingCalculation") && f.getMethodName().equals("<init>")));
        if(allocating)ci.setReturnValue(List.of());
    }
}