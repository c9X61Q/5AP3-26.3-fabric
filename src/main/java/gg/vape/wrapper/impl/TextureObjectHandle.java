package gg.vape.wrapper.impl;

import gg.vape.wrapper.Wrapper;

public class TextureObjectHandle
extends Wrapper {
    public int resolveFramebufferId(int depthTextureId) {
        return TextureObjectHandle.vapeInstance.getMappingsMapperCompat().gpuTexture.resolveFramebufferId(this.I, depthTextureId);
    }

    public int getId() {
        if (this.I instanceof com.mojang.renderpearl.backend.opengl.GlTexture texture) {
            return texture.glId();
        }
        if (this.I instanceof com.mojang.renderpearl.backend.opengl.GlTextureView view) {
            return view.glId();
        }
        return TextureObjectHandle.vapeInstance.getMappingsMapperCompat().gpuTexture.getTextureId(this.I);
    }

    public TextureObjectHandle(Object object) {
        super(object);
    }
}
