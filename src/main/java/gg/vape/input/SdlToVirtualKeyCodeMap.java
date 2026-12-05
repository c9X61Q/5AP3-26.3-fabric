package gg.vape.input;

import org.lwjgl.sdl.SDLScancode;

public final class SdlToVirtualKeyCodeMap {
    private static final int[] SDL_TO_VIRTUAL_KEY = new int[SDLScancode.SDL_SCANCODE_COUNT];

    private SdlToVirtualKeyCodeMap() {
    }

    public static int toVirtualKey(int sdlScancode) {
        if (sdlScancode < 0 || sdlScancode >= SDL_TO_VIRTUAL_KEY.length) {
            return 0;
        }
        return SDL_TO_VIRTUAL_KEY[sdlScancode];
    }

    public static int toSdlScancode(int virtualKey) {
        for (int scancode = 0; scancode < SDL_TO_VIRTUAL_KEY.length; ++scancode) {
            if (SDL_TO_VIRTUAL_KEY[scancode] == virtualKey) {
                return scancode;
            }
        }
        return SDLScancode.SDL_SCANCODE_UNKNOWN;
    }

    private static void map(int scancode, int virtualKey) {
        SDL_TO_VIRTUAL_KEY[scancode] = virtualKey;
    }

    static {
        for (int index = 0; index < 26; ++index) {
            map(SDLScancode.SDL_SCANCODE_A + index, 65 + index);
        }
        for (int index = 0; index < 9; ++index) {
            map(SDLScancode.SDL_SCANCODE_1 + index, 49 + index);
        }
        map(SDLScancode.SDL_SCANCODE_0, 48);
        map(SDLScancode.SDL_SCANCODE_RETURN, 13);
        map(SDLScancode.SDL_SCANCODE_ESCAPE, 27);
        map(SDLScancode.SDL_SCANCODE_BACKSPACE, 8);
        map(SDLScancode.SDL_SCANCODE_TAB, 9);
        map(SDLScancode.SDL_SCANCODE_SPACE, 32);
        map(SDLScancode.SDL_SCANCODE_MINUS, 189);
        map(SDLScancode.SDL_SCANCODE_EQUALS, 187);
        map(SDLScancode.SDL_SCANCODE_LEFTBRACKET, 219);
        map(SDLScancode.SDL_SCANCODE_RIGHTBRACKET, 221);
        map(SDLScancode.SDL_SCANCODE_BACKSLASH, 220);
        map(SDLScancode.SDL_SCANCODE_NONUSHASH, 220);
        map(SDLScancode.SDL_SCANCODE_SEMICOLON, 186);
        map(SDLScancode.SDL_SCANCODE_APOSTROPHE, 222);
        map(SDLScancode.SDL_SCANCODE_GRAVE, 192);
        map(SDLScancode.SDL_SCANCODE_COMMA, 188);
        map(SDLScancode.SDL_SCANCODE_PERIOD, 190);
        map(SDLScancode.SDL_SCANCODE_SLASH, 191);
        map(SDLScancode.SDL_SCANCODE_CAPSLOCK, 20);
        for (int index = 0; index < 12; ++index) {
            map(SDLScancode.SDL_SCANCODE_F1 + index, 112 + index);
        }
        map(SDLScancode.SDL_SCANCODE_PRINTSCREEN, 44);
        map(SDLScancode.SDL_SCANCODE_SCROLLLOCK, 145);
        map(SDLScancode.SDL_SCANCODE_PAUSE, 19);
        map(SDLScancode.SDL_SCANCODE_INSERT, 45);
        map(SDLScancode.SDL_SCANCODE_HOME, 36);
        map(SDLScancode.SDL_SCANCODE_PAGEUP, 33);
        map(SDLScancode.SDL_SCANCODE_DELETE, 46);
        map(SDLScancode.SDL_SCANCODE_END, 35);
        map(SDLScancode.SDL_SCANCODE_PAGEDOWN, 34);
        map(SDLScancode.SDL_SCANCODE_RIGHT, 39);
        map(SDLScancode.SDL_SCANCODE_LEFT, 37);
        map(SDLScancode.SDL_SCANCODE_DOWN, 40);
        map(SDLScancode.SDL_SCANCODE_UP, 38);
        map(SDLScancode.SDL_SCANCODE_NUMLOCKCLEAR, 144);
        map(SDLScancode.SDL_SCANCODE_KP_DIVIDE, 111);
        map(SDLScancode.SDL_SCANCODE_KP_MULTIPLY, 106);
        map(SDLScancode.SDL_SCANCODE_KP_MINUS, 109);
        map(SDLScancode.SDL_SCANCODE_KP_PLUS, 107);
        map(SDLScancode.SDL_SCANCODE_KP_ENTER, 13);
        for (int index = 0; index < 9; ++index) {
            map(SDLScancode.SDL_SCANCODE_KP_1 + index, 97 + index);
        }
        map(SDLScancode.SDL_SCANCODE_KP_0, 96);
        map(SDLScancode.SDL_SCANCODE_KP_PERIOD, 110);
        map(SDLScancode.SDL_SCANCODE_NONUSBACKSLASH, 226);
        map(SDLScancode.SDL_SCANCODE_APPLICATION, 93);
        map(SDLScancode.SDL_SCANCODE_KP_EQUALS, 187);
        for (int index = 0; index < 12; ++index) {
            map(SDLScancode.SDL_SCANCODE_F13 + index, 124 + index);
        }
        map(SDLScancode.SDL_SCANCODE_KP_COMMA, 188);
        map(SDLScancode.SDL_SCANCODE_LCTRL, 162);
        map(SDLScancode.SDL_SCANCODE_LSHIFT, 160);
        map(SDLScancode.SDL_SCANCODE_LALT, 164);
        map(SDLScancode.SDL_SCANCODE_LGUI, 91);
        map(SDLScancode.SDL_SCANCODE_RCTRL, 163);
        map(SDLScancode.SDL_SCANCODE_RSHIFT, 161);
        map(SDLScancode.SDL_SCANCODE_RALT, 165);
        map(SDLScancode.SDL_SCANCODE_RGUI, 92);
    }
}
