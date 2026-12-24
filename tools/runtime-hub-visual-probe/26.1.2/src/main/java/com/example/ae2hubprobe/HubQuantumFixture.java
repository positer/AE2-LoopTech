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
import com.example.ae2lightoptimizer.block.LoopIntegratedCpuBlockEntity;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.addon.HubQuantum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** End-to-end: two native Quantum sub-CPUs; their true inventory and native cancellation path. */
public final class HubQuantumFixture {
    private static final BlockPos A=new BlockPos(148,242,5),CORE=A.offset(1,1,1),STORAGE=A.offset(3,1,1),
        ACC=A.offset(3,3,3),MULTI=A.offset(1,3,1),ENT=A.offset(3,1,3),P=A.offset(3,2,2),DRIVE=A.offset(2,2,1),
        FRAME=A.offset(0,0,2),VANILLA=A.offset(2,3,1),COPROCESSOR=A.offset(3,2,1),MOREDISKS=A.offset(2,3,2);
    private static BlockPos ASSEMBLER=P.south();
    static void startRemote(MinecraftServer s,Path path){
        if(!s.isSameThread()){s.execute(()->startRemote(s,path));return;}
        if(server!=null)throw new IllegalStateException("Run near and remote quantum tests in separate fresh saves");
        ASSEMBLER=A.offset(1,2,3);
        start(s,path);
    }
    static final Map<String,Object> results=new LinkedHashMap<>();
    static final List<Future<ICraftingPlan>> plans=new ArrayList<>();
    static MinecraftServer server;static Path dir;static volatile boolean done;static boolean ticket;
    static int tick,phase;static long nominalStorage, diskFactor;static int nominalCo; static boolean realDisk;
    static Set<UUID> ids=Set.of();
    public static boolean finished(){return done;}
    public static void start(MinecraftServer s,Path path){
        if(!s.isSameThread()){s.execute(()->start(s,path));return;}if(server!=null)return;
        server=s;dir=path;
        if(!ModList.get().isLoaded("advanced_ae")){results.put("skipped","AdvancedAE not installed in this game");finish(null);return;}
        try{
            var l=s.overworld();ticket=l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);l.getChunk(A);
            for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
                int n=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
                l.setBlockAndUpdate(A.offset(x,y,z),(n>=2?ModBlocks.HUB_FRAME.get():n==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get()).defaultBlockState());
            }
            Map.of(CORE,"quantum_core",STORAGE,"quantum_storage_128",ACC,"quantum_accelerator",
                MULTI,"quantum_multi_threader",ENT,"data_entangler").forEach((p,id)->{
                var blk=BuiltInRegistries.BLOCK.stream().filter(b->BuiltInRegistries.BLOCK.getKey(b).toString().equals("advanced_ae:"+id)).findFirst().orElseThrow();
                l.setBlockAndUpdate(p,blk.defaultBlockState());
            });
            l.setBlockAndUpdate(P,AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
            l.setBlockAndUpdate(DRIVE,AEBlocks.DRIVE.block().defaultBlockState());
            ((DriveBlockEntity)l.getBlockEntity(DRIVE)).getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
            l.setBlockAndUpdate(MOREDISKS,ModBlocks.LOOP_INTEGRATED_CPU.get().defaultBlockState());
            l.setBlockAndUpdate(VANILLA,AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
            l.setBlockAndUpdate(COPROCESSOR,AEBlocks.CRAFTING_ACCELERATOR.block().defaultBlockState());
            l.setBlockAndUpdate(A.offset(1,2,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            NeoForge.EVENT_BUS.addListener(HubQuantumFixture::step);
        }catch(Throwable t){finish(t);}
    }
    static void check(String name,boolean ok){results.put(name,ok);if(!ok)throw new AssertionError(name);}
    static Object reflect(Object b,String method)throws Exception{return b.getClass().getMethod(method).invoke(b);}
    static Set<UUID> jobIds(List<?> cpus)throws Exception{
        var keys=new HashSet<UUID>();
        for(var cpu:cpus){var f=cpu.getClass().getDeclaredField("uniqueId");f.setAccessible(true);keys.add((UUID)f.get(cpu));}
        return keys;
    }
    @SuppressWarnings("unchecked")
    static void step(ServerTickEvent.Post e){
        if(done||e.getServer()!=server)return;
        try{
            if(++tick>875)throw new AssertionError("timeout in phase "+phase);
            var l=server.overworld();var h=HubStructures.find(l,A);
            var b=l.getBlockEntity(CORE);var p=(PatternProviderBlockEntity)l.getBlockEntity(P);
            var raw=b==null?null:reflect(b,"getCluster");
            if(phase==4){
                if(h!=null)return;
                var saved=b.getPersistentData().get(HubQuantum.CHECKPOINT);
                check("shell_break_detaches_and_stores_two_native_jobs",raw==null && saved instanceof CompoundTag && saved.toString().contains("cpuList") && ids.stream().allMatch(id->saved.toString().contains(id.toString())));
                // Compare the exact persisted UUIDs before rebuilding with a valid assembly path.
                var disk=b.saveWithFullMetadata(l.registryAccess());
                var state=l.getBlockState(CORE);
                var loaded=net.minecraft.world.level.block.entity.BlockEntity.loadStatic(CORE,state,disk,l.registryAccess());
                check("saved_detached_core_reconstructed_by_vanilla_loader",loaded!=null&&loaded!=b
                    &&loaded.getPersistentData().contains(HubQuantum.CHECKPOINT));
                l.setBlockAndUpdate(CORE,Blocks.AIR.defaultBlockState());
                l.setBlockAndUpdate(CORE,state);
                l.setBlockEntity(loaded);
                l.setBlockAndUpdate(ASSEMBLER,AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
                l.setBlockAndUpdate(FRAME,ModBlocks.HUB_FRAME.get().defaultBlockState());phase=5;return;
            }
            if(h==null||raw==null||!HubQuantum.managed(b)||!p.getMainNode().isActive()||!(Boolean)reflect(raw,"isActive"))return;
            var g=p.getMainNode().getGrid();var craft=g.getCraftingService();var inv=g.getStorageService().getInventory();
            var source=IActionSource.ofMachine(p);
            var oak=AEItemKey.of(Items.OAK_LOG);var birch=AEItemKey.of(Items.BIRCH_LOG);
            var out=AEItemKey.of(Items.OAK_PLANKS);var cancelOut=AEItemKey.of(Items.BIRCH_PLANKS);
            var active=(List<?>)reflect(raw,"getActiveCPUs");long storage=(Long)reflect(raw,"getAvailableStorage");
            if(phase==0){
                long base=0;int cp=0,en=0,th=0;
                for(var pos:List.of(CORE,STORAGE,ACC,MULTI,ENT)){
                    var m=l.getBlockEntity(pos);
                    check("same_native_quantum_cluster_"+pos.equals(CORE)+pos.asLong(),reflect(m,"getCluster")==raw);
                    base+=(Long)reflect(m,"getStorageBytes");cp+=(Integer)reflect(m,"getAcceleratorThreads");
                    en+=(Integer)reflect(m,"getStorageMultiplier");th+=(Integer)reflect(m,"getAccelerationMultiplier");
                }
                var plain=(CraftingBlockEntity)l.getBlockEntity(VANILLA);
                var copro=(CraftingBlockEntity)l.getBlockEntity(COPROCESSOR);
                diskFactor=Math.max(1,en);
                nominalStorage=(base+plain.getStorageBytes())*diskFactor;
                nominalCo=(cp+copro.getAcceleratorThreads())*Math.max(1,th);
                check("native_storage_accelerator_and_multipliers",storage==nominalStorage&&(Integer)reflect(raw,"getCoProcessors")==nominalCo);
                check("ordinary_storage_and_parallel_contribute_no_second_cpu",plain.getCluster()==null&&copro.getCluster()==null
                    &&nominalStorage>base&&nominalCo>cp);
                setup(server,p,0,"oak_planks",Items.OAK_LOG,Items.OAK_PLANKS);
                setup(server,p,1,"birch_planks",Items.BIRCH_LOG,Items.BIRCH_PLANKS);
                var drive=(LoopIntegratedCpuBlockEntity)l.getBlockEntity(MOREDISKS);
                drive.cells().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
                var fluid=BuiltInRegistries.ITEM.stream().filter(it->BuiltInRegistries.ITEM.getKey(it).toString().equals("ae2:fluid_storage_cell_1k")).findFirst().orElseThrow();
                drive.cells().setItemDirect(1,fluid.getDefaultInstance());
                phase=10;return;
            }
            if(phase==10){
                var drive=(LoopIntegratedCpuBlockEntity)l.getBlockEntity(MOREDISKS);
                if(storage==nominalStorage)return;
                check("same_native_pool_disks_hot_add_bytes",drive.getStorageBytes()>0&&storage==nominalStorage+diskFactor*drive.getStorageBytes());
                check("integrated_fluid_disk_parallel",drive.fluidBytes()>0&&(Integer)reflect(raw,"getCoProcessors")==nominalCo+drive.fluidBytes()/256);
                realDisk=true;phase=1;return;
            }
            if(phase==1){
                if(!craft.getCraftingFor(out).iterator().hasNext()||!craft.getCraftingFor(cancelOut).iterator().hasNext()
                        ||craft.getCpus().isEmpty())return;
                check("one_idle_native_quantum_pool_visible",craft.getCpus().size()==1&&craft.getCpus().iterator().next().getClass().getName().contains("AdvCraftingCPU"));
                check("stock_exact",inv.insert(oak,1,Actionable.MODULATE,source)==1&&inv.insert(birch,1,Actionable.MODULATE,source)==1);
                plans.add(craft.beginCraftingCalculation(l,()->source,out,4,CalculationStrategy.REPORT_MISSING_ITEMS));
                plans.add(craft.beginCraftingCalculation(l,()->source,cancelOut,4,CalculationStrategy.REPORT_MISSING_ITEMS));
                phase=2;return;
            }
            if(phase==2 && plans.stream().allMatch(Future::isDone)){
                for(int i=0;i<plans.size();i++){
                    var plan=plans.get(i).get();var quantum=(ICraftingCPU)reflect(raw,"getRemainingCapacityCPU");
                    check("real_split_order_submitted_"+i,!plan.simulation()&&plan.missingItems().isEmpty()&&craft.submitJob(plan,null,quantum,false,source).successful());
                }
                phase=3;return;
            }
            if(phase==3){
                var drive=(LoopIntegratedCpuBlockEntity)l.getBlockEntity(MOREDISKS);
                if(realDisk){
                    drive.cells().setItemDirect(0,ItemStack.EMPTY);
                    drive.cells().setItemDirect(1,ItemStack.EMPTY);
                    realDisk=false;return;
                }
                if(storage>nominalStorage)return;
                ids=jobIds(active);
                check("two_distinct_busy_quantum_uuids",ids.size()==2&&active.stream().allMatch(a->((ICraftingCPU)a).isBusy()));
                check("only_single_storage_pool_reserves_bytes",storage==nominalStorage-plans.get(0).get().bytes()-plans.get(1).get().bytes());
                // Verify the same save path used by a real BE/chunk save without destroying the current jobs.
                var full=b.saveWithoutMetadata(l.registryAccess());var saved=full.get(HubQuantum.CHECKPOINT);
                check("block_entity_disk_save_keeps_two_uuids",saved!=null&&ids.stream().allMatch(id->saved.toString().contains(id.toString())));
                l.setBlockAndUpdate(FRAME,Blocks.AIR.defaultBlockState());phase=4;return;
            }
            if(phase==5){
                check("native_reform_restore_same_two_uuids",jobIds(active).equals(ids));
                var doomed=active.stream().map(ICraftingCPU.class::cast).filter(c->{
                    try{var output=c.getClass().getField("finalOutput").get(c);
                        return output instanceof GenericStack stack&&stack.what().equals(cancelOut);}
                    catch(ReflectiveOperationException ex){throw new RuntimeException(ex);}
                }).findFirst().orElseThrow();
                doomed.cancelJob();
                // Supply a verifier-approved native remote assembler without altering member topology.
                phase=55;
                return;
            }
            if(phase==55){phase=6;}
            if(phase==6 && tick%20==0){
                var asm=(MolecularAssemblerBlockEntity)l.getBlockEntity(ASSEMBLER);
                var activeId=new ArrayList<String>();
                for(var j:active){
                    var logic=j.getClass().getField("craftingLogic").get(j);
                    var jobField=logic.getClass().getDeclaredField("job");jobField.setAccessible(true);
                    var liveJob=jobField.get(logic);
                    var sizes=new ArrayList<String>();
                    if(liveJob!=null){
                        var tasksField=liveJob.getClass().getDeclaredField("tasks");tasksField.setAccessible(true);
                        for(var key:((Map<?,?>)tasksField.get(liveJob)).keySet()){
                            var detail=(appeng.api.crafting.IPatternDetails)key;var service=(appeng.me.service.CraftingService)craft;
                            var providers=new ArrayList<String>();for(var prov:service.getProviders(detail))
                                providers.add(prov.getClass().getName()+":"+prov.isBusy());
                            sizes.add(detail.getClass().getSimpleName()+":"+providers);
                        }
                    }
                    activeId.add(j.toString()+":"+((ICraftingCPU)j).isBusy()+":"+craft.getCpus().contains(j)+":"+sizes);
                }
                results.put("latest_completion_state",Map.of("oak",inv.getAvailableStacks().get(oak),"birch",inv.getAvailableStacks().get(birch),
                    "oak_planks",inv.getAvailableStacks().get(out),"birch_planks",inv.getAvailableStacks().get(cancelOut),"busy_cpus",activeId,
                    "visible_cpus",craft.getCpus().size(),"assemblerActive",asm.getMainNode().isActive(),"sameGrid",asm.getMainNode().getGrid()==g,
                    "providerReady",!p.getLogic().isBusy(),"assemblerHub",HubStructures.find(l,ASSEMBLER)==h));
            }
            if(phase==6 && inv.getAvailableStacks().get(out)>=4 && inv.getAvailableStacks().get(birch)>=1 && active.isEmpty()){
                check("unrelated_order_completes_exactly",inv.getAvailableStacks().get(out)==4&&inv.getAvailableStacks().get(oak)==0);
                check("cancel_only_selected_job_material_not_duplicated",inv.getAvailableStacks().get(cancelOut)==0&&inv.getAvailableStacks().get(birch)==1);
                check("fully_reclaimed_storage_and_single_pool",storage==nominalStorage&&craft.getCpus().size()==1);
                results.put("storage",storage);results.put("nativeParallel",nominalCo);
                finish(null);
            }
        }catch(Throwable t){finish(t);}
    }
    @SuppressWarnings("unchecked")
    static void setup(MinecraftServer server,PatternProviderBlockEntity p,int slot,String recipe,Item input,Item output){
        var holder=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,net.minecraft.resources.Identifier.parse("minecraft:"+recipe))).orElseThrow();
        var arr=new ItemStack[9];Arrays.fill(arr,ItemStack.EMPTY);arr[0]=new ItemStack(input);
        p.getLogic().getPatternInv().setItemDirect(slot,PatternDetailsHelper.encodeCraftingPattern(holder,arr,new ItemStack(output,4),false,false));
    }
    static void finish(Throwable failure){
        if(done)return;results.put("phase",phase);results.put("ticks",tick);
        if(!results.containsKey("skipped"))results.put("passed",failure==null);
        results.put("placementDistance",P.distManhattan(ASSEMBLER));
        if(failure!=null){results.put("error",failure.toString());failure.printStackTrace();}
        try{Files.createDirectories(dir);Files.writeString(dir.resolve("hub-quantum.json"),new GsonBuilder().setPrettyPrinting().create().toJson(results));}
        catch(Exception ex){throw new RuntimeException(ex);}
        finally{if(ticket)server.overworld().setChunkForced(A.getX()>>4,A.getZ()>>4,false);done=true;}
    }
}
