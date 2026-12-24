package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.*;
import appeng.helpers.patternprovider.PatternContainer;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.Future;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Actual Lightning Tech matter-warping Matrix provider: native guide baseline + hub inclusion/exclusion. */
public final class HubMatterWarpingMatrixProbe {
    private static final String PATH="/assets/ae2lt/ae2guide/assets/assemblies/matter_warping_matrix.snbt";
    private static final String CONTROLLER="matter_warping_matrix_controller", PORT="matter_warping_matrix_port",
        CORE="matter_warping_matrix_stable_main_core", THREAD="matter_warping_matrix_thread_unit_t1",
        STORAGE="matter_warping_matrix_pattern_storage_t1";
    private static final Map<String,Object> report=new LinkedHashMap<>();
    private static final List<Trial> cases=List.of(new Trial("native_full_guide_structure",new BlockPos(273,205,49),null,true),
        new Trial("hub_all_required_components",new BlockPos(305,205,49),null,false),
        new Trial("hub_without_port",new BlockPos(337,205,49),PORT,false),
        new Trial("hub_without_main_core",new BlockPos(369,205,49),CORE,false),
        new Trial("hub_without_thread",new BlockPos(401,205,49),THREAD,false),
        new Trial("hub_without_pattern_storage",new BlockPos(433,205,49),STORAGE,false));
    private static final class Trial {
        final Map<String,Object> checks=new LinkedHashMap<>();
        final BlockPos anchor, controller,port,core,thread,storage,drive,cpu,energy;final String label, missing;final boolean nativeControl;
        boolean ticket;int phase, stockAt; Future<ICraftingPlan> plan;
        Trial(String label,BlockPos a,String missing,boolean nativeControl){
            this.label=label;anchor=a;this.missing=missing;this.nativeControl=nativeControl;
            controller=a.offset(nativeControl?0:1,nativeControl?5:2,nativeControl?3:1);
            port=a.offset(nativeControl?6:3,nativeControl?5:2,3);
            core=a.offset(nativeControl?3:2,nativeControl?5:2,nativeControl?3:2);
            thread=a.offset(nativeControl?4:3,nativeControl?5:3,3);
            storage=a.offset(1,1,1);
            drive=a.offset(nativeControl?7:2,nativeControl?5:1,nativeControl?3:1);
            cpu=a.offset(nativeControl?8:2,nativeControl?5:3,nativeControl?3:1);
            energy=a.offset(nativeControl?7:1,nativeControl?4:1,3);
        }
        void check(String key,boolean ok){checks.put(key,ok);if(!ok)throw new AssertionError(label+"."+key);}
    }
    private static final AEItemKey LOG=AEItemKey.of(Items.OAK_LOG), PLANK=AEItemKey.of(Items.OAK_PLANKS);
    private static MinecraftServer server;private static Path dir;private static volatile boolean done;private static int tick;
    private static ItemStack pattern;
    public static boolean finished(){return done;}
    public static void start(MinecraftServer s,Path path){
        if(!s.isSameThread()){s.execute(()->start(s,path));return;}
        if(server!=null)return;server=s;dir=path;
        var version=ModList.get().getModContainerById("ae2lt").map(x->x.getModInfo().getVersion().toString());
        if(version.isEmpty()){report.put("skipped","native Lightning Tech not installed");finish(null);return;}
        report.put("ae2lt_version",version.get());
        try{
            var l=s.overworld();
            pattern=encode();for(var trial:cases){report.put(trial.label,trial.checks);build(l,trial);}
            NeoForge.EVENT_BUS.addListener(HubMatterWarpingMatrixProbe::tick);
        }catch(Throwable t){finish(t);}
    }
    @SuppressWarnings("unchecked")
    private static ItemStack encode(){
        var recipe=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager().byKey(ResourceLocation.parse("minecraft:oak_planks")).orElseThrow();
        ItemStack[] inputs=new ItemStack[9];Arrays.fill(inputs,ItemStack.EMPTY);inputs[0]=new ItemStack(Items.OAK_LOG);
        return PatternDetailsHelper.encodeCraftingPattern(recipe,inputs,new ItemStack(Items.OAK_PLANKS,4),false,false);
    }
    private static void set(ServerLevel l,BlockPos p,String name,boolean east){
        var id=ResourceLocation.fromNamespaceAndPath("ae2lt",name);
        if(!BuiltInRegistries.BLOCK.containsKey(id))throw new IllegalArgumentException("official block absent: "+id);
        var state=BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        if(east){
            if(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))state=state.setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.EAST);
            else if(state.hasProperty(BlockStateProperties.FACING))state=state.setValue(BlockStateProperties.FACING,Direction.EAST);
            else throw new IllegalStateException("controller lacks orientation");
        }
        // Do not copy guide's formed flag; native scanning or hub attachment must form it.
        l.setBlockAndUpdate(p,state);
    }
    private static void build(ServerLevel l,Trial c)throws Exception{
        c.ticket=l.setChunkForced(c.anchor.getX()>>4,c.anchor.getZ()>>4,true);l.getChunk(c.anchor);
        if(!c.ticket)throw new IllegalStateException("fixture chunk already forced");
        if(c.nativeControl){
            var controllerType=Class.forName("com.moakiee.ae2lt.blockentity.MatrixControllerBlockEntity");
            byte[] bytes;
            try(var in=controllerType.getResourceAsStream(PATH)){
                if(in==null)throw new IllegalStateException("official native guide asset inaccessible");
                bytes=in.readAllBytes();
            }
            report.put("native_guide_template_sha256",HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
            var r=Pattern.compile("\\{pos: \\[([0-9]+), ([0-9]+), ([0-9]+)\\], state: \"ae2lt:([a-z0-9_]+)[^\"]*\"\\}");
            var m=r.matcher(new String(bytes,StandardCharsets.UTF_8));int blocks=0;
            while(m.find()){
                var name=m.group(4);var pos=c.anchor.offset(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)));
                set(l,pos,name,name.equals(CONTROLLER));blocks++;
            }
            c.checks.put("real_guide_voxels",blocks);c.check("loaded_all_official_guide_voxels",blocks>400);
        }else{
            for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
                int n=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
                l.setBlockAndUpdate(c.anchor.offset(x,y,z),(n>=2?ModBlocks.HUB_FRAME.get():n==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get()).defaultBlockState());
            }
            for(var row:Map.of(CONTROLLER,c.controller,PORT,c.port,CORE,c.core,THREAD,c.thread,STORAGE,c.storage).entrySet()){
                if(!Objects.equals(c.missing,row.getKey()))set(l,row.getValue(),row.getKey(),row.getKey().equals(CONTROLLER));
            }
            l.setBlockAndUpdate(c.anchor.offset(1,3,2),AEBlocks.CONTROLLER.block().defaultBlockState());
        }
        l.setBlockAndUpdate(c.drive,AEBlocks.DRIVE.block().defaultBlockState());
        l.setBlockAndUpdate(c.cpu,AEBlocks.CRAFTING_STORAGE_1K.block().defaultBlockState());
        l.setBlockAndUpdate(c.energy,AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        var d=(DriveBlockEntity)l.getBlockEntity(c.drive);d.getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
    }
    private static void tick(ServerTickEvent.Post e){
        if(done||e.getServer()!=server)return;
        try{
            if(++tick>1200)throw new AssertionError("timeout: "+cases.stream().map(c->c.label+"/"+c.phase).toList());
            if(tick<50)return;
            for(var c:cases)advance(server.overworld(),c);
            if(cases.stream().allMatch(c->c.phase==6))finish(null);
        }catch(Throwable t){finish(t);}
    }
    private static Object reflect(Object receiver,String method)throws Exception{return receiver.getClass().getMethod(method).invoke(receiver);}
    private static void advance(ServerLevel l,Trial c)throws Exception{
        if(c.phase==6)return;
        var ctrl=l.getBlockEntity(c.controller);
        var drive=(DriveBlockEntity)l.getBlockEntity(c.drive);
        var port=l.getBlockEntity(c.port);
        if(ctrl==null||drive==null)return;
        if(c.phase==0){
            if(c.nativeControl){
                // The native controller's actual GUI action, not writing its FORMED flag.
                var p=server.getPlayerList().getPlayers().getFirst();
                ctrl.getClass().getMethod("scanAndForm",ServerPlayer.class).invoke(ctrl,p);
            }else if(HubStructures.find(l,c.anchor)==null)return;
            c.phase=1;return;
        }
        var grid=drive.getMainNode().getGrid();if(grid==null||!drive.getMainNode().isActive())return;
        var storage=grid.getStorageService().getInventory();var service=grid.getCraftingService();var source=IActionSource.ofMachine(drive);
        var positive=c.missing==null;
        if(c.phase==1){
            c.checks.put("controller_formed",(Boolean)reflect(ctrl,"isFormed"));
            c.checks.put("native_slots",reflect(ctrl,"getPatternSlotCount"));
            if(service.getCpus().isEmpty())return;
            if(positive && !((Boolean)reflect(ctrl,"isFormed") && port instanceof AENetworkedBlockEntity n
                && n.getMainNode().getGrid()==grid && n.getMainNode().isActive()))return;
            if(positive){
                c.check("real_formed_port_and_storage_are_both_native", (Boolean)reflect(port,"isFormed")
                    && l.getBlockEntity(c.storage) instanceof PatternContainer);
                var physical=(PatternContainer)l.getBlockEntity(c.storage);
                c.check("native_storage_slot_contains_only_one_real_pattern",physical.getTerminalPatternInventory().insertItem(0,pattern.copy(),false).isEmpty()
                    && physical.getTerminalPatternInventory().getStackInSlot(0).getCount()==1);
            }else{
                var missingAt=switch(c.missing){case PORT -> c.port; case STORAGE -> c.storage; case CORE -> c.core; case THREAD -> c.thread; default -> throw new IllegalStateException(c.missing);};
                c.check("original_required_component_is_really_missing",l.getBlockState(missingAt).is(ModBlocks.HUB_PLACEHOLDER.get()));
                // Keep a physical encoded pattern in each negative fixture whenever its original storage exists.
                if(l.getBlockEntity(c.storage) instanceof PatternContainer physical){
                    var handler=(net.neoforged.neoforge.items.IItemHandlerModifiable)reflect(physical,"getInventory");
                    handler.setStackInSlot(0,pattern.copy());
                    c.check("negative_with_storage_still_has_one_physical_pattern",handler.getStackInSlot(0).getCount()==1);
                }
            }
            c.check("one_log_stock_and_no_output",storage.getAvailableStacks().get(PLANK)==0&&storage.insert(LOG,1,Actionable.MODULATE,source)==1);
            c.stockAt=tick;c.phase=2;return;
        }
        if(c.phase==2){
            if(tick<c.stockAt+35 || storage.getAvailableStacks().get(LOG)!=1)return;
            var patterns=service.getCraftingFor(PLANK);
            c.checks.put("live_grid_pattern_count",patterns.size());
            c.check("craftable_visibility_matches_complete_native_parts",positive==!patterns.isEmpty());
            c.plan=service.beginCraftingCalculation(l,()->source,PLANK,4,CalculationStrategy.REPORT_MISSING_ITEMS);
            c.phase=3;return;
        }
        if(c.phase==3&&c.plan.isDone()){
            var p=c.plan.get();
            c.checks.put("actual_plan_simulation",p.simulation());
            c.checks.put("actual_plan_missing",p.missingItems().keySet().stream().map(k->k+"="+p.missingItems().get(k)).toList());
            if(positive){
                c.check("live_ae2_plan_consumes_exactly_the_native_input",!p.simulation()&&p.missingItems().isEmpty()&&p.usedItems().get(LOG)==1);
                c.check("real_native_cpu_accepts_job_using_matrix_provider",service.submitJob(p,null,null,false,source).successful());
            }else c.check("native_planner_never_claims_a_missing_component_can_craft",p.simulation()||!p.missingItems().isEmpty());
            c.stockAt=tick;c.phase=4;return;
        }
        if(c.phase==4){
            if(positive){
                if(storage.getAvailableStacks().get(PLANK)<4)return;
                c.check("without_any_assembler_matrix_returns_exact_output",storage.getAvailableStacks().get(LOG)==0
                    && storage.getAvailableStacks().get(PLANK)==4 && storage.extract(PLANK,4,Actionable.MODULATE,source)==4);
            } else{
                if(tick-c.stockAt<60)return;
                c.check("no_free_output_or_input_loss_with_missing_component",storage.getAvailableStacks().get(LOG)==1
                    &&storage.getAvailableStacks().get(PLANK)==0);
            }
            c.checks.put("finished_tick",tick);c.phase=6;
        }
    }
    private static void finish(Throwable t){
        if(done)return;
        if(!report.containsKey("skipped"))report.put("passed",t==null);
        if(t!=null){report.put("failure",t.toString());t.printStackTrace();}
        report.put("ticks",tick);
        try{Files.writeString(dir.resolve("hub-matter-warping-matrix.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));}
        catch(Exception e){e.printStackTrace();}
        finally{
            for(var c:cases)if(c.ticket)server.overworld().setChunkForced(c.anchor.getX()>>4,c.anchor.getZ()>>4,false);
            done=true;
        }
    }
}
