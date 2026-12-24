package com.example.ae2hubprobe;

import appeng.core.definitions.AEBlocks;
import appeng.menu.AEBaseMenu;
import com.example.ae2lightoptimizer.client.FactoryIconButton;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.ui.HubMenu;
import com.google.gson.GsonBuilder;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Real 13³ multiblock, 29 physical AE2 BEs, actual client clicks and fresh server replies. */
final class HubLargeUiScene {
    private static final BlockPos A=new BlockPos(64,230,80), FACE=A.offset(6,6,0);
    private static final int TOTAL=29, TARGET=11;
    private final MinecraftServer server;
    private final Path evidence;
    private final Map<String,Object> report=new LinkedHashMap<>();
    private final List<BlockPos> members=new ArrayList<>();
    private final Map<BlockPos,Block> placed=new LinkedHashMap<>();
    private final Runnable exit;
    private volatile boolean built, pending, serverVerified, staleChecked, staleRejected, nativeChecked, serverNativeTarget;
    private double shellDistance, memberDistance; private boolean verifyingNative;
    private volatile Throwable buildFailure;
    private int ticks, phase, at, row, staleTicket; private boolean staleSubmitted;
    private boolean done;
    HubLargeUiScene(MinecraftServer server,Path evidence,Runnable exit){
        this.server=server; this.evidence=evidence;this.exit=exit;
        server.execute(this::build);
    }
    private void check(String label,boolean ok){
        report.put(label,ok); if(!ok)throw new IllegalStateException(label);
    }
    private void build(){
        try{
            var l=server.overworld();
            for(int x=1;x<=11;x+=2)for(int y=1;y<=3;y+=2)for(int z=1;z<=5;z+=2){
                if(members.size()<TOTAL)members.add(A.offset(x,y,z));
            }
            var variants=List.<Block>of(AEBlocks.DRIVE.block(),AEBlocks.MOLECULAR_ASSEMBLER.block(),
                    AEBlocks.INTERFACE.block(),AEBlocks.IO_PORT.block(),AEBlocks.ENERGY_CELL.block(),
                    AEBlocks.CRAFTING_STORAGE_1K.block(),AEBlocks.CRAFTING_ACCELERATOR.block(),
                    AEBlocks.PATTERN_PROVIDER.block(),AEBlocks.CREATIVE_ENERGY_CELL.block());
            for(int i=0;i<TOTAL;i++)placed.put(members.get(i), i==TARGET?AEBlocks.PATTERN_PROVIDER.block()
                    : i==0?AEBlocks.CONTROLLER.block():variants.get(i%variants.size()));
            cmd("time set noon");
            cmd("gamemode creative @a");
            // Keeping a real standing platform is essential while the separate exterior camera is active.
            for(int x=-1;x<=1;x++)for(int z=-1;z<=0;z++)
                l.setBlockAndUpdate(FACE.offset(x,-2,-3+z),Blocks.QUARTZ_BLOCK.defaultBlockState());
            cmd("tp @a 70.5 235 77.5 0 0");
            var frame=block("ae2lpt:loop_integration_hub_frame");
            var glass=block("ae2lpt:loop_integration_hub_glass");
            var filler=block("ae2lpt:loop_integration_hub_placeholder");
            if(frame==Blocks.AIR||glass==Blocks.AIR||filler==Blocks.AIR)throw new IllegalStateException("Actual shell blocks missing");
            int cx=A.getX()>>4,cz=A.getZ()>>4;
            l.setChunkForced(cx,cz,true);
            l.getChunk(cx,cz);
            for(int x=0;x<13;x++)for(int y=0;y<13;y++)for(int z=0;z<13;z++){
                var pos=A.offset(x,y,z);
                int faces=(x==0||x==12?1:0)+(y==0||y==12?1:0)+(z==0||z==12?1:0);
                var material=faces>=2?frame:faces==1?glass:placed.getOrDefault(pos,filler);
                l.setBlockAndUpdate(pos,material.defaultBlockState());
            }
            built=true;
        }catch(Throwable e){buildFailure=e;}
    }
    private void verifyServer(){
        server.execute(()->{
            try{
                var l=server.overworld();
                var hub=HubStructures.find(l,FACE);
                if(hub==null||(hub.sizeX()!=13 || hub.sizeY()!=13 || hub.sizeZ()!=13)||!hub.members().equals(members))throw new IllegalStateException("Not a formed 13³ and same actual 29 members");
                if(placed.entrySet().stream().anyMatch(e->l.getBlockEntity(e.getKey())==null||!l.getBlockState(e.getKey()).is(e.getValue())))
                    throw new IllegalStateException("Physical member identity mismatch");
                serverVerified=true;
            }catch(Throwable e){buildFailure=e;}
        });
    }
    private static Block block(String id){return BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(id));}
    private void cmd(String s){server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),s);}
    private boolean formed(Minecraft mc){
        var st=mc.level.getBlockState(FACE);
        var p=st.getBlock().getStateDefinition().getProperty("formed");
        return p!=null&&Boolean.TRUE.equals(st.getValue(p));
    }
    private void hideCursor(Minecraft mc){
        try{
            try{var m=mc.mouseHandler.getClass().getDeclaredMethod("onMove",long.class,double.class,double.class);
                m.setAccessible(true);m.invoke(mc.mouseHandler,org.lwjgl.glfw.GLFW.glfwGetCurrentContext(),24.0,24.0);}
            catch(NoSuchMethodException ignored){ }
        }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
    }
    private void exterior(Minecraft mc){
        var eye=new ArmorStand(mc.level,0,0,0);
        double yaw=Math.toRadians(27), pitch=Math.toRadians(22),d=25,flat=d*Math.cos(pitch);
        eye.setPos(70.5+flat*Math.sin(yaw),236.5+d*Math.sin(pitch)-eye.getEyeHeight(),86.5-flat*Math.cos(yaw));
        eye.setYRot(27);eye.setXRot(22);eye.setOldPosAndRot();eye.setYHeadRot(27);eye.yHeadRotO=27;
        mc.options.hideGui=true;mc.setCameraEntity(eye);
    }
    private void open(Minecraft mc){
        mc.setCameraEntity(mc.player);mc.options.hideGui=false;hideCursor(mc);
        report.put("player_standing_before_shell_"+phase,mc.player.position().toString());
        check("player_in_reach_of_real_shell_"+phase,mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(FACE))<4.5);
        var hit=new BlockHitResult(Vec3.atCenterOf(FACE).add(0,0,-.5),Direction.NORTH,FACE,false);
        report.put("shell_real_right_click_"+phase,mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit).toString());
    }
    private void shot(Minecraft mc,String file){
        pending=true;
        Screenshot.grab(evidence.toFile(),file+".png",mc.getMainRenderTarget(),1, msg->mc.execute(()->pending=false));
    }
    private void next(int state){phase=state;at=ticks;}
    private HubMenu page(Minecraft mc,int index,int count){
        if(mc.screen==null||!mc.screen.getClass().getSimpleName().equals("HubScreen")
                ||!(mc.player.containerMenu instanceof HubMenu menu)
                ||menu.page!=index||menu.memberCount!=TOTAL||menu.entries().size()!=count)return null;
        check("real_three_pages",menu.pages==3&&menu.windowRows==10);
        return menu;
    }
    private List<AbstractWidget> rows(Minecraft mc){
        return mc.screen.children().stream().filter(w->w.getClass().getSimpleName().equals("HubMemberRow"))
                .map(w->(AbstractWidget)w).filter(w->w.visible).toList();
    }
    private FactoryIconButton arrow(Minecraft mc,boolean forward){
        String key="gui.ae2lpt.hub."+(forward?"next":"previous");
        return mc.screen.children().stream().filter(FactoryIconButton.class::isInstance)
                .map(FactoryIconButton.class::cast)
                .filter(w->w.visible&&w.getMessage().getContents() instanceof TranslatableContents t&&t.getKey().equals(key))
                .findFirst().orElseThrow();
    }
    private boolean click(Minecraft mc,AbstractWidget w){
        double x=w.getX()+w.getWidth()/2.0, y=w.getY()+w.getHeight()/2.0;
        return mc.screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(0,0)),false);
    }

    void tick(Minecraft mc){
        if(done||mc.player==null||mc.level==null)return;
        try{
            if(++ticks>900){
                report.put("last_screen_and_position",(mc.screen==null?"none":mc.screen.getClass().getName())+" "+mc.player.position());
                if(mc.player.containerMenu instanceof HubMenu last){
                    report.put("last_client_page",List.of(last.page,last.pages,last.memberCount,last.entries().size()));
                }
                throw new IllegalStateException("Timeout in real UI step "+phase);
            }
            if(buildFailure!=null)throw new IllegalStateException("Large hub fixture",buildFailure);
            if(!built||pending||ticks-at<10)return;
            switch(phase){
                case 0 -> { if(!formed(mc))return;verifyServer();exterior(mc);next(1); }
                case 1 -> {
                    if(!serverVerified||ticks-at<28)return;
                    report.put("cube_width",13); report.put("real_members",TOTAL);
                    long variants=placed.values().stream().distinct().count();
                    report.put("distinct_ae2_members",variants);check("eight_or_more_real_AE2_types",variants>=8);
                    shot(mc,"L00-real-13-cube");next(2);
                }
                case 2 -> { open(mc); next(3); }
                case 3 -> {
                    var first=page(mc,0,10);if(first==null)return;
                    staleTicket=first.entries().get(1).ticket();
                    check("first_page_10_visible",rows(mc).size()==10);
                    check("disabled_previous_first_page",!arrow(mc,false).active&&arrow(mc,true).active);
                    click(mc,arrow(mc,false));next(4);
                }
                case 4 -> {
                    check("left_edge_click_stays_page_one",page(mc,0,10)!=null);
                    shot(mc,"L01-members-page-1");next(5);
                }
                case 5 -> { check("actual_first_next_accepted",click(mc,arrow(mc,true)));next(6); }
                case 6 -> {
                    var p=page(mc,1,10);if(p==null)return;
                    if(!staleSubmitted){
                        staleSubmitted=true;
                        server.execute(()->{
                            var player=server.getPlayerList().getPlayers().getFirst();
                            if(player.containerMenu instanceof HubMenu active && active.page==1){
                                active.select(staleTicket);
                                staleRejected=player.containerMenu==active && active.page==1;
                            }
                            staleChecked=true;
                        });
                        return;
                    }
                    if(!staleChecked)return;
                    check("server_rejected_previous_page_row_ticket",staleRejected);
                    check("second_page_10_visible",rows(mc).size()==10);
                    check("second_page_both_native_buttons",arrow(mc,true).active&&arrow(mc,false).active);
                    shot(mc,"L02-members-page-2");next(7);
                }
                case 7 -> { check("actual_second_next_accepted",click(mc,arrow(mc,true)));next(8); }
                case 8 -> {
                    if(page(mc,2,9)==null)return;
                    check("last_page_9_visible",rows(mc).size()==9);
                    check("disabled_next_last_page",!arrow(mc,true).active&&arrow(mc,false).active);
                    click(mc,arrow(mc,true));next(9);
                }
                case 9 -> {
                    check("right_edge_click_stays_last_page",page(mc,2,9)!=null);
                    shot(mc,"L03-members-last-page");next(10);
                }
                case 10 -> { check("actual_previous_accepted",click(mc,arrow(mc,false)));next(11); }
                case 11 -> {
                    var menu=page(mc,1,10);if(menu==null)return;
                    check("real_returned_to_second_page",true);
                    var target=members.get(TARGET);
                    row=-1;
                    for(int i=0;i<menu.entries().size();i++){
                        var e=menu.entries().get(i);
                        if(e.x()==target.getX()&&e.y()==target.getY()&&e.z()==target.getZ()
                                &&e.blockId().equals("ae2:pattern_provider")&&e.available()){row=i;break;}
                    }
                    check("second_page_has_actual_pattern_provider",row>=0);
                    check("actual_second_page_member_click",click(mc,rows(mc).get(row)));
                    next(12);
                }
                case 12 -> {
                    if(ticks-at<16 || mc.screen==null||!mc.screen.getClass().getSimpleName().equals("PatternProviderScreen"))return;
                    if(!verifyingNative){
                        verifyingNative=true;
                        server.execute(()->{
                            var player=server.getPlayerList().getPlayers().getFirst();
                            var target=members.get(TARGET);
                            shellDistance=player.getEyePosition().distanceTo(Vec3.atCenterOf(FACE));
                            memberDistance=player.getEyePosition().distanceTo(Vec3.atCenterOf(target));
                            serverNativeTarget=player.containerMenu instanceof AEBaseMenu ae
                                    && ae.getBlockEntity()==server.overworld().getBlockEntity(target);
                            nativeChecked=true;
                        });
                        return;
                    }
                    if(!nativeChecked)return;
                    report.put("server_eye_distance_to_shell",shellDistance);
                    report.put("server_eye_distance_to_member",memberDistance);
                    check("remote_member_native_menu_stable_and_server_real",serverNativeTarget&&shellDistance<4.5&&memberDistance>8);
                    check("real_ae2_native_target_block_entity",mc.player.containerMenu instanceof AEBaseMenu nativeMenu
                            && nativeMenu.getBlockEntity()!=null&&nativeMenu.getBlockEntity().getBlockPos().equals(members.get(TARGET)));
                    shot(mc,"L04-member-native-provider");next(13);
                }
                case 13 -> { mc.player.closeContainer();next(14); }
                case 14 -> { if(mc.screen!=null)return; open(mc);next(15); }
                case 15 -> {
                    var first=page(mc,0,10);if(first==null)return;
                    staleTicket=first.entries().get(1).ticket();
                    check("close_native_and_reopen_real_hub_list",true);
                    shot(mc,"L05-hub-list-reopened");next(16);
                }
                case 16 -> finish(null);
                default -> throw new IllegalStateException("Unexpected stage "+phase);
            }
        }catch(Throwable e){finish(e);}
    }
    private void finish(Throwable failure){
        if(done)return;done=true;
        report.put("ticks",ticks);report.put("passed",failure==null);
        if(failure!=null){report.put("failure",failure.toString());failure.printStackTrace();}
        try{Files.writeString(evidence.resolve("hub-large-member-ui.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));}
        catch(Exception e){throw new IllegalStateException(e);}
        finally{exit.run();}
    }
}

