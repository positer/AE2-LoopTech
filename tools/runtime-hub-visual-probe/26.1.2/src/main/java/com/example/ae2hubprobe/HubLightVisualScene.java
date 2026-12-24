package com.example.ae2hubprobe;

import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.hub.HubBlock;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.phys.Vec3;
import appeng.core.definitions.AEBlocks;

/** Native client and server light checks in an isolated QA world, without touching render/light internals. */
final class HubLightVisualScene {
    private static final BlockPos O = new BlockPos(526,254,526);
    private static final BlockPos CORNER=O.offset(5,5,5), FACE=O.offset(2,2,0);
    private static final BlockPos CPU=O.offset(1,3,1), PROVIDER=O.offset(3,3,1),
        PLACEHOLDER=O.offset(2,2,2), CONTROLLER=O.offset(2,3,1), ENERGY=O.offset(2,3,2);
    private static final BlockPos AUX=O.offset(21,0,0), AUX_LIGHT=AUX.offset(1,1,1), AUX_CORNER=AUX.offset(2,2,2);
    private static final BlockPos MAX=O.offset(42,-9,0), MAX_CORNER=MAX.offset(12,12,12);
    private static final int NIGHT=18000;
    private final boolean quick;
    private final boolean ring;
    private static final BlockPos CONTACT=O.offset(5,2,5), TOUCH=O.offset(6,2,5);
    private final Runnable onFinished;
    private final MinecraftServer server;
    private final Path evidence;
    private final Map<String,Object> result=new LinkedHashMap<>();
    private int meshFrame, meshLastTick;
    private int ticks, changedAt, step, snapStep=-1;
    private boolean grabbing, finished;
    private Vec3 cameraPosition;
    private CompletableFuture<Map<String,Object>> sampling;
    private final Map<String,Object> meta=new LinkedHashMap<>();
    private int darkExterior;
    private static final int NORMAL_FOV=42;
    private static final double GAMMA=0.0;
    private static final int WAIT=48;

    HubLightVisualScene(MinecraftServer s, Path p){
        this(s,p,Set.of("HubGreyQuickScene","HubRingQuickScene").contains(System.getProperty("ae2hub.onlyProbes","")),
                "HubRingQuickScene".equals(System.getProperty("ae2hub.onlyProbes","")),Minecraft.getInstance()::stop);
    }

