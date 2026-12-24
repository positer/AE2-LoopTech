package com.example.ae2hubprobe;

import appeng.api.upgrades.IUpgradeableObject;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.menu.AEBaseMenu;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubBlockEntity;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.ui.HubMenu;
import com.example.ae2lightoptimizer.hub.ui.HubUi;
import com.google.gson.Gson;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Real dedicated test-world inventory, menus and server-side client-action handlers; not a fake slot model. */
public final class HubUiProbe {
    private static final BlockPos ORIGIN=new BlockPos(8,240,8), FACE=ORIGIN.offset(2,2,0),
            A=ORIGIN.offset(1,1,1),B=ORIGIN.offset(1,1,3),PROVIDER=ORIGIN.offset(1,1,2),
            GAP=ORIGIN.offset(3,3,3);
    private static final Map<String,Object> results=new LinkedHashMap<>();
    private static Path out; private static int t,ticket,capacity; private static volatile boolean done;
    private static ItemStack previous;
    public static boolean finished(){return done;}
    private static void check(String key,boolean ok){results.put(key,ok); if(!ok)throw new IllegalStateException(key);}
    public static void start(MinecraftServer s,Path evidence){
        out=evidence.resolve("ui-interactions.json");
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),"tp @a 10.5 240 6.5 0 0");
        var l=s.overworld();
        l.setChunkForced(0,0,true);
        l.setBlockAndUpdate(new BlockPos(10,239,6),Blocks.SMOOTH_STONE.defaultBlockState());
        for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
            int faces=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
            var block=faces>=2?ModBlocks.HUB_FRAME.get():faces==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
            l.setBlockAndUpdate(ORIGIN.offset(x,y,z),block.defaultBlockState());
        }
        l.setBlockAndUpdate(PROVIDER,AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        l.setBlockAndUpdate(ORIGIN.offset(1,2,1),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        l.setBlockAndUpdate(ORIGIN.offset(1,2,2),AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
        l.removeBlock(GAP,false);
        l.setBlockAndUpdate(A,AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
        l.setBlockAndUpdate(B,AEBlocks.MOLECULAR_ASSEMBLER.block().defaultBlockState());
        for(int z=1;z<=3;z++)l.setBlockAndUpdate(ORIGIN.offset(3,1,z),AEBlocks.DRIVE.block().defaultBlockState());
        l.setBlockAndUpdate(ORIGIN.offset(3,2,3),AEBlocks.DRIVE.block().defaultBlockState());
        for(int z=1;z<=3;z++)l.setBlockAndUpdate(ORIGIN.offset(2,1,z),AEBlocks.DRIVE.block().defaultBlockState());
        l.setBlockAndUpdate(ORIGIN.offset(3,2,1),AEBlocks.DRIVE.block().defaultBlockState());
        NeoForge.EVENT_BUS.addListener(HubUiProbe::step);
    }
    private static void step(ServerTickEvent.Post event){
        if(done || out==null)return; t++;
        var s=event.getServer();var l=s.overworld();var players=s.getPlayerList().getPlayers();
        if(players.isEmpty()) {if(t>160)finish(null,new IllegalStateException("no live player")); return;}
        var p=players.get(0);
        try {
            if(t==40){
                check("one_interior_air_rejects_closed_shell",HubStructures.find(l,FACE)==null);
                l.setBlockAndUpdate(GAP,ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
            } else if(t==90){
                check("formed_before_use",HubStructures.find(l,FACE)!=null);
                HubUi.open(p,(HubBlockEntity)l.getBlockEntity(FACE));
            } else if(t==112){
                check("native_member_list_opened_for_client",p.containerMenu instanceof HubMenu);
                var menu=(HubMenu)p.containerMenu;
                menu.pageTo(menu.pages-1);
                menu.broadcastChanges();
            } else if(t==138){
                check("native_member_list_opened",p.containerMenu instanceof HubMenu);
                var menu=(HubMenu)p.containerMenu;
                menu.pageTo(0);menu.broadcastChanges();
                results.put("member_count",menu.memberCount);results.put("page1_zero_based",menu.page);results.put("page_count",menu.pages);results.put("pattern_slots",menu.patternSlots);
                check("real_page_one",menu.pages>=2 && menu.entries().size()==HubMenu.PAGE_SIZE);
                check("aggregate_slots_from_real_provider",menu.patternSlots>0);
                ticket=menu.entries().get(0).ticket();menu.pageTo(1);menu.broadcastChanges();menu.select(ticket);
                results.put("requested_page_zero_based",menu.page);
                check("old_page_ticket_rejected",p.containerMenu==menu && menu.page==1);
                var accumulated=new ArrayList<HubMenu.Entry>();
                for(int page=0;page<menu.pages;page++){
                    menu.pageTo(page);menu.broadcastChanges();accumulated.addAll(menu.entries());
                }
                var openable=accumulated.stream().filter(HubMenu.Entry::available).count();
                var flags=accumulated.stream().map(HubMenu.Entry::available).toList();
                results.put("openable_count",openable);results.put("ordered_availability",flags);
                check("available_rows_precede_all_unavailable_across_pages",openable>HubMenu.PAGE_SIZE
                        && flags.size()==menu.memberCount && openable<flags.size()
                        && flags.subList(0,(int)openable).stream().allMatch(Boolean::booleanValue)
                        && flags.subList((int)openable,flags.size()).stream().noneMatch(Boolean::booleanValue));
                var tail=menu.entries().stream().filter(e->!e.available()).findFirst().orElseThrow();
                menu.select(tail.ticket());
                check("disabled_tail_ticket_cannot_open",p.containerMenu==menu);
                check("structural_placeholder_excluded_from_list",accumulated.stream().noneMatch(e->e.x()==GAP.getX()
                        && e.y()==GAP.getY() && e.z()==GAP.getZ()));
                menu.pageTo(0);menu.broadcastChanges();
                var row=menu.entries().stream().filter(e->e.x()==PROVIDER.getX()&&e.y()==PROVIDER.getY()&&e.z()==PROVIDER.getZ()).findFirst().orElseThrow();
                menu.select(row.ticket());
                results.put("opened_menu_class",p.containerMenu.getClass().getName());results.put("provider_position",PROVIDER.toShortString());
                check("native_provider_menu_targets_real_be",p.containerMenu instanceof AEBaseMenu target && target.getBlockEntity()==l.getBlockEntity(PROVIDER));
            } else if(t==149){
                var machine=(IUpgradeableObject)l.getBlockEntity(A);
                capacity=machine.getUpgrades().getMaxInstalled(AEItems.SPEED_CARD.asItem());
                check("native_upgrade_limit",capacity>0 && capacity<64);
                previous=p.getItemInHand(InteractionHand.MAIN_HAND).copy();
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(AEItems.SPEED_CARD.asItem(),capacity+1));
                p.setShiftKeyDown(true);
                check("accepted_upgrade_gesture",HubUi.insertUpgrades(p,(HubBlockEntity)l.getBlockEntity(FACE),InteractionHand.MAIN_HAND));
                p.setShiftKeyDown(false);
                results.put("main_hand_count_after_insert",p.getItemInHand(InteractionHand.MAIN_HAND).getCount());results.put("first_installed",cards(l,A));results.put("second_installed",cards(l,B));results.put("offered_cards",capacity+1);
                check("stack_consumed_exactly_once",p.getItemInHand(InteractionHand.MAIN_HAND).isEmpty());
                check("first_machine_filled_before_second",cards(l,A)==capacity && cards(l,B)==1);
                l.setBlockAndUpdate(GAP,Blocks.AIR.defaultBlockState());
            } else if(t==180){
                results.put("menu_after_break",p.containerMenu.getClass().getName());
                check("native_member_menu_closed_on_break",p.containerMenu==p.inventoryMenu);
                check("unformed_members_retain_upgrades",cards(l,A)==capacity && cards(l,B)==1);
                check("interior_air_definitely_breaks_formed_hub",HubStructures.find(l,FACE)==null);
                l.setBlockAndUpdate(GAP,ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
            } else if(t==222){
                check("restore_interior_placeholder_reforms",HubStructures.find(l,FACE)!=null && cards(l,A)==capacity && cards(l,B)==1);
                finish(p,null);
            }
        }catch(Throwable e){finish(p,e);}
    }
    private static int cards(net.minecraft.server.level.ServerLevel l,BlockPos pos){return ((IUpgradeableObject)l.getBlockEntity(pos)).getUpgrades().getInstalledUpgrades(AEItems.SPEED_CARD.asItem());}
    private static void finish(ServerPlayer p,Throwable e){
        try{
            if(p!=null){p.setShiftKeyDown(false);if(previous!=null)p.setItemInHand(InteractionHand.MAIN_HAND,previous);p.closeContainer();}
            if(e!=null)results.put("failure",e.toString());
            results.put("passed",e==null);
            Files.writeString(out,new Gson().toJson(results));
        }catch(Exception io){throw new RuntimeException(io);} finally{done=true;}
    }
}