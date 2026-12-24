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
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in independent test fixture: a single geometric face must reach the exact aggregate budget. */
public final class HubOptimizerSaturationProbe {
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
            evidence.put("traffic","One actual AE2 controller throughout. 16 separate east-facing AE2 dense cable branches (80 real demand nodes each). No addon, no channel commands beyond fixing DEFAULT.");

            NeoForge.EVENT_BUS.addListener(HubOptimizerSaturationProbe::tick);
        } catch(Throwable t){finish(t);}
    }
    private static IGridNode port(int i){
        return PartHelper.getPart(server.overworld(),ends.get(i),null).getGridNode();
    }
    private static final BlockPos O1=A.offset(3,3,3),O2=A.offset(6,6,6),EX=A.offset(-1,3,3);
    private static void change(BlockPos p,boolean install){server.overworld().setBlockAndUpdate(p,(install?ModBlocks.SUPERCOMPUTING_CRAFTING_OPTIMIZER_INTERFACE.get():p.equals(EX)?net.minecraft.world.level.block.Blocks.AIR:ModBlocks.HUB_PLACEHOLDER.get()).defaultBlockState());}
    private static void connect(ServerLevel l,int start,int end){for(int i=start;i<end;i++)for(int k=0;k<80;k++){
        var node=GridHelper.createManagedNode(new Object(),(o,n)->{}).setFlags(GridFlags.REQUIRE_CHANNEL).setInWorldNode(false).setIdlePowerUsage(0);
        node.create(l,ends.get(i));branches.get(i).add(node);GridHelper.createConnection(port(i),node.getNode());
    }}
    private static void sample(String name,int expectedCapacity,int expectedCable,int internals,boolean external,int expectedTotal){
        var g=port(0).getGrid();var path=g.getPathingService();var source=HubNetwork.source(g);var l=server.overworld();
        int[] c=new int[16];int active=0,off=0,cableMax=0,externalCost=0;boolean ok=source!=null;
        for(int i=0;i<16;i++){var n=port(i);c[i]=(int)branches.get(i).stream().filter(IManagedGridNode::isActive).count();
            active+=c[i];off+=branches.get(i).size()-c[i];cableMax=Math.max(cableMax,c[i]);
            ok &= n.getGrid()==g && n.getMaxChannels()==expectedCable && n.getUsedChannels()==c[i] && c[i]<=expectedCable;}
        int realInside=0;
        for(var p:new BlockPos[]{O1,O2,EX})if(l.getBlockEntity(p) instanceof com.example.ae2lightoptimizer.block.SupercomputingCraftingOptimizerInterfaceBlockEntity be){
            var n=be.getGridNode(Direction.EAST);ok &= n!=null && n.getGrid()==g;
            if(n!=null && !p.equals(EX)){realInside++;ok &= n.isActive() && !n.hasFlag(GridFlags.REQUIRE_CHANNEL) && HubNetwork.memberPool(n)==source;}
            if(n!=null && p.equals(EX)){externalCost=n.isActive()?1:0;ok &= n.hasFlag(GridFlags.REQUIRE_CHANNEL) && HubNetwork.memberPool(n)==null;}
        }
        var attached=com.example.ae2lightoptimizer.integration.OptimizerChannelCapacity.enabled(g);int actual=source==null?-1:source.capacity(g);
        var r=new LinkedHashMap<String,Object>();r.put("sourceCapacity",actual);r.put("nativeUsed",path.getUsedChannels());r.put("nativeWireMax",port(0).getMaxChannels());r.put("largestSingleBranch",cableMax);r.put("activeExternalLoads",active);r.put("activeExternalInterface",externalCost);r.put("unservedLoads",off);r.put("realActiveChannelExemptInside",realInside);r.put("attachedPassiveBonus",attached);r.put("perCable",c);evidence.put(name,r);
        int account=active+externalCost+1;
        ok &= attached==(internals>0||external) && realInside==internals && actual==expectedCapacity && source.demand().getMaxChannels()==expectedCapacity
                && path.getControllerState()==ControllerState.CONTROLLER_ONLINE && path.getUsedChannels()==expectedTotal && account==expectedTotal && off>0;
        if(expectedTotal<expectedCapacity)ok &= cableMax==expectedCable;
        if(!ok)throw new AssertionError(name+" failed: "+r);
    }
    private static void tick(ServerTickEvent.Post e){
        if(done||e.getServer()!=server)return;age++;
        try{var l=server.overworld();switch(age){
            case 75->{((appeng.me.service.PathingService)port(0).getGrid().getPathingService()).setForcedChannelMode(ChannelMode.DEFAULT);connect(l,0,1);}
            case 175->{sample("no_interface_one_branch",192,32,0,false,33);change(O1,true);}
            case 275->{sample("one_internal_one_branch",384,64,1,false,65);connect(l,1,16);}
            case 390->{sample("one_internal_saturated",384,64,1,false,384);change(O2,true);}
            case 510->{sample("two_internal_nonstacking",384,64,2,false,384);change(O1,false);}
            case 635->{sample("one_remaining_preserves_bonus",384,64,1,false,384);change(O2,false);}
            case 755->{sample("remove_last_drops_total",192,32,0,false,192);change(EX,true);}
            case 875->{sample("one_outside_shared_grid",384,64,0,true,384);change(EX,false);}
            case 1000->{sample("remove_outside_drops_total",192,32,0,false,192);finish(null);}
        }}catch(Throwable t){finish(t);}
    }
    private static void finish(Throwable t){
        if(done)return;
        try{
            evidence.put("passed",t==null);if(t!=null)evidence.put("error",t.toString());
            Files.createDirectories(dir);Files.writeString(dir.resolve("optimizer-channel-saturation.json"),new GsonBuilder().setPrettyPrinting().create().toJson(evidence));
        }catch(Exception x){x.printStackTrace();}
        finally{for(var b:branches)for(var n:b)n.destroy();if(ticket)server.overworld().setChunkForced(10,2,false);done=true;}
    }
}