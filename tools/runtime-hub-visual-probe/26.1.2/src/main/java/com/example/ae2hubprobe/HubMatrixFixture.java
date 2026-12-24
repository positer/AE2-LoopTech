package com.example.ae2hubprobe;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Future;
import com.google.gson.GsonBuilder;
import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.*;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.*;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.addon.HubAddons;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** True EAE Matrix with no Matrix frame/controller and no vanilla molecular assembler. */
public final class HubMatrixFixture {
    static final BlockPos A=new BlockPos(148,224,5), PAT=A.offset(1,1,1), CRA=A.offset(3,3,3),
        SPD=A.offset(1,3,1),P=A.offset(3,1,2), DRIVE=A.offset(2,2,1),GLASS=A.offset(0,2,2);
    static final Map<String,Object> results=new LinkedHashMap<>();
    static MinecraftServer server;static Path dir;static volatile boolean done;static boolean ticket;
    static int tick,phase;static Future<ICraftingPlan> plan;static ItemStack card;
    public static boolean finished(){return done;}
    public static void start(MinecraftServer s,Path path){
        if(!s.isSameThread()){s.execute(()->start(s,path));return;}if(server!=null)return;
        server=s;dir=path;
        if(!ModList.get().isLoaded("extendedae")){results.put("skipped","ExtendedAE not installed in this game");finish(null);return;}
        try{
            var l=s.overworld(); ticket=l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);l.getChunk(A);
            for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
                int n=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
                l.setBlockAndUpdate(A.offset(x,y,z),(n>=2?ModBlocks.HUB_FRAME.get():n==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get()).defaultBlockState());
            }
            Map.of(PAT,"pattern",CRA,"crafter",SPD,"speed").forEach((pos,id)->{
                var blk=BuiltInRegistries.BLOCK.stream().filter(b->BuiltInRegistries.BLOCK.getKey(b).toString().equals("extendedae:assembler_matrix_"+id)).findFirst().orElseThrow();
                l.setBlockAndUpdate(pos,blk.defaultBlockState());
            });
            l.setBlockAndUpdate(A.offset(2,1,3),AEBlocks.CONTROLLER.block().defaultBlockState());
            l.setBlockAndUpdate(P,AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
            l.setBlockAndUpdate(DRIVE,AEBlocks.DRIVE.block().defaultBlockState());
            ((DriveBlockEntity)l.getBlockEntity(DRIVE)).getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
            l.setBlockAndUpdate(A.offset(2,3,1),AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
            l.setBlockAndUpdate(A.offset(1,2,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            NeoForge.EVENT_BUS.addListener(HubMatrixFixture::step);
        }catch(Throwable t){finish(t);}
    }
    static void check(String name,boolean ok){results.put(name,ok);if(!ok)throw new AssertionError(name);}
    @SuppressWarnings("unchecked")
    static void step(ServerTickEvent.Post e){
        if(done||e.getServer()!=server)return;
        try{
            if(++tick>650)throw new AssertionError("timeout in phase "+phase);
            var l=server.overworld();var h=HubStructures.find(l,A);
            var mat=l.getBlockEntity(PAT);
            var p=(PatternProviderBlockEntity)l.getBlockEntity(P);
            if(phase==8){
                if(h!=null)return;
                var count=l.getEntitiesOfClass(ItemEntity.class,new AABB(PAT).inflate(2)).stream().map(ItemEntity::getItem)
                    .filter(it->ItemStack.isSameItemSameComponents(it,card)).mapToInt(ItemStack::getCount).sum();
                check("breaking_pattern_member_dropped_exactly_one_encoded_pattern",count==1);finish(null);return;
            }
            var inv=mat==null?null:(appeng.api.inventories.InternalInventory)mat.getClass().getMethod("getPatternInventory").invoke(mat);
            if(phase==4){
                if(h!=null)return;
                check("removed_shell_preserves_pattern",ItemStack.isSameItemSameComponents(inv.getStackInSlot(0),card));
                check("removed_shell_detached_real_matrix",mat.getClass().getMethod("getCluster").invoke(mat)==null);
                l.setBlockAndUpdate(GLASS,ModBlocks.HUB_GLASS.get().defaultBlockState());phase=5;return;
            }
            if(phase==0){
                results.put("initialHubFormed",h!=null);
                results.put("initialPatternInventory",inv!=null);
                results.put("initialProviderActive",p!=null && p.getMainNode().isActive());
                results.put("initialNativeCluster",mat!=null && mat.getClass().getMethod("getCluster").invoke(mat)!=null);
                results.put("initialMatrixSpeed",h==null?0:HubAddons.matrixSpeed(l,h));
            }
            if(h==null || inv==null || p==null || !p.getMainNode().isActive() || HubAddons.matrixSpeed(l,h)==0)return;
            var g=p.getMainNode().getGrid();var service=g.getCraftingService();var storage=g.getStorageService().getInventory();
            var source=IActionSource.ofMachine(p);var log=AEItemKey.of(Items.OAK_LOG);var plank=AEItemKey.of(Items.OAK_PLANKS);
            if(phase==0){
                check("native_one_speed_core_returns_26_progress",HubAddons.matrixSpeed(l,h)==26);
                var cl=mat.getClass().getMethod("getCluster").invoke(mat);
                check("pattern_crafter_and_speed_share_exact_native_cluster",cl!=null && cl==l.getBlockEntity(CRA).getClass().getMethod("getCluster").invoke(l.getBlockEntity(CRA))
                    && cl==l.getBlockEntity(SPD).getClass().getMethod("getCluster").invoke(l.getBlockEntity(SPD)));
                var holder=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,net.minecraft.resources.Identifier.parse("minecraft:oak_planks"))).orElseThrow();
                var inputs=new ItemStack[9];Arrays.fill(inputs,ItemStack.EMPTY);inputs[0]=new ItemStack(Items.OAK_LOG);
                card=PatternDetailsHelper.encodeCraftingPattern(holder,inputs,new ItemStack(Items.OAK_PLANKS,4),false,false);
                inv.setItemDirect(0,card.copy());phase=1;return;
            }
            if(phase==1||phase==6){
                if(!service.getCraftingFor(plank).iterator().hasNext()||service.getCpus().isEmpty())return;
                if(phase==6 && ((ICraftingProvider)mat).getAvailablePatterns().iterator().hasNext())return;
                check("feed_one_log_phase"+phase,storage.insert(log,1,Actionable.MODULATE,source)==1);
                plan=service.beginCraftingCalculation(l,()->source,plank,4,CalculationStrategy.REPORT_MISSING_ITEMS);
                phase=phase==1?2:60;return;
            }
            if((phase==2||phase==60)&&plan.isDone()){
                var work=plan.get(); check("real_plan_and_cpu_accept_phase"+phase,!work.simulation()&&work.missingItems().isEmpty()
                    && service.submitJob(work,null,null,false,source).successful());
                phase=phase==2?3:7;return;
            }
            if(phase==3 && storage.getAvailableStacks().get(plank)>=4){
                check("matrix_native_pattern_log_to_4",storage.getAvailableStacks().get(plank)==4 && storage.getAvailableStacks().get(log)==0);
                check("remove_first_result_before_second_job",storage.extract(plank,4,Actionable.MODULATE,source)==4);
                l.setBlockAndUpdate(GLASS,Blocks.AIR.defaultBlockState());phase=4;return;
            }
            if(phase==5){
                check("reformed_kept_original_pattern",ItemStack.isSameItemSameComponents(inv.getStackInSlot(0),card));
                inv.setItemDirect(0,ItemStack.EMPTY); p.getLogic().getPatternInv().setItemDirect(0,card.copy());
                phase=6;return;
            }
            if(phase==7 && storage.getAvailableStacks().get(plank)>=4){
                check("ordinary_provider_to_remote_matrix_log_to_4",storage.getAvailableStacks().get(plank)==4 && storage.getAvailableStacks().get(log)==0);
                p.getLogic().getPatternInv().setItemDirect(0,ItemStack.EMPTY);inv.setItemDirect(0,card.copy());
                l.destroyBlock(PAT,true);phase=8;
            }
        }catch(Throwable t){finish(t);}
    }
    static void finish(Throwable failure){
        if(done)return;results.put("phase",phase);results.put("ticks",tick);
        if(!results.containsKey("skipped"))results.put("passed",failure==null);
        if(failure!=null){results.put("error",failure.toString());failure.printStackTrace();}
        try{ Files.createDirectories(dir);Files.writeString(dir.resolve("hub-matrix.json"),new GsonBuilder().setPrettyPrinting().create().toJson(results)); }
        catch(Exception ex){throw new RuntimeException(ex);}
        finally{if(ticket)server.overworld().setChunkForced(A.getX()>>4,A.getZ()>>4,false);done=true;}
    }
}
