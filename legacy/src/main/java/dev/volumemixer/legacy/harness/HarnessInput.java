package dev.volumemixer.legacy.harness;

import dev.volumemixer.core.dev.HarnessLog;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;

// Puts input into the event queues of the X11 window of LWJGL 2.
final class HarnessInput {
    private static final int X11_LEFT_BUTTON = 1;
    private static final long NANOS_PER_MILLI = 1_000_000L;

    private HarnessInput() {}

    // LWJGL 2 names most keys like the ids of newer versions.
    static void key(String id, boolean down) {
        String name = id.substring(id.lastIndexOf("keyboard.") + "keyboard.".length()).toUpperCase(Locale.ROOT);
        int code = Keyboard.getKeyIndex(name.equals("ENTER") ? "RETURN" : name.equals("BACKSPACE") ? "BACK" : name);
        if (code == Keyboard.KEY_NONE) throw new IllegalArgumentException("no key of LWJGL 2: " + id);
        keyEvent(code, down, 0, false);
    }

    // LWJGL 2 gives a typed character as the press of no key. Minecraft.dispatchKeypresses of 1.8.9 reads the character of such a
    // press as a key code (W would be F11), and it skips a repeat, so the character goes in as a repeat while a text screen takes
    // repeats.
    static void character(char c) {
        keyEvent(Keyboard.KEY_NONE, true, c, Keyboard.areRepeatEventsEnabled());
    }

    static void pointer(int windowX, int windowYFromTop) {
        try {
            movePointer(deviceOfTheWindow("mouse"), windowX, windowYFromTop);
        } catch (ReflectiveOperationException e) {
            HarnessLog.fail("the LWJGL 2 window has no X11 mouse queue: " + e);
        }
    }

    static void leftButton(int windowX, int windowYFromTop, boolean down) {
        try {
            Object mouse = deviceOfTheWindow("mouse");
            movePointer(mouse, windowX, windowYFromTop);
            Method button = mouse.getClass().getDeclaredMethod("handleButton", boolean.class, int.class, byte.class, long.class);
            button.setAccessible(true);
            button.invoke(mouse, false, X11_LEFT_BUTTON, (byte) (down ? 1 : 0), nanos());
        } catch (ReflectiveOperationException e) {
            HarnessLog.fail("the LWJGL 2 window has no X11 mouse queue: " + e);
        }
    }

    private static void movePointer(Object mouse, int windowX, int windowYFromTop) throws ReflectiveOperationException {
        Method move = mouse.getClass().getDeclaredMethod("setCursorPos", boolean.class, int.class, int.class, long.class);
        move.setAccessible(true);
        move.invoke(mouse, false, windowX, windowYFromTop, nanos());
    }

    private static void keyEvent(int code, boolean down, int character, boolean repeat) {
        try {
            Object keyboard = deviceOfTheWindow("keyboard");
            byte state = (byte) (down ? 1 : 0);
            if (code != Keyboard.KEY_NONE) ((byte[]) field(keyboard.getClass(), keyboard, "key_down_buffer"))[code] = state;
            Method put = keyboard.getClass().getDeclaredMethod("putKeyboardEvent", int.class, byte.class, int.class, long.class, boolean.class);
            put.setAccessible(true);
            put.invoke(keyboard, code, state, character, nanos(), repeat);
        } catch (ReflectiveOperationException e) {
            HarnessLog.fail("the LWJGL 2 window has no X11 key queue: " + e);
        }
    }

    private static Object deviceOfTheWindow(String name) throws ReflectiveOperationException {
        Object display = field(Display.class, null, "display_impl");
        return field(display.getClass(), display, name);
    }

    private static Object field(Class<?> owner, Object instance, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(instance);
    }

    private static long nanos() {
        return Minecraft.getSystemTime() * NANOS_PER_MILLI;
    }
}
