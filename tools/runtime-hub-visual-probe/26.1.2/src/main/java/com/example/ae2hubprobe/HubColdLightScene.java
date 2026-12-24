package com.example.ae2hubprobe;
import java.util.*;
import java.nio.file.*;
import java.util.concurrent.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import com.google.gson.GsonBuilder;
/** Cold resume is read-only until all original light and structure evidence is observed.
 * SOURCE is a copy of an already closed isolated QA world with a matching frozen mod.
 * Neither generation of this test accepts an arbitrary player profile or crafts a fresh world. */
final class HubColdLightScene {
    private final MinecraftServer s;private final Path evidence;
    private static final BlockPos O=new BlockPos(526,254,526), MAX=new BlockPos(568,245,526), AUX=new BlockPos(547,254,526);
    private final Map<String,Object> result=new LinkedHashMap<>();
    private CompletableFuture<Map<String,Object>> pending; private BlockState corner;
    private int t,stage,last,pulse; private boolean done;
    HubColdLightScene(MinecraftServer s,Path p){this.s=s;evidence=p;}
    private static boolean flag(Level l,BlockPos p,String id){ var st=l.getBlockState(p);var prop=st.getBlock().getStateDefinition().getProperty(id);return prop!=null&&Boolean.TRUE.equals(st.getValue(prop));}
    private static Map<Integer,Integer> hist(Level l,BlockPos a,int size){var m=new TreeMap<Integer,Integer>();for(var p:BlockPos.betweenClosed(a.offset(1,1,1),a.offset(size-2,size-2,size-2)))m.merge(l.getBrightness(LightLayer.BLOCK,p),1,Integer::sum);return m;}
    private static Map<String,Object> read(Level l){
        if(!l.hasChunkAt(O)||!l.hasChunkAt(MAX.offset(12,12,12))||!l.hasChunkAt(O.offset(5,5,5)))return Map.of();
        var a=new LinkedHashMap<String,Object>();a.put("main_formed",flag(l,O,"formed"));a.put("controller_online",flag(l,O,"controller_online"));
        a.put("main64",hist(l,O,6));a.put("dismantled1331",hist(l,MAX,13));a.put("max_corner_missing",l.isEmptyBlock(MAX.offset(12,12,12)));
        a.put("ore",l.getBrightness(LightLayer.BLOCK,AUX.offset(1,1,1)));return a;
    }
    private boolean good(Map<String,Object> m,boolean formed){return Boolean.valueOf(formed).equals(m.get("main_formed"))&&Boolean.FALSE.equals(m.get("controller_online"))
        &&Map.of(formed?15:0,64).equals(m.get("main64"))&&Map.of(0,1331).equals(m.get("dismantled1331"))
        &&Boolean.TRUE.equals(m.get("max_corner_missing"))&&Integer.valueOf(9).equals(m.get("ore"));}
    void tick(Minecraft mc){
        if(done)return;
        try{
            if(++t-last>610)throw new AssertionError("Timeout in stage "+stage+"; last "+result.get("last"));
            if(t-pulse<10)return;
            if(pending==null){pending=s.submit(()->read(s.overworld()));return;}
            if(!pending.isDone())return;
            var st=pending.join();pending=null;var client=read(mc.level);pulse=t;var pair=Map.of("client",client,"server",st);
            result.put("last",pair);
            if(!good(client,stage!=1)||!good(st,stage!=1))return;
            result.put(new String[]{"reopened_from_disk","true_break_in_copy","true_reform_in_copy"}[stage],pair);
            var p=O.offset(5,5,5);
            if(stage==0)s.execute(()->{var l=s.overworld();corner=l.getBlockState(p);l.removeBlock(p,false);});
            if(stage==1)s.execute(()->{var l=s.overworld();l.setBlockAndUpdate(p,corner);});
            if(++stage==3){finish(mc,null);return;}last=t;
        }catch(Throwable ex){finish(mc,ex);}
    }
    private void finish(Minecraft mc,Throwable failure){
        done=true;result.put("passed",failure==null);result.put("client_ticks",t);
        if(failure!=null)result.put("error",failure.toString());
        try{Files.writeString(evidence.resolve("hub-light-restart.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));}
        catch(Exception e){throw new RuntimeException(e);}finally{mc.stop();}
    }
}
