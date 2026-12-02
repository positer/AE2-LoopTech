package com.example.ae2lightoptimizer.hub.quantum;

import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.me.cluster.MBCalculator;
import appeng.me.cluster.implementations.QuantumCluster;
import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Only a physically isolated quantum chamber in a real formed hub receives the alternate geometry. */
public final class HubNativeQuantum implements HubStructures.Listener {
    private static final byte NATIVE_CENTER = 5;
    private final Map<HubStructure,List<BlockPos>> candidates=new IdentityHashMap<>();
    private final Map<HubStructure,Map<BlockPos,QuantumCluster>> clusters=new IdentityHashMap<>();
    public static void register(){HubStructures.listen(new HubNativeQuantum());}
    public static boolean isLoneCluster(QuantumCluster cluster){
        return cluster instanceof HubNativeQuantumAttachment attachment && attachment.ae2lpt$isLoneHubQuantumCluster();
    }
    @Override public void formed(ServerLevel level,HubStructure hub){
        var chambers=new ArrayList<BlockPos>();
        for(var pos:hub.members())if(level.getBlockState(pos).is(AEBlocks.QUANTUM_LINK.block()))chambers.add(pos);
        if(!chambers.isEmpty())candidates.put(hub,List.copyOf(chambers));
    }
    public static boolean isolated(ServerLevel level,BlockPos chamber){
        for(var side:Direction.values()){
            var pos=chamber.relative(side);
            if(!level.hasChunkAt(pos)||level.getBlockState(pos).is(AEBlocks.QUANTUM_RING.block()))return false;
        }
        return true;
    }
    @Override public void tick(ServerLevel level,HubStructure hub){
        var positions=candidates.get(hub);
        if(positions==null||MBCalculator.isModificationInProgress())return;
        var attached=clusters.computeIfAbsent(hub,k->new HashMap<>());
        var expectedGrid=HubNetwork.grid(level,hub);
        for(var p:positions){
            var old=attached.get(p);
            var chamber=level.hasChunkAt(p)&&level.getBlockEntity(p) instanceof QuantumBridgeBlockEntity be
                    && !be.isRemoved()&&be.getBlockState().is(AEBlocks.QUANTUM_LINK.block())?be:null;
            var node=chamber==null?null:chamber.getGridNode();
            var pool=node==null?null:HubNetwork.memberPool(node);
            boolean bonded=pool!=null&&expectedGrid!=null&&pool.demand()!=null
                    &&node.getGrid()==expectedGrid&&pool.demand().getGrid()==expectedGrid;
            if(old!=null && (!bonded || old.isDestroyed() || old.getCenter()!=chamber
                    || chamber.getCluster()!=old || !isolated(level,p))){
                attached.remove(p);release(old,true);old=null;
            }
            // An actual AE2 formed bridge (or even the start of an actual ring) always wins.
            if(old!=null||!bonded||chamber.getCluster()!=null||!isolated(level,p))continue;
            var own=new QuantumCluster(p,p);
            ((HubNativeQuantumAttachment)(Object)own).ae2lpt$bindLoneQuantumCenter(chamber);
            attached.put(p,own);
            chamber.updateStatus(own,NATIVE_CENTER,true);
            own.updateStatus(true);
        }
    }
    @Override public void removed(ServerLevel level,HubStructure hub,boolean unloading){
        candidates.remove(hub);
        var attached=clusters.remove(hub);
        if(attached!=null)for(var cluster:attached.values())release(cluster,!unloading);
    }
    public static void release(QuantumCluster cluster,boolean updateWorld){
        if(cluster!=null&&!cluster.isDestroyed()){cluster.setUpdateStatus(updateWorld);cluster.destroy();}
    }
}
