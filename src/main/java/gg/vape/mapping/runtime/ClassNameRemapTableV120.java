package gg.vape.mapping.runtime;

/** Minecraft 26.3 retains the 26.2 official-name class layout. */
public final class ClassNameRemapTableV120 extends ClassNameRemapTableV110 {
    public ClassNameRemapTableV120() {
        this.Q("com/mojang/blaze3d/vertex/VertexFormat", "com/mojang/renderpearl/api/vertex/VertexFormat");
        this.Q("com/mojang/blaze3d/vertex/VertexFormat$Mode", "com/mojang/renderpearl/api/pipeline/PrimitiveTopology");
        this.Q("com/mojang/blaze3d/vertex/VertexFormat$IndexType", "com/mojang/renderpearl/api/pipeline/IndexType");
        this.Q("com/mojang/blaze3d/buffers/GpuBufferSlice", "com/mojang/renderpearl/api/buffers/GpuBufferSlice");
        this.Q("com/mojang/blaze3d/textures/GpuTexture", "com/mojang/renderpearl/api/textures/GpuTexture");
        this.Q("com/mojang/blaze3d/textures/GpuTextureView", "com/mojang/renderpearl/api/textures/GpuTextureView");
        this.Q("com/mojang/blaze3d/opengl/GlCommandEncoder", "com/mojang/renderpearl/backend/opengl/GlCommandEncoder");
        this.Q("com/mojang/blaze3d/opengl/GlRenderPass", "com/mojang/renderpearl/backend/opengl/GlRenderPass");
        this.Q("com/mojang/blaze3d/opengl/GlRenderPipeline", "com/mojang/renderpearl/backend/opengl/GlRenderPipeline");
        this.Q("com/mojang/blaze3d/opengl/GlTexture", "com/mojang/renderpearl/backend/opengl/GlTexture");
        this.Q("net/minecraft/entity/monster/EntityEnderman", "net/minecraft/world/entity/monster/Enderman");
        this.Q("net/minecraft/network/play/client/C0APacketAnimation", "net/minecraft/network/protocol/game/ServerboundPunchPacket");
    }
}