    HubLightVisualScene(MinecraftServer s, Path p, boolean photosOnly, boolean ringOnly, Runnable onFinished){
        server=s;evidence=p;quick=photosOnly;ring=ringOnly;this.onFinished=onFinished;
        var client=Minecraft.getInstance();
        if(ring&&client.screen!=null&&client.player!=null){
            client.player.closeContainer();
            client.setScreen(null);
        }
        meta.put("test", ring?"Same-camera RGB exterior, static window ring; real abutting frame add/remove and break/reform":quick?"Grey frame daytime virtual studio, no numeric light test":"Fixed Minecraft nighttime, no night vision, native world block light");
        meta.put("gamma",GAMMA); meta.put("dayTime",quick?6000:NIGHT);
        var grayResource=Minecraft.getInstance().getResourceManager().getResource(net.minecraft.resources.Identifier.parse(
            "ae2lpt:textures/block/integration_hub/frame_controller_gray.png")).orElseThrow();
        meta.put("active_grey_sprite_resource_pack",grayResource.sourcePackId());
        try {
            var art=Class.forName("com.example.ae2lightoptimizer.client.HubControllerMeshSprite");
            meta.put("active_native_mesh_resource_pack",art.getField("sourcePack").get(null));
            int n=art.getField("opaquePerSheet").getInt(null);
            if(n!=996)throw new IllegalStateException("Installed native controller sprite alpha mask mismatch "+n);
            meta.put("active_native_controller_mesh_alpha_pixels",n);
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Missing native controller atlas texture",e);}

        meta.put("anchor",O.toShortString());meta.put("edge",6);
        if(!quick){
            meta.put("interior_cells",64);meta.put("max_hub_anchor",MAX.toShortString());meta.put("max_hub_interior_cells",1331);
            meta.put("restoration_control", "Separate 3 cube exposes the production compatibility adapter only to one test-only full native lit redstone ore (emission 9), allowing a real source underneath to be tested");
        }
        cmdAsync("time set "+(quick?6000:NIGHT),"weather clear","gamerule minecraft:advance_time false","gamerule minecraft:advance_weather false","gamerule minecraft:random_tick_speed 0","gamemode spectator @a","tp @a 528.5 256.5 522.8 0 0");
    }
    private void cmdAsync(String... commands){
        server.execute(()->{for(var c:commands)server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),c);});
    }
    private void capture(Minecraft mc, String name){
        grabbing=true;
        Screenshot.grab(evidence.toFile(),name+".png",mc.getMainRenderTarget(),1,msg->mc.execute(()->{
            grabbing=false;log("actual framebuffer "+name+" "+msg.getString()+" camera="+cameraPosition);
            if(!Files.isRegularFile(evidence.resolve("screenshots").resolve(name+".png"))){
                finish(mc,new AssertionError("Missing screenshot "+name));
            }
        }));
    }
    private void log(String line){
        try{Files.writeString(evidence.resolve("light-scene.log"),ticks+" "+line+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(Exception e){throw new RuntimeException(e);}
    }
    private static boolean flag(Level l,BlockPos p,String name){
        var st=l.getBlockState(p);var prop=st.getBlock().getStateDefinition().getProperty(name);
        return prop!=null && st.getValue(prop).equals(true);
    }
    private static int light(Level l,BlockPos p){return l.getBrightness(LightLayer.BLOCK,p);}
    private static Map<Integer,Integer> hist(Level l, BlockPos o, int edge){
        var out=new TreeMap<Integer,Integer>();
        for(var b:BlockPos.betweenClosed(o.offset(1,1,1),o.offset(edge-2,edge-2,edge-2)))out.merge(light(l,b),1,Integer::sum);
        return out;
    }
    private static Map<String,Object> measure(Level l){
        var out=new LinkedHashMap<String,Object>();
        out.put("native_sky_darken",l.getSkyDarken());
        out.put("formed",flag(l,FACE,"formed"));out.put("controller_online",flag(l,O,"controller_online"));
        out.put("hub_histogram",hist(l,O,6));
        out.put("max_13_cube_formed",flag(l,MAX,"formed"));
        out.put("max_13_cube_histogram",hist(l,MAX,13));
        out.put("cpu",light(l,CPU));out.put("provider",light(l,PROVIDER));
        out.put("placeholder",light(l,PLACEHOLDER));out.put("controller",light(l,CONTROLLER));
        out.put("glass",light(l,FACE));out.put("immediately_outside_glass",light(l,FACE.north()));
        out.put("glass_light_block",l.getBlockState(FACE).getLightDampening());
        out.put("native_ore_aux_formed",flag(l,AUX,"formed"));
        out.put("native_ore_light",light(l,AUX_LIGHT));
        out.put("ore_retains_lit_property",l.getBlockState(AUX_LIGHT).hasProperty(RedStoneOreBlock.LIT)&&l.getBlockState(AUX_LIGHT).getValue(RedStoneOreBlock.LIT));
        var chunks=new TreeMap<String,Object>();
        for(int x=0;x<=1;x++)for(int z=0;z<=1;z++) {
            var h=new TreeMap<Integer,Integer>();
            for(var p:BlockPos.betweenClosed(O.offset(1,1,1),O.offset(4,4,4)))if((p.getX()>>4)==(O.getX()>>4)+x && (p.getZ()>>4)==(O.getZ()>>4)+z)h.merge(light(l,p),1,Integer::sum);
            chunks.put(((O.getX()>>4)+x)+","+((O.getZ()>>4)+z),h);
        }
        out.put("by_chunk",chunks);
        var all=new TreeMap<String,Integer>();
        for(var p:BlockPos.betweenClosed(O.offset(1,1,1),O.offset(4,4,4)))all.put(p.toShortString(),light(l,p));
        out.put("all_internal_coordinates",all);
        int shellMax=0,adjacentOutsideMax=0;
        for(var p:BlockPos.betweenClosed(O,O.offset(5,5,5)))for(var d:net.minecraft.core.Direction.values()){
            var outer=p.relative(d);
            if(outer.getX()<O.getX()||outer.getY()<O.getY()||outer.getZ()<O.getZ()
              ||outer.getX()>O.getX()+5||outer.getY()>O.getY()+5||outer.getZ()>O.getZ()+5){
                shellMax=Math.max(shellMax,light(l,p));
                adjacentOutsideMax=Math.max(adjacentOutsideMax,light(l,outer));
            }
        }
        out.put("max_all_shell_block_light",shellMax);
        out.put("max_immediately_outside_all_six_faces",adjacentOutsideMax);

        return out;
    }
    private static boolean forms(Level l){return flag(l,FACE,"formed")&&flag(l,AUX,"formed");}
    private static boolean unloaded(ServerLevel l){
        for(int x=0;x<=1;x++)for(int z=0;z<=1;z++)if(l.getChunkSource().getChunkNow((O.getX()>>4)+x,(O.getZ()>>4)+z)!=null)return false;
        if(l.getChunkSource().getChunkNow(AUX.getX()>>4,AUX.getZ()>>4)!=null)return false;
        for(int x=MAX.getX()>>4;x<=MAX_CORNER.getX()>>4;x++)for(int z=MAX.getZ()>>4;z<=MAX_CORNER.getZ()>>4;z++)
            if(l.getChunkSource().getChunkNow(x,z)!=null)return false;
        return true;
    }
    private void waitStep(){step++; changedAt=ticks;sampling=null;snapStep=-1;}
    private void view(Minecraft mc){
        mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(NORMAL_FOV);
        mc.options.gamma().set(GAMMA);mc.options.hideGui=true;
        var camera=new ArmorStand(mc.level,0,0,0);
        double yaw=Math.toRadians(11),pitch=Math.toRadians(7),dist=10.2,hd=Math.cos(pitch)*dist;
        var at=new Vec3(O.getX()+3.0+Math.sin(yaw)*hd,O.getY()+3.0+Math.sin(pitch)*dist-camera.getEyeHeight(),O.getZ()+0.35-Math.cos(yaw)*hd);
        camera.setPos(at.x,at.y,at.z);camera.setYRot(11);camera.setXRot(7);camera.setOldPosAndRot();camera.setYHeadRot(11);camera.yHeadRotO=11;mc.setCameraEntity(camera);
        cameraPosition=at;
    }
    private void build(ServerLevel l,BlockPos at,int edge){
        for(int x=0;x<edge;x++)for(int y=0;y<edge;y++)for(int z=0;z<edge;z++){
            int planes=(x==0||x==edge-1?1:0)+(y==0||y==edge-1?1:0)+(z==0||z==edge-1?1:0);
            var block=planes>=2?ModBlocks.HUB_FRAME.get():planes==1?ModBlocks.HUB_GLASS.get():ModBlocks.HUB_PLACEHOLDER.get();
            if(x==edge-1&&y==edge-1&&z==edge-1)continue;
            l.setBlockAndUpdate(at.offset(x,y,z),block.defaultBlockState());
        }
    }
    private void prepare(ServerLevel l){
        for(int dx=-8;dx<=11;dx++)for(int dz=-10;dz<=12;dz++)
            l.setBlockAndUpdate(O.offset(dx,-1,dz),Blocks.SMOOTH_STONE.defaultBlockState());
        build(l,O,6);
        if(ring)l.setBlockAndUpdate(TOUCH,ModBlocks.HUB_FRAME.get().defaultBlockState());
        if(!quick){
            HubStructures.acceptAdditional((ll,pos,be)->ll==l&&pos.equals(AUX_LIGHT)&&l.getBlockState(pos).is(Blocks.REDSTONE_ORE));
            build(l,AUX,3);build(l,MAX,13);
            l.setBlockAndUpdate(AUX_LIGHT,Blocks.REDSTONE_ORE.defaultBlockState().setValue(RedStoneOreBlock.LIT,true));
        }
        l.setBlockAndUpdate(CPU,AEBlocks.CRAFTING_UNIT.block().defaultBlockState());
        l.setBlockAndUpdate(PROVIDER,AEBlocks.PATTERN_PROVIDER.block().defaultBlockState());
        l.setBlockAndUpdate(ENERGY,AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
    }
    private void cap(boolean closed){
        server.execute(()->{
            var l=server.overworld();
            if(closed){ l.setBlockAndUpdate(CORNER,ModBlocks.HUB_FRAME.get().defaultBlockState());l.setBlockAndUpdate(AUX_CORNER,ModBlocks.HUB_FRAME.get().defaultBlockState());l.setBlockAndUpdate(MAX_CORNER,ModBlocks.HUB_FRAME.get().defaultBlockState()); }
            else { l.removeBlock(CORNER,false);l.removeBlock(AUX_CORNER,false);l.removeBlock(MAX_CORNER,false); }
        });
    }
    private void checkpoint(Minecraft mc,String name,int expected,boolean formed,boolean online){
        if(snapStep!=step){
            snapStep=step;
            sampling=server.submit(()->measure(server.overworld()));
            return;
        }
        if(!sampling.isDone())return;
        var real=sampling.join();
        var client=measure(mc.level);
        // The client sky-darkening cache is not authoritative for command-frozen time.
        boolean good=((Integer)real.get("native_sky_darken"))>=4;
        for(var values:List.of(real,client)) {
            good&=Objects.equals(values.get("formed"),formed)&&Objects.equals(values.get("controller_online"),online);
            good&=Objects.equals(values.get("hub_histogram"),Map.of(expected,64));
            good&=Objects.equals(values.get("max_13_cube_formed"),formed);
            good&=Objects.equals(values.get("max_13_cube_histogram"),Map.of(expected,1331));
            good&=Objects.equals(values.get("glass_light_block"),15);
            good&=Objects.equals(values.get("glass"),darkExterior)&&Objects.equals(values.get("immediately_outside_glass"),darkExterior);
            good&=Objects.equals(values.get("max_all_shell_block_light"),darkExterior)
                 &&Objects.equals(values.get("max_immediately_outside_all_six_faces"),darkExterior);
            good&=Objects.equals(values.get("native_ore_aux_formed"),formed);
            good&=Objects.equals(values.get("native_ore_light"),formed?15:9)&&Boolean.TRUE.equals(values.get("ore_retains_lit_property"));
        }
        if(!good&&ticks-changedAt<210){snapStep=-1;return;}
        result.put(name,Map.of("passed",good,"server",real,"client",client));
        log("checkpoint "+name+" "+good+" hist(server/client)="+real.get("hub_histogram")+"/"+client.get("hub_histogram")
            +" maxShell/outside "+real.get("max_all_shell_block_light")+"/"+real.get("max_immediately_outside_all_six_faces")
            +" source-control "+real.get("native_ore_light")+"/client "+client.get("native_ore_light"));
        if(!good)throw new AssertionError("Native engine "+name+" check failed");
        waitStep();capture(mc,name);
    }
    void tick(Minecraft mc){
        if(finished)return;
        ++ticks;
        try {
            if(ticks>3500){throw new AssertionError("Timeout step "+step);}
            if(grabbing || mc.screen!=null || mc.getOverlay()!=null)return;
            var player=mc.player;
            if(step==0){
                if(player==null||player.distanceToSqr(O.getX()+2,O.getY()+2,O.getZ()-3)>80||!mc.level.isLoaded(FACE)||(!quick&&(!mc.level.isLoaded(AUX_LIGHT)||!mc.level.isLoaded(MAX_CORNER))))return;
                server.execute(()->prepare(server.overworld())); view(mc); waitStep();return;
            }
            if((ring || quick || step!=8) && ticks-changedAt<WAIT)return;
            if(ring){ringTick(mc);return;}
            if(quick){quickTick(mc);return;}
            switch(step){
                case 1 -> {darkExterior=0;checkpoint(mc,"01-night-unformed",0,false,false);}
                case 2 -> {cap(true);waitStep();}
                case 3 -> checkpoint(mc,"02-night-formed-no-controller",15,true,false);
                case 4 -> {server.execute(()->server.overworld().setBlockAndUpdate(CONTROLLER,AEBlocks.CONTROLLER.block().defaultBlockState()));waitStep();}
                case 5 -> checkpoint(mc,"03-night-formed-with-online-controller",15,true,true);
                case 6 -> {
                    mc.setCameraEntity(player);
                    cmdAsync("tp @a 790.5 254.0 790.5 0 0"); waitStep();
                }
                case 7 -> {
                    if(sampling==null)sampling=server.submit(()->Map.of("unloaded",unloaded(server.overworld())));
                    if(!sampling.isDone())return;
                    if(!Boolean.TRUE.equals(sampling.join().get("unloaded"))){sampling=null;return;}
                    result.put("physically_unloaded_all_four_target_chunks_and_auxiliary",true);result.put("physically_unloaded_all_max_cube_chunks",true);
                    cmdAsync("tp @a 528.5 256.5 522.8 0 0");waitStep();
                }
                case 8 -> {
                    if(player==null||player.distanceToSqr(O.getX()+2,O.getY()+2,O.getZ()-3)>80||!mc.level.isLoaded(FACE)||(!quick&&(!mc.level.isLoaded(AUX_LIGHT)||!mc.level.isLoaded(MAX_CORNER))))return;
                    view(mc);waitStep();
                }
                case 9 -> checkpoint(mc,"04-night-after-real-chunk-reload",15,true,true);
                case 10 -> {
                    // Remove controller first so an intrinsically active member cannot
                    // shift the reference. Native lit ore stays in the auxiliary structure.
                    server.execute(()->server.overworld().setBlockAndUpdate(CONTROLLER,ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState()));
                    cap(false);waitStep();
                }
                case 11 -> checkpoint(mc,"05-night-after-breaking-shell",0,false,false);
                case 12 -> {
                    cap(true);
                    server.execute(()->server.overworld().setBlockAndUpdate(CONTROLLER,AEBlocks.CONTROLLER.block().defaultBlockState()));
                    cmdAsync("time set noon");waitStep();
                }
                case 13 -> daytime(mc,true,"06-day-grey-frame-online");
                case 14 -> {
                    server.execute(()->server.overworld().setBlockAndUpdate(CONTROLLER,ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState()));
                    waitStep();
                }
                case 15 -> daytime(mc,false,"07-day-grey-frame-no-controller");
                case 16 -> {
                    server.execute(()->{
                        var l=server.overworld();
                        l.removeBlock(MAX_CORNER,false);l.removeBlock(AUX_CORNER,false);
                    });
                    waitStep();
                }
                case 17 -> {
                    var current=measure(mc.level);
                    if(Boolean.TRUE.equals(current.get("formed"))
                      &&Objects.equals(current.get("hub_histogram"),Map.of(15,64))
                      &&Boolean.FALSE.equals(current.get("max_13_cube_formed"))
                      &&Objects.equals(current.get("max_13_cube_histogram"),Map.of(0,1331))
                      &&Boolean.FALSE.equals(current.get("native_ore_aux_formed"))
                      &&Objects.equals(current.get("native_ore_light"),9)){
                        result.put("persisted_world_for_optional_cold_restart",current);
                        finish(mc,null);
                    }else if(ticks-changedAt>=210)throw new AssertionError("Final persisted state mismatch");
                }
                default -> throw new IllegalStateException("Unknown step "+step);
            }
        }catch(Throwable t){t.printStackTrace();finish(mc,t);}
    }
    private static boolean contactMatches(Level l, boolean assembled){
        return flag(l,CONTACT,"formed")==assembled && l.getBlockState(TOUCH).is(ModBlocks.HUB_FRAME.get())
            && flag(l,CONTACT,"up")&&flag(l,CONTACT,"down")&&!flag(l,CONTACT,"south")
            && flag(l,CONTACT,"north")==assembled&&flag(l,CONTACT,"west")==assembled
            && flag(l,CONTACT,"east")!=assembled;
    }
    private void contactTransition(Minecraft mc,boolean assembled,String key){
        if(contactMatches(mc.level,assembled)){result.put(key,true);waitStep();return;}
        if(ticks-changedAt>=210)throw new AssertionError("Real shell contact topology mismatch: "+key);
    }
    private void ringTick(Minecraft mc){
        switch(step){
            case 1 -> {
                server.execute(()->{
                    var l=server.overworld();
                    l.setBlockAndUpdate(CORNER,ModBlocks.HUB_FRAME.get().defaultBlockState());
                    l.setBlockAndUpdate(CONTROLLER,AEBlocks.CONTROLLER.block().defaultBlockState());
                });
                waitStep();
            }
            case 2 -> contactTransition(mc,true,"foreign_touch_does_not_become_inside");
            case 3 -> daytime(mc,true,"06-ring-online-phase-a");
            case 4 -> {
                server.execute(()->{
                    var l=server.overworld();
                    l.removeBlock(TOUCH,false);
                    l.setBlockAndUpdate(TOUCH,ModBlocks.HUB_FRAME.get().defaultBlockState());
                });
                waitStep();
            }
            case 5 -> contactTransition(mc,true,"foreign_touch_neighbor_updates_do_not_overwrite_formed_shape");
            case 6 -> daytime(mc,true,"07-ring-online-phase-b");
            case 7 -> {
                server.execute(()->server.overworld().setBlockAndUpdate(CONTROLLER,ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState()));
                waitStep();
            }
            case 8 -> daytime(mc,false,"08-ring-formed-no-controller");
            case 9 -> {
                server.execute(()->server.overworld().removeBlock(CORNER,false));waitStep();
            }
            case 10 -> contactTransition(mc,false,"break_restores_real_physical_neighbor_links");
            case 11 -> {
                server.execute(()->server.overworld().setBlockAndUpdate(CORNER,ModBlocks.HUB_FRAME.get().defaultBlockState()));
                waitStep();
            }
            case 12 -> contactTransition(mc,true,"reform_reinstates_geometry_not_foreign_touch");
            case 13 -> {
                server.execute(()->{
                    var l=server.overworld();
                    l.setBlockAndUpdate(CONTROLLER,AEBlocks.CONTROLLER.block().defaultBlockState());
                    l.setBlockAndUpdate(ENERGY,ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState());
                });waitStep();
            }
            case 14 -> meshSequence(mc,false,true,"controller-unpowered",4);
            case 15 -> {
                server.execute(()->server.overworld().setBlockAndUpdate(ENERGY,AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState()));
                waitStep();
            }
            case 16 -> meshSequence(mc,true,true,"controller-powered",13);
            case 17 -> {
                server.execute(()->server.overworld().setBlockAndUpdate(CONTROLLER,ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState()));
                waitStep();
            }
            case 18 -> meshSequence(mc,false,false,"controller-absent",4);
            case 19 -> finish(mc,null);
            default -> throw new IllegalStateException("Unknown ring stage "+step);
        }
    }

    private static boolean meshPaintReady(Level level,boolean online){
        for(var p:BlockPos.betweenClosed(O,CORNER)){
            var block=level.getBlockState(p);
            if(block.is(ModBlocks.HUB_FRAME.get())&&(!flag(level,p,"formed")||flag(level,p,"controller_online")!=online))return false;
        }
        return true;
    }
    private void meshSequence(Minecraft mc,boolean online,boolean hasController,String state,int frames){
        boolean ready=forms(mc.level)&&flag(mc.level,O,"controller_online")==online
                &&meshPaintReady(mc.level,online)
                &&mc.level.getBlockState(CONTROLLER).is(AEBlocks.CONTROLLER.block())==hasController;
        if(!ready){
            if(ticks-changedAt>=240)throw new AssertionError("Controller mesh sample state never settled: "+state);
            return;
        }
        if(ticks-meshLastTick<25)return;
        String name=String.format(java.util.Locale.ROOT,"mesh-%s-%02d",state,meshFrame++);
        result.put(name,Map.of("client_tick",ticks,"controller_online",online,"controller_present",hasController));
        meshLastTick=ticks;capture(mc,name);
        if(meshFrame>=frames){meshFrame=0;waitStep();}
    }

    private void quickTick(Minecraft mc){
        switch(step){
            case 1 -> {
                server.execute(()->{
                    var l=server.overworld();
                    l.setBlockAndUpdate(CORNER,ModBlocks.HUB_FRAME.get().defaultBlockState());
                    l.setBlockAndUpdate(CONTROLLER,AEBlocks.CONTROLLER.block().defaultBlockState());
                });
                waitStep();
            }
            case 2 -> daytime(mc,true,"06-day-grey-frame-online");
            case 3 -> {
                server.execute(()->server.overworld().setBlockAndUpdate(CONTROLLER,ModBlocks.HUB_PLACEHOLDER.get().defaultBlockState()));
                waitStep();
            }
            case 4 -> daytime(mc,false,"07-day-grey-frame-no-controller");
            case 5 -> finish(mc,null);
            default -> throw new IllegalStateException("Unknown quick stage "+step);
        }
    }
    private void daytime(Minecraft mc,boolean online,String name){
        if((quick?flag(mc.level,FACE,"formed"):forms(mc.level))&&flag(mc.level,O,"controller_online")==online&&meshPaintReady(mc.level,online)&&mc.level.getSkyDarken()<=2){
            result.put(name,Map.of("passed",true,"controller_online",online,"native_sky_darken",mc.level.getSkyDarken()));
            waitStep();capture(mc,name);
        } else if(ticks-changedAt>=210)throw new AssertionError("Daytime colour proof did not reach correct native state "+name);
    }
    private void finish(Minecraft mc,Throwable t){
        if(finished)return;
        finished=true;
        try{
            result.put("meta",meta); result.put("passed",t==null);result.put("client_ticks",ticks);
            if(t!=null)result.put("error",t.toString());
            Files.writeString(evidence.resolve(ring?"hub-rgb-ring.json":quick?"hub-grey-comparison.json":"hub-interior-light.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));
        }catch(Exception ex){ex.printStackTrace();}
        finally{onFinished.run();}
    }
}