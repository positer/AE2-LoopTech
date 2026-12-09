package com.example.ae2lightoptimizer.mixin;

import appeng.api.networking.*;
import appeng.me.GridNode;
import appeng.me.pathfinding.IPathItem;
import com.example.ae2lightoptimizer.hub.network.HubControllerAdapters;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=GridNode.class,remap=false)
abstract class HubChannelNodeMixin implements HubNetwork.LiveGrid {
    @Shadow private appeng.me.Grid myGrid;
    public IGrid hub$liveGrid(){return myGrid;}
    @Shadow private GridNode highestSimilarAncestor;
    @Shadow private int subtreeMaxChannels;
    @Shadow private boolean subtreeAllowsCompressedChannels;
    @Shadow private java.util.EnumSet<GridFlags> flags;

    @Inject(method="hasFlag",at=@At("HEAD"),cancellable=true)
    private void hub$oneDemand(GridFlags f,CallbackInfoReturnable<Boolean> ci){
        var node = (GridNode)(Object)this;
        if (f == GridFlags.REQUIRE_CHANNEL && HubNetwork.memberPool(node) != null
                || f == GridFlags.CANNOT_CARRY && flags.contains(f)
                && HubControllerAdapters.gravityRelayCapacity(myGrid, node) >= 0) {
            ci.setReturnValue(false);
        }
    }
    @Inject(method="meetsChannelRequirements",at=@At("HEAD"),cancellable=true)
    private void hub$shareDemand(CallbackInfoReturnable<Boolean> ci){
        var p=HubNetwork.memberPool((GridNode)(Object)this);
        if(p!=null){
            if(!flags.contains(GridFlags.REQUIRE_CHANNEL)){ci.setReturnValue(true);return;}
            var d=p.demand();ci.setReturnValue(d!=null && d.meetsChannelRequirements());
        }
    }
    @Inject(method="getMaxChannels",at=@At("HEAD"),cancellable=true)
    private void hub$busCapacity(CallbackInfoReturnable<Integer> ci){
        var n=(GridNode)(Object)this;var p=HubNetwork.capacityOwner(n);
        if(p!=null)ci.setReturnValue(p.capacity(n.getGrid()));
        else {
            int relay = HubControllerAdapters.gravityRelayCapacity(myGrid, n);
            if (relay >= 0) ci.setReturnValue(relay);
        }
    }
    @Inject(method="setControllerRoute",at=@At("TAIL"))
    private void hub$initializeVirtualRootChild(IPathItem via,CallbackInfo ci){
        var item=via.getControllerRoute();
        if(item instanceof IGridNode parent && parent.getOwner() instanceof HubNetwork.Root){
            var self=(GridNode)(Object)this;
            highestSimilarAncestor=null;subtreeMaxChannels=self.getMaxChannels();
            subtreeAllowsCompressedChannels=!self.hasFlag(GridFlags.CANNOT_CARRY_COMPRESSED);
        }
    }
}