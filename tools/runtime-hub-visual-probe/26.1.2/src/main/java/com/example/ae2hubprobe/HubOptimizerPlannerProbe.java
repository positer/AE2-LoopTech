package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.*;
import appeng.api.networking.pathing.ControllerState;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.*;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.block.SupercomputingCraftingOptimizerInterfaceBlockEntity;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import com.example.ae2lightoptimizer.integration.CraftingExecutionSchedule;
import com.example.ae2lightoptimizer.integration.ScheduledCraftingPlan;
import com.google.gson.GsonBuilder;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Real optimizer takeover paired against a geometrically identical, isolated AE2 network. */
public final class HubOptimizerPlannerProbe {
    private static final long LOGS=4, PLANKS=16;
    private static final Map<String,Object> result=new LinkedHashMap<>();
    private static final List<Trial> trials=List.of(new Trial("optimizer_present",new BlockPos(196,210,36),true),
        new Trial("optimizer_absent",new BlockPos(228,210,36),false));
    private static final class Trial {
        final String name; final BlockPos anchor, provider, assembler, drive, optimizer; final boolean expectOptimizer;
        final Map<String,Object> checks=new LinkedHashMap<>();
        boolean forced; int stage, stockAt; Future<ICraftingPlan> plan;
        Trial(String name,BlockPos a,boolean expectOptimizer){
            this.name=name;anchor=a;this.expectOptimizer=expectOptimizer;
            provider=a.offset(1,1,1);assembler=a.offset(3,3,3);drive=a.offset(2,2,1);optimizer=a.offset(3,1,3);
        }
        void check(String label,boolean pass){checks.put(label,pass);if(!pass)throw new AssertionError(name+"."+label);}
    }
    private static MinecraftServer server;private static Path dir;private static volatile boolean done;
    private static int ticks;
    private static final AEItemKey OAK=AEItemKey.of(Items.OAK_LOG), PLANK=AEItemKey.of(Items.OAK_PLANKS);
    public static boolean finished(){return done;}
    public static void start(MinecraftServer s,Path path){
        if(!s.isSameThread()){s.execute(()->start(s,path));return;}
        if(server!=null)return;
        server=s;dir=path;
        try{
            for(var c:trials)setup(s.overworld(),c);
            NeoForge.EVENT_BUS.addListener(HubOptimizerPlannerProbe::tick);
        }catch(Throwable t){finish(t);}
    }
    private static void setup(ServerLevel l,Trial c){
        result.put(c.name,c.checks);
        c.forced=l.setChunkForced(c.anchor.getX()>>4,c.anchor.getZ()>>4,true);l.getChunk(c.anchor);
        if(!c.forced)throw new IllegalStateException("fixture chunk already forced");
        var a=c.anchor;
        for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
            int n=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
            l.setBlockAndUpdate(a.offset(x,y,z),(n>=2?ModBlocks.HUB_FRAME.get():n==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get()).defaultBlockState());
        }
        l.setBlockAndUpdate(c.provider,AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        l.setBlockAndUpdate(c.assembler,AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
        l.setBlockAndUpdate(c.drive,AEBlocks.DRIVE.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(1,2,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(2,3,1),AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
        l.setBlockAndUpdate(a.offset(2,2,2),AEBlocks.CONTROLLER.block().defaultBlockState());
        if(c.expectOptimizer)l.setBlockAndUpdate(c.optimizer,ModBlocks.SUPERCOMPUTING_CRAFTING_OPTIMIZER_INTERFACE.get().defaultBlockState());
        ((DriveBlockEntity)l.getBlockEntity(c.drive)).getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
    }
    private static void tick(ServerTickEvent.Post e){
        if(done||server!=e.getServer())return;
        try{
            if(++ticks>650)throw new AssertionError("timeout, optimized phase "+trials.get(0).stage+", native phase "+trials.get(1).stage);
            if(ticks<45)return;
            for(var c:trials)advance(server.overworld(),c);
            if(trials.stream().allMatch(c->c.stage==4)){
                var a=trials.get(0);var b=trials.get(1);
                boolean equal=Objects.equals(a.checks.get("native_used_channels"),b.checks.get("native_used_channels"));
                result.put("same_channel_cost_with_or_without_internal_optimizer",equal);
                if(!equal)throw new AssertionError("optimizer consumed an extra channel");
                finish(null);
            }
        } catch(Throwable t){finish(t);}
    }
    @SuppressWarnings("unchecked")
    private static void advance(ServerLevel l, Trial c)throws Exception {
        if(c.stage==4)return;
        var hub=HubStructures.find(l,c.anchor);
        var p=(PatternProviderBlockEntity)l.getBlockEntity(c.provider);
        if(hub==null || p==null || !p.getMainNode().isActive())return;
        var grid=p.getMainNode().getGrid();
        if(grid==null)return;
        var service=grid.getCraftingService();
        var storage=grid.getStorageService().getInventory();
        var source=IActionSource.ofMachine(p);
        if(c.stage==0){
            if(grid.getPathingService().getControllerState()!=ControllerState.CONTROLLER_ONLINE
                    || service.getCpus().isEmpty())return;
            c.check("formed_with_real_controller_and_native_cpu",hub.contains(c.anchor.offset(2,2,2)) && grid.getPathingService().getControllerState()==ControllerState.CONTROLLER_ONLINE);
            var other=trials.get(c.expectOptimizer?1:0);
            var op=(PatternProviderBlockEntity)l.getBlockEntity(other.provider);
            c.check("different_physical_grid_than_control",op!=null && grid!=op.getMainNode().getGrid());
            var opts=grid.getActiveMachines(SupercomputingCraftingOptimizerInterfaceBlockEntity.class);
            if(c.expectOptimizer){
                if(!(l.getBlockEntity(c.optimizer) instanceof SupercomputingCraftingOptimizerInterfaceBlockEntity o))throw new AssertionError("missing physical optimizer");
                var node=o.getGridNode(Direction.UP);
                if(node==null || !node.isActive())return;
                c.check("internal_optimizer_real_same_grid",hub.contains(c.optimizer)&&node.getGrid()==grid
                    && opts.size()==1&&opts.contains(o));
            }else c.check("control_has_no_active_optimizers_by_native_grid_query",opts.isEmpty());
            c.checks.put("native_used_channels",grid.getPathingService().getUsedChannels());
            c.checks.put("nonadjacent_distance",c.provider.distManhattan(c.assembler));
            c.check("assembler_is_nonadjacent",c.provider.distManhattan(c.assembler)>1);
            var holder=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager()
                .byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,net.minecraft.resources.Identifier.parse("minecraft:oak_planks"))).orElseThrow();
            var inputs=new ItemStack[9];Arrays.fill(inputs,ItemStack.EMPTY);inputs[0]=new ItemStack(Items.OAK_LOG);
            var pattern=PatternDetailsHelper.encodeCraftingPattern(holder,inputs,new ItemStack(Items.OAK_PLANKS,4),false,false);
            c.check("physical_provider_received_one_crafting_pattern",p.getLogic().getPatternInv().insertItem(0,pattern,false).isEmpty());
            c.check("four_real_input_and_no_initial_output",storage.getAvailableStacks().get(PLANK)==0
                && storage.insert(OAK,LOGS,Actionable.MODULATE,source)==LOGS);
            c.stockAt=ticks;c.stage=1;return;
        }
        if(c.stage==1){
            if(ticks-c.stockAt<15 || storage.getAvailableStacks().get(OAK)!=LOGS
                || !service.getCraftingFor(PLANK).iterator().hasNext())return;
            c.plan=service.beginCraftingCalculation(l,()->source,PLANK,PLANKS,CalculationStrategy.REPORT_MISSING_ITEMS);
            c.stage=2;return;
        }
        if(c.stage==2&&c.plan.isDone()){
            var plan=c.plan.get();
            c.checks.put("planner_used_oak_logs",plan.usedItems().get(OAK));
            c.checks.put("plan_recipe_count",plan.patternTimes().size());
            c.check("real_me_plan_no_missing_exact_io",!plan.simulation()&&plan.missingItems().isEmpty()
                && plan.finalOutput().what().equals(PLANK)&&plan.finalOutput().amount()==PLANKS&&plan.usedItems().get(OAK)==LOGS);
            var schedule=((ScheduledCraftingPlan)(Object)plan).ae2lightoptimizer$getSchedule();
            c.checks.put("schedule_owner",schedule==null?"NATIVE_AE2":schedule.owner().name());
            if(c.expectOptimizer){
                c.check("native_me_calculation_returned_optimizer_plan",schedule!=null
                    && schedule.owner()==CraftingExecutionSchedule.Owner.OPTIMIZER_INTERFACE);
                long repetitions=schedule.batches().stream().mapToLong(CraftingExecutionSchedule.Batch::repetitions).sum();
                c.checks.put("compressed_batches",schedule.batches().size());c.checks.put("batch_total_repetitions",repetitions);
                c.check("four_executions_really_compressed_to_one_ordered_batch",schedule.batches().size()==1&&repetitions==LOGS
                    && schedule.batches().getFirst().pattern().getPrimaryOutput().what().equals(PLANK));
            }else c.check("without_optimizer_actual_calculation_used_native_fallback",schedule==null);
            c.check("real_native_cpu_job_accepted",service.submitJob(plan,null,null,false,source).successful());
            c.stage=3;return;
        }
        if(c.stage==3&&storage.getAvailableStacks().get(PLANK)>=PLANKS){
            c.checks.put("finished_tick",ticks);
            c.check("exact_private_inputs_consumed_and_outputs_returned",storage.getAvailableStacks().get(OAK)==0
                && storage.getAvailableStacks().get(PLANK)==PLANKS);
            c.check("physical_nonadjacent_assembler_was_routed",l.getBlockEntity(c.assembler).getPersistentData().contains(HubCrafting.RETURN_TO));
            c.check("all_sixteen_real_outputs_extractable",storage.extract(PLANK,PLANKS,Actionable.MODULATE,source)==PLANKS);
            c.stage=4;
        }
    }
    private static void finish(Throwable t){
        if(done)return;
        result.put("ticks",ticks);result.put("passed",t==null);
        if(t!=null){result.put("failure",t.toString());t.printStackTrace();}
        try{Files.writeString(dir.resolve("hub-optimizer-plan.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));}
        catch(Exception ex){ex.printStackTrace();}
        finally{
            for(var c:trials)if(c.forced)server.overworld().setChunkForced(c.anchor.getX()>>4,c.anchor.getZ()>>4,false);
            done=true;
        }
    }
}
