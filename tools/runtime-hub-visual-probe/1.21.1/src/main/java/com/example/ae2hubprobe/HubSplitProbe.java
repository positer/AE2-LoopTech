package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.*;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.*;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;

import com.google.gson.GsonBuilder;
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

/** Uses the actual upstream 1.2.6 splitter and job outputs, without substituting a mock splitter. */
public final class HubSplitProbe {
    private static final BlockPos A=new BlockPos(228,232,9), MEM=A.offset(1,1,1), SPLIT=A.offset(1,1,3),
            COP1=A.offset(1,2,2),COP2=A.offset(1,3,3),PROD=A.offset(2,2,3), DRIVE=A.offset(2,2,1),
            MACHINE=A.offset(3,1,1), ENERGY=A.offset(2,1,2);
    private static final Map<String,Object> report=new LinkedHashMap<>();
    private static volatile boolean done;
    private static MinecraftServer server;
    private static Path out;
    private static int ticks,phase,unavailableSince=-1,quietSince=-1,armedAt;
    private static Future<ICraftingPlan> plan;
    private static CraftingCPUCluster before;
    private static Map<String,String> expectedReservations=Map.of();
    private static Map<String,String> reservations(net.minecraft.nbt.CompoundTag tag){
        var children=tag.getList("ae2split_children",10);
        var found=new TreeMap<String,String>();
        for(int i=0;i<children.size();i++){
            var child=children.getCompound(i);

            var link=child.getCompound("Logic").getCompound("job").getCompound("link");
            var id=link.hasUUID("craftId")?link.getUUID("craftId").toString().replace("-",""):"";
            found.put(id,child.getLong("Bytes")+" bytes/"+child.getInt("Threads")+" thread");
        }
        return found;
    }
    private static Map<String,String> reservations(CraftingCPUCluster cluster,
            net.minecraft.core.HolderLookup.Provider registry){
        var state=new net.minecraft.nbt.CompoundTag();cluster.writeToNBT(state,registry);
        return reservations(state);
    }
    public static boolean finished(){return done;}
    private static boolean guard(CraftingCPUCluster master)throws Exception{
        // Test only consumes the bridge dynamically so an older frozen jar may still run
        // unrelated optional add-on probes from the same source set.
        return (boolean)Class.forName("com.example.ae2lightoptimizer.hub.cpu.HubSplitGuard")
                .getMethod("active",CraftingCPUCluster.class).invoke(null,master);
    }
    public static void start(MinecraftServer s,Path evidence){
        if(server!=null)return;
        server=s;out=evidence.resolve("hub-split-cpu.json");
        try{
            var l=s.overworld();
            if(CpuRestartQa.resume()){
                var facts=CpuRestartQa.read("split");
                // The fresh isolated server resumes normal Minecraft ticking.
                server.tickRateManager().setFrozen(false);
                check("checkpoint_has_two_real_native_children","2".equals(facts.getProperty("nativeChildren")));
                var original=new TreeMap<String,String>();
                for(String field:facts.stringPropertyNames())if(field.startsWith("job.")){
                    original.put(field.substring(4),facts.getProperty(field));
                }
                expectedReservations=original;
                report.put("checkpoint_original_job_ids_and_reservations",expectedReservations);
                check("marker_has_exact_two_distinct_native_ids",expectedReservations.size()==2&&!expectedReservations.containsKey(""));
                l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);l.getChunk(A);
                check("copied_world_retains_real_frame",l.getBlockState(A).is(ModBlocks.HUB_FRAME.get()));
                if(l.getBlockEntity(MEM) instanceof CraftingBlockEntity owner){
                    var raw=owner.getPreviousState();
                    report.put("physical_be_previous_children_at_load",raw==null?0:raw.getList("ae2split_children",10).size());
                    try{
                        var accessor=Class.forName("com.example.ae2lightoptimizer.hub.cpu.HubCpuMemberAccess");
                        var own=(net.minecraft.nbt.CompoundTag)accessor.getMethod("ae2lpt$getHubCheckpoint").invoke(owner);
                        report.put("physical_be_retained_children_at_load",own==null?0:own.getList("ae2split_children",10).size());
                    }catch(NoSuchMethodException baseline){report.put("retained_accessor","baseline build");}
                }
                phase=4;NeoForge.EVENT_BUS.addListener(HubSplitProbe::step);return;
            }
            l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);l.getChunk(A);
            for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
                int n=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
                var block=n>=2?ModBlocks.HUB_FRAME.get():n==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
                l.setBlockAndUpdate(A.offset(x,y,z),block.defaultBlockState());
            }
            var split=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("ae2_split_cpu:split_component"));
            check("upstream_split_component_registered",split!=Blocks.AIR);
            l.setBlockAndUpdate(SPLIT,split.defaultBlockState());
            l.setBlockAndUpdate(MEM,AEBlocks.CRAFTING_STORAGE_16K.block().defaultBlockState());
            for(var p:List.of(COP1,COP2))l.setBlockAndUpdate(p,AEBlocks.CRAFTING_ACCELERATOR.block().defaultBlockState());
            l.setBlockAndUpdate(PROD,AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
            l.setBlockAndUpdate(MACHINE,AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
            l.setBlockAndUpdate(ENERGY,AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            l.setBlockAndUpdate(DRIVE,AEBlocks.DRIVE.block().defaultBlockState());
            ((DriveBlockEntity)l.getBlockEntity(DRIVE)).getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
            NeoForge.EVENT_BUS.addListener(HubSplitProbe::step);
        }catch(Throwable e){finish(e);}
    }
    private static void check(String key,boolean ok){report.put(key,ok);if(!ok)throw new AssertionError(key);}
    @SuppressWarnings("unchecked")
    private static void step(ServerTickEvent.Post e){
        if(done || e.getServer()!=server)return;
        try{
            var l=server.overworld();if(++ticks>1400)throw new AssertionError("timed out stage="+phase);
            if(phase==32){
                if((ticks-armedAt)%10==0)
                    SplitChunkTickets.record(l,A,out.getParent().resolve("hub-split-tickets.jsonl"),ticks,"after-explicit-force-ticket-release");
                if(ticks-armedAt<40)return;
                var fixtureChunk=new net.minecraft.world.level.ChunkPos(A);
                report.put("explicit_force_left_after_observation",l.getForcedChunks().contains(fixtureChunk.toLong()));
                report.put("native_block_ticking_after_observation",l.getChunkSource().isPositionTicking(fixtureChunk.toLong()));
                report.put("full_chunk_evicted_without_request",l.getChunkSource().getChunkNow(fixtureChunk.x,fixtureChunk.z)==null);
                if(before.isDestroyed()){
                    // After natural detachment only the serialized checkpoint is authoritative.
                    // The restart launcher independently verifies the closed region with the audit script.
                    report.put("live_cluster_suspended_after_ticket_release",true);
                }else{
                    var checkTag=new net.minecraft.nbt.CompoundTag();
                    before.writeToNBT(checkTag,l.registryAccess());
                    check("both_jobs_retained_while_fixture_paused",checkTag.getList("ae2split_children",10).size()==2);
                }
                server.saveEverything(false,true,true);
                var facts=new Properties();facts.setProperty("nativeChildren","2");
                for(var child:expectedReservations.entrySet())facts.setProperty("job."+child.getKey(),child.getValue());
                CpuRestartQa.marker(out.getParent(),"split",facts);
                report.put("native_full_stop_checkpoint_armed",true);
                report.put("checkpoint_prepared",true);finish(null);return;
            }
            if(phase==3){
                if(ticks%40==0)SplitChunkTickets.record(l,A,out.getParent().resolve("hub-split-tickets.jsonl"),ticks,"natural-eviction-wait");
                if(l.hasChunkAt(A)){unavailableSince=-1;return;}
                if(unavailableSince<0){unavailableSince=ticks;return;}
                if(ticks-unavailableSince<20)return;
                check("active_split_fixture_unloaded_from_memory",true);
                SplitChunkTickets.record(l,A,out.getParent().resolve("hub-split-tickets.jsonl"),ticks,"natural-full-eviction-verified");
                l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);l.getChunk(A);
                phase=4;return;
            }
            var structure=HubStructures.find(l,A);
            if(structure==null || ticks<60)return;
            var p=(PatternProviderBlockEntity)l.getBlockEntity(PROD);
            var member=(CraftingBlockEntity)l.getBlockEntity(MEM);
            var master=member.getCluster();
            var grid=p.getMainNode().getGrid();
            if(master==null||grid==null||!master.isActive())return;
            var craft=grid.getCraftingService();var store=grid.getStorageService().getInventory();
            var src=IActionSource.ofMachine(p);
            var log=AEItemKey.of(Items.OAK_LOG);var product=AEItemKey.of(Items.OAK_PLANKS);
            if(phase==0){
                if(!craft.getCpus().contains(master))return;
                check("nonadjacent_physical_cpu_and_split_share_one_master",((CraftingBlockEntity)l.getBlockEntity(SPLIT)).getCluster()==master);
                var recipe=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager().byKey(ResourceLocation.parse("minecraft:oak_planks")).orElseThrow();
                var input=new ItemStack[9];Arrays.fill(input,ItemStack.EMPTY);input[0]=new ItemStack(Items.OAK_LOG);
                p.getLogic().getPatternInv().setItemDirect(0,PatternDetailsHelper.encodeCraftingPattern(recipe,input,new ItemStack(Items.OAK_PLANKS,4),false,false));
                phase=1;return;
            }
            if(phase==1){
                if(!craft.getCraftingFor(product).iterator().hasNext())return;
                check("real_inventory_input",store.insert(log,12,Actionable.MODULATE,src)==12);
                plan=craft.beginCraftingCalculation(l,()->src,product,24,CalculationStrategy.REPORT_MISSING_ITEMS);
                phase=2;return;
            }
            if(phase==2&&plan.isDone()){
                var job=plan.get();
                var one=craft.submitJob(job,null,master,false,src);report.put("submit_one",one.toString());
                check("master_accepted_real_job",one.successful());
                var two=craft.submitJob(job,null,master,false,src);report.put("submit_two",two.toString());
                check("busy_master_accepted_second_job_upstream",two.successful());
                check("upstream_reserved_real_budget",guard(master));
                check("active_split_blocks_external_lease",HubCpu.tryExternal(l,structure,"fixture:must_not_mount",m->true)==null);
                var payload=new net.minecraft.nbt.CompoundTag();
                master.writeToNBT(payload,l.registryAccess());
                int children=payload.getList("ae2split_children",10).size();
                expectedReservations=reservations(payload);
                report.put("checkpoint_original_job_ids_and_reservations",expectedReservations);
                check("two_separate_native_job_ids",expectedReservations.size()==2&&!expectedReservations.containsKey(""));
                report.put("native_split_children",children);
                report.put("master_reports_busy",master.isBusy());
                check("upstream_subtree_written_in_native_nbt",children==2);
                before=master;
                if(CpuRestartQa.checkpoint()){
                    // The fully formed ordinary hub can legitimately keep a chunk ticket
                    // alive while jobs are active. Freeze only this disposable world at
                    // the checkpoint to test an actual clean JVM stop, not natural eviction.
                    server.tickRateManager().setFrozen(true);
                    SplitChunkTickets.record(l,A,out.getParent().resolve("hub-split-tickets.jsonl"),ticks,"before-explicit-force-ticket-release");
                    server.saveEverything(false,true,true);
                    boolean removed=l.setChunkForced(A.getX()>>4,A.getZ()>>4,false);
                    report.put("explicit_forced_ticket_removal_returned",removed);
                    SplitChunkTickets.record(l,A,out.getParent().resolve("hub-split-tickets.jsonl"),ticks,"immediately-after-release");
                    armedAt=ticks;phase=32;return;
                }
                server.saveEverything(false,true,true);
                l.setChunkForced(A.getX()>>4,A.getZ()>>4,false);
                phase=3;return;
            }
            if(phase==4){
                check("loaded_to_new_native_master",master!=before);
                check("upstream_children_restored_real_allocation",guard(master));
                var actual=reservations(master,l.registryAccess());
                report.put("restored_native_job_ids_and_reservations",actual);
                check("original_job_ids_and_reservations_exact_match",expectedReservations.equals(actual));
                phase=5;
            }
            if(phase==5) {
                boolean pending=guard(master);
                if(ticks%40==0){
                    report.put("last_logs_in_cell",store.getAvailableStacks().get(log));
                    report.put("last_planks_in_cell",store.getAvailableStacks().get(product));
                    report.put("last_native_pending_split",pending);
                    if(pending)report.put("last_native_job_ids",reservations(master,l.registryAccess()));
                }
                if(pending || store.getAvailableStacks().get(product)<48){quietSince=-1;return;}
                if(quietSince<0)quietSince=ticks;
                if(ticks-quietSince<20)return;
                report.put("logs_remaining",store.getAvailableStacks().get(log));report.put("planks_produced",store.getAvailableStacks().get(product));
                check("exact_real_crafting_consumption",store.getAvailableStacks().get(log)==0 && store.getAvailableStacks().get(product)==48);
                finish(null);
            }
        }catch(Throwable t){finish(t);}
    }
    private static void finish(Throwable failure){
        if(done)return;
        report.put("scope",CpuRestartQa.scope());report.put("phase",phase);report.put("ticks",ticks);report.put("passed",failure==null);
        if(failure!=null){report.put("failure",failure.toString());failure.printStackTrace();}
        try{Files.createDirectories(out.getParent());Files.writeString(out,new GsonBuilder().setPrettyPrinting().create().toJson(report));}
        catch(Exception e){throw new IllegalStateException(e);}finally{if(server!=null)server.overworld().setChunkForced(A.getX()>>4,A.getZ()>>4,false);done=true;}
    }
}

