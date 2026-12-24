package com.example.ae2hubprobe;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.me.helpers.IGridConnectedBlockEntity;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.parts.encoding.PatternEncodingTerminalPart;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.addon.HubAddons;
import com.google.gson.GsonBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.Future;

/** Live differential for base/Plus roles, native Super roles, and bare-hybrid/upload-only controls.
 * An incomplete control is reported explicitly and does not certify super-hub functionality. */
public final class HubEaepMatrixCoresProbe {
    private static final String[] CASES={"ordinary_native","ordinary_hub","super_native","bare_hybrid_hub","upload_only_hub"};
    private static final String EAE="extendedae:assembler_matrix_", EAEP="extendedae_plus:",
            SUPER=EAEP+"super_assembler_matrix_";
    private static final Map<String,Object> report=new LinkedHashMap<>();
    private static Map<String,Object> row;
    private static MinecraftServer server;
    private static ServerLevel l;
    private static ServerPlayer player;
    private static Path out;
    private static int scenario, stage, elapsed, stageTicks, size, failed, endCase=CASES.length;
    private static BlockPos a,power,drive,terminal,cpu;
    private static BlockPos pattern, basePattern, hybrid, plusCrafter, baseCrafter, speed, upload, hole;
    private static boolean ownsTicket;
    private static volatile boolean done;
    private static PatternEncodingTerminalPart part;
    private static ItemStack card,processing;
    private static Future<ICraftingPlan> plan;
    private static Object beforeCluster;
    private static Class<?> uploadApi;
    private static Method uploadMethod, encodedSlot;
    private static final AEItemKey LOG=AEItemKey.of(Items.OAK_LOG), PLANK=AEItemKey.of(Items.OAK_PLANKS);

