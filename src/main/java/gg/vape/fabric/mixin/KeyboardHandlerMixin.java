package gg.vape.fabric.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import gg.vape.input.SdlToVirtualKeyCodeMap;
import gg.vape.input.InputEventDispatcher;
import gg.vape.module.none.ClientSettings;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.sdl.SDLScancode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void vapeinall$dispatchKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (event.key() < 0) {
            return;
        }
        int virtualKey = SdlToVirtualKeyCodeMap.toVirtualKey(event.key());
        long metadata = ((long) event.key() << 16)
                | ((event.key() == SDLScancode.SDL_SCANCODE_RSHIFT
                || event.key() == SDLScancode.SDL_SCANCODE_RCTRL
                || event.key() == SDLScancode.SDL_SCANCODE_RALT) ? 0x1000000L : 0L);
        InputEventDispatcher dispatcher = InputEventDispatcher.getInstance();
        dispatcher.setWindowHandle(window);
        int notification = action == InputConstants.RELEASE ? 257 : 256;
        boolean guiOpen = ClientSettings.INSTANCE != null && !ClientSettings.INSTANCE.isInputEnabled();
        boolean handled = dispatcher.dispatch(notification, virtualKey, metadata);
        if (guiOpen && ClientSettings.INSTANCE.getBind().handleInput(virtualKey, action != InputConstants.RELEASE)) {
            handled = true;
        }
        if (handled) {
            ci.cancel();
        }
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void vapeinall$dispatchCharacter(long window, CharacterEvent event, CallbackInfo ci) {
        InputEventDispatcher dispatcher = InputEventDispatcher.getInstance();
        dispatcher.setWindowHandle(window);
        boolean handled = false;
        for (char character : Character.toChars(event.codepoint())) {
            handled |= dispatcher.dispatch(258, character, 0L);
        }
        if (handled) {
            ci.cancel();
        }
    }

    @Inject(method = "textInput", at = @At("HEAD"), cancellable = true)
    private void vapeinall$dispatchText(long window, String text, CallbackInfo ci) {
        InputEventDispatcher dispatcher = InputEventDispatcher.getInstance();
        dispatcher.setWindowHandle(window);
        boolean handled = false;
        for (int offset = 0; offset < text.length();) {
            int codepoint = text.codePointAt(offset);
            for (char character : Character.toChars(codepoint)) {
                handled |= dispatcher.dispatch(258, character, 0L);
            }
            offset += Character.charCount(codepoint);
        }
        if (handled) {
            ci.cancel();
        }
    }
}
