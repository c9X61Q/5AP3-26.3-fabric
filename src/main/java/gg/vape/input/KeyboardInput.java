package gg.vape.input;

import gg.vape.input.InputEventDispatcher;
import gg.vape.input.KeyboardInputState;


public class KeyboardInput {
    private static KeyboardInputState cachedState;

    public static boolean isKeyDown(int keyCode) {
        return KeyboardInput.getState().isKeyDown(keyCode);
    }

    public static String getKeyName(int keyCode) {
        if (keyCode < 0) {
            int mouseButton = keyCode + 100;
            return "M" + mouseButton;
        }
        return KeyboardCodeUtil.getVirtualKeyName(keyCode);
    }


    public static KeyboardInputState getState() {
        if (cachedState == null) {
            cachedState = InputEventDispatcher.getInstance().getKeyboardState();
        }
        return cachedState;
    }
}

