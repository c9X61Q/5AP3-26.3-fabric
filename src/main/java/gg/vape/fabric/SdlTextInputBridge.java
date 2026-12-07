package gg.vape.fabric;

import net.minecraft.client.Minecraft;

/** Gives Vape's custom GUI its own owner in Minecraft's text-input manager. */
public final class SdlTextInputBridge {
    private static final Object TEXT_INPUT_OWNER = new Object();
    private static volatile boolean guiActive;
    private static Boolean appliedGuiActive;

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
            if (appliedGuiActive != null && appliedGuiActive == guiActive) {
                return;
            }
            Minecraft client = Minecraft.getInstance();
            if (client == null || client.getWindow() == null) {
                return;
            }
            long handle = client.getWindow().handle();
            if (handle == 0L) {
                return;
            }
            appliedGuiActive = guiActive;
            if (guiActive) {
                client.textInputManager().startTextInput(TEXT_INPUT_OWNER);
            } else {
                client.textInputManager().stopTextInput(TEXT_INPUT_OWNER);
            }
        }
        catch (Throwable ignored) {
        }
    }
}