    public static boolean finished(){return done;}
    public static void start(MinecraftServer s,Path evidence){
        if(!s.isSameThread()){s.execute(()->start(s,evidence));return;}
        if(server!=null)return;
        out=evidence;server=s;l=s.overworld();
        if(!ModList.get().isLoaded("extendedae_plus")){report.put("skipped","official ExtendedAE Plus not installed");finish(null);return;}
        try{
            player=s.getPlayerList().getPlayers().isEmpty() ? net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l) : s.getPlayerList().getPlayers().getFirst();
            report.put("eaep",ModList.get().getModContainerById("extendedae_plus").orElseThrow().getModInfo().getVersion().toString());
            report.put("eae",ModList.get().getModContainerById("extendedae").orElseThrow().getModInfo().getVersion().toString());
            String v=(String)report.get("eaep");
            String util=switch(v){
                case "1.6.3" -> "ExtendedAEPatternUploadUtil";
                case "1.6.4","1.6.4.1" -> "MatrixUploadUtil";
                default -> throw new IllegalStateException("unverified EAEP ABI "+v);
            };
            uploadApi=Class.forName("com.extendedae_plus.util.uploadPattern."+util);
            uploadMethod=uploadApi.getMethod("uploadFromEncodingMenuToMatrix",ServerPlayer.class,PatternEncodingTermMenu.class);
            encodedSlot=Class.forName("com.extendedae_plus.mixin.ae2.accessor.PatternEncodingTermMenuAccessor").getMethod("eap$getEncodedPatternSlot");
            String only=System.getenv("AE2LPT_QA_EAEP_CASE");
            if(only!=null && !only.isBlank()){
                int selected=Arrays.asList(CASES).indexOf(only);
                if(selected<0)throw new IllegalArgumentException("unknown EAEP fixture case: "+only);
                report.put("selected_only",only);
                scenario=selected;endCase=selected+1;
            }
            makePatterns();
            make();
            NeoForge.EVENT_BUS.addListener(HubEaepMatrixCoresProbe::tick);
        }catch(Throwable t){finish(t);}
    }
    @SuppressWarnings("unchecked")
    private static void makePatterns(){
        var r=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager().byKey(ResourceLocation.parse("minecraft:oak_planks")).orElseThrow();
        var in=new ItemStack[9];Arrays.fill(in,ItemStack.EMPTY);in[0]=new ItemStack(Items.OAK_LOG);
        card=PatternDetailsHelper.encodeCraftingPattern(r,in,new ItemStack(Items.OAK_PLANKS,4),false,false);
        processing=PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(LOG,1)),List.of(new GenericStack(PLANK,4)));
    }
    private static boolean hub(){return scenario==1 || scenario>=3;}
    private static Block block(String id){
        var b=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        if(b==Blocks.AIR)throw new AssertionError("missing native block "+id);return b;
    }
    private static void put(BlockPos p, Block b){l.setBlockAndUpdate(p,b.defaultBlockState());}
    private static void make(){
        row=new LinkedHashMap<>();report.put(CASES[scenario],row);stage=0;stageTicks=0;
        plan=null;beforeCluster=null;
        a=new BlockPos(598+64*scenario,220,5);
        ownsTicket=l.setChunkForced(a.getX()>>4,a.getZ()>>4,true);l.getChunk(a);
        size=scenario>=2?3:4;
        for(int x=0;x<size;x++)for(int y=0;y<size;y++)for(int z=0;z<size;z++){
            int boundaries=(edge(x)?1:0)+(edge(y)?1:0)+(edge(z)?1:0);
            Block b;
            if(hub())b=boundaries>=2?ModBlocks.HUB_FRAME.get():boundaries==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
            else if(scenario==2)b=boundaries>=2?block(SUPER+"frame"):boundaries==1?block(SUPER+"wall"):block(EAEP+"assembler_matrix_hybrid_plus");
            else b=boundaries>=2?block(EAE+"frame"):boundaries==1?block(EAE+"wall"):block(EAE+"speed");
            put(a.offset(x,y,z),b);
        }
        pattern=a.offset(1,1,1);basePattern=a.offset(1,1,2);plusCrafter=a.offset(1,2,1);baseCrafter=a.offset(1,2,2);
        speed=a.offset(2,1,1);hybrid=a.offset(2,1,2);upload=a.offset(2,2,1);
        if(scenario<=1){
            put(pattern,block(EAEP+"assembler_matrix_pattern_plus"));put(basePattern,block(EAE+"pattern"));
            put(plusCrafter,block(EAEP+"assembler_matrix_crafter_plus"));put(baseCrafter,block(EAE+"crafter"));
            put(speed,block(EAEP+"assembler_matrix_speed_plus"));put(hybrid,block(EAEP+"assembler_matrix_hybrid_plus"));
        }else if(scenario==3)put(pattern,block(EAEP+"assembler_matrix_hybrid_plus"));
        else if(scenario==4)put(pattern,block(EAEP+"assembler_matrix_upload_core"));
        hole=a.offset(0,1,1);
        power=a.offset(-1,2,2);drive=a.offset(-1,1,1);cpu=a.offset(-1,1,2);terminal=a.offset(-1,2,1);
        put(power,AEBlocks.CREATIVE_ENERGY_CELL.block());
        put(drive,AEBlocks.DRIVE.block());
        ((DriveBlockEntity)l.getBlockEntity(drive)).getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
        put(cpu,AEBlocks.CRAFTING_STORAGE_1K.block());
        put(terminal,AEBlocks.CABLE_BUS.block());
        var cable=(CableBusBlockEntity)l.getBlockEntity(terminal);
        cable.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT),null,player);
        part=cable.addPart(AEParts.PATTERN_ENCODING_TERMINAL.get(),Direction.WEST,player);
        if(part==null)throw new AssertionError("external encoding terminal unavailable");
        row.put("physical_pattern_entity",l.getBlockEntity(pattern).getClass().getName());
    }
    private static boolean edge(int v){return v==0||v==size-1;}
    private static Object call(Object o,String n)throws Exception{return o.getClass().getMethod(n).invoke(o);}
    private static BlockEntity tile(BlockPos p){return l.getBlockEntity(p);}
    private static IGrid grid(BlockPos p){
        var node=((IGridConnectedBlockEntity)tile(p)).getMainNode();
        return node.isActive()?node.getGrid():null;
    }
    private static InternalInventory inv(BlockPos p)throws Exception{return (InternalInventory)call(tile(p),"getPatternInventory");}
    private static int threads(BlockEntity c)throws Exception{
        for(Class<?> cl=c.getClass();cl!=null;cl=cl.getSuperclass())try{
            var f=cl.getDeclaredField("threads");f.setAccessible(true);
            return Array.getLength(f.get(c));
        }catch(NoSuchFieldException ignored){}
        throw new AssertionError("native crafter thread array unavailable");
    }
    private static long count(ItemStack type)throws Exception{
        if(scenario==4)return 0;
        int n=0;
        for(var p:scenario<=1?List.of(pattern,basePattern,hybrid):List.of(pattern)){
            var inv=inv(p);for(int i=0;i<inv.size();i++){
                var s=inv.getStackInSlot(i);if(ItemStack.isSameItemSameComponents(s,type))n+=s.getCount();
            }
        }
        return n;
    }
    private static void expect(String key,boolean ok){row.put(key,ok);if(!ok)throw new AssertionError(CASES[scenario]+": "+key);}
    private static void next(int value){stage=value;stageTicks=0;}
    private static void upload(ItemStack s,boolean allowed,String check)throws Exception{
        var menu=new PatternEncodingTermMenu(198,player.getInventory(),part);
        var n=count(s);
        var slot=(net.minecraft.world.inventory.Slot)encodedSlot.invoke(menu); slot.set(s.copy());
        var result=(Boolean)uploadMethod.invoke(null,player,menu);
        var pending=slot.getItem();
        expect(check,result==allowed && count(s)==(allowed?n+1:n)
            && (allowed?pending.isEmpty():pending.getCount()==1&&ItemStack.isSameItemSameComponents(s,pending)));
        slot.set(ItemStack.EMPTY);
    }
    private static void tick(ServerTickEvent.Post e){
        if(done||e.getServer()!=server)return;
        try{
            elapsed++;stageTicks++;
            if(stageTicks>270)throw new AssertionError(CASES[scenario]+" timeout in stage "+stage+" context="+row);
            if(stageTicks<10)return;
            if(hub()&&stage!=6&&HubStructures.find(l,a)==null)return;
            Object cluster=call(tile(pattern),scenario==2?"eap$getSuperMatrixCluster":"getCluster");
            if(stage==6){
                if(cluster!=null)return;
                if(hub()&&HubStructures.find(l,a)!=null)return;
                expect("broken_geometry_deactivates_without_moving_encoded_pattern",count(card)==1);
                put(hole,hub()?ModBlocks.HUB_GLASS.get():scenario==2?block(SUPER+"wall"):block(EAE+"wall"));
                next(7);return;
            }
            if(stage==0)row.put("native_cluster_observed",cluster!=null);
            if(stage==0 && scenario>=3){
                if(stageTicks<90)return;
                expect("incomplete_matrix_stays_unformed_with_hub_online",cluster==null && grid(drive)!=null);
                completeCase(null);return;
            }
            if(cluster==null)return;
            var g=grid(drive);
            var endpoint=scenario==2 ? (BlockEntity)call(cluster,"getCore") : tile(pattern);
            var node=part.getActionableNode();
            var ownerGrid=endpoint==null?null:grid(endpoint.getBlockPos());
            if(stage==0){
                row.put("physical_network_owner",endpoint==null?"absent":endpoint.getClass().getName());
                row.put("member_pattern_node_active",grid(pattern)!=null);
                row.put("native_owner_active",ownerGrid!=null);
                row.put("external_terminal_active",node!=null && node.isActive());
                row.put("external_drive_active",g!=null);
            }
            if(g==null||node==null||!node.isActive()||node.getGrid()!=g||ownerGrid!=g)return;
            if(stage==0){
                row.put("same_real_grid",true);
                if(scenario<=1){
                    expect("pattern_slots_plus_72_base_36_hybrid_72",inv(pattern).size()==72&&inv(basePattern).size()==36&&inv(hybrid).size()==72);
                    expect("actual_array_plus_32_base_8",threads(tile(plusCrafter))==32&&threads(tile(baseCrafter))==8);
                    expect("native_speed_tier_5",((Integer)call(cluster,"getSpeedCore"))==5);
                    expect("ordinary_hybrid_does_not_elect_super_core",call(tile(hybrid),"eap$getSuperMatrixCluster")==null);
                    if(hub()){
                        var actualRate=HubAddons.matrixSpeed(l,Objects.requireNonNull(HubStructures.find(l,a)));
                        if(actualRate==0)return; expect("native_hub_dispatch_rate",actualRate==100);
                    }
                    upload(card,false,"no_upload_core_no_matrix_auto_upload");
                    beforeCluster=cluster;
                    put(upload,block(EAEP+"assembler_matrix_upload_core"));next(1);return;
                }
                if(scenario==2){
                    var core=call(cluster,"getCore");var stats=call(cluster,"getStats");
                    expect("native_real_core_and_hybrid_72_slots",core instanceof BlockEntity && (Boolean)call(core,"isCore")
                        && inv(pattern).size()==72 && ((Integer)call(stats,"patternCapacity"))==72);
                    expect("native_512_jobs_and_speed_tier_1",((Integer)call(stats,"parallelBudget"))==512
                        && ((Integer)call(stats,"speedTier"))==1 && ((Integer)call(stats,"singleCraftTicks"))==10);
                    expect("native_default_no_upload_core_stat",!((Boolean)call(stats,"uploadEnabled")));
                    upload(card,true,"native_super_real_port_upload_without_extra_core");
                    upload(processing,false,"processing_native_rejection_conserves_slots");
                    next(2);return;
                }
                if(scenario==4){
                    expect("upload_core_alone_has_no_slots_speed_or_crafter",((List<?>)call(cluster,"getPatterns")).isEmpty()
                        && ((Integer)call(cluster,"getSpeedCore"))==0 && HubAddons.matrixSpeed(l,Objects.requireNonNull(HubStructures.find(l,a)))==0);
                    expect("upload_core_alone_has_no_super_owner",call(tile(pattern),"eap$getSuperMatrixCluster")==null);
                    upload(card,false,"upload_core_alone_does_not_accept_pattern");
                    completeCase(null);return;
                }
                expect("ordinary_fallback_retains_72_slots",inv(pattern).size()==72);
                expect("no_super_owner_synthesized",call(tile(pattern),"eap$getSuperMatrixCluster")==null);
                expect("no_virtual_crafter_or_speed_without_real_components",HubAddons.matrixSpeed(l,Objects.requireNonNull(HubStructures.find(l,a)))==0
                    && ((Integer)call(cluster,"getSpeedCore"))==0);
                upload(card,false,"no_port_or_upload_without_native_equipment");
                inv(pattern).setItemDirect(0,card.copy());
                row.put("super_hub_compatibility","NOT_IMPLEMENTED: no native super frame/wall owner port in this control");
                put(hole,Blocks.AIR);next(6);return;
            }
            if(stage==1){
                if(cluster==beforeCluster || call(tile(upload),"getCluster")!=cluster)return;
                expect("reformed_native_upload_core_membership",grid(upload)==g);
                upload(card,true,"real_upload_core_transfers_exactly_one_pattern");
                upload(processing,false,"processing_native_rejection_conserves_slots");
                next(2);return;
            }
            var cs=g.getCraftingService();
            var storage=g.getStorageService().getInventory();
            var src=IActionSource.ofMachine((DriveBlockEntity)tile(drive));
            if(stage==2){
                if(cs.getCpus().isEmpty()||!cs.getCraftingFor(PLANK).iterator().hasNext())return;
                expect("insert_one_log_into_real_storage",storage.insert(LOG,1,Actionable.MODULATE,src)==1);
                plan=cs.beginCraftingCalculation(l,()->src,PLANK,4,CalculationStrategy.REPORT_MISSING_ITEMS);
                next(3);return;
            }
            if(stage==3&&plan.isDone()){
                var job=plan.get();
                expect("real_cpu_accepts_autocrafting",!job.simulation() && job.missingItems().isEmpty()
                    && cs.submitJob(job,null,null,false,src).successful());
                next(4);return;
            }
            if(stage==4&&storage.getAvailableStacks().get(PLANK)>=4){
                expect("real_grid_exact_1_log_to_4_planks_once",storage.getAvailableStacks().get(PLANK)==4
                    && storage.getAvailableStacks().get(LOG)==0 && count(card)==1);
                put(hole,Blocks.AIR);next(6);return;
            }
            if(stage==7){
                expect("reformed_geometry_keeps_original_slot_contents",count(card)==1);
                completeCase(null);
            }
        }catch(Throwable t){completeCase(t);}
    }
    private static void completeCase(Throwable why){
        row.put("passed",why==null);
        if(why!=null){failed++;row.put("error",why.toString());row.put("stage",stage);why.printStackTrace();}
        release();scenario++;
        if(scenario==endCase){finish(null);return;}
        try{make();}catch(Throwable t){finish(t);}
    }
    private static void release(){if(ownsTicket){l.setChunkForced(a.getX()>>4,a.getZ()>>4,false);ownsTicket=false;}}
    private static void finish(Throwable t){
        if(done)return;
        if(t!=null){report.put("error",t.toString());report.put("case",scenario<CASES.length?CASES[scenario]:"complete");report.put("stage",stage);t.printStackTrace();}
        if(!report.containsKey("skipped"))report.put("passed",t==null && failed==0);
        report.put("ticks",elapsed);
        try{Files.createDirectories(out);Files.writeString(out.resolve("hub-eaep-matrix-cores.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));}
        catch(Exception e){throw new IllegalStateException(e);}
        finally{release();done=true;}
    }
}
