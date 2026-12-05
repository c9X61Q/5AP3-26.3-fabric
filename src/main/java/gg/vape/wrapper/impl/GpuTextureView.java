package gg.vape.wrapper.impl;

import gg.vape.wrapper.Wrapper;

public class GpuTextureView
extends Wrapper {
    public int getTextureId() {
        Object texture = this.getTexture();
        if (texture == null) {
            return -1;
        }
        TextureObjectHandle textureHandle = new TextureObjectHandle(texture);
        return textureHandle.getId();
    }

    public int getBaseMipLevel() {
        if (ForgeVersion.MC_26_3.d()
                && this.I instanceof com.mojang.renderpearl.api.textures.GpuTextureView view) {
            return view.baseMipLevel();
        }
        return GpuTextureView.vapeInstance.getMappingsMapperCompat().gpuTextureView.getBaseMipLevel(this.I);
    }

    public boolean isClosed() {
        if (ForgeVersion.MC_26_3.d()
                && this.I instanceof com.mojang.renderpearl.api.textures.GpuTextureView view) {
            return view.isClosed();
        }
        return GpuTextureView.vapeInstance.getMappingsMapperCompat().gpuTextureView.isClosed(this.I);
    }

    public GpuTextureView(Object wrappedObject) {
        super(wrappedObject);
    }

    public int getMipLevels() {
        if (ForgeVersion.MC_26_3.d()
                && this.I instanceof com.mojang.renderpearl.api.textures.GpuTextureView view) {
            return view.mipLevels();
        }
        return GpuTextureView.vapeInstance.getMappingsMapperCompat().gpuTextureView.getMipLevels(this.I);
    }

    public Object getTexture() {
        if (ForgeVersion.MC_26_3.d()
                && this.I instanceof com.mojang.renderpearl.api.textures.GpuTextureView view) {
            return view.texture();
        }
        return GpuTextureView.vapeInstance.getMappingsMapperCompat().gpuTextureView.getTexture(this.I);
    }

    public int getWidth(int mipLevel) {
        if (ForgeVersion.MC_26_3.d()
                && this.I instanceof com.mojang.renderpearl.api.textures.GpuTextureView view) {
            return view.getWidth(mipLevel);
        }
        return GpuTextureView.vapeInstance.getMappingsMapperCompat().gpuTextureView.getWidth(this.I, mipLevel);
    }

    public int getHeight(int mipLevel) {
        if (ForgeVersion.MC_26_3.d()
                && this.I instanceof com.mojang.renderpearl.api.textures.GpuTextureView view) {
            return view.getHeight(mipLevel);
        }
        return GpuTextureView.vapeInstance.getMappingsMapperCompat().gpuTextureView.getHeight(this.I, mipLevel);
    }
}
