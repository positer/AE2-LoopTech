package com.example.ae2hubprobe;
import appeng.api.networking.*;
import appeng.api.networking.security.IActionSource;
import appeng.api.config.Actionable;
import appeng.api.stacks.*;
import appeng.blockentity.misc.InterfaceBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.*;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import com.google.gson.GsonBuilder;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;import java.util.*;
/** Additional real single-block network members. This is not proof of every machine-specific recipe. */
public final class HubLightningSingleMembersProbe {
 static final BlockPos A=new BlockPos(306,212,80),drive=A.offset(2,1,1),ifpos=A.offset(1,3,1);
 static final AEItemKey oak=AEItemKey.of(Items.OAK_LOG);
 static final Map<String,BlockPos> placements=new LinkedHashMap<>();static final Map<String,Object> facts=new LinkedHashMap<>();
 static final String[] ids={"overloaded_interface","overloaded_pattern_provider","wireless_receiver","extended_overloaded_pattern_provider","pigmee_pattern_provider","pigmee_molecular_assembler","pigmee_mentalmath_unit","overloaded_io_port","overloaded_power_supply"};
 static MinecraftServer server;static ServerLevel l;static Path out;static int age,phase;static boolean forced,done;
 static InterfaceBlockEntity iface;static DriveBlockEntity store;
 static Block block(String name){return BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ae2lt",name));}
 public static void start(MinecraftServer s,Path dest){
  if(!s.isSameThread()){s.execute(()->start(s,dest));return;}server=s;l=s.overworld();out=dest;try{
   forced=l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);l.getChunkAt(A);
   for(int x=0;x<9;x++)for(int y=0;y<9;y++)for(int z=0;z<9;z++){int f=(x==0||x==8?1:0)+(y==0||y==8?1:0)+(z==0||z==8?1:0);l.setBlockAndUpdate(A.offset(x,y,z),(f>=2?ModBlocks.HUB_FRAME.get():f==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get()).defaultBlockState());}
   l.setBlockAndUpdate(A.offset(1,1,1),AEBlocks.CONTROLLER.block().defaultBlockState());l.setBlockAndUpdate(A.offset(3,1,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());l.setBlockAndUpdate(drive,AEBlocks.DRIVE.block().defaultBlockState());
   store=(DriveBlockEntity)l.getBlockEntity(drive);store.getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
   int i=0;for(String id:ids){Block b=block(id);if(b==null||b==Blocks.AIR)throw new AssertionError("specified registered block absent: "+id);
    var pos=A.offset(1+(i%4)*2,3,1+(i/4)*2);l.setBlockAndUpdate(pos,b.defaultBlockState());placements.put(id,pos);i++;}
   iface=(InterfaceBlockEntity)l.getBlockEntity(ifpos);NeoForge.EVENT_BUS.addListener(HubLightningSingleMembersProbe::tick);
  }catch(Throwable t){end(t);}
 }
 static void tick(ServerTickEvent.Post e){
  if(done||e.getServer()!=server)return;if(++age>800){end(new AssertionError("timeout phase "+phase+" age "+age));return;}
  try{
   if(phase==0){if(age<110)return;var h=HubStructures.find(l,A);if(h==null)return;var g=HubNetwork.grid(l,h);
    if(g==null||g.getPathingService().isNetworkBooting()||!g.getEnergyService().isNetworkPowered())return;
    var status=new LinkedHashMap<String,String>();boolean ok=true;
    for(var entry:placements.entrySet()){var be=l.getBlockEntity(entry.getValue());IGridNode n=be instanceof appeng.me.helpers.IGridConnectedBlockEntity c?c.getMainNode().getNode():null;
     boolean bound=n!=null&&n.getGrid()==g&&n.isActive()&&!n.hasFlag(GridFlags.REQUIRE_CHANNEL)&&HubNetwork.memberPool(n)==HubNetwork.source(g);
     status.put(entry.getKey(),(be==null?"null":be.getClass().getSimpleName())+":"+bound);ok &= bound;}
    facts.put("actualNativeMembers",status);if(!ok)return;facts.put("nativeChannelCost",g.getPathingService().getUsedChannels());if(g.getPathingService().getUsedChannels()!=1)throw new AssertionError("member charged extra");
    var inv=g.getStorageService().getInventory();if(inv.insert(oak,12,Actionable.MODULATE,IActionSource.ofMachine(iface))!=12)throw new AssertionError("no ME storage for initial 12 logs");var logic=iface.getInterfaceLogic();
    proxy=logic.getClass().getMethod("getProxiedStorage").invoke(logic);
    facts.put("nativeProxy",proxy.getClass().getName());
    phase++;
   }else if(phase==1){
    if(networkAmount()!=12)return;
    long moved=proxy("proxyExtract",5);
    facts.put("nativeProxyExtracted",moved);facts.put("remainingBeforeBreak",networkAmount());
    if(moved!=5||networkAmount()!=7)throw new AssertionError("overloaded proxy extract balance");
    l.setBlockAndUpdate(A,Blocks.AIR.defaultBlockState());phase++;
   }else if(phase==2){
    if(HubStructures.find(l,A)!=null)return;
    var wasDetached=HubNetwork.memberPool(iface.getMainNode().getNode())==null;
    long whileDetached=proxy("proxyExtract",1);
    facts.put("externalInventoryAccessWhileDetached",whileDetached);
    if(iface!=l.getBlockEntity(ifpos)||!wasDetached||whileDetached!=0)throw new AssertionError("detached interface could access old grid");
    l.setBlockAndUpdate(A,ModBlocks.HUB_FRAME.get().defaultBlockState());phase++;
   }else if(phase==3){
    if(HubStructures.find(l,A)==null||!iface.getMainNode().isActive()||networkAmount()!=7)return;
    long returned=proxy("proxyInsert",5);
    facts.put("nativeProxyReturned",returned);facts.put("finalInventory",networkAmount());
    if(returned!=5||networkAmount()!=12)throw new AssertionError("overloaded proxy reformed balance");
    end(null);
   }
  }catch(Throwable t){end(t);}
 }
 static Object proxy; static long proxy(String method,long count)throws ReflectiveOperationException{return ((Number)proxy.getClass().getMethod(method,AEKey.class,long.class,Actionable.class).invoke(proxy,oak,count,Actionable.MODULATE)).longValue();}
 static long networkAmount(){var g=iface.getMainNode().getGrid();return g==null?-1:g.getStorageService().getInventory().extract(oak,999,Actionable.SIMULATE,IActionSource.ofMachine(iface));}
 static void end(Throwable t){if(done)return;done=true;try{facts.put("passed",t==null);facts.put("ticks",age);if(t!=null)facts.put("error",t.toString());Files.writeString(out.resolve("lightning-single-members.json"),new GsonBuilder().setPrettyPrinting().create().toJson(facts));}catch(Exception ex){ex.printStackTrace();}if(forced)l.setChunkForced(A.getX()>>4,A.getZ()>>4,false);}
 public static boolean finished(){return done;}
}
