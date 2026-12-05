package gg.vape.fabric.mixin;

import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import gg.vape.fabric.scenario.ScenarioCounters;
import gg.vape.mapping.EventRender3DCallback;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void vapeinall$render3D(GraphicsResourceAllocator allocator, boolean renderBlockOutline,
                                    CameraRenderState cameraRenderState, GpuBufferSlice bufferSlice,
                                    Vector4f fogColor, boolean renderSky, boolean renderEntities,
                                    CallbackInfo ci) {
        if (gg.vape.Vape.INSTANCE == null || gg.vape.Vape.INSTANCE.getMappings() == null) {
            return;
        }
        ScenarioCounters.noteRender3D();
        new EventRender3DCallback(cameraRenderState.projectionMatrix).fire();
    }
}
