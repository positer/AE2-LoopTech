package com.example.ae2hubprobe;

import appeng.api.networking.IGridConnection;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.me.cluster.implementations.QuantumCluster;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.quantum.HubNativeQuantum;
import com.google.gson.GsonBuilder;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Both ends are real AE2 blocks with native singularities. Remote load is 33 physical drives, not fabricated nodes. */
public final class HubNativeQuantumProbe {
    private static final BlockPos CTRL=new BlockPos(163,174,53), LOCAL=new BlockPos(226,175,51),
            OUTER=new BlockPos(224,173,49), REMOTE=new BlockPos(290,174,53);
    private static HubNativeQuantumProbe INSTANCE;
    private final MinecraftServer server;
    private final Path out;
    private final ServerLevel world,nether;
    private final Map<String,Object> results=new LinkedHashMap<>();
    private final Set<Footprint> forced=new HashSet<>();
    private volatile boolean done;
    private int age,phase,phaseAt;
    private ItemStack sourceToken=ItemStack.EMPTY, wrongToken=ItemStack.EMPTY, targetToken=ItemStack.EMPTY;
    private long frequency;
    private QuantumCluster beforeBreak;
    private record Footprint(ServerLevel level,int x,int z) {}
    private record Link(boolean direct,boolean sameGrid,int edgeChannels,int activeDrives,int physicalDrives) {}
    public static boolean finished(){return INSTANCE!=null&&INSTANCE.done;}
    private HubNativeQuantumProbe(MinecraftServer server,Path output){
        this.server=server;out=output.resolve("hub-vanilla-quantum-bridge.json");
        world=server.overworld();nether=server.getLevel(Level.NETHER);
    }
    public static void start(MinecraftServer server,Path path){
        if(!server.isSameThread()){server.execute(()->start(server,path));return;}
        if(INSTANCE!=null)return;
        INSTANCE=new HubNativeQuantumProbe(server,path);
        try { INSTANCE.setup(); NeoForge.EVENT_BUS.addListener(INSTANCE::tick); }
        catch(Throwable e){ INSTANCE.finish(e); }
    }
    private void check(String label,boolean pass){results.put(label,pass);if(!pass)throw new IllegalStateException(label);}
    private void chunk(ServerLevel l,BlockPos p){
        int x=p.getX()>>4,z=p.getZ()>>4; var foot=new Footprint(l,x,z);
        if(forced.add(foot)){l.setChunkForced(x,z,true);l.getChunk(x,z);}
    }
    private QuantumBridgeBlockEntity bridge(ServerLevel l,BlockPos p){return (QuantumBridgeBlockEntity)l.getBlockEntity(p);}
    private void ring(ServerLevel l,BlockPos p){
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++){
            var pos=p.offset(x,y,0);chunk(l,pos);
            if(x!=0||y!=0)l.setBlockAndUpdate(pos,AEBlocks.QUANTUM_RING.block().defaultBlockState());
        }
        if(!l.getBlockState(p).is(AEBlocks.QUANTUM_LINK.block()))
            l.setBlockAndUpdate(p,AEBlocks.QUANTUM_LINK.block().defaultBlockState());
        bridge(l,p).updateMultiBlock(p.east());
    }
    private void ordinarySource(){
        ring(world,CTRL);
        for(int offset=2;offset<=3;offset++)chunk(world,CTRL.west(offset));
        world.setBlockAndUpdate(CTRL.west(2),AEBlocks.CONTROLLER.block().defaultBlockState());
        world.setBlockAndUpdate(CTRL.west(3),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
    }
    private static List<BlockPos> loads(BlockPos p){
        var ret=new ArrayList<BlockPos>();
        for(int x=2;x<=18;x++){
            ret.add(p.offset(x,0,1));if(x<18)ret.add(p.offset(x,0,-1));
        }
        return ret;
    }
    private void receiver(ServerLevel l,BlockPos p){
        ring(l,p);
        chunk(l,p.west(2));
        l.setBlockAndUpdate(p.west(2),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        var player=server.getPlayerList().getPlayers().getFirst();
        for(int x=2;x<=34;x++){
            var pos=p.east(x);chunk(l,pos);
            PartHelper.setPart(l,pos,null,player,AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT));
            if(PartHelper.getPart(l,pos,null)==null)throw new IllegalStateException("Native dense part placement failed at "+pos);
        }
        for(var pos:loads(p)){chunk(l,pos);l.setBlockAndUpdate(pos,AEBlocks.DRIVE.block().defaultBlockState());}
    }
    private void hub(){
        for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
            var pos=OUTER.offset(x,y,z);
            chunk(world,pos);
            if(pos.equals(OUTER))continue; // Intentionally start without its first corner.
            int k=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
            net.minecraft.world.level.block.Block block=k>=2?ModBlocks.HUB_FRAME.get():k==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
            if(pos.equals(LOCAL))block=AEBlocks.QUANTUM_LINK.block();
            if(pos.equals(OUTER.offset(1,1,1)))block=AEBlocks.CONTROLLER.block();
            if(pos.equals(OUTER.offset(1,2,1)))block=AEBlocks.CREATIVE_ENERGY_CELL.block();
            world.setBlockAndUpdate(pos,block.defaultBlockState());
        }
    }
    private void set(ServerLevel l,BlockPos p,ItemStack stack){
        bridge(l,p).getInternalInventory().setItemDirect(0,stack);
    }
    private ItemStack take(ServerLevel l,BlockPos p){
        var current=bridge(l,p).getInternalInventory().getStackInSlot(0);
        set(l,p,ItemStack.EMPTY);return current;
    }
    private boolean token(ServerLevel l,BlockPos p,long freq){
        var b=bridge(l,p);
        var it=b.getInternalInventory().getStackInSlot(0);
        return it.getCount()==1 && QuantumBridgeBlockEntity.isValidEntangledSingularity(it) && b.getQEFrequency()==freq;
    }
    private void setup(){
        check("native_nether_exists",nether!=null);
        ordinarySource();receiver(world,REMOTE);
        var pair=AEItems.QUANTUM_ENTANGLED_SINGULARITY.stack(2);
        QuantumBridgeBlockEntity.assignFrequency(pair);
        set(world,CTRL,pair.split(1));targetToken=pair;
        frequency=bridge(world,CTRL).getQEFrequency();
        var mismatched=AEItems.QUANTUM_ENTANGLED_SINGULARITY.stack();
        QuantumBridgeBlockEntity.assignFrequency(mismatched);
        set(world,REMOTE,mismatched);
        check("mismatched_items_physically_different",frequency!=bridge(world,REMOTE).getQEFrequency());
        results.put("native_matched_frequency",frequency);
    }
    private Link observe(BlockPos from,ServerLevel dest,BlockPos target){
        var a=bridge(world,from).getGridNode();var b=bridge(dest,target).getGridNode();
        boolean same=a!=null&&b!=null&&a.getGrid()==b.getGrid();
        IGridConnection relay=null;
        if(a!=null&&b!=null) for(var c:a.getConnections()){
            if((c.a()==a&&c.b()==b)||(c.a()==b&&c.b()==a)){relay=c;break;}
        }
        int count=0,total=0;
        for(var p:loads(target))if(dest.getBlockEntity(p) instanceof DriveBlockEntity d){
            total++;
            var n=d.getGridNode();
            if(n!=null&&a!=null&&n.getGrid()==a.getGrid()&&n.isActive())count++;
        }
        return new Link(relay!=null,same,relay==null?0:relay.getUsedChannels(),count,total);
    }
    private Map<String,Object> trace(BlockPos src,ServerLevel l,BlockPos dst){
        var a=bridge(world,src).getGridNode();var entries=new LinkedHashMap<String,Object>();
        if(a!=null){var g=a.getGrid();
            entries.put("controller_state",g.getPathingService().getControllerState().toString());
            entries.put("channel_mode",g.getPathingService().getChannelMode().toString());
            entries.put("grid_used_channels",g.getPathingService().getUsedChannels());
        }
        var cables=new ArrayList<String>();
        for(int dx=2;dx<=34;dx++){
            var part=PartHelper.getPart(l,dst.east(dx),null);var node=part==null?null:part.getGridNode();
            cables.add(dx+":"+(node instanceof appeng.me.GridNode n ? n.getUsedChannels()+"/"+n.getMaxChannels()
                    +":same="+(a!=null&&n.getGrid()==a.getGrid()) : "no-cable-node"));
        }
        entries.put("physical_dense_segments",cables);
        var devices=new ArrayList<String>();
        for(var p:loads(dst)){
            var be=l.getBlockEntity(p);
            var n=be instanceof DriveBlockEntity d?d.getGridNode():null;
            devices.add(p.toShortString()+":"+(n!=null&&n.isActive())+":same="+(n!=null&&a!=null&&n.getGrid()==a.getGrid()));
        }
        entries.put("physical_load_nodes",devices);return entries;
    }
    private int referenceChannels;
    private boolean recorded(String label,Link l,boolean positive){
        results.put(label,l);
        if(positive && label.startsWith("A_native_pair") && l.direct && l.sameGrid && l.edgeChannels>0 && l.edgeChannels==l.activeDrives) {referenceChannels=l.edgeChannels; results.put("measured_native_reference_channels",referenceChannels);}
        return l.physicalDrives==33&&(positive?(l.direct&&l.sameGrid&&l.edgeChannels>=Math.max(referenceChannels,1)&&l.edgeChannels==l.activeDrives)
                :(!l.direct&&!l.sameGrid&&l.edgeChannels==0&&l.activeDrives==0));
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private void absentOptimizer(BlockPos p){
        try{
            Class optimizer=Class.forName("com.example.ae2lightoptimizer.block.SupercomputingCraftingOptimizerInterfaceBlockEntity");
            check("no_optimizer_service_or_block_used_for_"+p.getX(),
                    !bridge(world,p).getGridNode().getGrid().getMachineNodes(optimizer).iterator().hasNext());
        }catch(ClassNotFoundException absent){
            results.put("optimizer_block_not_present_in_fixture_runtime",true);
        }
    }
    private boolean completeRealBridge(ServerLevel l,BlockPos center){
        var cluster=bridge(l,center).getCluster();
        if(cluster==null||cluster.getClass()!=QuantumCluster.class||HubNativeQuantum.isLoneCluster(cluster)||cluster.getCenter()!=bridge(l,center))return false;
        int count=0;for(var it=cluster.getBlockEntities();it.hasNext();){if(it.next()==null)return false;count++;}
        return count==9;
    }
    private boolean formedLone(){
        var h=HubStructures.find(world,OUTER);
        var q=bridge(world,LOCAL);
        var cluster=q.getCluster();
        if(h==null||cluster==null||cluster.getClass()!=QuantumCluster.class
                ||!HubNativeQuantum.isLoneCluster(cluster)||cluster.getCenter()!=q||cluster.isCorner(q))return false;
        for(var side:net.minecraft.core.Direction.values())if(world.getBlockState(LOCAL.relative(side)).is(AEBlocks.QUANTUM_RING.block()))return false;
        var it=cluster.getBlockEntities();return it.hasNext()&&it.next()==q&&!it.hasNext();
    }
    private void proceed(){phase++;phaseAt=age;}

    private void tick(ServerTickEvent.Post event){
        if(done||event.getServer()!=server)return;
        age++;
        try{
            if(age-phaseAt<85)return; // Demand an actual, settled AE2 channel solve.
            if(age-phaseAt>260)throw new IllegalStateException("Did not reach real condition in phase "+phase);
            switch(phase){
            case 0 -> {
                if(!completeRealBridge(world,CTRL)||!completeRealBridge(world,REMOTE))return;
                if(!recorded("A_unpaired_two_real_complete_bridges",observe(CTRL,world,REMOTE),false))return;
                wrongToken=take(world,REMOTE);
                set(world,REMOTE,targetToken);targetToken=ItemStack.EMPTY;
                proceed();
            }
            case 1 -> {
                if(!recorded("A_native_pair_33_drives_measured_reference",observe(CTRL,world,REMOTE),true))return;
                check("both_full_chambers_have_one_matching_native_token",token(world,CTRL,frequency)&&token(world,REMOTE,frequency));
                absentOptimizer(CTRL);sourceToken=take(world,CTRL);proceed();
            }
            case 2 -> {
                if(!recorded("A_removed_native_item_breaks_direct_bridge",observe(CTRL,world,REMOTE),false))return;
                hub();set(world,LOCAL,sourceToken);sourceToken=ItemStack.EMPTY;proceed();
            }
            case 3 -> {
                check("one_missing_corner_hub_not_formed",HubStructures.find(world,OUTER)==null&&bridge(world,LOCAL).getCluster()==null);
                check("B_unformed_hub_with_valid_item_does_not_pair",recorded("B_negative_incomplete_shell",observe(LOCAL,world,REMOTE),false));
                world.setBlockAndUpdate(OUTER,ModBlocks.HUB_FRAME.get().defaultBlockState());proceed();
            }
            case 4 -> {
                if(!formedLone()||!recorded("B_lone_chamber_native_pair_channels",observe(LOCAL,world,REMOTE),true))return;
                check("B_lone_geometry_single_physical_center",formedLone());absentOptimizer(LOCAL);
                targetToken=take(world,REMOTE);
                set(world,REMOTE,wrongToken);wrongToken=ItemStack.EMPTY;proceed();
            }
            case 5 -> {
                if(!recorded("B_wrong_frequency_removes_direct_wire_and_loads",observe(LOCAL,world,REMOTE),false))return;
                wrongToken=take(world,REMOTE);
                set(world,REMOTE,targetToken);targetToken=ItemStack.EMPTY;proceed();
            }
            case 6 -> {
                if(!recorded("B_native_matching_pair_recovers",observe(LOCAL,world,REMOTE),true))return;
                beforeBreak=bridge(world,LOCAL).getCluster();
                world.setBlockAndUpdate(OUTER,Blocks.AIR.defaultBlockState());proceed();
            }
            case 7 -> {
                if(bridge(world,LOCAL).getCluster()!=null||!recorded("B_break_shell_disjoins_real_remote_nodes",observe(LOCAL,world,REMOTE),false))return;
                check("native_singularity_unchanged_in_both_actual_slots_after_break",token(world,LOCAL,frequency)&&token(world,REMOTE,frequency));
                world.setBlockAndUpdate(OUTER,ModBlocks.HUB_FRAME.get().defaultBlockState());proceed();
            }
            case 8 -> {
                if(!formedLone()||!recorded("B_reform_new_native_cluster_and_measured_channels",observe(LOCAL,world,REMOTE),true))return;
                check("original_cluster_destroyed_reform_replaced",beforeBreak.isDestroyed()&&bridge(world,LOCAL).getCluster()!=beforeBreak);
                receiver(nether,REMOTE);targetToken=take(world,REMOTE);
                set(nether,REMOTE,targetToken);targetToken=ItemStack.EMPTY;proceed();
            }
            case 9 -> {
                if(!completeRealBridge(nether,REMOTE)||!recorded("B_direct_cross_dimension_measured_channels",observe(LOCAL,nether,REMOTE),true))return;
                check("old_same_dimension_connected_only_by_pair_not_local_world_path",recorded("B_previous_remote_now_offline",observe(LOCAL,world,REMOTE),false));
                check("same_native_pair_in_overworld_and_nether",token(world,LOCAL,frequency)&&token(nether,REMOTE,frequency));
                ring(world,LOCAL);proceed();
            }
            case 10 -> {
                if(!completeRealBridge(world,LOCAL)||!recorded("B_real_full_ring_supersedes_lone_without_losing_pair",observe(LOCAL,nether,REMOTE),true))return;
                check("native_bridge_priority_keeps_slot",token(world,LOCAL,frequency)&&token(nether,REMOTE,frequency));
                check("source_and_target_actual_dimensions",world.dimension()!=nether.dimension());
                finish(null);
            }
            default -> throw new IllegalStateException("Unexpected phase "+phase);
            }
        }catch(Throwable e){finish(e);}
    }
    private void finish(Throwable failure){
        if(done)return;
        var l=world;
        results.put("phase",phase);results.put("ticks",age);results.put("passed",failure==null);
        if(failure!=null){
            try {
                if(l.getBlockEntity(CTRL) instanceof QuantumBridgeBlockEntity b)
                    results.put("diagnostic_control_class",b.getCluster()==null?"none":b.getCluster().getClass().getName());
                if(l.getBlockEntity(LOCAL) instanceof QuantumBridgeBlockEntity b)
                    results.put("diagnostic_local_class",b.getCluster()==null?"none":b.getCluster().getClass().getName());
                if(l.getBlockEntity(REMOTE) instanceof QuantumBridgeBlockEntity b)
                    results.put("diagnostic_remote_class",b.getCluster()==null?"none":b.getCluster().getClass().getName());
            }catch(Throwable ignored){}
            try{
                results.put("physical_route_diagnostic",trace(phase<3?CTRL:LOCAL,phase>=9?nether:world,REMOTE));
            }catch(RuntimeException ignored){}
            results.put("failure",failure.toString());failure.printStackTrace();
        }
        try{Files.writeString(out,new GsonBuilder().setPrettyPrinting().create().toJson(results));}
        catch(Exception e){throw new IllegalStateException(e);}
        finally {
            for(var f:forced)f.level.setChunkForced(f.x,f.z,false);
            done=true;
        }
    }
}

