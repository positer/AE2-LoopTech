package com.example.ae2hubprobe;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import appeng.helpers.patternprovider.PatternContainer;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.parts.encoding.PatternEncodingTerminalPart;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Exercises the pinned EAEP release's real mapped provider discovery and slot transfer. */
public final class HubEaepUploadProbe {
    private static final BlockPos A=new BlockPos(164,232,4), P=A.offset(1,1,2), Q=A.offset(3,1,2), TERM=A.offset(-1,1,2);
    private static final Map<String,Object> result=new LinkedHashMap<>();
    private static MinecraftServer server;
    private static Path dir;
    private static PatternEncodingTerminalPart part;
    private static volatile boolean done;
    private static boolean ticket;
    private static int ticks;
    public static boolean finished(){return done;}
    public static void start(MinecraftServer server,Path out){
        if(!server.isSameThread()){server.execute(()->start(server,out));return;}
        if(HubEaepUploadProbe.server!=null)return;
        HubEaepUploadProbe.server=server;dir=out;
        if(!ModList.get().isLoaded("extendedae_plus")){result.put("skipped","ExtendedAE Plus not installed");finish(null);return;}
        try{
            var l=server.overworld();
            ticket=l.setChunkForced(A.getX()>>4,A.getZ()>>4,true);l.getChunk(A);
            for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
                int n=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
                l.setBlockAndUpdate(A.offset(x,y,z),(n>=2?ModBlocks.HUB_FRAME.get():n==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get()).defaultBlockState());
            }
            l.setBlockAndUpdate(P,AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
            l.setBlockAndUpdate(Q,AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
            l.setBlockAndUpdate(A.offset(2,2,2),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            l.setBlockAndUpdate(TERM,AEBlocks.CABLE_BUS.block().defaultBlockState());
            var cable=(CableBusBlockEntity)l.getBlockEntity(TERM);
            var player=server.getPlayerList().getPlayers().getFirst();
            cable.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT),null,player);
            part=cable.addPart(AEParts.PATTERN_ENCODING_TERMINAL.get(),Direction.WEST,player);
            if(part==null)throw new AssertionError("external AE2 terminal not placed");
            NeoForge.EVENT_BUS.addListener(HubEaepUploadProbe::tick);
        }catch(Throwable e){finish(e);}
    }
    private static void check(String name,boolean passed){result.put(name,passed);if(!passed)throw new AssertionError(name);}
    private static int total(PatternProviderBlockEntity be){
        var inv=be.getLogic().getPatternInv();
        int n=0;for(int i=0;i<inv.size();i++)n+=inv.getStackInSlot(i).getCount();return n;
    }
    @SuppressWarnings("unchecked")
    private static void tick(ServerTickEvent.Post event){
        if(done||event.getServer()!=server)return;
        try{
            if(++ticks>250)throw new AssertionError("external terminal/provider grid readiness timeout");
            if(ticks<20 || part.getActionableNode()==null || !part.getActionableNode().isActive())return;
            var l=server.overworld();
            var a=(PatternProviderBlockEntity)l.getBlockEntity(P);
            var b=(PatternProviderBlockEntity)l.getBlockEntity(Q);
            if(HubStructures.find(l,P)==null || !a.getMainNode().isActive() || !b.getMainNode().isActive())return;
            var player=server.getPlayerList().getPlayers().getFirst();
            var menu=new PatternEncodingTermMenu(199,player.getInventory(),part);
            Class<?> eaep=Class.forName("com.extendedae_plus.util.uploadPattern.ProviderUploadUtil");
            result.put("eaepVersion",ModList.get().getModContainerById("extendedae_plus").orElseThrow().getModInfo().getVersion().toString());
            var h=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager().byKey(ResourceLocation.parse("minecraft:oak_planks")).orElseThrow();
            var key=(String)Class.forName("com.extendedae_plus.util.uploadPattern.RecipeTypeNameConfig").getMethod("mapRecipeTypeToSearchKey",Recipe.class).invoke(null,h.value());
            var list=(List<PatternContainer>)eaep.getMethod("listAvailableProvidersFromGrid",PatternEncodingTermMenu.class).invoke(null,menu);
            var display=eaep.getMethod("getProviderDisplayName",PatternContainer.class);
            var dest=(String)display.invoke(null,b);
            var other=(String)display.invoke(null,a);
            result.put("mappedKey",key);result.put("candidateA",other);result.put("candidateB",dest);
            check("external_terminal_same_real_grid",part.getActionableNode().getGrid()==b.getMainNode().getGrid());
            check("both_real_hub_providers_match_eaep_recipe_key",key!=null && !key.isBlank() && list.contains(a) && list.contains(b)
              && dest.equals(other) && dest.toLowerCase(Locale.ROOT).contains(key.toLowerCase(Locale.ROOT))
              && other.toLowerCase(Locale.ROOT).contains(key.toLowerCase(Locale.ROOT)));
            var setter=eaep.getMethod("setEncodedPatternSlot",Object.class,ItemStack.class);
            var getter=eaep.getMethod("getEncodedPatternSlot",Object.class);
            var upload=eaep.getMethod("uploadFromEncodingMenuToProviderByIndex",ServerPlayer.class,PatternEncodingTermMenu.class,int.class);
            var i=list.indexOf(b);
            var inputs=new ItemStack[9];Arrays.fill(inputs,ItemStack.EMPTY);inputs[0]=new ItemStack(Items.OAK_LOG);
            var good=PatternDetailsHelper.encodeCraftingPattern(h,inputs,new ItemStack(Items.OAK_PLANKS,4),false,false);
            setter.invoke(null,menu,good.copy());
            check("eaep_actual_upload_returns_success","SUCCESS".equals(upload.invoke(null,player,menu,i).toString()));
            check("one_and_only_one_in_selected_physical_slot",total(a)==0 && total(b)==1
                && ItemStack.isSameItemSameComponents(b.getLogic().getPatternInv().getStackInSlot(0),good));
            check("original_encoded_slot_is_consumed",((net.minecraft.world.inventory.Slot)getter.invoke(null,menu)).getItem().isEmpty());
            var bad=PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(AEItemKey.of(Items.OAK_LOG),1)),
                List.of(new GenericStack(AEItemKey.of(Items.OAK_PLANKS),4)));
            setter.invoke(null,menu,bad.copy());
            check("eaep_actual_processing_upload_denied",!"SUCCESS".equals(upload.invoke(null,player,menu,i).toString()));
            var residual=((net.minecraft.world.inventory.Slot)getter.invoke(null,menu)).getItem();
            check("denied_processing_neither_copied_nor_lost",total(a)==0&&total(b)==1&&residual.getCount()==1
                && ItemStack.isSameItemSameComponents(bad,residual));
            // Also exercise EAEP's genuine no-provider-index path with a distinct recipe. The
            // selected path above verifies mapping/physical ownership; this one delegates choice.
            var birch=(RecipeHolder<CraftingRecipe>)(Object)server.getRecipeManager().byKey(ResourceLocation.parse("minecraft:birch_planks")).orElseThrow();
            inputs[0]=new ItemStack(Items.BIRCH_LOG);
            var automatic=PatternDetailsHelper.encodeCraftingPattern(birch,inputs,new ItemStack(Items.BIRCH_PLANKS,4),false,false);
            setter.invoke(null,menu,automatic.copy());
            var auto=eaep.getMethod("uploadFromEncodingMenuToAnyProvider",ServerPlayer.class,PatternEncodingTermMenu.class);
            check("eaep_automatic_upload_returns_success",(Boolean)auto.invoke(null,player,menu));
            check("automatic_upload_moves_exactly_one_to_real_hub_slots",total(a)+total(b)==2
                && ((net.minecraft.world.inventory.Slot)getter.invoke(null,menu)).getItem().isEmpty()
                && List.of(a,b).stream().map(pp->pp.getLogic().getPatternInv()).flatMap(inv->
                java.util.stream.IntStream.range(0,inv.size()).mapToObj(inv::getStackInSlot))
                .filter(s->ItemStack.isSameItemSameComponents(s,automatic)).count()==1);
            finish(null);
        }catch(Throwable failure){finish(failure);}
    }
    private static void finish(Throwable failure){
        if(done)return;
        if(failure!=null){result.put("failure",failure.toString());failure.printStackTrace();}
        if(!result.containsKey("skipped"))result.put("passed",failure==null);
        result.put("ticks",ticks);
        try{Files.writeString(dir.resolve("hub-eaep-upload.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));}
        catch(Exception write){write.printStackTrace();}
        finally{
            if(ticket)server.overworld().setChunkForced(A.getX()>>4,A.getZ()>>4,false);
            done=true;
        }
    }
}
