package gg.vape.runtime;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.instrument.ClassDefinition;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import com.mojang.blaze3d.platform.InputConstants;
import gg.vape.input.SdlToVirtualKeyCodeMap;
import net.bytebuddy.agent.ByteBuddyAgent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonInfo;
import org.lwjgl.sdl.SDLClipboard;
import org.lwjgl.sdl.SDLKeyboard;
import org.lwjgl.sdl.SDLKeycode;
import org.lwjgl.sdl.SDLMouse;

/**
 * Pure Java replacements for the functions the native DLL used to provide.
 * The mod runs inside the Minecraft JVM, so no JVMTI agent, Win32 message
 * loop or loader bootstrap is available; SDL and reflection cover the rest.
 */
public final class NativeBridgePlatform {
    private static final int VK_LBUTTON = 1;
    private static final int VK_RBUTTON = 2;
    private static final int VK_MBUTTON = 4;
    private static final int VK_XBUTTON1 = 5;
    private static final int VK_XBUTTON2 = 6;

    private NativeBridgePlatform() {
    }

    public static Object invoke(Method method, Object target, Object... arguments) {
        try {
            if (!method.canAccess(target)) {
                method.setAccessible(true);
            }
            return method.invoke(target, arguments);
        }
        catch (InvocationTargetException error) {
            Throwable cause = error.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error fatal) {
                throw fatal;
            }
            throw new RuntimeException(cause);
        }
        catch (ReflectiveOperationException error) {
            throw new RuntimeException(error);
        }
    }

    public static void copyToClipboard(String text) {
        if (text != null) {
            SDLClipboard.SDL_SetClipboardText(text);
        }
    }

    public static byte[] readResourceBytes(String name) {
        if (name == null) {
            return null;
        }
        String path = name.startsWith("/") ? name.substring(1) : name;
        ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
        ClassLoader[] loaders = {
                contextLoader,
                NativeBridgePlatform.class.getClassLoader(),
                ClassLoader.getSystemClassLoader()
        };
        for (ClassLoader loader : loaders) {
            if (loader == null) {
                continue;
            }
            try (InputStream stream = loader.getResourceAsStream(path)) {
                if (stream != null) {
                    return drain(stream);
                }
            }
            catch (IOException error) {
                System.err.println("[VapeInAll] resource read failed: " + path + " " + error);
            }
        }
        return null;
    }

    private static byte[] drain(InputStream stream) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = stream.read(buffer)) != -1) {
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    public static void logClientError(String message) {
        System.err.println("[VapeInAll] client error report: " + (message == null ? "<null>" : message));
    }

    public static String getAccessToken() {
        String token = System.getProperty("vape.token");
        if (token == null || token.isEmpty()) {
            token = System.getenv("VAPE_TOKEN");
        }
        return token;
    }

    public static String getKeyName(long keyData) {
        int scanCode = (int) ((keyData >> 16) & 0xFFFF);
        if (scanCode <= 0) {
            return "";
        }
        int keycode = SDLKeyboard.SDL_GetKeyFromScancode(scanCode, (short) SDLKeycode.SDL_KMOD_NONE, false);
        String name = SDLKeyboard.SDL_GetKeyName(keycode);
        return name == null ? "" : name;
    }

    public static short getKeyState(int virtualKey) {
        int button = mouseButtonFromVirtualKey(virtualKey);
        if (button >= 0) {
            gg.vape.input.InputEventDispatcher dispatcher = gg.vape.input.InputEventDispatcher.getInstance();
            if (dispatcher.getMouseState().isButtonDown(button)) {
                return (short) 0x100;
            }
            int sdlButton = sdlMouseButtonFromVirtualKey(virtualKey);
            int state = SDLMouse.SDL_GetMouseState(null, null);
            return (state & (1 << (sdlButton - 1))) != 0 ? (short) 0x100 : (short) 0;
        }
        int scanCode = SdlToVirtualKeyCodeMap.toSdlScancode(virtualKey);
        if (scanCode <= 0) {
            return 0;
        }
        java.nio.ByteBuffer keyboard = SDLKeyboard.SDL_GetKeyboardState();
        if (keyboard == null || scanCode >= keyboard.capacity()) {
            return 0;
        }
        return keyboard.get(scanCode) != 0 ? (short) 0x100 : (short) 0;
    }

    private static int mouseButtonFromVirtualKey(int virtualKey) {
        return switch (virtualKey) {
            case VK_LBUTTON -> 0;
            case VK_RBUTTON -> 1;
            case VK_MBUTTON -> 2;
            case VK_XBUTTON1 -> 3;
            case VK_XBUTTON2 -> 4;
            default -> -1;
        };
    }

    private static int sdlMouseButtonFromVirtualKey(int virtualKey) {
        return switch (virtualKey) {
            case VK_LBUTTON -> SDLMouse.SDL_BUTTON_LEFT;
            case VK_RBUTTON -> SDLMouse.SDL_BUTTON_RIGHT;
            case VK_MBUTTON -> SDLMouse.SDL_BUTTON_MIDDLE;
            case VK_XBUTTON1 -> SDLMouse.SDL_BUTTON_X1;
            case VK_XBUTTON2 -> SDLMouse.SDL_BUTTON_X2;
            default -> -1;
        };
    }

    public static int mapVirtualKey(int code, int mapType) {
        return code;
    }

    public static void sendMouseMessage(int buttonMask, int message) {
        int button = switch (message) {
            case 513, 514, 515 -> 0;
            case 516, 517 -> 1;
            case 519, 520 -> 2;
            case 523, 524 -> (buttonMask & 0x10000) != 0 ? 4 : 3;
            default -> -1;
        };
        if (button < 0) {
            return;
        }
        boolean down = message == 513 || message == 515 || message == 516
                || message == 519 || message == 523;
        injectMouseButton(button, down ? InputConstants.PRESS : InputConstants.RELEASE, buttonMask);
    }

    private static void injectMouseButton(int button, int action, int modifiers) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getWindow() == null) {
            return;
        }
        int sdlButton = gg.vape.input.SdlMouseButtonMap.toSdlButton(button);
        if (sdlButton < 0) {
            return;
        }
        minecraft.mouseHandler.onButton(minecraft.getWindow().handle(),
                new MouseButtonInfo(sdlButton, modifiers), action);
    }

    public static byte[] getClassBytes(Class<?> targetClass) {
        if (targetClass == null) {
            return null;
        }
        if (ensureInstrumentation()) {
            byte[] current = captureCurrentBytecode(targetClass);
            if (current != null) {
                return current;
            }
        }
        return readResourceBytes(targetClass.getName().replace('.', '/') + ".class");
    }

    private static byte[] captureCurrentBytecode(Class<?> targetClass) {
        final byte[][] captured = new byte[1][];
        ClassFileTransformer transformer = new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String className,
                                    Class<?> classBeingRedefined,
                                    java.security.ProtectionDomain protectionDomain,
                                    byte[] classfileBuffer) {
                if (classBeingRedefined == targetClass) {
                    captured[0] = classfileBuffer;
                }
                return null;
            }
        };
        try {
            instrumentation.addTransformer(transformer, true);
            instrumentation.retransformClasses(targetClass);
            return captured[0];
        }
        catch (Throwable error) {
            System.err.println("[VapeInAll] bytecode capture " + targetClass.getName() + " failed: " + error);
            return null;
        }
        finally {
            try {
                instrumentation.removeTransformer(transformer);
            }
            catch (Throwable ignored) {
            }
        }
    }

    private static volatile Instrumentation instrumentation;

    public static synchronized boolean ensureInstrumentation() {
        if (instrumentation != null) {
            return true;
        }
        try {
            System.setProperty("jdk.attach.allowAttachSelf", "true");
            instrumentation = ByteBuddyAgent.install();
            return instrumentation != null;
        }
        catch (Throwable error) {
            System.err.println("[VapeInAll] instrumentation unavailable: " + error);
            return false;
        }
    }

    public static int setClassBytes(Class<?> targetClass, byte[] bytecode) {
        if (targetClass == null || bytecode == null) {
            return -1;
        }
        if (!ensureInstrumentation()) {
            return -1;
        }
        try {
            instrumentation.redefineClasses(new ClassDefinition(targetClass, bytecode));
            return 0;
        }
        catch (Throwable error) {
            System.err.println("[VapeInAll] redefine " + targetClass.getName() + " failed: " + error);
            return -2;
        }
    }

    public static void reportTransformProgress(int step) {
    }
}
