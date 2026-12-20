package com.example.ae2lfprobe;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@Mod(value = "ae2lf_runtime_probe", dist = Dist.CLIENT)
public final class ClientBootstrap {
    private static boolean started;
    private static int ticks;
    private static int visualTicks;
    private static boolean disconnectRequested;
    private static String pendingShot = "";
    private static int matchingScreenTicks;
    public ClientBootstrap() { NeoForge.EVENT_BUS.addListener(ClientBootstrap::tick); }
    private static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        // Generic visual capture hook: name the screen and the file, take one screenshot, clear the flag.
        String shot = System.getProperty("ae2lf.probe.screenshot", "");
        boolean matchingScreen = !shot.isEmpty() && mc.screen != null
                && mc.screen.getClass().getSimpleName().equals(System.getProperty("ae2lf.probe.screenshotScreen", "FactoryEditorScreen"));
        if (!shot.equals(pendingShot) || !matchingScreen) { pendingShot = shot; matchingScreenTicks = 0; }
        // A menu can exist before its first render; wait for native frames instead of capturing the old world.
        if (matchingScreen && ++matchingScreenTicks >= 8) {
            System.clearProperty("ae2lf.probe.screenshot");
            net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
                try (image) {
                    var directory = java.nio.file.Path.of(System.getProperty("ae2lf.probe.reportDir")).resolve("screenshots");
                    java.nio.file.Files.createDirectories(directory);
                    image.writeToFile(directory.resolve(shot + ".png"));
                } catch (java.io.IOException failure) {
                    throw new RuntimeException(failure);
                }
            });
        }
        if (Boolean.getBoolean("ae2lf.probe.background")) {
            if (org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(mc.getWindow().handle(), org.lwjgl.glfw.GLFW.GLFW_VISIBLE) != 0)
                throw new IllegalStateException("Background probe window became visible");
        }
        if (Boolean.getBoolean("ae2lf.probe.visualEditor") && started) {
            VisualEditorAudit.tick(mc);
            // Once finish() requests exit, fall through to the graceful shutdown branches below.
            if (!RestartState.exitRequested && !disconnectRequested) return;
        }
        if (!RestartState.exitRequested && !disconnectRequested && Boolean.getBoolean("ae2lf.probe.fullAudit") && RestartState.visualReady) {
            BackgroundAudit.tick(mc);
            return;
        }
        if (!RestartState.exitRequested && !disconnectRequested && RestartState.visualReady && mc.player != null && mc.screen == null) {
            ++visualTicks;
            if (visualTicks < 35) {
                mc.player.getAbilities().flying=true;
                mc.player.setPos(4.5,102,10);mc.player.setYRot(180f);mc.player.setXRot(20f);
            }
            if (visualTicks == 40) {
            net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
                try (image) { image.writeToFile(java.nio.file.Path.of(System.getProperty("ae2lf.probe.reportDir")).resolve("factory-assets.png")); }
                catch(java.io.IOException failure) { throw new RuntimeException(failure); }
            });
            }
            if (visualTicks >= 80 && java.nio.file.Files.isRegularFile(java.nio.file.Path.of(System.getProperty("ae2lf.probe.reportDir")).resolve("factory-assets.png"))) {
                RestartState.visualReady=false;RestartState.exitRequested=true;
            }
        }
        if (RestartState.exitRequested) {
            RestartState.exitRequested = false;
            disconnectRequested = true;
            mc.disconnect(new TitleScreen(), false);
            return;
        }
        if (disconnectRequested) {
            var server = mc.getSingleplayerServer();
            if (server != null && !server.isShutdown()) return;
            if (server != null) return;
            try { java.nio.file.Files.writeString(java.nio.file.Path.of(System.getProperty("ae2lf.probe.reportDir")).resolve("normal-shutdown.txt"),
                    "Integrated server fully stopped; requesting normal process exit"); }
            catch(java.io.IOException failure) { throw new RuntimeException(failure); }
            mc.stop();
            return;
        }
        // 26 EMI displays the same NeoForge warning screen as in the Simulator audit.
        // Continue only the explicit native warning-only button; fatal screens have no such action.
        if (!started && "emi".equals(System.getProperty("ae2lf.probe.viewerMode")) &&
                mc.getOverlay() == null && mc.screen instanceof net.neoforged.neoforge.client.gui.LoadingErrorScreen warning) {
            String continueLabel = net.neoforged.fml.i18n.FMLTranslations.parseMessage("fml.button.continue.launch");
            for (var child : warning.children()) {
                if (child instanceof net.minecraft.client.gui.components.Button btn &&
                        btn.active && btn.visible && btn.getMessage().getString().equals(continueLabel)) {
                    try {
                        var d = java.nio.file.Path.of(System.getProperty("ae2lf.probe.reportDir"));
                        java.nio.file.Files.writeString(d.resolve("startup-warning-continuation.txt"),
                            "Same NeoForge warning screen as the Simulator EMI test; clicked explicit enabled button: "+btn.getMessage().getString());
                        net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
                            try(image) {
                                image.writeToFile(d.resolve("startup-warning-continuation.png"));
                            } catch(java.io.IOException failure) { throw new RuntimeException(failure); }
                        });
                    } catch(java.io.IOException failure) { throw new RuntimeException(failure); }
                    warning.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(
                        btn.getX()+8, btn.getY()+8, new net.minecraft.client.input.MouseButtonInfo(0,0)), false);
                    break;
                }
            }
            return;
        }
        if (started || !Boolean.getBoolean("ae2lf.probe") || mc.level != null || mc.getOverlay() != null) return;
        if (!(mc.screen instanceof TitleScreen) && !(mc.screen != null &&
                mc.screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen"))) return;
        if (++ticks < 40) return;
        started = true;
        if (RestartState.RESUME) {
            String resume = System.getProperty("ae2lf.probe.world", "");
            if (!resume.matches("AE2LF-Factory-Probe-[0-9a-f-]{36}") ||
                    !java.nio.file.Files.isRegularFile(mc.gameDirectory.toPath().resolve("saves").resolve(resume).resolve("ae2lf-probe-owned.txt")))
                throw new IllegalStateException("Refusing an unowned resume world");
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(4);
            mc.options.simulationDistance().set(5);
            mc.createWorldOpenFlows().openWorld(resume, () -> { throw new IllegalStateException("Test world loading cancelled"); });
            return;
        }
        // Read-only inspection of a prepared copy of an existing world.
        String openWorld = System.getProperty("ae2lf.probe.openWorld", "");
        if (!openWorld.isEmpty()) {
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.options.simulationDistance().set(8);
            mc.createWorldOpenFlows().openWorld(openWorld, () -> { throw new IllegalStateException("Inspect world loading cancelled"); });
            return;
        }
        String name = "AE2LF-Factory-Probe-" + java.util.UUID.randomUUID();
        if (java.nio.file.Files.exists(mc.gameDirectory.toPath().resolve("saves").resolve(name)))
            throw new IllegalStateException("Refusing an existing world");
        mc.options.pauseOnLostFocus = false;
        mc.options.renderDistance().set(4);
        mc.options.simulationDistance().set(5);
        mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
        mc.getTutorial().stop();
        var settings = new LevelSettings(name, GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
        var worldOptions = new WorldOptions(0xAE210005L, false, false);
        if (Boolean.getBoolean("ae2lf.probe.flat")) {
            mc.createWorldOpenFlows().createFreshLevel(name, settings, worldOptions, WorldPresets::createFlatWorldDimensions, mc.screen);
        } else {
            mc.createWorldOpenFlows().createFreshLevel(name, settings, worldOptions, WorldPresets::createNormalWorldDimensions, mc.screen);
        }
    }
}