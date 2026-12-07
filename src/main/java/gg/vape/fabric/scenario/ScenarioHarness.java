package gg.vape.fabric.scenario;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import gg.vape.Vape;
import gg.vape.module.Mod;
import gg.vape.module.none.ClientSettings;
import gg.vape.module.render.hud.HudModule;
import gg.vape.ui.click.frame.Frame;
import gg.vape.ui.click.frame.impl.hud.HudModuleConfigFrameBase;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import java.io.File;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Gradle-driven scenario runner. Enabled with {@code -Dvapeinall.scenario=<name>}.
 * Drives the real product-layer API (module toggles, HUD frame pinning) instead of
 * synthetic mouse events, captures framebuffer evidence and writes a JSON report.
 */
public final class ScenarioHarness {
    private static final String PROPERTY = "vapeinall.scenario";
    private static final String REPORT_DIR_PROPERTY = "vapeinall.scenario.dir";
    private static final int BASELINE_TICK = 40;
    private static final int ENABLE_TICK = 55;
    private static final int AFTER_TICK = 130;
    private static final int FUNCTION_TICK = 140;
    private static final int RESPAWN_TICK = 145;
    private static final int GUI_OPEN_TICK = 150;
    private static final int GUI_CAPTURE_TICK = 190;
    private static final int GUI_CLOSE_TICK = 210;
    private static final int FINISH_TICK = 275;

    private static boolean installed;
    private static int ticks;
    private static int readyTicks;
    private static int finishGuard;
    private static double functionStartY;
    private static net.minecraft.world.entity.Entity attackTarget;
    private static int autoAttackBaseline;
    private static int autoPostAttackBaseline;
    private static gg.vape.ui.click.component.input.BindableInputComponent bindProbe;
    private static Mod bindProbeModule;
    private static List<Integer> originalBind = new ArrayList<>();
    private static boolean originalBindModuleEnabled;
    private static final JsonObject bindRegression = new JsonObject();
    private static boolean bindRegressionFailed;

    private static final List<String> log = new ArrayList<>();
    private static final List<String> enabledHud = new ArrayList<>();
    private static final List<String> pinnedFrames = new ArrayList<>();

    private static final Capture baseline = new Capture("baseline");
    private static final Capture after = new Capture("after");
    private static final Capture gui = new Capture("clickgui");
    private static final Capture worldRender = new Capture("world-render");

    private ScenarioHarness() {
    }

    public static String scenarioName() {
        String value = System.getProperty(PROPERTY, "").trim();
        return value.isEmpty() ? null : value;
    }

    public static void installIfRequested() {
        if (scenarioName() == null || installed) {
            return;
        }
        installed = true;
        log.add("scenario=" + scenarioName());
        ClientTickEvents.END_CLIENT_TICK.register(ScenarioHarness::tick);
        System.err.println("[scenario] installed: " + scenarioName());
    }

