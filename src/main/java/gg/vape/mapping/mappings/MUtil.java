package gg.vape.mapping.mappings;

import gg.vape.mapping.MappedClasses;
import gg.vape.mapping.Mapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLEvents;

public class MUtil
extends Mapping {
    public long glfwGetCurrentContext() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null || minecraft.getWindow() == null
                ? 0L : minecraft.getWindow().handle();
    }

    public void glfwPollEvents() {
        SDLEvents.SDL_PollEvent(null);
    }

    public MUtil() {
        super(MappedClasses.zb);
    }
}
