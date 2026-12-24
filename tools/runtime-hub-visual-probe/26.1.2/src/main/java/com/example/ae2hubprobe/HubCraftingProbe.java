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
import appeng.blockentity.crafting.*;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.*;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Disposable integrated-server fixture. No injected output or mocked planner. */
public final class HubCraftingProbe {
    private static final BlockPos A=new BlockPos(116,232,8),P=A.offset(1,1,1),Q=A.offset(1,1,2),
            SLOW=A.offset(3,1,1),FAST=A.offset(3,3,3),DRIVE=A.offset(2,2,1);
    private static final Map<String,Object> report=new LinkedHashMap<>();
    private static MinecraftServer server;private static Path dir;private static volatile boolean done;
    private static int tick,phase; private static boolean ticket;
    private static Future<ICraftingPlan> future;
    public static boolean finished(){return done;}
    public static void start(MinecraftServer s,Path path) {
        if(!s.isSameThread()){s.execute(()->start(s,path));return;}
        if(server!=null)return;server=s;dir=path;
        try {
            var l=s.overworld();ticket=l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);l.getChunk(A);
            for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
                int f=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
                var b=f>=2?ModBlocks.HUB_FRAME.get():f==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
                l.setBlockAndUpdate(A.offset(x,y,z),b.defaultBlockState());
            }
            for(var p:List.of(P,Q))l.setBlockAndUpdate(p,AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
            for(var p:List.of(SLOW,FAST))l.setBlockAndUpdate(p,AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
            l.setBlockAndUpdate(DRIVE,AEBlocks.DRIVE.block().defaultBlockState());
            l.setBlockAndUpdate(A.offset(1,2,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            l.setBlockAndUpdate(A.offset(2,3,1),AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
            var drive=(DriveBlockEntity)l.getBlockEntity(DRIVE);
            drive.getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
            ((MolecularAssemblerBlockEntity)l.getBlockEntity(FAST)).getUpgrades().setItemDirect(0,AEItems.SPEED_CARD.stack());
            NeoForge.EVENT_BUS.addListener(HubCraftingProbe::step);
        } catch(Throwable t) {finish(t);}
    }
    private static void check(String key,boolean value){report.put(key,value);if(!value)throw new AssertionError(key);}
    @SuppressWarnings("unchecked")
    private static void step(ServerTickEvent.Post e) {
        if(done||e.getServer()!=server)return;
        try {
            var l=server.overworld();if(++tick>650)throw new AssertionError("timeout in phase "+phase);
            var p=(PatternProviderBlockEntity)l.getBlockEntity(P);var q=(PatternProviderBlockEntity)l.getBlockEntity(Q);
            if(tick<50||p==null||HubStructures.find(l,A)==null)return;
            var grid=p.getMainNode().getGrid(); if(grid==null)return;
            var storage=grid.getStorageService().getInventory();var source=IActionSource.ofMachine(p);
            var plank=AEItemKey.of(Items.OAK_PLANKS);var log=AEItemKey.of(Items.OAK_LOG);
            if(phase==0){
                var view=HubCrafting.patternPort(l.getBlockEntity(A));var pp=p.getLogic().getPatternInv();var qq=q.getLogic().getPatternInv();
                check("virtual_sum_of_two_real_providers",view.size()==pp.size()+qq.size()&&pp.size()>0);
                var holder=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,net.minecraft.resources.Identifier.parse("minecraft:oak_planks"))).orElseThrow();
                var inputs=new ItemStack[9];Arrays.fill(inputs,ItemStack.EMPTY);inputs[0]=new ItemStack(Items.OAK_LOG);
                var pat=PatternDetailsHelper.encodeCraftingPattern(holder,inputs,new ItemStack(Items.OAK_PLANKS,4),false,false);
                var bad=PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(log,1)),List.of(new GenericStack(plank,4)));
                check("processing_rejected_not_consumed",!view.insertItem(0,bad,false).isEmpty()&&pp.getStackInSlot(0).isEmpty());
                check("native_provider_rejects_processing",!pp.isItemValid(0,bad));
                check("simulated_upload_no_mutation",view.insertItem(pp.size(),pat,true).isEmpty()&&qq.getStackInSlot(0).isEmpty());
                check("global_slot_maps_to_real_second_provider",view.insertItem(pp.size(),pat,false).isEmpty()&&!qq.getStackInSlot(0).isEmpty()&&pp.getStackInSlot(0).isEmpty());
                phase=1;return;
            }
            if(phase==1){
                if(!q.getMainNode().isActive() || !grid.getCraftingService().getCraftingFor(plank).iterator().hasNext()
                    || grid.getCraftingService().getCpus().isEmpty())return;
                check("one_real_log_and_empty_outputs",storage.getAvailableStacks().get(plank)==0 && storage.insert(log,1,Actionable.MODULATE,source)==1);
                future=grid.getCraftingService().beginCraftingCalculation(l,()->source,plank,4,CalculationStrategy.REPORT_MISSING_ITEMS);
                phase=2;return;
            }
            if(phase==2 && future.isDone()){
                var plan=future.get();check("native_plan_no_missing",!plan.simulation()&&plan.missingItems().isEmpty());
                check("real_cpu_job_submitted",grid.getCraftingService().submitJob(plan,null,null,false,source).successful());
                phase=3;return;
            }
            if(phase==3 && storage.getAvailableStacks().get(plank)>=4){
                check("exact_one_log_to_four_planks",storage.getAvailableStacks().get(log)==0 && storage.getAvailableStacks().get(plank)==4);
                check("faster_nonadjacent_assembler_won",l.getBlockEntity(FAST).getPersistentData().contains(HubCrafting.RETURN_TO)
                    && !l.getBlockEntity(SLOW).getPersistentData().contains(HubCrafting.RETURN_TO));
                finish(null);
            }
        }catch(Throwable t){finish(t);}
    }
    private static void finish(Throwable failure){
        if(done)return;
        report.put("ticks",tick);report.put("phase",phase);report.put("passed",failure==null);
        if(failure!=null){report.put("failure",failure.toString());failure.printStackTrace();}
        try { Files.createDirectories(dir);Files.writeString(dir.resolve("hub-crafting.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report)); }
        catch(Exception ex){throw new RuntimeException(ex);}
        finally{if(ticket)server.overworld().setChunkForced(A.getX()>>4,A.getZ()>>4,false);done=true;}
    }
}