    private static void tick(Minecraft client) {
        if (!ready()) {
            if (ticks % 20 == 0) {
                String note = "waiting for world at tick " + ticks + " " + readiness();
                log.add(note);
                System.err.println("[scenario] " + note);
            }
            ticks++;
            if (ticks > 1200) {
                log.add("timeout waiting for world");
                System.err.println("[scenario] timeout waiting for world");
                writeReport(client, "TIMEOUT_NO_WORLD");
            }
            return;
        }
        ticks++;
        readyTicks++;
        if (attackTarget != null && Vape.INSTANCE.getModManager().getMod("AutoClicker").isEnabled()) {
            client.hitResult = new net.minecraft.world.phys.EntityHitResult(attackTarget);
        }
        if (readyTicks == 1) {
            if (client.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen) {
                respawnPlayer();
                client.gui.setScreen(null);
            }
            forceCreativeAndHeal(client);
            log.add("world ready at total tick " + ticks + " " + readiness());
            System.err.println("[scenario] world ready at total tick " + ticks);
        }
        if (readyTicks == BASELINE_TICK) {
            requestCapture(baseline);
        } else if (readyTicks == ENABLE_TICK) {
            log.add("baseline state: " + baseline.describe());
            System.err.println("[scenario] baseline: " + baseline.describe());
            enableHudModules();
            pinHudFrames();
            ScenarioCounters.reset();
        } else if (readyTicks == FUNCTION_TICK + 5) {
            recordFunctionalBehavior(client);
            Vape.INSTANCE.getModManager().getMod("Fly").setEnabled(false, true);
        } else if (readyTicks == FUNCTION_TICK + 6) {
            sendVelocityProbe(client);
        } else if (readyTicks == FUNCTION_TICK + 7) {
            recordVelocityProbe(client);
        } else if (readyTicks == FUNCTION_TICK + 25) {
            System.err.println("[scenario] post-function counters: " + ScenarioCounters.summary());
            log.add("post-function counters: " + ScenarioCounters.summary());
        } else if (readyTicks == AFTER_TICK) {
            log.add("after-counters: " + ScenarioCounters.summary());
            System.err.println("[scenario] after-counters: " + ScenarioCounters.summary());
            requestCapture(after);
        } else if (readyTicks == FUNCTION_TICK) {
            if (client.player != null) {
                functionStartY = client.player.getY() + 3.0;
                client.player.setPos(client.player.getX(), functionStartY, client.player.getZ());
                client.player.setDeltaMovement(0.0, 0.0, 0.0);
            }
            enableFunctionalModules();
        } else if (readyTicks == RESPAWN_TICK) {
            respawnPlayer();
        } else if (readyTicks == GUI_OPEN_TICK - 1) {
            verifyPreCguiChatInput(client);
        } else if (readyTicks == GUI_OPEN_TICK) {
            pressRealKey(org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_RSHIFT, 1);
        } else if (readyTicks == GUI_OPEN_TICK + 4) {
            pressRealKey(org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_RSHIFT, 0);
            System.err.println("[scenario] after RShift press: " + guiState());
            moveSearchPointer(client);
        } else if (readyTicks == GUI_OPEN_TICK + 10) {
            runSearchTextProbe(client);
            startBindProbe(false);
        } else if (readyTicks == GUI_OPEN_TICK + 6) {
            runSearchFocusClickProbe(client);
        } else if (readyTicks == GUI_OPEN_TICK + 8) {
            pressRealMouse(0, com.mojang.blaze3d.platform.InputConstants.RELEASE);
        } else if (readyTicks == GUI_OPEN_TICK + 12) {
            pressRealKey(org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_A, 1);
        } else if (readyTicks == GUI_OPEN_TICK + 14) {
            pressRealKey(org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_A, 0);
        } else if (readyTicks == GUI_OPEN_TICK + 16) {
            recordBindProbe("keyboardA", 65, "A", true);
        } else if (readyTicks == GUI_OPEN_TICK + 18) {
            startBindProbe(false);
        } else if (readyTicks == GUI_OPEN_TICK + 20) {
            pressRealKey(org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_F5, 1);
        } else if (readyTicks == GUI_OPEN_TICK + 22) {
            pressRealKey(org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_F5, 0);
        } else if (readyTicks == GUI_OPEN_TICK + 24) {
            recordBindProbe("keyboardF5", 116, "F5", true);
        } else if (readyTicks == GUI_OPEN_TICK + 26) {
            startBindProbe(false);
        } else if (readyTicks == GUI_OPEN_TICK + 28) {
            pressRealKey(org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_LSHIFT, 1);
        } else if (readyTicks == GUI_OPEN_TICK + 30) {
            pressRealKey(org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_LSHIFT, 0);
        } else if (readyTicks == GUI_OPEN_TICK + 32) {
            recordBindProbe("keyboardLeftShift", 160, "Left Shift", true);
        } else if (readyTicks == GUI_OPEN_TICK + 34) {
            startBindProbe(false);
        } else if (readyTicks == GUI_OPEN_TICK + 36) {
            pressRealMouse(3, com.mojang.blaze3d.platform.InputConstants.PRESS);
        } else if (readyTicks == GUI_OPEN_TICK + 38) {
            pressRealMouse(3, com.mojang.blaze3d.platform.InputConstants.RELEASE);
        } else if (readyTicks == GUI_CAPTURE_TICK) {
            recordBindProbe("mouseButton4", -97, "M4", true);
            requestCapture(gui);
            System.err.println("[scenario] gui state: " + guiState());
        } else if (readyTicks == GUI_CAPTURE_TICK + 2) {
            startBindProbe(false);
        } else if (readyTicks == GUI_CAPTURE_TICK + 3) {
            pressRealMouse(0, com.mojang.blaze3d.platform.InputConstants.PRESS);
        } else if (readyTicks == GUI_CAPTURE_TICK + 5) {
            removeBindThroughComponent();
        } else if (readyTicks == GUI_CAPTURE_TICK + 6) {
            pressRealMouse(0, com.mojang.blaze3d.platform.InputConstants.RELEASE);
        } else if (readyTicks == GUI_CAPTURE_TICK + 8) {
            recordBindRemoval();
            restoreBindProbe();
        } else if (readyTicks == GUI_CLOSE_TICK) {
            pressRealKey(org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_RSHIFT, 1);
        } else if (readyTicks == GUI_CLOSE_TICK + 4) {
            pressRealKey(org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_RSHIFT, 0);
            System.err.println("[scenario] gui closed: " + guiState());
        } else if (readyTicks == GUI_CLOSE_TICK + 5) {
            client.mouseHandler.grabMouse();
            summonAttackTarget(client);
        } else if (readyTicks == GUI_CLOSE_TICK + 8) {
            startAutoClicker(client);
        } else if (readyTicks == GUI_CLOSE_TICK + 12) {
            setFreeLook(true);
        } else if (readyTicks == GUI_CLOSE_TICK + 18) {
            client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        } else if (readyTicks == GUI_CLOSE_TICK + 19) {
            enableModule("Time Changer");
        } else if (readyTicks == GUI_CLOSE_TICK + 20) {
            requestCapture(worldRender);
            log.add("behavior Time Changer dayTime=" + gg.vape.fabric.FabricTimeChanger.getOverworldTime(client.level)
                    + " gameTime=" + client.level.getGameTime()
                    + " entityJoinWorld=" + ScenarioCounters.entityJoinWorld.get()
                    + " lastJoinType=" + ScenarioCounters.lastEntityJoinType);
            recordFreeLook(client, "active");
            log.add("behavior GuiOpen count=" + ScenarioCounters.guiOpen.get()
                    + " lastScreen=" + ScenarioCounters.lastGuiScreen);
            try {
                net.minecraft.client.multiplayer.PlayerInfo playerInfo = client.getConnection().getPlayerInfo(client.player.getUUID());
                net.minecraft.network.chat.Component tabName = client.gui.hud.getTabList().getNameForDisplay(playerInfo);
                log.add("behavior Name formats nameCallbacks=" + ScenarioCounters.nameFormat.get()
                        + " tabCallbacks=" + ScenarioCounters.tabNameFormat.get()
                        + " tabName=" + tabName.getString());
            }
            catch (Throwable error) {
                log.add("behavior Name formats failed: " + error);
            }
            log.add("behavior world render counters render3D=" + ScenarioCounters.render3D.get()
                    + " preWorldPass=" + ScenarioCounters.preWorldPass.get()
                    + " postWorldPass=" + ScenarioCounters.postWorldPass.get()
                    + " submitEntity=" + ScenarioCounters.submitEntity.get()
                    + " renderPlayer=" + ScenarioCounters.renderPlayer.get()
                    + " renderPlayerPost=" + ScenarioCounters.renderPlayerPost.get()
                    + " renderHand=" + ScenarioCounters.renderHand.get()
                    + " esp3DRender=" + ScenarioCounters.esp3DRender.get()
                    + " esp3DBox=" + ScenarioCounters.esp3DBox.get()
                    + " esp2DBounds=" + ScenarioCounters.esp2DBounds.get()
                    + " esp2DDrawn=" + ScenarioCounters.esp2DDrawn.get()
                    + " espOutlineEntity=" + ScenarioCounters.espOutlineEntity.get()
                    + " skeletonPost=" + ScenarioCounters.skeletonPost.get()
                    + " skeletonDrawn=" + ScenarioCounters.skeletonDrawn.get()
                    + " tracersRender=" + ScenarioCounters.tracersRender.get()
                    + " tracersEntries=" + ScenarioCounters.tracersEntries.get()
                    + " bedBreakerUpdate=" + ScenarioCounters.bedBreakerUpdate.get()
                    + " preRenderPlayerSpec=" + ScenarioCounters.preRenderPlayerSpec.get()
                    + " nameTagsRender3D=" + ScenarioCounters.nameTagsRender3D.get()
                    + " nameTagsDrawn=" + ScenarioCounters.nameTagsDrawn.get()
                    + " nameTagsFailure=" + ScenarioCounters.lastNameTagsFailure);
        } else if (readyTicks == GUI_CLOSE_TICK + 22) {
            setFreeLook(false);
        } else if (readyTicks == GUI_CLOSE_TICK + 24) {
            recordFreeLook(client, "stopped");
            int sprintBaseline = ScenarioCounters.setSprinting.get();
            client.player.setSprinting(true);
            client.player.setSprinting(false);
            log.add("behavior SetSprinting events=" + (ScenarioCounters.setSprinting.get() - sprintBaseline)
                    + " cancelled=" + ScenarioCounters.setSprintingCancelled.get());
        } else if (readyTicks == GUI_CLOSE_TICK + 25) {
            try {
                client.getConnection().handleEntityEvent(new net.minecraft.network.protocol.game.ClientboundEntityEventPacket(
                        attackTarget, (byte) 2));
                log.add("behavior LivingUpdate entity status dispatched count=" + ScenarioCounters.livingUpdate.get());
            }
            catch (Throwable error) {
                log.add("behavior LivingUpdate entity status failed: " + error);
            }
        } else if (readyTicks == GUI_CLOSE_TICK + 26) {
            client.gui.hud.getChat().addClientSystemMessage(
                    net.minecraft.network.chat.Component.literal("vapeinall-scenario-chat"));
            log.add("behavior ChatMessageRender count=" + ScenarioCounters.chatMessageRender.get()
                    + " content=" + ScenarioCounters.lastChatMessage);
        } else if (readyTicks == GUI_CLOSE_TICK + 27) {
            client.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false));
            verifyNativeChatInput(client, "postCgui");
            log.add("behavior GuiOpen vanilla screen count=" + ScenarioCounters.guiOpen.get()
                    + " lastScreen=" + ScenarioCounters.lastGuiScreen);
            client.gui.setScreen(null);
        } else if (readyTicks == GUI_CLOSE_TICK + 28) {
            finishAutoClicker(client);
        } else if (readyTicks == GUI_CLOSE_TICK + 29) {
            enableModule("Clear Water");
        } else if (readyTicks == GUI_CLOSE_TICK + 30) {
            try {
                net.minecraft.core.BlockPos eyePos = net.minecraft.core.BlockPos.containing(client.player.getEyePosition());
                client.getConnection().sendCommand(String.format(java.util.Locale.ROOT,
                        "setblock %d %d %d minecraft:water", eyePos.getX(), eyePos.getY(), eyePos.getZ()));
                log.add("behavior water fixture placed at eye " + eyePos.toShortString());
            }
            catch (Throwable error) {
                log.add("behavior water fixture failed: " + error);
            }
        } else if (readyTicks == GUI_CLOSE_TICK + 33) {
            log.add("behavior Clear Water underWater=" + client.player.isUnderWater()
                    + " eyeInWater=" + client.player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)
                    + " cameraFluid=" + client.gameRenderer.mainCamera().getFluidInCamera()
                    + " fogType=" + ScenarioCounters.lastFogType
                    + " vanillaFog=" + ScenarioCounters.lastFogVanillaEnvironmentalStart
                    + "," + ScenarioCounters.lastFogVanillaEnvironmentalEnd
                    + " clearedFog=" + ScenarioCounters.lastFogClearedEnvironmentalStart
                    + "," + ScenarioCounters.lastFogClearedEnvironmentalEnd
                    + " fogCleared=" + ScenarioCounters.fogCleared.get());
        } else if (readyTicks == GUI_CLOSE_TICK + 35) {
            client.getConnection().sendCommand("give @s minecraft:bow 1");
        } else if (readyTicks == GUI_CLOSE_TICK + 38) {
            startItemUse(client);
        } else if (readyTicks == GUI_CLOSE_TICK + 45) {
            finishItemUse(client);
        } else if (readyTicks == GUI_CLOSE_TICK + 46) {
            enableModule("AntiDebuff");
            client.player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.BLINDNESS, 200, 0, true, false));
            log.add("behavior AntiDebuff blindness effect added");
        } else if (readyTicks == GUI_CLOSE_TICK + 49) {
            log.add("behavior AntiDebuff effectPresent=" + (client.player.getEffect(net.minecraft.world.effect.MobEffects.BLINDNESS) != null)
                    + " suppressed=" + ScenarioCounters.antiDebuffBlindnessSuppressed.get()
                    + " potionChecks=" + ScenarioCounters.potionEffectCheck.get()
                    + " cameraBlocksSky=" + client.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.entityRenderState.doesMobEffectBlockSky);
            client.player.removeEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
            Vape.INSTANCE.getModManager().getMod("AntiDebuff").setEnabled(false, true);
            net.minecraft.core.BlockPos eyePos = net.minecraft.core.BlockPos.containing(client.player.getEyePosition());
            client.getConnection().sendCommand(String.format(java.util.Locale.ROOT,
                    "setblock %d %d %d minecraft:air", eyePos.getX(), eyePos.getY(), eyePos.getZ()));
        } else if (readyTicks == GUI_CLOSE_TICK + 52) {
            enableModule("Freecam");
        } else if (readyTicks == GUI_CLOSE_TICK + 56) {
            client.options.keyUp.setDown(true);
            log.add("behavior Freecam forward pressed keyDown=" + client.options.keyUp.isDown()
                    + " cancelled=" + ScenarioCounters.keyBindingStateCancelled.get()
                    + " keyEvents=" + ScenarioCounters.keyBindingState.get());
        } else if (readyTicks == GUI_CLOSE_TICK + 58) {
            client.options.keyUp.setDown(false);
            Vape.INSTANCE.getModManager().getMod("Freecam").setEnabled(false, true);
        } else if (readyTicks == GUI_CLOSE_TICK + 62) {
            log.add("behavior Freecam stopped enabled="
                    + Vape.INSTANCE.getModManager().getMod("Freecam").isEnabled()
                    + " forwardDown=" + client.options.keyUp.isDown());
        } else if (readyTicks == GUI_CLOSE_TICK + 63) {
            try {
                client.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
                net.minecraft.world.InteractionResult result = client.gameMode.useItem(client.player,
                        net.minecraft.world.InteractionHand.MAIN_HAND);
                log.add("behavior Bucket use result=" + result
                        + " pre=" + ScenarioCounters.threadBoundPreTick.get()
                        + " post=" + ScenarioCounters.threadBoundPostTick.get());
            }
            catch (Throwable error) {
                log.add("behavior Bucket use failed: " + error);
            }
        } else if (readyTicks >= FINISH_TICK) {
            if (!after.done && finishGuard < 40) {
                finishGuard++;
                return;
            }
            System.err.println("[scenario] captures: " + baseline.describe() + " | " + after.describe());
            writeReport(client, null);
        }
    }

    private static void recordFunctionalBehavior(Minecraft client) {
        if (client.player == null) {
            log.add("behavior failed: no player");
            return;
        }
        double deltaY = client.player.getY() - functionStartY;
        boolean flyHeldAltitude = Math.abs(deltaY) < 0.1;
        boolean sprintKeyDown = gg.vape.wrapper.impl.Minecraft.gameSettings().r().isKeyDown();
        String result = "behavior Fly startY=" + functionStartY + " endY=" + client.player.getY()
                + " deltaY=" + deltaY + " heldAltitude=" + flyHeldAltitude
                + " motionOnGround=" + gg.vape.event.impl.EventMotion.isOnGround()
                + " Sprint keyDown=" + sprintKeyDown
                + " vanillaKeyDown=" + client.options.keySprint.isDown()
                + " sprinting=" + client.player.isSprinting()
                + " screen=" + screenName()
                + " wrapperSneaking=" + gg.vape.wrapper.impl.Minecraft.thePlayer().r()
                + " wrapperSprinting=" + gg.vape.wrapper.impl.Minecraft.thePlayer().B$src$Z$f90iek();
        log.add(result);
        System.err.println("[scenario] " + result);
    }

    private static void sendVelocityProbe(Minecraft client) {
        try {
            net.minecraft.network.Connection connection = client.getConnection().getConnection();
            java.lang.reflect.Method read = net.minecraft.network.Connection.class.getDeclaredMethod(
                    "channelRead0", io.netty.channel.ChannelHandlerContext.class,
                    net.minecraft.network.protocol.Packet.class);
            read.setAccessible(true);
            read.invoke(connection, null, new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(
                    client.player.getId(), new net.minecraft.world.phys.Vec3(0.4, 0.5, -0.3)));
            log.add("behavior Velocity probe sent");
        }
        catch (Throwable error) {
            log.add("behavior Velocity probe failed: " + error);
        }
    }

    private static void recordVelocityProbe(Minecraft client) {
        net.minecraft.world.phys.Vec3 motion = client.player.getDeltaMovement();
        boolean cancelled = Math.abs(motion.x) < 0.0001 && Math.abs(motion.z) < 0.0001;
        String result = "behavior Velocity horizontal=" + motion.x + "," + motion.z
                + " vertical=" + motion.y + " cancelled=" + cancelled;
        log.add(result);
        System.err.println("[scenario] " + result);
    }

    private static void summonAttackTarget(Minecraft client) {
        try {
            client.player.setPos(client.player.getX(), 70.0, client.player.getZ());
            client.player.setDeltaMovement(0.0, 0.0, 0.0);
            spawnRemotePlayer(client);
            client.getConnection().sendCommand("kill @e[type=minecraft:zombie,distance=..8]");
            String command = String.format(java.util.Locale.ROOT,
                    "summon minecraft:zombie %.3f 70.0 %.3f {NoAI:1b,NoGravity:1b,Invulnerable:1b,PersistenceRequired:1b}",
                    client.player.getX() + 2.0, client.player.getZ());
            client.getConnection().sendCommand(command);
            log.add("behavior attack target summoned");
        }
        catch (Throwable error) {
            log.add("behavior attack summon failed: " + error);
        }
    }

    private static void spawnRemotePlayer(Minecraft client) {
        try {
            com.mojang.authlib.GameProfile profile = new com.mojang.authlib.GameProfile(
                    java.util.UUID.nameUUIDFromBytes("vapeinall-target".getBytes()), "EspTarget");
            net.minecraft.client.player.RemotePlayer remote = new net.minecraft.client.player.RemotePlayer(
                    client.level, profile);
            remote.setPos(client.player.getX() + 4.0, 70.0, client.player.getZ());
            remote.setId(900000 + new java.util.Random().nextInt(1000));
            client.level.addEntity(remote);
            log.add("behavior remote player spawned id=" + remote.getId());
        }
        catch (Throwable error) {
            log.add("behavior remote player spawn failed: " + error);
        }
    }

    private static void enableModule(String name) {
        try {
            gg.vape.module.Mod mod = Vape.INSTANCE.getModManager().getMod(name);
            if (mod == null) {
                log.add("behavior module missing: " + name);
                return;
            }
            mod.setEnabled(true, true);
            log.add("behavior module " + name + " enabled=" + mod.isEnabled());
        }
        catch (Throwable error) {
            log.add("behavior module " + name + " enable failed: " + error);
        }
    }

    private static void setFreeLook(boolean enabled) {
        try {
            gg.vape.module.render.hud.FreeLookHudModule freeLook =
                    (gg.vape.module.render.hud.FreeLookHudModule) Vape.INSTANCE.getModManager().getMod("Freelook");
            if (enabled) {
                freeLook.activationMode.setSelectedIndex(1);
                freeLook.setEnabled(true, true);
            }
            freeLook.onBindActivated();
            log.add("behavior Freelook toggle requested enabled=" + enabled);
        }
        catch (Throwable error) {
            log.add("behavior Freelook toggle failed enabled=" + enabled + ": " + error);
        }
    }

    private static void recordFreeLook(Minecraft client, String phase) {
        log.add("behavior Freelook " + phase + " active=" + gg.vape.module.render.hud.FreeLookHudModule.isActive()
                + " savedYaw=" + gg.vape.module.render.hud.FreeLookHudModule.getSavedYaw()
                + " savedPitch=" + gg.vape.module.render.hud.FreeLookHudModule.getSavedPitch()
                + " renderYaw=" + gg.vape.module.render.hud.FreeLookHudModule.getRenderYaw()
                + " renderPitch=" + gg.vape.module.render.hud.FreeLookHudModule.getRenderPitch()
                + " playerYaw=" + client.player.getYRot()
                + " playerPitch=" + client.player.getXRot()
                + " preApplied=" + ScenarioCounters.freeLookPreApplied.get()
                + " postRestored=" + ScenarioCounters.freeLookPostRestored.get()
                + " camera=" + client.options.getCameraType());
    }

    private static void startAutoClicker(Minecraft client) {
        try {
            java.util.List<net.minecraft.world.entity.monster.zombie.Zombie> targets = client.level.getEntitiesOfClass(
                    net.minecraft.world.entity.monster.zombie.Zombie.class,
                    client.player.getBoundingBox().inflate(6.0));
            targets.removeIf(target -> !target.isAlive());
            targets.sort(java.util.Comparator.comparingDouble(client.player::distanceToSqr));
            if (targets.isEmpty()) {
                log.add("behavior AutoClicker failed: no target");
                return;
            }
            attackTarget = targets.get(0);
            net.minecraft.world.phys.Vec3 delta = attackTarget.getEyePosition().subtract(client.player.getEyePosition());
            double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
            client.player.setYRot((float) (Math.atan2(delta.z, delta.x) * 180.0 / Math.PI) - 90.0f);
            client.player.setXRot((float) (-Math.atan2(delta.y, horizontal) * 180.0 / Math.PI));
            client.player.setYHeadRot(client.player.getYRot());
            client.player.setYBodyRot(client.player.getYRot());
            client.hitResult = new net.minecraft.world.phys.EntityHitResult(attackTarget);
            try {
                client.gameMode.attack(client.player, attackTarget);
                float directReach = ((gg.vape.module.render.hud.ReachDisplayHudModule)
                        Vape.INSTANCE.getModManager().getMod("Reach Display")).getLastReach();
                log.add("behavior direct attack pre=" + ScenarioCounters.preAttack.get()
                        + " post=" + ScenarioCounters.postAttack.get() + " reach=" + directReach);
            }
            catch (Throwable error) {
                log.add("behavior direct attack failed: " + error);
            }
            enableModule("NameTags");
            try {
                ((gg.vape.value.BooleanValue) Vape.INSTANCE.getModManager().getMod("NameTags")
                        .getValue("Render Mobs")).setValue(true);
            }
            catch (Throwable ignored) {
            }
            gg.vape.module.render.ESP esp = (gg.vape.module.render.ESP)
                    Vape.INSTANCE.getModManager().getMod("ESP");
            enableModule("ESP");
            enableModule("Chams");
            enableModule("Tracers");
            log.add("behavior render modules listeners tracers="
                    + gg.vape.event.impl.EventRenderTracers3D.getEventListeners().hasListeners());
            try {
                ((gg.vape.value.ModeValue) esp.getValue("Mode")).setSelectedIndex(0);
                log.add("behavior ESP mode=" + ((gg.vape.value.ModeValue) esp.getValue("Mode")).getDisplayValue());
            }
            catch (Throwable error) {
                log.add("behavior ESP mode switch failed: " + error);
            }
            autoAttackBaseline = ScenarioCounters.preAttack.get();
            autoPostAttackBaseline = ScenarioCounters.postAttack.get();
            Vape.INSTANCE.getModManager().getMod("AutoClicker").setEnabled(true, true);
            pressRealMouse(0, com.mojang.blaze3d.platform.InputConstants.PRESS);
            log.add("behavior AutoClicker holding attack on entity " + attackTarget.getId());
        }
        catch (Throwable error) {
            log.add("behavior AutoClicker start failed: " + error);
            error.printStackTrace();
        }
    }

    private static void finishAutoClicker(Minecraft client) {
        gg.vape.module.combat.LeftClicker clicker = (gg.vape.module.combat.LeftClicker)
                Vape.INSTANCE.getModManager().getMod("AutoClicker");
        boolean activationHeld = clicker.getClickEngine().isActivationHeld();
        boolean blocked = clicker.isClickCycleBlocked();
        boolean gameFocused = gg.vape.wrapper.impl.Minecraft.a();
        String hit = String.valueOf(client.hitResult);
        pressRealMouse(0, com.mojang.blaze3d.platform.InputConstants.RELEASE);
        Vape.INSTANCE.getModManager().getMod("AutoClicker").setEnabled(false, true);
        float reach = ((gg.vape.module.render.hud.ReachDisplayHudModule)
                Vape.INSTANCE.getModManager().getMod("Reach Display")).getLastReach();
        String result = "behavior AutoClicker preAttack=" + (ScenarioCounters.preAttack.get() - autoAttackBaseline)
                + " postAttack=" + (ScenarioCounters.postAttack.get() - autoPostAttackBaseline)
                + " clickMouse=" + ScenarioCounters.clickMouse.get()
                + " reach=" + reach
                + " activationHeld=" + activationHeld
                + " guiScreen=" + screenName()
                + " wrapperScreenNull=" + gg.vape.wrapper.impl.Minecraft.currentScreen().isNull()
                + " inputFocused=" + gg.vape.input.InputEventDispatcher.getInstance().getFocusState().isFocused()
                + " canClick=" + clicker.getClickEngine().canClick(gg.vape.wrapper.impl.Minecraft.thePlayer())
                + " deferAttack=" + clicker.shouldDeferAttack(gg.vape.wrapper.impl.Minecraft.thePlayer())
                + " blocked=" + blocked
                + " gameFocused=" + gameFocused
                + " hit=" + hit;
        log.add(result);
        System.err.println("[scenario] " + result);
    }

    private static void pressRealMouse(int button, int action) {
        try {
            Minecraft client = Minecraft.getInstance();
            java.lang.reflect.Method onButton = net.minecraft.client.MouseHandler.class.getDeclaredMethod(
                    "onButton", long.class, net.minecraft.client.input.MouseButtonInfo.class, int.class);
            onButton.setAccessible(true);
            onButton.invoke(client.mouseHandler, client.getWindow().handle(),
                    new net.minecraft.client.input.MouseButtonInfo(
                            gg.vape.input.SdlMouseButtonMap.toSdlButton(button), 0), action);
            log.add("real mouse " + button + " action=" + action + " sent");
        }
        catch (Throwable error) {
            log.add("real mouse failed: " + error);
        }
    }

    private static void runSearchTextProbe(Minecraft client) {
        gg.vape.ui.click.component.GuiComponent previousComponent =
                gg.vape.module.none.ClientSettings.activeComponent;
        gg.vape.ui.click.component.input.ModuleSearchInputComponent input =
                new gg.vape.ui.click.component.input.ModuleSearchInputComponent(
                        (gg.vape.ui.click.frame.impl.ModuleSearchFrameHeader) null);
        try {
            gg.vape.module.none.ClientSettings.activeComponent = input;
            input.o(200.0);
            boolean textInputActive = org.lwjgl.sdl.SDLKeyboard.SDL_TextInputActive(
                    client.getWindow().handle());
            client.keyboardHandler.textInput(client.getWindow().handle(), "speed");
            String actual = input.getText();
            boolean passed = textInputActive && "speed".equals(actual);
            bindRegression.addProperty("sdlTextInputActive", textInputActive);
            bindRegression.addProperty("searchTextInputActual", actual);
            bindRegression.addProperty("searchTextInputPassed", passed);
            bindRegressionFailed |= !passed;
            log.add("behavior Search textInput expected=speed actual=" + actual
                    + " sdlActive=" + textInputActive + " passed=" + passed);
        }
        catch (Throwable error) {
            bindRegression.addProperty("searchTextInputPassed", false);
            bindRegressionFailed = true;
            log.add("behavior Search textInput failed: " + error);
        }
        finally {
            gg.vape.module.none.ClientSettings.activeComponent = previousComponent;
        }
    }

    private static void runSearchFocusClickProbe(Minecraft client) {
        try {
            gg.vape.ui.click.frame.impl.ModuleSearchFrameHeader header =
                    gg.vape.module.none.ClientSettings.moduleSearchFrame
                            .n$src$Lgg_vape_ui_click_frame_impl_ModuleSearchFrameHe$xia8v2();
            header.H();
            gg.vape.ui.click.component.input.ModuleSearchInputComponent input =
                    header.A$src$Lgg_vape_ui_click_component_input_ModuleSearchIn$1efzz7n();
            input.setText("");
            pressRealMouse(0, com.mojang.blaze3d.platform.InputConstants.PRESS);
        }
        catch (Throwable error) {
            log.add("behavior Search focus click failed: " + error);
        }
    }

    private static void moveSearchPointer(Minecraft client) {
        try {
            gg.vape.ui.click.frame.impl.ModuleSearchFrameHeader header =
                    gg.vape.module.none.ClientSettings.moduleSearchFrame
                            .n$src$Lgg_vape_ui_click_frame_impl_ModuleSearchFrameHe$xia8v2();
            header.H();
            gg.vape.ui.click.component.input.ModuleSearchInputComponent input =
                    header.A$src$Lgg_vape_ui_click_component_input_ModuleSearchIn$1efzz7n();
            double scale = 2.0 * Vape.INSTANCE.getClientSettings().getGuiScaleFactor();
            double x = (input.G$src$D$1b2f02a() + input.A() / 2.0) * scale;
            double y = (input.n() + input.L() / 2.0) * scale;
            client.mouseHandler.onMove(client.getWindow().handle(), x, y, 0.0, 0.0);
        }
        catch (Throwable error) {
            log.add("behavior Search pointer move failed: " + error);
        }
    }

    private static void startItemUse(Minecraft client) {
        try {
            client.player.setXRot(-90.0f);
            client.hitResult = net.minecraft.world.phys.BlockHitResult.miss(
                    client.player.getEyePosition(), net.minecraft.core.Direction.UP,
                    client.player.blockPosition().above(100));
            pressRealMouse(1, com.mojang.blaze3d.platform.InputConstants.PRESS);
            log.add("behavior item use started with " + client.player.getMainHandItem().getItem());
        }
        catch (Throwable error) {
            log.add("behavior item use start failed: " + error);
        }
    }

    private static void finishItemUse(Minecraft client) {
        try {
            boolean using = client.player.isUsingItem();
            int remaining = client.player.getUseItemRemainingTicks();
            pressRealMouse(1, com.mojang.blaze3d.platform.InputConstants.RELEASE);
            client.gameMode.releaseUsingItem(client.player);
            client.gameMode.handleContainerInput(0, 0, 0,
                    net.minecraft.world.inventory.ContainerInput.PICKUP, client.player);
            String result = "behavior item use rightClickMouse=" + ScenarioCounters.rightClickMouse.get()
                    + " playerUseItem=" + ScenarioCounters.playerUseItem.get()
                    + " using=" + using + " remaining=" + remaining
                    + " windowClick=" + ScenarioCounters.windowClick.get();
            log.add(result);
            System.err.println("[scenario] " + result);
        }
        catch (Throwable error) {
            log.add("behavior item use finish failed: " + error);
        }
    }

    private static void forceCreativeAndHeal(Minecraft client) {
        try {
            if (client.player == null) {
                return;
            }
            client.player.setHealth(client.player.getMaxHealth());
            client.player.setRemainingFireTicks(0);
            if (client.gameMode != null) {
                client.gameMode.setLocalMode(net.minecraft.world.level.GameType.CREATIVE);
            }
            log.add("fixture: creative+heal screen=" + screenName());
            System.err.println("[scenario] fixture ready: creative healed, screen=" + screenName());
        }
        catch (Throwable error) {
            log.add("fixture setup failed: " + error);
        }
    }

    private static String readiness() {
        try {
            return "vape=" + (Vape.INSTANCE != null)
                    + " frames=" + ClientSettings.framesInitialized
                    + " player=" + (Minecraft.getInstance().player != null)
                    + " level=" + (Minecraft.getInstance().level != null)
                    + " screen=" + screenName();
        }
        catch (Throwable error) {
            return "readiness threw " + error;
        }
    }

    private static void enableFunctionalModules() {
        String[] names = {"Fly", "Speed", "NoFall", "Sprint", "Velocity", "Reach"};
        for (String name : names) {
            try {
                Mod mod = Vape.INSTANCE.getModManager().getMod(name);
                if (mod == null) {
                    log.add("function module missing: " + name);
                    continue;
                }
                mod.setEnabled(true, true);
                log.add("function " + name + " enabled=" + mod.isEnabled()
                        + " blatant=" + mod.isBlatantMod());
            }
            catch (Throwable error) {
                log.add("function " + name + " failed: " + error);
            }
        }
        try {
            Mod velocity = Vape.INSTANCE.getModManager().getMod("Velocity");
            ((gg.vape.value.NumberValue) velocity.getValue("Chance")).setValue(100.0);
            ((gg.vape.value.NumberValue) velocity.getValue("Horizontal")).setValue(0.0);
            ((gg.vape.value.NumberValue) velocity.getValue("Vertical")).setValue(0.0);
            ((gg.vape.value.NumberValue) velocity.getValue("Ticks")).setValue(0.0);
        }
        catch (Throwable error) {
            log.add("behavior Velocity setup failed: " + error);
        }
        ScenarioCounters.reset();
        System.err.println("[scenario] function modules: " + log.get(log.size() - 1));
    }

    /** The saved world has a dead player; the vanilla bind handler ignores
     * key input while a Screen is open, so respawn first. */
    private static void respawnPlayer() {
        try {
            net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
            if (client.getConnection() != null) {
                client.getConnection().send(new net.minecraft.network.protocol.game
                        .ServerboundClientCommandPacket(net.minecraft.network.protocol.game
                        .ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
                log.add("respawn sent");
                System.err.println("[scenario] respawn sent");
            }
        }
        catch (Throwable error) {
            log.add("respawn failed: " + error);
        }
    }

    /** Drives the real SDL -> mixin -> dispatcher -> keybind path. */
    private static void pressRealKey(int scanCode, int action) {
        try {
            net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
            java.lang.reflect.Method keyPress = net.minecraft.client.KeyboardHandler.class
                    .getDeclaredMethod("keyPress", long.class, int.class,
                            net.minecraft.client.input.KeyEvent.class);
            keyPress.setAccessible(true);
            long window = client.getWindow().handle();
            int keycode = org.lwjgl.sdl.SDLKeyboard.SDL_GetKeyFromScancode(scanCode,
                    (short) org.lwjgl.sdl.SDLKeycode.SDL_KMOD_NONE, false);
            net.minecraft.client.input.KeyEvent event =
                    new net.minecraft.client.input.KeyEvent(scanCode, keycode,
                            org.lwjgl.sdl.SDLKeycode.SDL_KMOD_SHIFT);
            keyPress.invoke(client.keyboardHandler, window, action, event);
            log.add("real key " + scanCode + " action=" + action + " sent");
        }
        catch (Throwable error) {
            log.add("real key " + scanCode + " failed: " + error);
            System.err.println("[scenario] real key failed: " + error);
            error.printStackTrace();
        }
    }

    private static void verifyPreCguiChatInput(Minecraft client) {
        try {
            client.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false));
            verifyNativeChatInput(client, "preCgui");
        }
        catch (Throwable error) {
            bindRegression.addProperty("preCguiChatInputPassed", false);
            bindRegressionFailed = true;
            log.add("behavior Pre-CGUI chat input failed: " + error);
        }
        finally {
            client.gui.setScreen(null);
        }
    }

    private static void verifyNativeChatInput(Minecraft client, String phase) {
        try {
            gg.vape.fabric.SdlTextInputBridge.sync();
            boolean active = org.lwjgl.sdl.SDLKeyboard.SDL_TextInputActive(
                    client.getWindow().handle());
            client.keyboardHandler.textInput(client.getWindow().handle(), "chat");
            java.lang.reflect.Field inputField = net.minecraft.client.gui.screens.ChatScreen.class
                    .getDeclaredField("input");
            inputField.setAccessible(true);
            String actual = ((net.minecraft.client.gui.components.EditBox)
                    inputField.get(client.gui.screen())).getValue();
            java.lang.reflect.Field enabledField = com.mojang.blaze3d.platform.TextInputManager.class
                    .getDeclaredField("textInputEnabled");
            enabledField.setAccessible(true);
            boolean managerEnabled = enabledField.getBoolean(client.textInputManager());
            boolean passed = active && managerEnabled && "chat".equals(actual);
            bindRegression.addProperty(phase + "ChatInputActive", active);
            bindRegression.addProperty(phase + "ChatManagerEnabled", managerEnabled);
            bindRegression.addProperty(phase + "ChatTextActual", actual);
            bindRegression.addProperty(phase + "ChatInputPassed", passed);
            bindRegressionFailed |= !passed;
            log.add("behavior " + phase + " chat sdlActive=" + active
                    + " managerEnabled=" + managerEnabled
                    + " expected=chat actual=" + actual + " passed=" + passed);
        }
        catch (Throwable error) {
            bindRegression.addProperty(phase + "ChatInputPassed", false);
            bindRegressionFailed = true;
            log.add("behavior " + phase + " chat input failed: " + error);
        }
    }

    private static void startBindProbe(boolean preserveExistingBind) {
        try {
            if (bindProbe == null) {
                bindProbeModule = Vape.INSTANCE.getModManager().getMod("Sprint");
                originalBind = new ArrayList<>(bindProbeModule.getBind().getBoundInputs());
                originalBindModuleEnabled = bindProbeModule.isEnabled();
                bindProbe = new gg.vape.ui.click.component.input.BindableInputComponent(bindProbeModule.getBind());
            }
            if (!preserveExistingBind) {
                bindProbeModule.getBind().setBoundInputs(java.util.Collections.emptyList());
            }
            bindProbeModule.setEnabled(false, true);
            bindProbe.dispatchPrimaryClick();
            bindRegression.addProperty("lastCaptureStarted", bindProbe.isCapturing());
            log.add("behavior Bind capture started=" + bindProbe.isCapturing());
        }
        catch (Throwable error) {
            bindRegressionFailed = true;
            bindRegression.addProperty("startFailure", String.valueOf(error));
            log.add("behavior Bind capture start failed: " + error);
        }
    }

    private static void recordBindProbe(String label, int expectedCode, String expectedName, boolean testActivation) {
        try {
            List<Integer> actualCodes = new ArrayList<>(bindProbeModule.getBind().getBoundInputs());
            String actualName = bindProbeModule.getBind().getBindText();
            int scanCode = gg.vape.input.SdlToVirtualKeyCodeMap.toSdlScancode(expectedCode);
            String localizedExpectedName = expectedCode > 0 && scanCode > 0
                    ? com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(scanCode)
                    .getDisplayName().getString() : expectedName;
            boolean capturing = bindProbe.isCapturing();
            boolean codesMatch = actualCodes.equals(java.util.Collections.singletonList(expectedCode));
            boolean nameMatches = actualName.equalsIgnoreCase(localizedExpectedName);
            boolean activationMatches = true;
            if (testActivation && codesMatch && !capturing) {
                bindProbeModule.setEnabled(false, true);
                bindProbeModule.getBind().handleInput(expectedCode, true);
                activationMatches = bindProbeModule.isEnabled();
                bindProbeModule.getBind().handleInput(expectedCode, true);
                activationMatches &= !bindProbeModule.isEnabled();
            }
            JsonObject result = new JsonObject();
            result.addProperty("capturing", capturing);
            result.addProperty("expectedCodes", java.util.Collections.singletonList(expectedCode).toString());
            result.addProperty("actualCodes", actualCodes.toString());
            result.addProperty("expectedName", localizedExpectedName);
            result.addProperty("actualName", actualName);
            result.addProperty("activationMatches", activationMatches);
            result.addProperty("passed", !capturing && codesMatch && nameMatches && activationMatches);
            bindRegression.add(label, result);
            bindRegressionFailed |= capturing || !codesMatch || !nameMatches || !activationMatches;
            log.add("behavior Bind " + label + " capturing=" + capturing + " codes=" + actualCodes
                    + " text=" + actualName + " activation=" + activationMatches);
        }
        catch (Throwable error) {
            bindRegressionFailed = true;
            bindRegression.addProperty(label + "Failure", String.valueOf(error));
            log.add("behavior Bind " + label + " failed: " + error);
        }
    }

    private static void removeBindThroughComponent() {
        try {
            bindProbe.dispatchPrimaryClick();
        }
        catch (Throwable error) {
            bindRegressionFailed = true;
            bindRegression.addProperty("removeFailure", String.valueOf(error));
        }
    }

    private static void recordBindRemoval() {
        try {
            boolean passed = !bindProbe.isCapturing() && bindProbeModule.getBind().getBoundInputs().isEmpty();
            bindRegression.addProperty("removePassed", passed);
            bindRegression.addProperty("removeCapturing", bindProbe.isCapturing());
            bindRegression.addProperty("removeActualCodes", bindProbeModule.getBind().getBoundInputs().toString());
            bindRegressionFailed |= !passed;
            log.add("behavior Bind remove passed=" + passed + " capturing=" + bindProbe.isCapturing()
                    + " codes=" + bindProbeModule.getBind().getBoundInputs());
        }
        catch (Throwable error) {
            bindRegressionFailed = true;
            bindRegression.addProperty("removeResultFailure", String.valueOf(error));
        }
    }

    private static void restoreBindProbe() {
        boolean mappingsPassed = true;
        for (int key = 48; key <= 57; ++key) {
            int scanCode = gg.vape.input.SdlToVirtualKeyCodeMap.toSdlScancode(key);
            mappingsPassed &= scanCode > 0 && gg.vape.input.SdlToVirtualKeyCodeMap.toVirtualKey(scanCode) == key;
        }
        for (int key = 65; key <= 90; ++key) {
            int scanCode = gg.vape.input.SdlToVirtualKeyCodeMap.toSdlScancode(key);
            mappingsPassed &= scanCode > 0 && gg.vape.input.SdlToVirtualKeyCodeMap.toVirtualKey(scanCode) == key;
        }
        bindRegression.addProperty("alphaNumericMappingsPassed", mappingsPassed);
        bindRegressionFailed |= !mappingsPassed;
        if (bindProbeModule != null) {
            bindProbeModule.getBind().setBoundInputs(originalBind);
            bindProbeModule.setEnabled(originalBindModuleEnabled, true);
        }
    }

    private static void openClickGui() {
        try {
            ClientSettings.INSTANCE.setInputEnabled(false);
            ClientSettings.INSTANCE.openGui();
            log.add("click gui opened, inputEnabled=" + ClientSettings.INSTANCE.isInputEnabled());
        }
        catch (Throwable error) {
            log.add("open gui failed: " + error);
        }
    }

    private static void closeClickGui() {
        try {
            ClientSettings.INSTANCE.setInputEnabled(true);
            log.add("click gui closed");
        }
        catch (Throwable error) {
            log.add("close gui failed: " + error);
        }
    }

    private static String guiState() {
        try {
            return "inputEnabled=" + ClientSettings.INSTANCE.isInputEnabled()
                    + " enabled=" + ClientSettings.INSTANCE.isEnabled()
                    + " bindDown=" + ClientSettings.INSTANCE.getBind().areBoundInputsDown()
                    + " stack=" + ClientSettings.INSTANCE.getActiveStack().getClass().getSimpleName()
                    + " overlayFailures=" + gg.vape.fabric.scenario.OverlayFailure.count()
                    + " screen=" + screenName()
                    + " wrapperScreenNull=" + gg.vape.wrapper.impl.Minecraft.currentScreen().isNull();
        }
        catch (Throwable error) {
            return "gui state failed " + error;
        }
    }

    private static boolean ready() {
        try {
            return Vape.INSTANCE != null
                    && ClientSettings.framesInitialized
                    && Minecraft.getInstance().player != null
                    && Minecraft.getInstance().level != null;
        }
        catch (Throwable ignored) {
            return false;
        }
    }

    private static void enableHudModules() {
        if (Vape.INSTANCE.getModManager() == null) {
            log.add("no mod manager");
            return;
        }
        java.util.Collection<Mod> active = Vape.INSTANCE.getModManager().collectMods();
        int hudSeen = 0;
        for (Mod mod : active) {
            if (!(mod instanceof HudModule)) {
                continue;
            }
            hudSeen++;
            if (((HudModule) mod).getConfigFrameClass() == null) {
                enabledHud.add(mod.getName() + " SKIP(no config frame)");
                continue;
            }
            try {
                mod.setEnabled(true, true);
                enabledHud.add(mod.getName() + " enabled=" + mod.isEnabled()
                        + " visible=" + mod.isVisible());
            }
            catch (Throwable error) {
                enabledHud.add(mod.getName() + " FAIL " + error);
            }
        }
        log.add("active modules=" + active.size() + " hud modules=" + hudSeen);
        System.err.println("[scenario] active modules=" + active.size() + " hud=" + hudSeen);
    }

    private static void pinHudFrames() {
        for (Frame frame : ClientSettings.getAllFrames()) {
            if (!(frame instanceof HudModuleConfigFrameBase)) {
                continue;
            }
            HudModuleConfigFrameBase hudFrame = (HudModuleConfigFrameBase) frame;
            try {
                Mod module = (Mod) hudFrame.getModule();
                boolean shouldShow = module != null && module.isEnabled();
                hudFrame.setVisible(shouldShow);
                hudFrame.c(true);
                hudFrame.U();
                hudFrame.q$src$V$1x8c1kv();
                pinnedFrames.add(frame.getName()
                        + " visible=" + shouldShow
                        + " pos=" + (int) frame.G$src$D$1b2f02a() + "," + (int) frame.n()
                        + " size=" + (int) frame.A() + "x" + (int) frame.L());
            }
            catch (Throwable error) {
                log.add("pin failed " + frame.getName() + ": " + error);
            }
        }
    }

    private static void requestCapture(Capture capture) {
        Minecraft client = Minecraft.getInstance();
        RenderTarget target = client.gameRenderer.mainRenderTarget();
        if (target == null) {
            log.add(capture.label + ": no main render target");
            return;
        }
        capture.requested = true;
        try {
            Screenshot.takeScreenshot(target, image -> {
                try (NativeImage nativeImage = image) {
                    capture.width = nativeImage.getWidth();
                    capture.height = nativeImage.getHeight();
                    capture.pixels = nativeImage.getPixelsABGR();
                    capture.done = true;
                }
                catch (Throwable error) {
                    capture.failure = String.valueOf(error);
                }
            });
            log.add(capture.label + ": screenshot requested");
        }
        catch (Throwable error) {
            log.add(capture.label + ": takeScreenshot threw " + error);
        }
    }

    private static void writeReport(Minecraft client, String forcedVerdict) {
        JsonObject report = new JsonObject();
        report.addProperty("scenario", scenarioName());
        if (forcedVerdict != null) {
            report.addProperty("forcedVerdict", forcedVerdict);
        }
        report.addProperty("ticks", ticks);
        report.addProperty("framesInitialized", ClientSettings.framesInitialized);
        report.addProperty("inputEnabled", ClientSettings.INSTANCE != null && ClientSettings.INSTANCE.isInputEnabled());
        report.addProperty("activeStack", ClientSettings.INSTANCE == null ? "null"
                : String.valueOf(ClientSettings.INSTANCE.getActiveStack().getClass().getSimpleName()));
        report.addProperty("world", client.level == null ? "null" : client.level.dimension().toString());
        report.addProperty("player", client.player == null ? "null" : client.player.getName().getString());
        report.addProperty("display", safeInt(() -> gg.vape.wrapper.impl.Minecraft.J()) + "x"
                + safeInt(() -> gg.vape.wrapper.impl.Minecraft.h()));
        report.addProperty("guiScale", safeScale());
        JsonArray functions = new JsonArray();
        log.stream().filter(line -> line.startsWith("function ")).forEach(functions::add);
        report.add("functionalModules", functions);
        JsonArray behaviors = new JsonArray();
        log.stream().filter(line -> line.startsWith("behavior ")).forEach(behaviors::add);
        report.add("functionalBehaviors", behaviors);
        bindRegression.addProperty("passed", !bindRegressionFailed);
        report.add("bindRegression", bindRegression);
        report.addProperty("fps", safeInt(() -> gg.vape.wrapper.impl.Minecraft.l()));

        JsonObject counters = new JsonObject();
        counters.addProperty("render2dCreates", ScenarioCounters.render2dCreates.get());
        counters.addProperty("hudOverlayCalls", ScenarioCounters.hudOverlayCalls.get());
        counters.addProperty("frameRenderCalls", ScenarioCounters.framesVisited.get());
        counters.addProperty("hudContentDraws", ScenarioCounters.framesDrawn.get());
        JsonObject perFrame = new JsonObject();
        for (Map.Entry<String, java.util.concurrent.atomic.AtomicInteger> entry : ScenarioCounters.perFrameVisits.entrySet()) {
            perFrame.addProperty(entry.getKey(), entry.getValue().get());
        }
        counters.add("perFrameRenderCalls", perFrame);
        JsonObject perDraw = new JsonObject();
        for (Map.Entry<String, java.util.concurrent.atomic.AtomicInteger> entry : ScenarioCounters.perFrameDraws.entrySet()) {
            perDraw.addProperty(entry.getKey(), entry.getValue().get());
        }
        counters.add("perFrameContentDraws", perDraw);
        report.add("counters", counters);

        JsonArray hud = new JsonArray();
        enabledHud.forEach(hud::add);
        report.add("enabledHud", hud);

        JsonArray pinned = new JsonArray();
        pinnedFrames.forEach(pinned::add);
        report.add("pinnedFrames", pinned);

        report.add("baselineCapture", baseline.describeJson());
        report.add("afterCapture", after.describeJson());
        report.add("clickGuiCapture", gui.describeJson());
        report.add("worldRenderCapture", worldRender.describeJson());
        JsonObject pixelDiff = diffJson();
        if (bindRegressionFailed && forcedVerdict == null) {
            forcedVerdict = "BIND_REGRESSION_FAILED";
        }
        if (forcedVerdict != null) {
            pixelDiff.addProperty("verdict", forcedVerdict);
        }
        report.add("pixelDiff", pixelDiff);

        JsonArray logs = new JsonArray();
        log.forEach(logs::add);
        report.add("log", logs);

        File dir = reportDir();
        File out = new File(dir, "scenario-report.json");
        try {
            dir.mkdirs();
            Files.write(out.toPath(), new GsonBuilder().setPrettyPrinting().create()
                    .toJson(report).getBytes(StandardCharsets.UTF_8));
        }
        catch (Throwable error) {
            System.err.println("[scenario] report write failed: " + error);
        }
        System.err.println("[scenario] report -> " + out.getAbsolutePath());
        System.err.println("[scenario] verdict -> " + pixelDiff.get("verdict"));
        System.err.println("[scenario] counters: " + ScenarioCounters.summary());

        try {
            client.stop();
        }
        catch (Throwable error) {
            System.err.println("[scenario] stop failed: " + error);
        }
        // client.stop() returns before the window is destroyed; make sure the
        // gradle task terminates instead of hanging on the render thread.
        Thread shutdown = new Thread(() -> {
            try {
                Thread.sleep(8000L);
            }
            catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            Runtime.getRuntime().halt(0);
        }, "VapeInAll-Scenario-Exit");
        shutdown.setDaemon(true);
        shutdown.start();
    }

    private static JsonObject diffJson() {
        JsonObject diff = new JsonObject();
        if (baseline.pixels == null || after.pixels == null) {
            diff.addProperty("verdict", "INSUFFICIENT_CAPTURES");
            diff.addProperty("baselinePresent", baseline.pixels != null);
            diff.addProperty("afterPresent", after.pixels != null);
            return diff;
        }
        if (baseline.width != after.width || baseline.height != after.height) {
            diff.addProperty("verdict", "SIZE_MISMATCH");
            return diff;
        }
        int changed = 0;
        long lumaDelta = 0;
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;
        int width = baseline.width;
        int length = Math.min(baseline.pixels.length, after.pixels.length);
        for (int i = 0; i < length; i++) {
            int a = baseline.pixels[i];
            int b = after.pixels[i];
            if (a == b) {
                continue;
            }
            changed++;
            lumaDelta += Math.abs(luma(a) - luma(b));
            int x = i % width;
            int y = i / width;
            if (x < minX) minX = x;
            if (x > maxX) maxX = x;
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
        }
        diff.addProperty("width", width);
        diff.addProperty("height", baseline.height);
        diff.addProperty("changedPixels", changed);
        diff.addProperty("totalPixels", length);
        diff.addProperty("changedPercent", length == 0 ? 0.0 : changed * 100.0 / length);
        diff.addProperty("meanLumaDelta", changed == 0 ? 0.0 : (double) lumaDelta / changed);
        if (changed > 0) {
            diff.addProperty("changedBox", minX + "," + minY + " -> " + maxX + "," + maxY);
        }
        diff.addProperty("verdict", changed > length / 500 ? "HUD_DREW_PIXELS"
                : changed > 0 ? "MARGINAL_CHANGE" : "NO_VISIBLE_CHANGE");
        return diff;
    }

    private static int luma(int abgr) {
        int r = abgr & 0xFF;
        int g = (abgr >> 8) & 0xFF;
        int b = (abgr >> 16) & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000;
    }

    private static String screenName() {
        if (Vape.INSTANCE == null) {
            return "boot";
        }
        try {
            Object screen = gg.vape.wrapper.impl.Minecraft.currentScreen().getObject();
            return screen == null ? "none" : screen.getClass().getSimpleName();
        }
        catch (Throwable error) {
            return "unknown";
        }
    }

    private static double safeScale() {
        try {
            return Vape.INSTANCE.getClientSettings().getGuiScaleFactor();
        }
        catch (Throwable ignored) {
            return -1.0;
        }
    }

    private static int safeInt(IntSupplier supplier) {
        try {
            return supplier.get();
        }
        catch (Throwable ignored) {
            return -1;
        }
    }

    private static File reportDir() {
        return new File(System.getProperty(REPORT_DIR_PROPERTY, "scenario-output"));
    }

    @FunctionalInterface
    private interface IntSupplier {
        int get();
    }

    private static final class Capture {
        final String label;
        boolean requested;
        boolean done;
        String failure;
        int width;
        int height;
        int[] pixels;

        Capture(String label) {
            this.label = label;
        }

        String describe() {
            return label + " requested=" + requested + " done=" + done
                    + " size=" + width + "x" + height + " failure=" + failure;
        }

        JsonObject describeJson() {
            JsonObject object = new JsonObject();
            object.addProperty("label", label);
            object.addProperty("requested", requested);
            object.addProperty("done", done);
            object.addProperty("width", width);
            object.addProperty("height", height);
            object.addProperty("failure", failure);
            object.addProperty("pixels", pixels == null ? 0 : pixels.length);
            if (pixels != null) {
                object.addProperty("file", writePpm(label, pixels, width, height));
            }
            return object;
        }

        private static String writePpm(String label, int[] pixels, int width, int height) {
            File out = new File(reportDir(), "scenario-" + label + ".ppm");
            try {
                out.getParentFile().mkdirs();
                try (OutputStream stream = Files.newOutputStream(out.toPath())) {
                    stream.write(("P6\n" + width + " " + height + "\n255\n").getBytes(StandardCharsets.US_ASCII));
                    byte[] row = new byte[width * 3];
                    for (int y = 0; y < height; y++) {
                        for (int x = 0; x < width; x++) {
                            int pixel = pixels[y * width + x];
                            row[x * 3] = (byte) (pixel & 0xFF);
                            row[x * 3 + 1] = (byte) ((pixel >> 8) & 0xFF);
                            row[x * 3 + 2] = (byte) ((pixel >> 16) & 0xFF);
                        }
                        stream.write(row);
                    }
                }
                return out.getAbsolutePath();
            }
            catch (Throwable error) {
                return "write failed: " + error;
            }
        }
    }
}
