package com.example.ae2hubprobe;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Future;
import com.google.gson.GsonBuilder;
import appeng.api.config.*;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.*;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.*;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.me.helpers.IGridConnectedBlockEntity;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Tests physical addon implementations, not a mock of a similarly named block. */
public final class HubAddonProviderProbe {
    private static final BlockPos A=new BlockPos(132,226,8),P=A.offset(1,1,1),M=A.offset(3,3,3);
    private static Block block(String id){return BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(id));}
    private static boolean present(String id){return BuiltInRegistries.BLOCK.containsKey(net.minecraft.resources.Identifier.parse(id));}
    private record Step(String key,String provider,String machine,boolean lock){}
    private static final List<Step> queue=new ArrayList<>();
    private static final Map<String,Object> result=new LinkedHashMap<>();
    private static MinecraftServer server;private static Path dir;private static volatile boolean done;
    private static boolean ticket;private static int step,phase,ticks,stockTick,replans;private static Future<ICraftingPlan> plan;
    public static boolean finished(){return done;}
    public static void start(MinecraftServer s,Path path){
        if(!s.isSameThread()){s.execute(()->start(s,path));return;}
        if(server!=null)return;server=s;dir=path;
        try{
           for(var stage:List.of(new Step("extended","extendedae:ex_pattern_provider","extendedae:ex_molecular_assembler",true),
                   new Step("overloaded","ae2lt:overloaded_pattern_provider","ae2:molecular_assembler",false),
                   new Step("extended_overloaded","ae2lt:extended_overloaded_pattern_provider","ae2:molecular_assembler",false),
                   new Step("crystal_self_assembly","ae2:pattern_provider","ae2cs:meteorite_pattern_provider",false),new Step("looptech_ripper","ae2:pattern_provider","ae2lpt:crafting_ripper",false))){
               if(!System.getProperty("ae2lpt.qa.craftingCase","all").equals("all") && !stage.key.equals(System.getProperty("ae2lpt.qa.craftingCase")))continue;
               if(present(stage.provider)&&present(stage.machine))queue.add(stage);else result.put(stage.key,"SKIPPED: addon target not installed");
           }
           if(queue.isEmpty()){finish(null);return;}
           var l=s.overworld();ticket=l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);l.getChunk(A);
           for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
              int f=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
              var b=f>=2?ModBlocks.HUB_FRAME.get():f==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
              l.setBlockAndUpdate(A.offset(x,y,z),b.defaultBlockState());
           }
           var drivePos=A.offset(2,2,1);
           l.setBlockAndUpdate(drivePos,AEBlocks.DRIVE.block().defaultBlockState());
           ((DriveBlockEntity)l.getBlockEntity(drivePos)).getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
           l.setBlockAndUpdate(A.offset(1,2,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
           l.setBlockAndUpdate(A.offset(2,3,1),AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
           install();NeoForge.EVENT_BUS.addListener(HubAddonProviderProbe::tick);
        }catch(Throwable t){finish(t);}
    }
    private static void install(){
        var a=queue.get(step);var l=server.overworld();
        // Ambient inventory from a previous completed fixture isn't retained in a new case.
        l.setBlockAndUpdate(P,Blocks.AIR.defaultBlockState());l.setBlockAndUpdate(M,Blocks.AIR.defaultBlockState());
        l.setBlockAndUpdate(P,block(a.provider).defaultBlockState());l.setBlockAndUpdate(M,block(a.machine).defaultBlockState());
        phase=0;ticks=0;stockTick=-1;replans=0;plan=null;
    }
    private static void check(String name,boolean good){result.put(queue.get(step).key+"."+name,good);if(!good)throw new AssertionError(name);}
    @SuppressWarnings("unchecked")
    private static void tick(ServerTickEvent.Post e) {
       if(done||e.getServer()!=server)return;
       try{
          if(++ticks>450)throw new AssertionError("timeout: "+queue.get(step)+" phase="+phase);
          var l=server.overworld();
          if(ticks<35 || HubStructures.find(l,P)==null || !(l.getBlockEntity(P) instanceof PatternProviderLogicHost source)
               || !(source instanceof IGridConnectedBlockEntity be) || !be.getMainNode().isActive())return;
          var grid=be.getMainNode().getGrid();var storage=grid.getStorageService().getInventory();
          var log=AEItemKey.of(Items.OAK_LOG);var plank=AEItemKey.of(Items.OAK_PLANKS);var action=IActionSource.ofMachine(be);
          if(phase==0){
              var h=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,net.minecraft.resources.Identifier.parse("minecraft:oak_planks"))).orElseThrow();
              var input=new ItemStack[9];Arrays.fill(input,ItemStack.EMPTY);input[0]=new ItemStack(Items.OAK_LOG);
              var pattern=PatternDetailsHelper.encodeCraftingPattern(h,input,new ItemStack(Items.OAK_PLANKS,4),false,false);
              var inv=source.getLogic().getPatternInv();check("provider_real_inventory",inv.size()>0&&inv.insertItem(0,pattern,false).isEmpty());
              check("terminal_auto_upload_search_key",source.getTerminalGroup().name().getString().contains("crafting"));
              if(queue.get(step).key.equals("looptech_ripper"))source.getLogic().getConfigManager().putSetting(Settings.LOCK_CRAFTING_MODE,LockCraftingMode.LOCK_UNTIL_PULSE);
              if(queue.get(step).lock)source.getLogic().getConfigManager().putSetting(Settings.LOCK_CRAFTING_MODE,LockCraftingMode.LOCK_UNTIL_RESULT);
              check("empty_initial_result",storage.getAvailableStacks().get(plank)==0);
              phase=1;return;
          }
          if(phase==1){
              if(grid.getCraftingService().getCraftingFor(plank).isEmpty() || grid.getCraftingService().getCpus().isEmpty())return;
              check("one_real_log",storage.insert(log,1,Actionable.MODULATE,action)==1);
              stockTick=ticks;phase=11;return;
          }
          if(phase==11){
              // Removal/reformation detaches and remounts the physical drive. Never reserve a second log:
              // wait for its accepted insert + pattern catalog to be visible together on the current grid.
              result.put(queue.get(step).key+".latest_snapshot_log",storage.getAvailableStacks().get(log));
              result.put(queue.get(step).key+".latest_recipes",grid.getCraftingService().getCraftingFor(plank).size());
              if(ticks-stockTick<20 || storage.getAvailableStacks().get(log)!=1 || grid.getCraftingService().getCraftingFor(plank).isEmpty())return;
              result.put(queue.get(step).key+".preplan.stock",storage.getAvailableStacks().get(log));
              result.put(queue.get(step).key+".preplan.recipes",grid.getCraftingService().getCraftingFor(plank).size());
              plan=grid.getCraftingService().beginCraftingCalculation(l,()->action,plank,4,CalculationStrategy.REPORT_MISSING_ITEMS);
              phase=2;return;
          }
          if(phase==2 && plan.isDone()){
              var actual=plan.get();
              result.put(queue.get(step).key+".plan.simulation",actual.simulation());
              result.put(queue.get(step).key+".plan.missing",actual.missingItems().keySet().stream().map(k->k+"="+actual.missingItems().get(k)).toList());
              result.put(queue.get(step).key+".plan.patterns",actual.patternTimes().size());
              if((actual.simulation()||!actual.missingItems().isEmpty()) && replans==0){
                  result.put(queue.get(step).key+".first_transient_missing",result.get(queue.get(step).key+".plan.missing"));
                  replans++;stockTick=ticks;phase=11;return;
              }
              check("real_plan",!actual.simulation()&&actual.missingItems().isEmpty());
              check("real_submission",grid.getCraftingService().submitJob(actual,null,null,false,action).successful());
              phase=3;return;
          }
          if(phase==3 && storage.getAvailableStacks().get(plank)>=4){
              check("exact_1_to_4",storage.getAvailableStacks().get(plank)==4&&storage.getAvailableStacks().get(log)==0);
              if(queue.get(step).key.equals("looptech_ripper"))check("borrowed_provider_pulse_lock_preserved",source.getLogic().getCraftingLockedReason()==LockCraftingMode.LOCK_UNTIL_PULSE);
              if(queue.get(step).lock)check("native_return_unlocked",source.getLogic().getCraftingLockedReason()==LockCraftingMode.NONE);
              check("returned_via_me",storage.extract(plank,4,Actionable.MODULATE,action)==4);
              result.put(queue.get(step).key+".ticks",ticks);
              if(++step==queue.size())finish(null);else install();
          }
       }catch(Throwable t){finish(t);}
    }
    private static void finish(Throwable t){
       if(done)return;result.put("completed_cases",step);result.put("passed",t==null&&!queue.isEmpty());
       if(t!=null){result.put("failure",t.toString());t.printStackTrace();}
       try{Files.createDirectories(dir);Files.writeString(dir.resolve("hub-addon-providers.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));}
       catch(Exception ex){ex.printStackTrace();}finally{if(ticket)server.overworld().setChunkForced(A.getX()>>4,A.getZ()>>4,false);done=true;}
    }
}

