package com.example.ae2hubprobe;
import appeng.api.networking.*;
import appeng.api.networking.pathing.*;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.*;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;
import java.nio.file.*;
import com.google.gson.GsonBuilder;

/** Disposable world only. Each branch uses a genuine placed AE2 cable and isolated real REQUIRE_CHANNEL nodes. */
public final class HubChannelFixture {
    static final BlockPos A=new BlockPos(130,185,34);
    static final BlockPos[] ends={A.offset(-1,1,1),A.offset(5,1,1),A.offset(1,-1,1),A.offset(1,5,1),
        A.offset(1,1,-1),A.offset(1,1,5),A.offset(-1,3,3),A.offset(5,3,3)};
    private record Load(IManagedGridNode node,int branch){}
    static final List<Load> loads=new ArrayList<>();static final List<int[]> tickets=new ArrayList<>();
    static final Map<String,Object> results=new LinkedHashMap<>();
    static volatile boolean done;static MinecraftServer server;static Path output;static int age;
    static Block addon; static long addonSupply;
    private static final boolean DEEP="1".equals(System.getenv("AE2LPT_QA_DEEP_CHANNELS"));
    public static boolean finished(){return done && (!DEEP || HubDeepChannelFixture.finished());}
    public static void start(MinecraftServer s,Path path){
        if(!s.isSameThread()){s.execute(()->start(s,path));return;}if(server!=null)return;
        server=s; output=path;var level=s.overworld();
        if(DEEP)HubDeepChannelFixture.start(s,path);
        try{
            for(int cx=7;cx<=8;cx++)for(int cz=2;cz<=2;cz++){
                level.getChunk(cx,cz);
                if(level.setChunkForced(cx,cz,true))tickets.add(new int[]{cx,cz});
            }
            var player=s.getPlayerList().getPlayers().getFirst();
            for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
                int k=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
                level.setBlockAndUpdate(A.offset(x,y,z),(k>=2?ModBlocks.HUB_FRAME.get():k==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get()).defaultBlockState());
            }
            level.setBlockAndUpdate(A.offset(1,1,1),AEBlocks.CONTROLLER.block().defaultBlockState());
            level.setBlockAndUpdate(A.offset(1,2,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            for(int i=0;i<ends.length;i++){
                var item=(i==7?AEParts.SMART_CABLE.item(AEColor.TRANSPARENT):AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT));
                PartHelper.setPart(level,ends[i],null,player,item);
            }
            NeoForge.EVENT_BUS.addListener(HubChannelFixture::tick);
        }catch(Throwable t){finish(t);}
    }
    static IGridNode node(int i){return PartHelper.getPart(server.overworld(),ends[i],null).getGridNode();}
    static void check(String key,boolean b){results.put(key,b);if(!b)throw new AssertionError(key);}
    static void read(String phase,int expected,int capacity){
        int active=0;int[] byBranch=new int[8];
        for(var ld:loads)if(ld.node.isActive()){active++;byBranch[ld.branch]++;}
        var g=node(0).getGrid();var src=HubNetwork.source(g);var service=g.getPathingService();
        results.put(phase,Map.of("branchLoads",byBranch,"activeExternal",active,"used",service.getUsedChannels(),
            "controller",service.getControllerState().toString(),"capacity",src==null?-1:src.capacity(g)));
        check(phase+"_exact_shared_budget",active==expected && service.getUsedChannels()==expected+1 && src!=null && src.capacity(g)==capacity);
        for(int i=0;i<8;i++)check(phase+"_cable_"+i,node(i).getGrid()==g && byBranch[i]<=(i==7?8:32));
    }
    static void tick(ServerTickEvent.Post e){
        if(e.getServer()!=server||done)return;age++;var l=server.overworld();
        try{
            if(age==60){
                var g=node(0).getGrid();((appeng.me.service.PathingService)g.getPathingService()).setForcedChannelMode(ChannelMode.DEFAULT);
                for(int i=0;i<8;i++)for(int n=0;n<40;n++){
                    var ld=GridHelper.createManagedNode(new Object(),(o,gn)->{}).setFlags(GridFlags.REQUIRE_CHANNEL).setInWorldNode(false).setIdlePowerUsage(0);
                    ld.create(l,ends[i]);loads.add(new Load(ld,i));GridHelper.createConnection(node(i),ld.getNode());
                }
            }
            if(age==150){
                read("single",191,192);
                l.setBlockAndUpdate(A.offset(3,3,3),AEBlocks.CONTROLLER.block().defaultBlockState());
            }
            if(age==240){
                read("double",232,384);
                l.setBlockAndUpdate(ends[0].west(),AEBlocks.CONTROLLER.block().defaultBlockState());
            }
            if(age==330){
                var path=node(0).getGrid().getPathingService();
                check("external_controller_conflict",path.getControllerState()==ControllerState.CONTROLLER_CONFLICT && path.getUsedChannels()==0 && loads.stream().noneMatch(ld->ld.node.isActive()));
                l.removeBlock(ends[0].west(),false);
            }
            if(age==420){
                read("conflict_recovery",232,384);
                addon=BuiltInRegistries.BLOCK.stream().filter(b->BuiltInRegistries.BLOCK.getKey(b).toString().equals("ae2lt:advanced_wireless_overloaded_controller")).findFirst().orElse(null);
                results.put("optional_ae2lt_available",addon!=null);
                if(addon!=null){addonSupply=((Number)Class.forName("com.moakiee.ae2lt.config.AE2LTCommonConfig").getMethod("overloadedControllerChannelsPerController").invoke(null)).intValue();
                    l.setBlockAndUpdate(A.offset(3,3,3),addon.defaultBlockState());
                }else if("1".equals(System.getenv("AE2LPT_QA_REQUIRE_LIGHTNING")))throw new AssertionError("Required released AE2LT controller missing; no wireless acceptance");else finish(null);
            }
            if(age==510){int expected=(int)Math.min(Integer.MAX_VALUE,192L+addonSupply);read("mixed_advanced_ae2lt",Math.min(232,expected-1),expected);
                for(var x:loads)x.node.destroy();loads.clear();radioPrepare(true);}
            if(age==540){if(!waitRadio("advanced_chunk_ready",0))return;radioPlace();}
            if(age==556){if(!waitRadio("advanced_nodes_ready",1))return;radioBind(true);}
            if(age==570){if(!waitRadio("advanced_actual_link_ready",2))return;radioAttach();}
            if(age==670){radioRead(true);panelRead((int)Math.min(Integer.MAX_VALUE,192L+addonSupply),"advanced_mixed_panel"); addWired(l);radioAttach(80);}
            if(age==765){combined("advanced_and_wired"); wrongFrequency=createFrequency("hub-qa-wrong"); tuneReceiver(wrongFrequency); }
            if(age==875){disconnected("wrong_frequency_refused",wrongFrequency);
                read("wireless_capacity_reclaimed",Math.min(232,(int)Math.min(Integer.MAX_VALUE,192L+addonSupply)-1),(int)Math.min(Integer.MAX_VALUE,192L+addonSupply));var b=binding();b.getClass().getMethod("clearFrequency").invoke(b);}
            if(age==920){disconnected("manually_unbound",-1);read("manually_unbound_reclaimed",Math.min(232,(int)Math.min(Integer.MAX_VALUE,192L+addonSupply)-1),(int)Math.min(Integer.MAX_VALUE,192L+addonSupply));tuneReceiver(frequency);}
            if(age==970){if(!waitRadio("advanced_retuned_link_ready",2))return;combined("retuned_same_shared_pool");
                for(var x:loads)x.node.destroy();loads.clear();radioClean();l.setBlockAndUpdate(A.offset(3,3,3),addonBlock("wireless_overloaded_controller").defaultBlockState());}
            if(age==1040)radioPrepare(false);
            if(age==1070){if(!waitRadio("ordinary_chunk_ready",0))return;radioPlace();}
            if(age==1086){if(!waitRadio("ordinary_nodes_ready",1))return;radioBind(false);}
            if(age==1100){if(!waitRadio("ordinary_actual_link_ready",2))return;radioAttach();}
            if(age==1200){radioRead(false);panelRead((int)Math.min(Integer.MAX_VALUE,192L+addonSupply),"ordinary_mixed_panel");
                ((appeng.me.service.PathingService)node(0).getGrid().getPathingService()).setForcedChannelMode(ChannelMode.INFINITE);}
            if(age==1290){panelRead(-1,"infinite_panel_native_sentinel");
                ((appeng.me.service.PathingService)node(0).getGrid().getPathingService()).setForcedChannelMode(ChannelMode.DEFAULT);
                receiverDetach();radioPrepare(true);}
            if(age==1320){if(!waitRadio("ordinary_cross_chunk_ready",0))return;radioPlace();}
            if(age==1340){if(!waitRadio("ordinary_cross_node_ready",1))return;
                var rx=(appeng.me.helpers.IGridConnectedBlockEntity)radioLevel.getBlockEntity(RADIO);rx.setOwner(server.getPlayerList().getPlayers().getFirst());
                tuneReceiver(frequency);}
            if(age==1460){
                disconnected("ordinary_matching_frequency_cross_dimension_refused",frequency);
                l.setBlockAndUpdate(ends[0].west(),AEBlocks.CONTROLLER.block().defaultBlockState());}
            if(age==1540){
                var g=node(0).getGrid();
                if(supportedPanel())check("panel_delegate_on_foreign_controller",g.getPathingService().getControllerState()==ControllerState.CONTROLLER_CONFLICT && HubNetwork.class.getMethod("wirelessPanelMaximum",IGrid.class).invoke(null,g)==null);
                radioClean();finish(null);}

        }catch(Throwable t){finish(t);}
    }
    static final List<IManagedGridNode> radioLoads=new ArrayList<>();static ServerLevel radioLevel;
    static final BlockPos RADIO=new BlockPos(137,185,42);
    static int frequency=-1;static Object manager;static boolean radioTicket;
    static Block addonBlock(String id){
        return BuiltInRegistries.BLOCK.stream().filter(b->BuiltInRegistries.BLOCK.getKey(b).toString().equals("ae2lt:"+id)).findFirst().orElseThrow();
    }
    static final List<int[]> radioTickets=new ArrayList<>();
    static int readyWait;
    static boolean supportedPanel(){
        try{HubNetwork.class.getMethod("wirelessPanelMaximum",IGrid.class);return true;}
        catch(NoSuchMethodException old){return false;}
    }
    static boolean waitRadio(String label,int state){
        var tx=server.overworld().getBlockEntity(A.offset(3,3,3));
        var raw=radioLevel.getBlockEntity(RADIO);
        var rx=raw instanceof appeng.me.helpers.IGridConnectedBlockEntity h?h.getMainNode().getNode():null;
        var txn=tx instanceof appeng.me.helpers.IGridConnectedBlockEntity h?h.getMainNode().getNode():null;
        boolean ticking=appeng.util.Platform.areBlockEntitiesTicking(radioLevel,RADIO);
        boolean connected=rx!=null && txn!=null && rx.getGrid()==txn.getGrid() && txn.getGrid()==node(0).getGrid();
        var d=new LinkedHashMap<String,Object>();d.put("dimension",radioLevel.dimension().toString());
        d.put("chunkLoaded",radioLevel.hasChunkAt(RADIO));d.put("blockEntitiesTicking",ticking);
        d.put("be",raw==null?"null":raw.getClass().getName());d.put("beRemoved",raw!=null&&raw.isRemoved());
        d.put("receiverNodeReady",rx!=null);d.put("transmitterNodeReady",txn!=null);d.put("connected",connected);
        d.put("waitTicks",readyWait);results.put(label,d);
        if(ticking && (state==0 || rx!=null&&txn!=null && (state==1 || connected))){readyWait=0;return true;}
        if(++readyWait>400)throw new AssertionError(label+" readiness timeout: "+d);
        --age;return false;
    }
    static void radioPrepare(boolean crossDimension){
        radioLevel=crossDimension?server.getLevel(net.minecraft.world.level.Level.NETHER):server.overworld();
        if(radioLevel==null)throw new AssertionError("No destination dimension for radio test");
        int cx=RADIO.getX()>>4,cz=RADIO.getZ()>>4;
        for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++){
            if(radioLevel.setChunkForced(x,z,true))radioTickets.add(new int[]{x,z});
            radioLevel.getChunk(x,z);
        }
    }
    static void radioPlace(){
        var b=addonBlock("wireless_receiver");
        if(!radioLevel.setBlockAndUpdate(RADIO,b.defaultBlockState()) || radioLevel.getBlockState(RADIO).getBlock()!=b)
            throw new AssertionError("Failed to place genuine receiver at "+RADIO);
    }
    static void radioBind(boolean crossDimension)throws Exception{
        var player=server.getPlayerList().getPlayers().getFirst();
        var m=Class.forName("com.moakiee.ae2lt.grid.WirelessFrequencyManager");
        var sc=Class.forName("com.moakiee.ae2lt.grid.FrequencySecurityLevel");
        manager=m.getMethod("get").invoke(null);
        var freq=m.getMethod("createFrequency",ServerPlayer.class,String.class,int.class,sc,String.class).invoke(manager,player,
            crossDimension?"hub-qa-advanced":"hub-qa-normal",0x6688dd,sc.getField("PRIVATE").get(null),"");
        frequency=((Number)freq.getClass().getMethod("getId").invoke(freq)).intValue();
        var tx=server.overworld().getBlockEntity(A.offset(3,3,3));
        if(tx instanceof appeng.me.helpers.IGridConnectedBlockEntity t)t.setOwner(player);
        if(radioLevel.getBlockEntity(RADIO) instanceof appeng.me.helpers.IGridConnectedBlockEntity r)r.setOwner(player);
        tx.getClass().getMethod("setFrequency",int.class).invoke(tx,frequency);
        var rx=radioLevel.getBlockEntity(RADIO);
        var binding=rx.getClass().getMethod("getFrequencyBinding").invoke(rx);
        binding.getClass().getMethod("setFrequency",int.class).invoke(binding,frequency);
    }
    static int wrongFrequency=-1;
    static int createFrequency(String name)throws Exception{
        var m=Class.forName("com.moakiee.ae2lt.grid.WirelessFrequencyManager");
        var sc=Class.forName("com.moakiee.ae2lt.grid.FrequencySecurityLevel");
        manager=m.getMethod("get").invoke(null);
        var f=m.getMethod("createFrequency",ServerPlayer.class,String.class,int.class,sc,String.class).invoke(manager,
                server.getPlayerList().getPlayers().getFirst(),name,0x6688dd,sc.getField("PRIVATE").get(null),"");
        return ((Number)f.getClass().getMethod("getId").invoke(f)).intValue();
    }
    static Object binding()throws Exception{
        var rx=radioLevel.getBlockEntity(RADIO);
        return rx.getClass().getMethod("getFrequencyBinding").invoke(rx);
    }
    static void tuneReceiver(int id)throws Exception{
        var b=binding();b.getClass().getMethod("setFrequency",int.class).invoke(b,id);
    }
    static void combined(String key){
        var rx=((appeng.me.helpers.IGridConnectedBlockEntity)radioLevel.getBlockEntity(RADIO)).getMainNode().getNode();
        var g=node(0).getGrid();var service=g.getPathingService();
        int cap=HubNetwork.source(g).capacity(g);
        int wired=(int)loads.stream().filter(i->i.node.isActive()).count(), radio=(int)radioLoads.stream().filter(IManagedGridNode::isActive).count();
        int rxCost=rx.hasFlag(GridFlags.REQUIRE_CHANNEL)?1:0;
        int offered=232+radioLoads.size()+1+rxCost;
        var tx=((appeng.me.helpers.IGridConnectedBlockEntity)server.overworld().getBlockEntity(A.offset(3,3,3))).getMainNode().getNode();
        var edge=rx.getConnections().stream().filter(c->!c.isInWorld() && c.getOtherSide(rx)==tx).findFirst().orElseThrow();
        results.put(key,Map.of("totalNativeUsed",service.getUsedChannels(),"capacity",cap,"wiredExternal",wired,"wirelessExternal",radio,"edgeCarried",edge.getUsedChannels(),"trunkCharge",1,"receiverCharge",rxCost));
        check(key+"_not_two_pools",rx.getGrid()==g && wired>0&&radio>0 && service.getUsedChannels()==Math.min(offered,cap)
                && service.getUsedChannels()==wired+radio+1+rxCost && edge.getUsedChannels()==radio+rxCost);
    }
    static void disconnected(String key,int id)throws Exception{
        var b=binding();int selected=((Number)b.getClass().getMethod("getFrequencyId").invoke(b)).intValue();
        var rx=((appeng.me.helpers.IGridConnectedBlockEntity)radioLevel.getBlockEntity(RADIO)).getMainNode().getNode();
        var tx=((appeng.me.helpers.IGridConnectedBlockEntity)server.overworld().getBlockEntity(A.offset(3,3,3))).getMainNode().getNode();
        boolean linked=(boolean)b.getClass().getMethod("isConnected").invoke(b);
        boolean edge=rx.getConnections().stream().anyMatch(c->!c.isInWorld() && c.getOtherSide(rx)==tx);
        long live=radioLoads.stream().filter(IManagedGridNode::isActive).count();
        results.put(key,Map.of("chosenFrequency",selected,"attemptedFrequency",id,"nativeConnected",linked,"nativeEdge",edge,"sameGrid",rx.getGrid()==tx.getGrid(),"radioActive",live));
        check(key+"_no_leak",selected==id && !linked&&!edge&&rx.getGrid()!=tx.getGrid()&&live==0);
    }
    static void addWired(ServerLevel l){
        for(int i=0;i<8;i++)for(int n=0;n<40;n++){
            var ld=GridHelper.createManagedNode(new Object(),(o,gn)->{}).setFlags(GridFlags.REQUIRE_CHANNEL).setInWorldNode(false).setIdlePowerUsage(0);
            ld.create(l,ends[i]);loads.add(new Load(ld,i));GridHelper.createConnection(node(i),ld.getNode());
        }
    }

    static void radioAttach(){radioAttach(48);}
    static void radioAttach(int count){
        var rx=(appeng.me.helpers.IGridConnectedBlockEntity)radioLevel.getBlockEntity(RADIO);
        for(int n=0;n<count;n++){
            var ld=GridHelper.createManagedNode(new Object(),(o,gn)->{}).setInWorldNode(false).setFlags(GridFlags.REQUIRE_CHANNEL).setIdlePowerUsage(0);
            ld.create(radioLevel,RADIO);radioLoads.add(ld);GridHelper.createConnection(rx.getMainNode().getNode(),ld.getNode());
        }
    }
    static void radioRead(boolean advanced){
        var rx=((appeng.me.helpers.IGridConnectedBlockEntity)radioLevel.getBlockEntity(RADIO)).getMainNode().getNode();
        var tx=((appeng.me.helpers.IGridConnectedBlockEntity)server.overworld().getBlockEntity(A.offset(3,3,3))).getMainNode().getNode();
        var e=rx.getConnections().stream().filter(c->!c.isInWorld() && c.getOtherSide(rx)==tx).findFirst().orElseThrow();
        long ac=radioLoads.stream().filter(IManagedGridNode::isActive).count();
        String key=advanced?"advanced_cross_dimension":"ordinary_same_dimension";
        results.put(key,Map.of("rxActiveLoads",ac,"linkUsed",e.getUsedChannels(),"receiverRequires",rx.hasFlag(GridFlags.REQUIRE_CHANNEL),
                "nativeWirelessEdge",true,"sameGrid",rx.getGrid()==node(0).getGrid()));
        check(key+"_actual_native_link",rx.getGrid()==node(0).getGrid() && (advanced?ac==48 && e.getUsedChannels()>=48:ac==(rx.hasFlag(GridFlags.REQUIRE_CHANNEL)?31:32) && e.getUsedChannels()==32));
    }
    private static void panelRead(int expected,String key)throws Exception{
        if(!supportedPanel()){results.put(key+"_unsupported","frozen production predates wirelessPanelMaximum; no panel pass claimed");return;}
        var l=server.overworld();var tx=l.getBlockEntity(A.offset(3,3,3));
        var rx=radioLevel.getBlockEntity(RADIO);var binding=rx.getClass().getMethod("getFrequencyBinding").invoke(rx);
        int tm=((Number)tx.getClass().getMethod("getGridMaxChannels").invoke(tx)).intValue();
        int rm=((Number)binding.getClass().getMethod("getGridMaxChannels").invoke(binding)).intValue();
        results.put(key,Map.of("transmitterPanel",tm,"receiverPanel",rm,"expected",expected));
        check(key+"_both_actual_panel_getters",tm==expected && rm==expected);
    }
    static void receiverDetach()throws Exception{
        for(var n:radioLoads)n.destroy();radioLoads.clear();
        if(radioLevel!=null){
            radioLevel.removeBlock(RADIO,false);for(var c:radioTickets)radioLevel.setChunkForced(c[0],c[1],false);radioTickets.clear();
            radioLevel=null;radioTicket=false;
        }
    }
    static void radioClean()throws Exception{receiverDetach();
        if(wrongFrequency>=0 && manager!=null){manager.getClass().getMethod("deleteFrequency",int.class,MinecraftServer.class).invoke(manager,wrongFrequency,server);wrongFrequency=-1;}
        if(frequency>=0 && manager!=null){
            manager.getClass().getMethod("deleteFrequency",int.class,MinecraftServer.class).invoke(manager,frequency,server);
            frequency=-1;manager=null;
        }
    }

    static void finish(Throwable t){
        if(done)return;done=true;results.put("ticks",age);results.put("passed",t==null);
        if(t!=null){results.put("error",t.toString());var sw=new java.io.StringWriter();t.printStackTrace(new java.io.PrintWriter(sw));results.put("stack",sw.toString());}
        try{
            try { radioClean(); } catch(Exception cleanup) {results.put("radio_cleanup",cleanup.toString());}
            var l=server.overworld();for(var x:loads)x.node.destroy();loads.clear();
            for(var c:tickets)l.setChunkForced(c[0],c[1],false);
            Files.createDirectories(output);Files.writeString(output.resolve("channel-saturation.json"),new GsonBuilder().setPrettyPrinting().create().toJson(results));
        }catch(Exception err){err.printStackTrace();}
    }
}