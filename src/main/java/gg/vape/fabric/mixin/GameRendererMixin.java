package gg.vape.fabric.mixin;

import gg.vape.event.impl.EventEntityRendererMouseUpdate;
import gg.vape.event.impl.EventPostEntityRendererMouseUpdate;
import gg.vape.event.impl.EventPostRenderTick;
import gg.vape.event.impl.EventPreEntityRendererMouseUpdate;
import gg.vape.event.impl.EventPreRenderTick;
import gg.vape.event.impl.EventRender2D;
import gg.vape.module.none.ClientSettings;
import gg.vape.event.impl.EventRenderWorldPassExecutorDrain;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Minecraft 26.2 replaced the immediate-mode HUD pass with the deferred
 * GuiRenderer/GuiRenderState pipeline, and MTitledScreen deliberately leaves
 * renderHudMethod null on that version, so the legacy EventRender2D hook is
 * never installed. This mixin re-establishes the per-frame entry point at the
 * tail of GameRenderer.render, while the main render target is still bound.
 *
 * It also drains Vape's render-thread executor. The product layer used to rely
 * on a bytecode hook inside the world pass for that drain; without a working
 * instrumentation agent the hook never lands and ClientSettings.initializeFrames
 * would never run, leaving the whole GUI uninitialised. Draining from this
 * mixin (which is always applied by Fabric) removes that dependency.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "update", at = @At("HEAD"))
    private void vapeinall$preMouseUpdate(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (gg.vape.Vape.INSTANCE == null || gg.vape.Vape.INSTANCE.getMappings() == null) {
            return;
        }
        new EventPreEntityRendererMouseUpdate().fire();
        gg.vape.fabric.scenario.ScenarioCounters.notePreEntityRendererMouseUpdate();
        gg.vape.fabric.scenario.ScenarioCounters.noteFreeLookPreRotation();
    }

    @Inject(method = "update", at = @At("TAIL"))
    private void vapeinall$mouseUpdate(DeltaTracker deltaTracker, CallbackInfo ci) {
        if (gg.vape.Vape.INSTANCE == null || gg.vape.Vape.INSTANCE.getMappings() == null) {
            return;
        }
        new EventEntityRendererMouseUpdate(deltaTracker.getGameTimeDeltaPartialTick(true)).fire();
        gg.vape.fabric.scenario.ScenarioCounters.noteEntityRendererMouseUpdate();
    }

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void vapeinall$postMouseUpdate(CallbackInfo ci) {
        if (gg.vape.Vape.INSTANCE == null || gg.vape.Vape.INSTANCE.getMappings() == null) {
            return;
        }
        new EventPostEntityRendererMouseUpdate().fire();
        gg.vape.fabric.scenario.ScenarioCounters.notePostEntityRendererMouseUpdate();
        gg.vape.fabric.scenario.ScenarioCounters.noteFreeLookPostRotation();
    }

    @Inject(method = "extract", at = @At("HEAD"))
    private void vapeinall$preRender(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        if (ClientSettings.INSTANCE == null || !ClientSettings.framesInitialized) {
            return;
        }
        new EventPreRenderTick(deltaTracker.getGameTimeDeltaTicks()).fire();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void vapeinall$renderOverlay(CallbackInfo ci) {
        try {
            EventRenderWorldPassExecutorDrain.EXECUTOR.runPending();
            gg.vape.fabric.SdlTextInputBridge.sync();
        }
        catch (Throwable error) {
            gg.vape.fabric.scenario.OverlayFailure.report(error);
            return;
        }
        if (ClientSettings.INSTANCE == null || !ClientSettings.framesInitialized) {
            return;
        }
        try {
            // The level is torn down before the last frame is presented, so the
            // HUD would otherwise sample a null world on shutdown.
            if (net.minecraft.client.Minecraft.getInstance().level != null) {
                EventRender2D.create();
            }
            new EventPostRenderTick(net.minecraft.client.Minecraft.getInstance()
                    .getDeltaTracker().getGameTimeDeltaTicks()).fire();
        }
        catch (Throwable error) {
            gg.vape.fabric.scenario.OverlayFailure.report(error);
        }
    }
}
