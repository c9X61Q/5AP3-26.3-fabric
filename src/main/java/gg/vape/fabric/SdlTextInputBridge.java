package gg.vape.fabric;

import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLKeyboard;

/** Keeps SDL Unicode text input enabled while Vape's custom GUI is active. */
public final class SdlTextInputBridge {
    private static volatile boolean guiActive;

    private SdlTextInputBridge() {
    }

    public static void setGuiActive(boolean active) {
        guiActive = active;
        sync();
    }

    public static boolean isGuiActive() {
        return guiActive;
    }

    public static void sync() {
        try {
            Minecraft client = Minecraft.getInstance();
            if (client == null || client.getWindow() == null) {
                return;
            }
            long handle = client.getWindow().handle();
            if (handle == 0L) {
                return;
            }
            boolean active = SDLKeyboard.SDL_TextInputActive(handle);
            if (guiActive && !active) {
                SDLKeyboard.SDL_StartTextInput(handle);
            } else if (!guiActive && active) {
                SDLKeyboard.SDL_StopTextInput(handle);
            }
        }
        catch (Throwable ignored) {
        }
    }
}
