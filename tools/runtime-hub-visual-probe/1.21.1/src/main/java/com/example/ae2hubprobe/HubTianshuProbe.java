package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.*;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.*;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.google.gson.GsonBuilder;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Actual Lightning controller, Thunderbolt CPU directory, AE2 calculation and item storage. */
public final class HubTianshuProbe {
    private static final BlockPos A=new BlockPos(284,232,9), CTRL=A.offset(1,1,1), PORT=A.offset(1,1,2),
            CORE=A.offset(1,1,3), VA=A.offset(1,2,1), COP=A.offset(1,2,2), PROD=A.offset(1,2,3),
            ASSEMBLE=A.offset(2,2,3), DRIVE=A.offset(2,2,1);
    private static final BlockPos PLACEMENT_CONTROLLER=A.offset(2,2,2), PLACEMENT_PORT=A.offset(1,2,1),
            EXTRA_CORE=A.offset(1,2,2), BASELINE_CORE=A.offset(1,1,2);
    private static final boolean PLACEMENT_ONLY="1".equals(System.getenv("AE2LPT_QA_TIANSHU_PLACEMENT"));
    private static final Map<String,Object> report=new LinkedHashMap<>();
    private static volatile boolean done;
    private static MinecraftServer server;
    private static Path out;
    private static int ticks,phase,unavailableSince=-1,quietSince=-1;
    private static Object cpu, originalController;
    private static UUID identity;
    private static Future<ICraftingPlan> plan;
    private static Object get(Object x,String method)throws Exception {
        return x.getClass().getMethod(method).invoke(x);
    }
    public static boolean finished(){return done;}
    public static void start(MinecraftServer s,Path evidence){
        if(server!=null)return;
        server=s;out=evidence.resolve("hub-tianshu.json");
        try {
            var l=s.overworld();
            if(PLACEMENT_ONLY){
                l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);
                l.getChunk(A);
                for(int x=0;x<4;x++)for(int y=0;y<4;y++)for(int z=0;z<4;z++){
                    int faces=(x==0||x==3?1:0)+(y==0||y==3?1:0)+(z==0||z==3?1:0);
                    var block=faces>=2?ModBlocks.HUB_FRAME.get():faces==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
                    l.setBlockAndUpdate(A.offset(x,y,z),block.defaultBlockState());
                }
                placeLightning(BASELINE_CORE,"tianshu_baseline_main_core");
                placeLightning(PLACEMENT_PORT,"tianshu_quantum_main_core");
                placeLightning(EXTRA_CORE,"tianshu_overload_main_core");
                NeoForge.EVENT_BUS.addListener(HubTianshuProbe::placementStep);
                return;
            }
            if(CpuRestartQa.resume()){
                var facts=CpuRestartQa.read("tianshu");
                identity=UUID.fromString(facts.getProperty("uuid"));
                check("checkpoint_identifies_two_native_jobs","2".equals(facts.getProperty("nativeJobs")));
                l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);
                l.setChunkForced((A.getX()+4)>>4,(A.getZ()+4)>>4,true);
                l.getChunk(A);l.getChunk(A.offset(4,0,0));
                check("copied_world_has_original_shutdown_break",l.getBlockState(A).isAir());
                check("copied_world_keeps_nonadjacent_native_assembler",l.getBlockEntity(A.offset(3,3,1)) instanceof MolecularAssemblerBlockEntity
                        && !(l.getBlockEntity(ASSEMBLE) instanceof MolecularAssemblerBlockEntity));
                l.setBlockAndUpdate(A,ModBlocks.HUB_FRAME.get().defaultBlockState());
                phase=4;NeoForge.EVENT_BUS.addListener(HubTianshuProbe::step);return;
            }
            l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);
            l.setChunkForced((A.getX()+4)>>4,(A.getZ()+4)>>4,true);
            l.getChunk(A);
            for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
                int n=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
                var block=n>=2?ModBlocks.HUB_FRAME.get():n==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
                l.setBlockAndUpdate(A.offset(x,y,z),block.defaultBlockState());
            }
            for(var e:Map.of(CTRL,"tianshu_supercomputer_controller",PORT,"tianshu_supercomputer_port",CORE,"tianshu_baseline_main_core",A.offset(2,1,1),"storage_supercomputing_unit",A.offset(2,1,2),"parallel_supercomputing_unit").entrySet()){
                var block=BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ae2lt",e.getValue()));
                if(block==Blocks.AIR)throw new AssertionError("native dependency missing block "+e.getValue());
                l.setBlockAndUpdate(e.getKey(),block.defaultBlockState());
            }
            l.setBlockAndUpdate(PROD,AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
            var assembler=CpuRestartQa.checkpoint()? A.offset(3,3,1) : ASSEMBLE;
            l.setBlockAndUpdate(assembler,AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
            report.put("provider_to_only_assembler_manhattan",PROD.distManhattan(assembler));
            l.setBlockAndUpdate(DRIVE,AEBlocks.DRIVE.block().defaultBlockState());
            l.setBlockAndUpdate(A.offset(2,1,3),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            ((DriveBlockEntity)l.getBlockEntity(DRIVE)).getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
            NeoForge.EVENT_BUS.addListener(HubTianshuProbe::step);
        }catch(Throwable e){finish(e);}
    }
    private static void placeLightning(BlockPos position,String name){
        var block=BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("ae2lt",name));
        if(block==Blocks.AIR)throw new AssertionError("native dependency missing block "+name);
        var state=block.defaultBlockState();
        if(position.equals(PLACEMENT_CONTROLLER))state=state.setValue(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,
                net.minecraft.core.Direction.WEST);
        server.overworld().setBlockAndUpdate(position,state);
    }
    private static void placementStep(ServerTickEvent.Post event){
        if(done || event.getServer()!=server)return;
        try{
            var level=server.overworld();
            switch(++ticks){
                case 40 -> {
                    check("four_block_hub_forms_before_controller",HubStructures.find(level,A)!=null);
                    placeLightning(PLACEMENT_CONTROLLER,"tianshu_supercomputer_controller");
                }
                case 90 -> {
                    check("three_cores_without_port_do_not_form",HubStructures.find(level,A)!=null &&
                            !(boolean)get(level.getBlockEntity(PLACEMENT_CONTROLLER),"isFormed"));
                    level.setBlockAndUpdate(BASELINE_CORE,ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                    level.setBlockAndUpdate(PLACEMENT_PORT,ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                }
                case 140 -> {
                    check("one_core_still_requires_real_port",!(boolean)get(level.getBlockEntity(PLACEMENT_CONTROLLER),"isFormed"));
                    placeLightning(PLACEMENT_PORT,"tianshu_supercomputer_port");
                    placeLightning(BASELINE_CORE,"tianshu_baseline_main_core");
                }
                case 190 -> {
                    check("real_port_with_two_cores_rejected",!(boolean)get(level.getBlockEntity(PLACEMENT_CONTROLLER),"isFormed"));
                    level.setBlockAndUpdate(BASELINE_CORE,AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
                }
                case 250 -> {
                    var controller=level.getBlockEntity(PLACEMENT_CONTROLLER);
                    var port=level.getBlockEntity(PLACEMENT_PORT);
                    check("removing_duplicate_automatically_forms_tianshu",(boolean)get(controller,"isFormed"));
                    check("controller_and_real_port_share_active_native_pool",(boolean)get(controller,"isCpuActive") &&
                            get(controller,"getTimeWheelCraftingCpuPool")==get(port,"getTimeWheelCraftingCpuPool"));
                    check("native_core_tier_preserved",get(get(controller,"getCoreProfile"),"mainCore").toString().equals("OVERLOAD"));
                    check("hub_shell_stays_formed",HubStructures.find(level,A)!=null);
                    finish(null);
                }
            }
        }catch(Throwable failure){finish(failure);}
    }
    private static void check(String key,boolean ok){report.put(key,ok);if(!ok)throw new AssertionError(key);}
    @SuppressWarnings("unchecked")
    private static void step(ServerTickEvent.Post e){
        if(done || e.getServer()!=server)return;
        try{
            var l=server.overworld();ticks++;
            // Level.getBlockEntity() loads the chunk on this thread. During the eviction
            // window observe only chunk flags, never keep the fixture loaded with the observer.
            var c=phase==31||!l.hasChunkAt(CTRL)?null:l.getBlockEntity(CTRL);
            if(ticks>1400)throw new AssertionError("timed out stage="+phase+", formed="+(c==null?null:get(c,"isFormed"))+", active="+(c==null?null:get(c,"isCpuActive"))+", issue="+(c==null?null:get(c,"issueText")));
            if(phase==31) {
                if(l.hasChunkAt(A) || l.hasChunkAt(A.offset(4,0,0))){unavailableSince=-1;return;}
                if(unavailableSince<0){unavailableSince=ticks;return;}
                if(ticks-unavailableSince<20)return;
                check("actual_original_chunks_unloaded",true);
                if(CpuRestartQa.checkpoint()){
                    server.saveEverything(false,true,true);
                    var facts=new Properties();
                    facts.setProperty("uuid",identity.toString());facts.setProperty("nativeJobs","2");
                    CpuRestartQa.marker(out.getParent(),"tianshu",facts);
                    report.put("checkpoint_prepared",true);finish(null);return;
                }
                l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);
                l.setChunkForced((A.getX()+4)>>4,(A.getZ()+4)>>4,true);
                l.getChunk(A);l.getChunk(A.offset(4,0,0));
                l.setBlockAndUpdate(A,ModBlocks.HUB_FRAME.get().defaultBlockState());phase=4;return;
            }
            if(c==null || ticks<55)return;
            var port=l.getBlockEntity(PORT);
            var p=(PatternProviderBlockEntity)l.getBlockEntity(PROD);
            var grid=p.getMainNode().getGrid();
            var log=AEItemKey.of(Items.OAK_LOG);var pl=AEItemKey.of(Items.OAK_PLANKS);
            var source=IActionSource.ofMachine(p);
            if(phase==0){
                if(HubStructures.find(l,A)==null || !(boolean)get(c,"isCpuActive") || grid==null)return;
                cpu=get(c,"getTimeWheelCraftingCpuPool");identity=(UUID)get(c,"getMachineId");
                check("native_controller_port_has_one_pool",cpu==get(port,"getTimeWheelCraftingCpuPool")
                        && cpu.getClass().getSimpleName().equals("TimeWheelCraftingCpuPool"));
                var machines=grid.getCraftingService().getCpus();
                report.put("cpu_directory",machines.stream().map(x->x.getClass().getName()).sorted().toList());
                if(!machines.contains(cpu))return;
                check("native_directory_has_no_other_cpu",machines.size()==1);
                var core=get(c,"getCoreProfile");
                var tier=get(core,"mainCore");
                var calc=Class.forName("com.moakiee.ae2lt.logic.tianshu.CpuInternalCoreCalculator");
                var pure=calc.getMethod("calculate",tier.getClass(),int.class,int.class,int.class).invoke(null,tier,1,1,0);
                if(l.getBlockState(VA).is(ModBlocks.HUB_PLACEHOLDER.get())) {
                    check("pure_native_tianshu_pool_capacity",(long)get(cpu,"getTotalStorage")==(long)get(pure,"storageBytes")
                            && (int)get(core,"coProcessors")== (int)get(pure,"coProcessors"));
                    l.setBlockAndUpdate(VA,AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
                    l.setBlockAndUpdate(COP,AEBlocks.CRAFTING_ACCELERATOR.block().defaultBlockState());
                    return;
                }
                if(HubStructures.find(l,A).members().stream().noneMatch(VA::equals) || HubStructures.find(l,A).members().stream().noneMatch(COP::equals))return;
                check("vanilla_members_no_second_cluster", ((CraftingBlockEntity)l.getBlockEntity(VA)).getCluster()==null
                     && ((CraftingBlockEntity)l.getBlockEntity(COP)).getCluster()==null);
                long expected=(long)get(pure,"storageBytes")+((CraftingBlockEntity)l.getBlockEntity(VA)).getStorageBytes();
                int expectedThreads=(int)get(pure,"coProcessors")+((CraftingBlockEntity)l.getBlockEntity(COP)).getAcceleratorThreads();
                report.put("pool_storage",get(cpu,"getTotalStorage"));report.put("pool_coprocessors",get(core,"coProcessors"));
                check("vanilla_real_storage_acceleration_in_pool",(long)get(cpu,"getTotalStorage")==expected
                        && (int)get(core,"coProcessors")==expectedThreads);
                var r=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager().byKey(ResourceLocation.parse("minecraft:oak_planks")).orElseThrow();
                var input=new ItemStack[9];Arrays.fill(input,ItemStack.EMPTY);input[0]=new ItemStack(Items.OAK_LOG);
                p.getLogic().getPatternInv().setItemDirect(0,PatternDetailsHelper.encodeCraftingPattern(r,input,new ItemStack(Items.OAK_PLANKS,4),false,false));
                report.put("native_machine_uuid",identity.toString());phase=1;return;
            }
            if(phase==1){
                if(grid==null || !grid.getCraftingService().getCraftingFor(pl).iterator().hasNext())return;
                var store=grid.getStorageService().getInventory();
                check("real_seed_inventory",store.insert(log,2L,Actionable.MODULATE,source)==2);
                plan=grid.getCraftingService().beginCraftingCalculation(l,()->source,pl,4,CalculationStrategy.REPORT_MISSING_ITEMS);
                phase=2;return;
            }
            if(phase==2 && plan.isDone()){
                var nativePlan=plan.get();var craft=grid.getCraftingService();
                check("normal_plan", !nativePlan.simulation() && nativePlan.missingItems().isEmpty());
                var one=craft.submitJob(nativePlan,null,(ICraftingCPU)cpu,false,source);
                report.put("submit_one",one.toString());check("native_job_one_committed",one.successful());
                var two=craft.submitJob(nativePlan,null,(ICraftingCPU)cpu,false,source);
                report.put("submit_two",two.toString());check("native_job_two_committed",two.successful());
                check("native_split_two_active_jobs",((Collection<?>)get(cpu,"getActiveCpus")).size()==2);
                var snapshot=c.getClass().getDeclaredMethod("createRuntimeStateSnapshot",net.minecraft.server.level.ServerLevel.class);
                snapshot.setAccessible(true);
                var state=(net.minecraft.nbt.CompoundTag)snapshot.invoke(c,l);
                check("native_state_serializer_has_two_job_states",state.getCompound("CpuPool").getList("cpus",10).size()==2);
                report.put("state_tag_keys",state.getAllKeys());report.put("cpu_snapshot_keys",state.getCompound("CpuPool").getAllKeys());
                l.setBlockAndUpdate(A,Blocks.AIR.defaultBlockState());phase=3;return;
            }
            if(phase==3){
                if(HubStructures.find(l,A)!=null || (boolean)get(c,"isCpuActive"))return;
                check("shell_break_freezes_original_pool",(boolean)get(cpu,"hasPersistentState") &&
                    ((Collection<?>)get(cpu,"getActiveCpus")).size()==2);
                originalController=c;
                server.saveEverything(false,true,true);
                var persisted=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                        .resolve("data").resolve("ae2lt_controller_machine_states.dat");
                check("lightning_world_saved_data_written",Files.isRegularFile(persisted)&&Files.size(persisted)>0);
                l.setChunkForced(A.getX()>>4,A.getZ()>>4,false);
                l.setChunkForced((A.getX()+4)>>4,(A.getZ()+4)>>4,false);
                phase=31;return;
            }
            if(phase==4 && grid!=null && (boolean)get(c,"isCpuActive")){
                report.put("reloadExpectedUuid",identity.toString());
                report.put("reloadNativeUuid",String.valueOf(get(c,"getMachineId")));
                report.put("reloadNewBlockEntity",c!=originalController);
                report.put("reloadNewPool",cpu!=get(c,"getTimeWheelCraftingCpuPool"));
                var restored=get(c,"getTimeWheelCraftingCpuPool");
                check("native_scheduler_reloaded_same_uuid_new_be_and_pool",identity.equals(get(c,"getMachineId"))
                        && c!=originalController && cpu!=restored && restored==get(port,"getTimeWheelCraftingCpuPool"));
                var store=grid.getStorageService().getInventory();
                if(!((Collection<?>)get(restored,"getActiveCpus")).isEmpty() || store.getAvailableStacks().get(pl)<8){
                    quietSince=-1;return;
                }
                if(quietSince<0)quietSince=ticks;
                if(ticks-quietSince>=20){
                    report.put("logs_remaining",store.getAvailableStacks().get(log));report.put("planks_produced",store.getAvailableStacks().get(pl));
                    check("two_inputs_consumed_one_time_exact_outputs",store.getAvailableStacks().get(log)==0 && store.getAvailableStacks().get(pl)==8);
                    finish(null);
                }
            }
        }catch(Throwable t){finish(t);}
    }
    private static void finish(Throwable failure){
        if(done)return;
        report.put("scope",PLACEMENT_ONLY?"placement":CpuRestartQa.scope());report.put("phase",phase);report.put("ticks",ticks);report.put("passed",failure==null);
        if(failure!=null){report.put("failure",failure.toString());failure.printStackTrace();}
        try{Files.createDirectories(out.getParent());Files.writeString(out,new GsonBuilder().setPrettyPrinting().create().toJson(report));}
        catch(Exception e){throw new IllegalStateException(e);}finally{if(server!=null){
            var level=server.overworld();level.setChunkForced(A.getX()>>4,A.getZ()>>4,false);
            level.setChunkForced((A.getX()+4)>>4,(A.getZ()+4)>>4,false);
        }done=true;}
    }
}
