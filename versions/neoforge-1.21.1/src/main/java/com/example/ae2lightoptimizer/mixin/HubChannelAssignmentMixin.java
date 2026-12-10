package com.example.ae2lightoptimizer.mixin;

import appeng.api.networking.*;
import com.example.ae2lightoptimizer.controller.LoopControllerChannels;
import appeng.me.GridNode;
import appeng.me.pathfinding.PathingCalculation;
import com.example.ae2lightoptimizer.hub.network.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=PathingCalculation.class,remap=false)
abstract class HubChannelAssignmentMixin {
    @Shadow @Final private IGrid grid;
    @Unique private HubNetwork.Pool hub$source;
    @Unique private int hub$limit = -1;
    @Unique private int hub$granted;
    @Unique private boolean hub$reserved;
    @Unique private final java.util.IdentityHashMap<IGridConnection,Integer> hub$wirelessUse=new java.util.IdentityHashMap<>();
    @Unique private java.util.List<IGridConnection> hub$pending=java.util.List.of();
    @Unique private final java.util.IdentityHashMap<GridNode,Integer> hub$physicalUse=new java.util.IdentityHashMap<>();
    @Unique private java.util.List<GridNode> hub$physical=java.util.List.of();
    // PathingCalculation enumerates the roots independently both when building the tree
    // AND when flushing assignments. Returning the same unique virtual root is essential.
    @Redirect(method={"<init>","propagateAssignments"},at=@At(value="INVOKE",target="Lappeng/api/networking/IGrid;getMachineNodes(Ljava/lang/Class;)Ljava/lang/Iterable;"),require=2)
    private Iterable<IGridNode> hub$root(IGrid g,Class<?> type){
        if(HubNetwork.source(g)!=null)return g.getMachineNodes(HubNetwork.Root.class);
        return LoopControllerChannels.nativeRoots(g, type);
    }
    @Inject(method="compute",at=@At("HEAD"))
    private void hub$budget(CallbackInfo ci){
        hub$source=HubNetwork.source(grid);
        hub$limit = hub$source != null ? hub$source.capacity(grid) : LoopControllerChannels.clusterCapacity(grid);
    }
    @Inject(method="tryUseChannel",at=@At("HEAD"),cancellable=true)
    private void hub$check(GridNode n,CallbackInfoReturnable<Boolean> ci){
        if (hub$source == null) {
            if (hub$limit >= 0 && hub$granted >= hub$limit) ci.setReturnValue(false);
            return;
        }
        if(!HubChannelBudget.canAssign(hub$limit,hub$granted,hub$reserved,n==hub$source.demand())){ci.setReturnValue(false);return;}
        // Keep real cable/node limits even across an internal wrapped controller, which native AE2 normally treats as a fresh root.
        var mode=grid.getPathingService().getChannelMode();
        var checks=new java.util.ArrayList<IGridConnection>();hub$pending=java.util.List.of();
        var physical=new java.util.ArrayList<GridNode>(); hub$physical=java.util.List.of();var cur=n;
        // Walk the actual BFS route, not every connected edge (branching/cycles and cross-dimension links).
        for(int steps=0;!(cur.getOwner() instanceof HubNetwork.Root);steps++){
            if(steps>grid.size() || !(cur.getControllerRoute() instanceof appeng.me.GridConnection edge)){ci.setReturnValue(false);return;}
            if(hub$physicalUse.getOrDefault(cur,0)>=cur.getMaxChannels()){ci.setReturnValue(false);return;}
            physical.add(cur);
            int limit=hub$source.hasWireless()?HubControllerAdapters.edgeLimit(edge,mode):-1;
            if(limit>=0){
                if(hub$wirelessUse.getOrDefault(edge,0)>=limit){ci.setReturnValue(false);return;}
                checks.add(edge);
            }
            cur=edge.getControllerRoute();
        }
        hub$pending=checks;hub$physical=physical;
    }
    @Inject(method="tryUseChannel",at=@At("RETURN"))
    private void hub$commit(GridNode n,CallbackInfoReturnable<Boolean> ci){
        if (hub$source == null && hub$limit >= 0 && ci.getReturnValueZ()) hub$granted++;
        if(hub$source!=null && ci.getReturnValueZ()){
            hub$granted++;
            for(var e:hub$pending)hub$wirelessUse.merge(e,1,Integer::sum);
            for(var p:hub$physical)hub$physicalUse.merge(p,1,Integer::sum);
            if(n==hub$source.demand())hub$reserved=true;
        }
    }
}