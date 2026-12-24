package com.example.ae2hubprobe;

import appeng.api.networking.*;
import appeng.api.networking.pathing.*;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.*;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.google.gson.GsonBuilder;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in independent test fixture: a single geometric face must reach the exact aggregate budget. */
public final class HubDeepChannelFixture {
    private static final BlockPos A=new BlockPos(162,190,35);
    private static final List<BlockPos> ends=new ArrayList<>();
    private static final List<List<IManagedGridNode>> branches=new ArrayList<>();
    private static final Map<String,Object> evidence=new LinkedHashMap<>();
    private static MinecraftServer server;private static Path dir;private static int age;private static boolean ticket;
    private static volatile boolean done;
    public static boolean finished(){return done;}
    public static void start(MinecraftServer s,Path destination){
        if(!s.isSameThread()){s.execute(()->start(s,destination));return;}if(server!=null)return;
        server=s;dir=destination;
        try {
            var l=s.overworld(); ticket=l.setChunkForced(10,2,true);l.getChunk(10,2);
            for(int x=0;x<9;x++)for(int y=0;y<9;y++)for(int z=0;z<9;z++){
                int f=(x==0||x==8?1:0)+(y==0||y==8?1:0)+(z==0||z==8?1:0);
                l.setBlockAndUpdate(A.offset(x,y,z),(f>=2?ModBlocks.HUB_FRAME.get():f==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get()).defaultBlockState());
            }
            l.setBlockAndUpdate(A.offset(1,1,1),AEBlocks.CONTROLLER.block().defaultBlockState());
            l.setBlockAndUpdate(A.offset(2,1,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            var player=s.getPlayerList().getPlayers().getFirst();
            for(int y=1;y<=7;y+=2)for(int z=1;z<=7;z+=2){
                var p=A.offset(9,y,z);ends.add(p);branches.add(new ArrayList<>());
                PartHelper.setPart(l,p,null,player,AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT));
            }
            evidence.put("traffic","16 independent smart-dense cables on the EAST face only, 640 real REQUIRE_CHANNEL nodes");
            NeoForge.EVENT_BUS.addListener(HubDeepChannelFixture::tick);
        } catch(Throwable t){finish(t);}
    }
    private static IGridNode port(int i){
        return PartHelper.getPart(server.overworld(),ends.get(i),null).getGridNode();
    }
    private static void sample(String name,int capacity){
        var g=port(0).getGrid();var path=g.getPathingService();var source=HubNetwork.source(g);
        int[] counts=new int[16],cableUsed=new int[16];boolean good=source!=null && source.capacity(g)==capacity
                && path.getControllerState()==ControllerState.CONTROLLER_ONLINE && path.getUsedChannels()==capacity;
        int physical=0;
        for(int i=0;i<16;i++){
            var n=port(i);counts[i]=(int)branches.get(i).stream().filter(IManagedGridNode::isActive).count();
            cableUsed[i]=n.getUsedChannels();physical+=counts[i];good &= n.getGrid()==g && n.getMaxChannels()==32 && counts[i]<=32 && cableUsed[i]==counts[i];
        }
        evidence.put(name,Map.of("pool",source==null?-1:source.capacity(g),"nativeUsed",path.getUsedChannels(),"externalActive",physical,"cableUsed",cableUsed,"branchActive",counts));
        if(!good || physical!=capacity-1)throw new AssertionError(name+" expected "+capacity+" used and "+(capacity-1)+" external: "+evidence.get(name));
    }
    private static void tick(ServerTickEvent.Post e){
        if(done||e.getServer()!=server)return;age++;
        try{
            var l=server.overworld();
            if(age==75){
                ((appeng.me.service.PathingService)port(0).getGrid().getPathingService()).setForcedChannelMode(ChannelMode.DEFAULT);
                for(int i=0;i<16;i++)for(int k=0;k<40;k++){
                    var node=GridHelper.createManagedNode(new Object(),(o,n)->{}).setFlags(GridFlags.REQUIRE_CHANNEL).setInWorldNode(false).setIdlePowerUsage(0);
                    node.create(l,ends.get(i));branches.get(i).add(node);GridHelper.createConnection(port(i),node.getNode());
                }
            }
            if(age==165){sample("oneController",192);l.setBlockAndUpdate(A.offset(7,7,7),AEBlocks.CONTROLLER.block().defaultBlockState());}
            if(age==260){sample("twoNonAdjacentControllers",384);finish(null);}
        }catch(Throwable t){finish(t);}
    }
    private static void finish(Throwable t){
        if(done)return;
        try{
            evidence.put("passed",t==null);if(t!=null)evidence.put("error",t.toString());
            Files.createDirectories(dir);Files.writeString(dir.resolve("deep-single-face-saturation.json"),new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
        }catch(Exception x){x.printStackTrace();}
        finally{for(var b:branches)for(var n:b)n.destroy();if(ticket)server.overworld().setChunkForced(10,2,false);done=true;}
    }
}