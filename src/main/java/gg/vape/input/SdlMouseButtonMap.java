package gg.vape.input;

import org.lwjgl.sdl.SDLMouse;

/** Converts between Vape's left/right/middle indices and SDL button numbers. */
public final class SdlMouseButtonMap {
    private SdlMouseButtonMap() {
    }

    public static int toButtonIndex(int sdlButton) {
        return switch (sdlButton) {
            case SDLMouse.SDL_BUTTON_LEFT -> 0;
            case SDLMouse.SDL_BUTTON_RIGHT -> 1;
            case SDLMouse.SDL_BUTTON_MIDDLE -> 2;
            case SDLMouse.SDL_BUTTON_X1 -> 3;
            case SDLMouse.SDL_BUTTON_X2 -> 4;
            default -> -1;
        };
    }

    public static int toSdlButton(int buttonIndex) {
        return switch (buttonIndex) {
            case 0 -> SDLMouse.SDL_BUTTON_LEFT;
            case 1 -> SDLMouse.SDL_BUTTON_RIGHT;
            case 2 -> SDLMouse.SDL_BUTTON_MIDDLE;
            case 3 -> SDLMouse.SDL_BUTTON_X1;
            case 4 -> SDLMouse.SDL_BUTTON_X2;
            default -> -1;
        };
    }
}
