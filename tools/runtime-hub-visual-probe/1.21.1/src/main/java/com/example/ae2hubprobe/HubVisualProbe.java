package com.example.ae2hubprobe;

import java.nio.file.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Opt-in isolated fixture. Only the real Minecraft framebuffer is saved. No forced FORMED states. */
@Mod(value="ae2hubprobe",dist=Dist.CLIENT)
public final class HubVisualProbe {
    private final boolean lightOnly=java.util.Set.of("HubLightVisualScene","HubGreyQuickScene","HubRingQuickScene")
        .contains(System.getProperty("ae2hub.onlyProbes",""));
    private HubLightVisualScene lightScene;
    private HubLargeUiScene largeUi;
    private HubOmniOverflowProbe omniOverflow;
    private boolean largeUiFinished;
    private final boolean ringAfterUi=Boolean.getBoolean("ae2hub.ringAfterUi")
        && java.util.Arrays.asList(System.getProperty("ae2hub.onlyProbes","").split(",")).contains("HubUiProbe");
    private final boolean greyAfterUpload="1".equals(System.getenv("AE2LPT_QA_COLOR_AFTER"))
        && java.util.Arrays.asList(System.getProperty("ae2hub.onlyProbes","").split(",")).contains("HubEaepUploadProbe");

    private final boolean coldLight="HubColdLightScene".equals(System.getProperty("ae2hub.onlyProbes"));
    private final boolean saveAudit="HubSaveChannelAuditProbe".equals(System.getProperty("ae2hub.onlyProbes"))
        || "HubSaveChannelAuditProbe".equals(System.getenv("AE2LPT_QA_PROBE"));
    private HubColdLightScene coldLightScene;
    private final boolean fastCpu=Boolean.getBoolean("ae2hub.fastCpuProbe");
    private final Path evidence=Path.of(System.getProperty("ae2hub.evidence")).toAbsolutePath();
    private static final String WORLD="AE2HubVisual";
    private static final BlockPos O=new BlockPos(8,240,8), CHECK=O.offset(2,2,0), MISSING=O.offset(4,4,4);
    private int studio; private boolean nightStarted,packOrdered; private volatile boolean packReloaded;
    private boolean started,shotPending,touched,requestedUi,clearMouse,hoverMouse,clickedMember,gallery; private volatile boolean geometryStarted,geometryDone;
    private int ticks,stage,extra,stageStart; private static final String[] EXTRAS={"HubLightningOptimizerProbe","HubFluxStorageProbe","HubEcoFunctionalProbe","HubTrinityStorageProbe","HubOmniSequenceProbe","HubGeometryProbe","HubCraftingProbe","HubChannelFixture","HubOptimizerSaturationProbe","HubOptimizerPlannerProbe","HubLightningSingleMembersProbe","HubMatrixFixture","HubAddonProviderProbe","HubEaepUploadProbe","HubEaepMatrixCoresProbe","HubQuantumFixture","HubQuantumRemoteFixture","HubNativeQuantumProbe","HubTianshuProbe","HubMatterWarpingMatrixProbe","HubInternalBlockersProbe","HubUiProbe","HubSplitProbe"}; private ArmorStand camera; private volatile String completed="";
    public HubVisualProbe() {
        if(Boolean.getBoolean("ae2hub.requireFrozen"))for (String mod : new String[]{"ae2lpt","ae2hubprobe"}){
            Path expected=evidence.resolve("game/mods/"+(mod.equals("ae2lpt")?"ae2lpt-frozen.jar":"ae2hubprobe.jar"));
            Path actual=net.neoforged.fml.ModList.get().getModFileById(mod).getFile().getFilePath().toAbsolutePath().normalize();
            try { if(!Files.isSameFile(expected,actual))throw new IllegalStateException("Class origin mismatch "+mod+" expected="+expected+" got="+actual); }
            catch(java.io.IOException e){throw new IllegalStateException(e);}
            log("verified native loader origin "+mod+" = "+actual);
        }
        NeoForge.EVENT_BUS.addListener(this::tick);
    }
    private void log(String s) { try {Files.createDirectories(evidence);Files.writeString(evidence.resolve("scene.log"),ticks+" "+s+"\n", StandardOpenOption.CREATE,StandardOpenOption.APPEND);} catch(Exception e){throw new RuntimeException(e);} }
    private static Block block(String id) {return BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(id));}
    private static boolean formed(BlockState s) {var prop=s.getBlock().getStateDefinition().getProperty("formed");return prop!=null && s.getValue(prop).equals(true);}
    private void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance(); ++ticks;
        if(saveAudit){
            var srv=mc.getSingleplayerServer();
            if(mc.level!=null && mc.player!=null && srv!=null){
                if(!touched){touched=true;stageStart=ticks;HubSaveChannelAuditProbe.start(srv,evidence);}
                if(HubSaveChannelAuditProbe.finished() || ticks-stageStart>4200){mc.stop();}
            }else if(ticks>2400){log("TEST BLOCKED: saveAudit world not reached");mc.stop();}
            return;
        }
        if(!started && ticks%120==0)log("pre-world screen="+(mc.screen==null?"null":mc.screen.getClass().getName())+" overlay="+(mc.getOverlay()==null?"null":mc.getOverlay().getClass().getName()));
        if(!started && ticks>2000){log("TEST BLOCKED: title not reached");mc.stop();return;}
        if(!started && mc.level==null && mc.getOverlay()==null && (mc.screen instanceof TitleScreen || mc.screen!=null && mc.screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen"))) {
            if(ticks<50)return;
            if(Boolean.getBoolean("ae2hub.expectPack")&&!packOrdered){
                var packs=mc.getResourcePackRepository();packs.reload();
                String overlay=packs.getAvailableIds().stream().filter(id->id.contains("hub-candidate.zip")).findFirst().orElseThrow();
                var ids=new java.util.ArrayList<String>(packs.getSelectedIds());ids.remove(overlay);ids.add(overlay);
                packs.setSelected(ids);packOrdered=true;log("explicit candidate order "+packs.getSelectedIds());mc.reloadResourcePacks().whenComplete((v,ex)->{if(ex!=null)log("candidate reload error "+ex);packReloaded=true;});return;
            }
            if(Boolean.getBoolean("ae2hub.expectPack") && !packReloaded)return;
            started=true;
            // A/B must use the same renderer/scene with a proven overlay, never a silently rejected zip.
            boolean expect=Boolean.getBoolean("ae2hub.expectPack");int pickedStates=0;
            for(String suffix: new String[]{"blockstates/loop_integration_hub_frame.json","blockstates/loop_integration_hub_glass.json","blockstates/loop_integration_hub_placeholder.json","models/block/integration_hub/ceramic_c.json","textures/block/integration_hub/ceramic.png","textures/block/integration_hub/spectral.png","textures/block/integration_hub/pane.png"}){
                var loc=net.minecraft.resources.ResourceLocation.parse("ae2lpt:"+suffix);
                var res=mc.getResourceManager().getResource(loc);
                if(res.isPresent()){String pack=res.get().sourcePackId();log("candidate resource "+suffix+" -> "+pack);if(suffix.startsWith("blockstates/") && pack.contains("hub-candidate.zip"))pickedStates++;}
            }
            if(expect&&pickedStates!=3)throw new IllegalStateException("Requested B candidate supplied none of the expected real active resources");

            var path=mc.gameDirectory.toPath().resolve("saves").resolve(WORLD);
            if("resume".equals(System.getProperty("ae2hub.cpuRestart"))){
                if(!Boolean.getBoolean("ae2hub.fastCpuProbe") || !Files.isRegularFile(evidence.resolve("restart-provenance.json")) || !Files.isRegularFile(path.resolve("level.dat")))
                    throw new IllegalStateException("Missing isolated CPU restart provenance");
                mc.options.pauseOnLostFocus=false;
                mc.createWorldOpenFlows().openWorld(WORLD,()->{throw new IllegalStateException("Failed to reopen isolated checkpoint");});return;
            }
    if(coldLight){
                if(!Files.isRegularFile(evidence.resolve("restart-provenance.json"))||!Files.isRegularFile(path.resolve("level.dat")))throw new IllegalStateException("Expected frozen QA save copy");
                mc.options.pauseOnLostFocus=false;
                mc.createWorldOpenFlows().openWorld(WORLD,()->{throw new IllegalStateException("Failed to reopen QA light checkpoint");});return;
            }
            if(Files.exists(path))throw new IllegalStateException("Refusing an existing save "+path);
            mc.options.pauseOnLostFocus=false;mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);
            mc.options.guiScale().set(2);mc.resizeDisplay();mc.getTutorial().stop();
            mc.options.tutorialStep=net.minecraft.client.tutorial.TutorialSteps.NONE;
            log("creating "+path);var set=new LevelSettings(WORLD,GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new net.minecraft.world.level.GameRules(),WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel(WORLD,set,new WorldOptions(0xAE2A015L,false,false),access -> fastCpu
                            ? access.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions()
                            : WorldPresets.createNormalWorldDimensions(access),mc.screen);return;
        }
        var server=mc.getSingleplayerServer();
        if(mc.level==null||mc.player==null||server==null||!WORLD.equals(server.getWorldData().getLevelName()))return;
        if (java.util.Set.of("NativePlannerCoexistenceProbe", "NativePlannerWithOmniProbe")
                .contains(System.getProperty("ae2hub.onlyProbes", ""))) {
            NativePlannerCoexistenceProbe.start(server, evidence);
            if (NativePlannerCoexistenceProbe.finished()) mc.stop();
            return;
        }
        if (Boolean.getBoolean("ae2hub.functionalSuite")) {
            if (extra < EXTRAS.length && "HubUiProbe".equals(EXTRAS[extra]) && !shotPending
                    && mc.screen instanceof com.example.ae2lightoptimizer.hub.ui.HubScreen hubScreen
                    && !hubScreen.getMenu().entries().isEmpty()) {
                int page = hubScreen.getMenu().page;
                String file = "members-" + (page + 1);
                if (!Files.exists(evidence.resolve(file + ".png"))) {
                    capture(mc, file);
                }
            }
            if (!touched) {
                touched = true;
                stage = 5;
                stageStart = ticks;
                startExtra(server);
            }
            if (geometryStarted) {
                try {
                    geometryDone = (boolean) Class.forName("com.example.ae2hubprobe." + EXTRAS[extra])
                            .getDeclaredMethod("finished").invoke(null);
                } catch (ReflectiveOperationException error) {
                    throw new IllegalStateException(error);
                }
            }
            if (geometryDone) {
                log(EXTRAS[extra] + " finished");
                geometryStarted = false;
                geometryDone = false;
                if (++extra < EXTRAS.length) {
                    stageStart = ticks;
                    startExtra(server);
                } else {
                    mc.stop();
                }
            } else if (ticks - stageStart > 4200) {
                log(EXTRAS[extra] + " functional suite timeout");
                mc.stop();
            }
            return;
        }
        if ("HubMaximumCompatibilityProbe".equals(System.getProperty("ae2hub.onlyProbes"))) {
            if (!touched) {
                touched = true;
                if (Boolean.getBoolean("ae2hub.captureCreativeTab")) HubCreativeTabProbe.capture(mc, evidence);
                HubMaximumCompatibilityProbe.start(server, evidence);
            }
            if (HubMaximumCompatibilityProbe.finished()) mc.stop();
            return;
        }
        if("HubNativeQuantumProbe".equals(System.getProperty("ae2hub.onlyProbes"))){
            if(!touched){touched=true;HubNativeQuantumProbe.start(server,evidence);}
            if(HubNativeQuantumProbe.finished())mc.stop();
            return;
        }
        if("HubWirelessBridgeCoreProbe".equals(System.getProperty("ae2hub.onlyProbes"))){
            if(!touched){touched=true;HubWirelessBridgeCoreProbe.start(server,evidence);}
            if(HubWirelessBridgeCoreProbe.finished())mc.stop();
            return;
        }
        if(java.util.Set.of("HubLargeUiScene","HubLargeUiSceneOnly").contains(System.getProperty("ae2hub.onlyProbes",""))){
            if(largeUi==null)largeUi=new HubLargeUiScene(server,evidence,()->largeUiFinished=true);
            if(!largeUiFinished){largeUi.tick(mc);return;}
            if("HubLargeUiSceneOnly".equals(System.getProperty("ae2hub.onlyProbes"))){mc.stop();return;}
            if(omniOverflow==null)omniOverflow=new HubOmniOverflowProbe(server,evidence);
            if(omniOverflow.tick(mc))mc.stop();
            return;
        }
        if(coldLight){if(coldLightScene==null)coldLightScene=new HubColdLightScene(server,evidence);coldLightScene.tick(mc);return;}
        if(lightOnly || (stage==6 && (greyAfterUpload || ringAfterUi))){
            if(lightScene==null)lightScene=stage==6
                ? new HubLightVisualScene(server,evidence,true,ringAfterUi,mc::stop)
                : new HubLightVisualScene(server,evidence);
            lightScene.tick(mc);return;
        }
        if(!touched){
            touched=true;stageStart=ticks;
            if(fastCpu){
                stage=5;
                log("CPU-only real game fixture (no visual captures)");
                server.execute(()->{
                    cmd(server,"gamemode spectator @a");cmd(server,"tp @a 0.5 240 0.5 0 0");
                });
                startExtra(server);
            }else{
                log("fixture starting");server.execute(()->build(server));
            }
            return;
        }
        if(ticks-stageStart>1600 && stage<5){log("FAILED_TIMEOUT stage="+stage+" screen="+(mc.screen==null?"null":mc.screen.getClass().getName()));mc.stop();return;}
        if(stage<5 && !fastCpu && !mc.level.getBlockState(CHECK).is(block("ae2lpt:loop_integration_hub_glass")))return;
        if(stage<3 && mc.screen==null && mc.getOverlay()==null && camera==null) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(40);mc.options.hideGui=true;
            camera=new ArmorStand(mc.level,0,0,0);
            double yaw=Math.toRadians(23),pitch=Math.toRadians(18),dist=15,hd=Math.cos(pitch)*dist;
            camera.setPos(10.5+Math.sin(yaw)*hd,242.5+Math.sin(pitch)*dist-camera.getEyeHeight(),10.5-Math.cos(yaw)*hd);
            camera.setYRot(23);camera.setXRot(18);camera.setOldPosAndRot();camera.setYHeadRot(23);camera.yHeadRotO=23;mc.setCameraEntity(camera);stageStart=ticks;
        }
        if(shotPending || mc.getOverlay()!=null)return;
        if(stage==0 && camera!=null && ticks-stageStart>=75 && !formed(mc.level.getBlockState(CHECK))){
            stage=1;stageStart=ticks;capture(mc,"01-unformed");return;
        }
        if(stage==1 && completed.equals("01-unformed")){
            completed="";server.execute(()->server.overworld().setBlockAndUpdate(MISSING,block("ae2lpt:loop_integration_hub_frame").defaultBlockState()));
            log("put final corner in world");stageStart=ticks;
        }
        if(stage==1 && ticks-stageStart>=75 && formed(mc.level.getBlockState(CHECK))){
            stage=2;stageStart=ticks;capture(mc,"02-formed");return;
        }
        if(stage==2 && ticks-stageStart>=52 && formed(mc.level.getBlockState(CHECK))){
            stage=3;stageStart=ticks;capture(mc,"03-formed-motion");return;
        }
        if(stage==3 && !requestedUi && completed.equals("03-formed-motion")) {
            requestedUi=true; mc.setCameraEntity(mc.player);mc.options.hideGui=false;
            var hit=new BlockHitResult(Vec3.atCenterOf(CHECK).add(0,0,-.5),Direction.NORTH,CHECK,false);
            var result=mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,hit);log("actual right click="+result);return;
        }
        if(stage==3 && mc.screen!=null && mc.screen.getClass().getName().toLowerCase(java.util.Locale.ROOT).contains("hub") && ticks-stageStart>=35){
            if(!clearMouse){moveTestCursor(mc,24,24);clearMouse=true;stageStart=ticks-17;return;}
            log("actual screen="+mc.screen.getClass().getName()); stage=4;stageStart=ticks;capture(mc,"04-member-list");return;
        }
        if(stage==4 && completed.equals("04-member-list")){
            if(!hoverMouse){moveTestCursor(mc,mc.getWindow().getWidth()/2,mc.getWindow().getHeight()/2);hoverMouse=true;stageStart=ticks;return;}
            if(ticks-stageStart>=16){capture(mc,"05-member-list-hover");}return;
        }
        if(stage==4 && ringAfterUi && completed.equals("05-member-list-hover")){
            if(!clickedMember){
                var sceneScreen=mc.screen;
                if(sceneScreen==null || !sceneScreen.getClass().getSimpleName().equals("HubScreen"))
                    throw new IllegalStateException("Expected the real Integration Hub screen before clicking its first member");
                var row=sceneScreen.children().stream()
                        .filter(w->w.getClass().getSimpleName().equals("HubMemberRow"))
                        .map(w->(net.minecraft.client.gui.components.AbstractWidget)w)
                        .filter(w->w.visible&&w.active).findFirst().orElseThrow();
                double x=row.getX()+row.getWidth()/2.0, y=row.getY()+row.getHeight()/2.0;
                if(!sceneScreen.mouseClicked(x,y,0))throw new IllegalStateException("Real Integration Hub row did not accept a left click");
                log("clicked actual member row at gui="+x+","+y);
                clickedMember=true;stageStart=ticks;return;
            }
            if(ticks-stageStart>185)throw new IllegalStateException("Member row did not open the real AE2 PatternProviderScreen");
            if(ticks-stageStart>=8 && mc.screen!=null && mc.screen.getClass().getSimpleName().equals("PatternProviderScreen")){
                log("actual member jump screen="+mc.screen.getClass().getName());
                capture(mc,"05b-native-pattern-provider");
            }
            return;
        }
        if(stage==4 && (completed.equals("05-member-list-hover") || completed.equals("05b-native-pattern-provider"))){
            if(!gallery){gallery=true;mc.player.closeContainer();mc.options.hideGui=true;
                camera=new ArmorStand(mc.level,0,0,0);double yaw=Math.toRadians(16),pitch=Math.toRadians(21),dist=9.1,hd=Math.cos(pitch)*dist;
                camera.setPos(36.5+Math.sin(yaw)*hd,240.5+Math.sin(pitch)*dist-camera.getEyeHeight(),8.5-Math.cos(yaw)*hd);
                camera.setYRot(16);camera.setXRot(21);camera.setOldPosAndRot();camera.setYHeadRot(16);camera.yHeadRotO=16;mc.setCameraEntity(camera);stageStart=ticks;return;
            }
            if(ticks-stageStart>=32 && mc.screen==null && mc.level.getBlockState(new BlockPos(34,240,8)).is(block("ae2lpt:loop_integration_hub_placeholder"))){capture(mc,"06-unformed-block-palette");}
            return;
        }
        if(stage==4 && !nightStarted && completed.equals("06-unformed-block-palette") && Boolean.getBoolean("ae2hub.visualsOnly") && mc.level.getBlockState(CHECK).getBlock().getStateDefinition().getProperty("controller_online")!=null){
            nightStarted=true;nativeArtProof();mc.options.gamma().set(1.0D);studio=100;stageStart=ticks;completed="";studioView(mc);
            server.execute(()->{
                var l=server.overworld();cmd(server,"time set noon");
                l.setBlockAndUpdate(MISSING, Blocks.AIR.defaultBlockState());
                l.setBlockAndUpdate(O.offset(1,2,1),block("ae2:crafting_unit").defaultBlockState());
                l.setBlockAndUpdate(O.offset(2,2,1),block("ae2:pattern_provider").defaultBlockState());
                l.setBlockAndUpdate(O.offset(3,2,1),block("ae2lpt:loop_integration_hub_placeholder").defaultBlockState());
                // Comparable no-grid and live-grid states; the creative cell stays for
                // both so disconnecting/replacing the only controller is unambiguous.
                l.setBlockAndUpdate(O.offset(2,2,3),appeng.core.definitions.AEBlocks.CREATIVE_ENERGY_CELL.block().defaultBlockState());
            });return;
        }
        if(nightStarted && studio>0){studioTick(mc,server);return;}
        if(stage==4 && (completed.equals("06-unformed-block-palette")||completed.equals("13-night-disassembled"))){
            mc.setCameraEntity(mc.player);mc.options.hideGui=false;
            stage=5;stageStart=ticks;
            if(Boolean.getBoolean("ae2hub.visualsOnly")){log("functional probes deferred to dedicated run");stage=6;mc.stop();return;}
            startExtra(server);
        }
        if(stage==5 && geometryStarted)try{geometryDone=(boolean)Class.forName("com.example.ae2hubprobe."+EXTRAS[extra]).getDeclaredMethod("finished").invoke(null);}catch(Exception e){throw new RuntimeException(e);}
        if(stage==5 && (geometryDone||ticks-stageStart>3200)){
            log(EXTRAS[extra]+" finished="+geometryDone); geometryStarted=false;geometryDone=false;
            if(++extra<EXTRAS.length){stageStart=ticks;startExtra(server);} else {stage=6;if(!greyAfterUpload&&!ringAfterUi)mc.stop();}
        }
    }
    private void studioView(Minecraft mc){
        camera=new ArmorStand(mc.level,0,0,0);double yaw=Math.toRadians(17),pitch=Math.toRadians(10),dist=9.6,hd=Math.cos(pitch)*dist;
        camera.setPos(10.5+Math.sin(yaw)*hd,242.4+Math.sin(pitch)*dist-camera.getEyeHeight(),10.0-Math.cos(yaw)*hd);
        camera.setYRot(17);camera.setXRot(10);camera.setOldPosAndRot();camera.setYHeadRot(17);camera.yHeadRotO=17;mc.setCameraEntity(camera);
    }
    private void squareView(Minecraft mc){
        camera=new ArmorStand(mc.level,10.5,0,0);
        camera.setPos(10.5,242.5-camera.getEyeHeight(),-1.6);
        camera.setYRot(0);camera.setXRot(0);camera.setOldPosAndRot();camera.setYHeadRot(0);camera.yHeadRotO=0;mc.setCameraEntity(camera);
    }
    private void nativeArtProof(){
        try{
            Class<?> art=Class.forName("com.example.ae2lightoptimizer.client.HubControllerMeshSprite");
            int w=art.getField("sourceWidth").getInt(null),h=art.getField("sourceHeight").getInt(null),n=art.getField("opaquePerSheet").getInt(null);
            if(w<1||h<w||n<1)throw new IllegalStateException("No runtime sprite extracted");
            log("ORIGINAL AE2 VIRTUAL SPRITE source="+art.getField("sourcePack").get(null)+" path=ae2:textures/block/controller_lights.png nativeDimensions="+w+"x"+h+" alphaPixels="+n);
            try{Class.forName("com.example.ae2lightoptimizer.hub.HubVisualCoreIndex");throw new IllegalStateException("Obsolete selective emission class still present");}catch(ClassNotFoundException expected){}
        }catch(ReflectiveOperationException ex){throw new IllegalStateException("Missing verified runtime adaptation",ex);}
    }
    private void studioTick(Minecraft mc,MinecraftServer server){
        if(ticks-stageStart>750){log("STUDIO_TIMEOUT step="+studio+" state="+mc.level.getBlockState(CHECK)+" frame="+mc.level.getBlockState(O));mc.stop();return;}
        if(ticks-stageStart<28 || shotPending)return;
        var st=mc.level.getBlockState(CHECK);
        var frame=mc.level.getBlockState(O);
        boolean f=formed(st),on=frame.getValue(frame.getBlock().getStateDefinition().getProperty("controller_online")).equals(true);
        var third=mc.level.getBlockState(O.offset(3,2,1));boolean realController=third.is(appeng.core.definitions.AEBlocks.CONTROLLER.block());
        String name=null;
        switch(studio){
          case 100->{if(!f)name="07a-day-unformed-bevel-closeup";}
          case 101->{if(completed.equals("07a-day-unformed-bevel-closeup")){server.execute(()->cmd(server,"time set midnight"));}}
          case 1->{if(!f)name="07-night-unformed";}
          case 2->{if(completed.equals("07-night-unformed")){server.execute(()->server.overworld().setBlockAndUpdate(MISSING,block("ae2lpt:loop_integration_hub_frame").defaultBlockState()));}}
          case 3->{if(f&&!on&&!realController)name="08-night-formed-no-controller";}
          case 4->{if(completed.equals("08-night-formed-no-controller")){server.execute(()->server.overworld().setBlockAndUpdate(O.offset(3,2,1),appeng.core.definitions.AEBlocks.CONTROLLER.block().defaultBlockState()));}}
          case 5->{if(f&&on&&realController)name="09-night-online";}
          case 6->{if(f&&on&&ticks-stageStart>=73)name="10-night-online-pulse";}
          case 61->{if(completed.equals("10-night-online-pulse")){server.execute(()->cmd(server,"time set noon"));studio++;stageStart=ticks;return;}}
          case 62->{if(f&&on)name="10a-day-online-native-mesh";}
          case 63->{if(completed.equals("10a-day-online-native-mesh")){server.execute(()->cmd(server,"time set midnight"));studio=7;stageStart=ticks;return;}}
          case 7->{if(completed.equals("10a-day-online-native-mesh")){server.execute(()->server.overworld().setBlockAndUpdate(O.offset(2,2,5),appeng.core.definitions.AEBlocks.CONTROLLER.block().defaultBlockState()));}}
          case 71->{if(f&&!on&&realController)name="10b-night-controller-conflict";}
          case 72->{if(completed.equals("10b-night-controller-conflict")){server.execute(()->server.overworld().setBlockAndUpdate(O.offset(2,2,5),Blocks.AIR.defaultBlockState()));}}
          case 73->{if(f&&on&&realController)name="10c-night-conflict-recovered";}
          case 74->{if(completed.equals("10c-night-conflict-recovered")){server.execute(()->server.overworld().setBlockAndUpdate(O.offset(3,2,1),block("ae2lpt:loop_integration_hub_placeholder").defaultBlockState()));}}
          case 8->{if(f&&!on&&!realController)name="11-night-controller-removed";}
          case 9->{if(completed.equals("11-night-controller-removed")){squareView(mc);server.execute(()->cmd(server,"time set noon"));}}
          case 10->{if(f&&!on)name="12-day-frame-bevel-closeup";}
          case 11->{if(completed.equals("12-day-frame-bevel-closeup")){studioView(mc);server.execute(()->{cmd(server,"time set midnight");server.overworld().setBlockAndUpdate(MISSING,Blocks.AIR.defaultBlockState());});}}
          case 12->{if(!f&&!on&&!realController)name="13-night-disassembled";}
          default->{studio=0;return;}
        }
        if(name!=null){
            log("STUDIO "+name+" formed="+f+" controller_online="+on+" plain native meshes; realController="+realController+
              " world block light CPU/provider="+mc.level.getBrightness(LightLayer.BLOCK,O.offset(1,2,1))+"/"+mc.level.getBrightness(LightLayer.BLOCK,O.offset(2,2,1)));
            capture(mc,name);studio=studio==6?61:studio+1;stageStart=ticks;
        }else if(studio==2||studio==4||studio==7||studio==9||studio==11||studio==72||studio==74||studio==101){
            studio=studio==7?71:studio==74?8:studio==101?1:studio+1;stageStart=ticks;}
    }
    private void startExtra(MinecraftServer server){
        String name=EXTRAS[extra];
        if((name.startsWith("HubOptimizer")||name.equals("HubLightningSingleMembersProbe")||name.equals("HubLightningOptimizerProbe")||name.equals("HubFluxStorageProbe")||name.equals("HubEcoFunctionalProbe")||name.equals("HubTrinityStorageProbe")||name.equals("HubOmniSequenceProbe")) && !java.util.Arrays.asList(System.getProperty("ae2hub.onlyProbes","").split(",")).contains(name)){geometryDone=true;return;}
        String selected=System.getProperty("ae2hub.onlyProbes","");
        if((name.equals("HubQuantumRemoteFixture")||name.equals("HubNativeQuantumProbe")) && (selected.isBlank()
                || java.util.Arrays.asList(selected.split(",")).contains("HubQuantumFixture"))){log(name+" is separately opt-in");geometryDone=true;return;}
        if((name.equals("HubEaepUploadProbe") || name.equals("HubEaepMatrixCoresProbe")) && selected.isBlank()){log(name+" is separately opt-in");geometryDone=true;return;}
        if(name.equals("HubMatterWarpingMatrixProbe") && selected.isBlank()){log(name+" is separately opt-in");geometryDone=true;return;}
        if(name.equals("HubInternalBlockersProbe") && selected.isBlank()){log(name+" is separately opt-in");geometryDone=true;return;}
        if(!selected.isBlank() && !java.util.Arrays.asList(selected.split(",")).contains(name)){log(name+" not selected");geometryDone=true;return;}
        server.execute(()->{try{
            Class<?> cl=Class.forName("com.example.ae2hubprobe."+name);
            cl.getDeclaredMethod("start",MinecraftServer.class,Path.class).invoke(null,server,evidence);geometryStarted=true;
        }catch(ClassNotFoundException ex){log(name+" absent");geometryDone=true;}catch(Exception e){log(name+" start failed: "+e);geometryDone=true;}});
    }
    private void build(MinecraftServer server) {
        var level=server.overworld();
        cmd(server,"forceload add 0 0 15 15");cmd(server,"tp @a 10.5 240 6.5 0 0");cmd(server,"effect give @a minecraft:invisibility infinite 0 true");cmd(server,"time set noon");cmd(server,"gamerule doDaylightCycle false");cmd(server,"weather clear 1000000");
        for(int x=-6;x<11;x++)for(int z=-6;z<11;z++)level.setBlockAndUpdate(O.offset(x,-1,z),Blocks.SMOOTH_STONE.defaultBlockState());
        for(int x=0;x<5;x++)for(int y=0;y<5;y++)for(int z=0;z<5;z++){
            int e=(x==0||x==4?1:0)+(y==0||y==4?1:0)+(z==0||z==4?1:0);
            String id=e>=2?"ae2lpt:loop_integration_hub_frame":e==1?"ae2lpt:loop_integration_hub_glass":"ae2lpt:loop_integration_hub_placeholder";
            if(x==2&&y==2&&z==2)id="ae2:crafting_unit";if(x==1&&y==1&&z==2)id="ae2:pattern_provider";
            if(!MISSING.equals(O.offset(x,y,z)))level.setBlockAndUpdate(O.offset(x,y,z),block(id).defaultBlockState());
        }
        // Separate specimen plinth, outside the exterior camera frustum. Left to right: frame, glass, CPU blank.
        for(int x=31;x<=41;x++)for(int z=5;z<=11;z++)level.setBlockAndUpdate(new BlockPos(x,239,z),Blocks.SMOOTH_STONE.defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(38,240,8),block("ae2lpt:loop_integration_hub_frame").defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(36,240,8),block("ae2lpt:loop_integration_hub_glass").defaultBlockState());
        level.setBlockAndUpdate(new BlockPos(34,240,8),block("ae2lpt:loop_integration_hub_placeholder").defaultBlockState());
        log("fixture placed 124/125; native controller-free functional members; daylight at noon");
    }
    /** Inject the genuine native mouse movement callback into this hidden test window, without moving the OS pointer. */
    private void moveTestCursor(Minecraft mc,int x,int y){
        try { var moved=mc.mouseHandler.getClass().getDeclaredMethod("onMove",long.class,double.class,double.class);
              moved.setAccessible(true);moved.invoke(mc.mouseHandler,org.lwjgl.glfw.GLFW.glfwGetCurrentContext(),(double)x,(double)y);
              log("isolated native mouse "+x+","+y);}
        catch(ReflectiveOperationException e){log("mouse callback unavailable "+e);}
    }
    private static void cmd(MinecraftServer s,String cmd){s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),cmd);}
    private void capture(Minecraft mc,String name){shotPending=true;log("capture "+name+" camera="+mc.getCameraEntity().position()+" formed="+formed(mc.level.getBlockState(CHECK))+" viewport="+mc.getWindow().getWidth()+"x"+mc.getWindow().getHeight());Screenshot.grab(evidence.toFile(),name+".png",mc.getMainRenderTarget(),msg->mc.execute(()->{log("capture callback "+name+": "+msg.getString());completed=name;shotPending=false;}));}
}