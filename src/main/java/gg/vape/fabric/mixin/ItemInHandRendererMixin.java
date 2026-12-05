package gg.vape.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import gg.vape.event.impl.EventPostRenderHand;
import gg.vape.event.impl.EventPreRenderHand;
import gg.vape.fabric.scenario.ScenarioCounters;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Inject(method = "submitHandsWithItems", at = @At("HEAD"))
    private void vapeinall$preRenderHand(float partialTicks, PoseStack poseStack,
                                         SubmitNodeCollector collector, PlayerRenderState player,
                                         FirstPersonHandsAndItemsRenderState renderState,
                                         CallbackInfo ci) {
        if (gg.vape.Vape.INSTANCE == null || gg.vape.Vape.INSTANCE.getMappings() == null) {
            return;
        }
        ScenarioCounters.noteRenderHand();
        new EventPreRenderHand().fire();
    }

    @Inject(method = "submitHandsWithItems", at = @At("TAIL"))
    private void vapeinall$postRenderHand(float partialTicks, PoseStack poseStack,
                                          SubmitNodeCollector collector, PlayerRenderState player,
                                          FirstPersonHandsAndItemsRenderState renderState,
                                          CallbackInfo ci) {
        if (gg.vape.Vape.INSTANCE == null || gg.vape.Vape.INSTANCE.getMappings() == null) {
            return;
        }
        new EventPostRenderHand().fire();
    }
}
