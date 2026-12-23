package dev.volumemixer.modern.harness;

import com.mojang.blaze3d.platform.InputConstants;
import dev.volumemixer.modern.mixin.KeyboardHandlerInvoker;
import net.minecraft.client.Minecraft;

final class HarnessKeyboard {
    private static final int NO_MODIFIERS = 0;

    private HarnessKeyboard() {}

    static void key(String id, boolean down) {
        long window = HarnessWindow.handle();
        int code = InputConstants.getKey(id).getValue();
        int action = down ? HarnessWindow.PRESS : HarnessWindow.RELEASE;
        //? if >=26.4 {
        // The key code of an SDL event is a scancode, and the event also has the key of the keyboard layout.
        int layoutKey = org.lwjgl.sdl.SDLKeyboard.SDL_GetKeyFromScancode(code, (short) 0, false);
        handler().volumemixer$keyPress(window, action, new net.minecraft.client.input.KeyEvent(code, layoutKey, NO_MODIFIERS, false));
        //?} elif >=26.3 {
        /*// The key code of an SDL event is a scancode, and the event also has the key of the keyboard layout.
        int layoutKey = org.lwjgl.sdl.SDLKeyboard.SDL_GetKeyFromScancode(code, (short) 0, false);
        handler().volumemixer$keyPress(window, action, new net.minecraft.client.input.KeyEvent(code, layoutKey, NO_MODIFIERS));
        *///?} elif >=1.21.9 {
        /*int scancode = org.lwjgl.glfw.GLFW.glfwGetKeyScancode(code);
        handler().volumemixer$keyPress(window, action, new net.minecraft.client.input.KeyEvent(code, scancode, NO_MODIFIERS));
        *///?} else {
        /*handler().volumemixer$keyPress(window, code, org.lwjgl.glfw.GLFW.glfwGetKeyScancode(code), action, NO_MODIFIERS);
        *///?}
    }

    static boolean character(char c) {
        long window = HarnessWindow.handle();
        //? if >=26.3 {
        if (!org.lwjgl.sdl.SDLKeyboard.SDL_TextInputActive(window)) return false;
        handler().volumemixer$textInput(window, String.valueOf(c));
        //?} elif >=26.1 {
        /*handler().volumemixer$charTyped(window, new net.minecraft.client.input.CharacterEvent(c));
        *///?} elif >=1.21.9 {
        /*handler().volumemixer$charTyped(window, new net.minecraft.client.input.CharacterEvent(c, 0));
        *///?} else {
        /*handler().volumemixer$charTyped(window, c, 0);
        *///?}
        return true;
    }

    private static KeyboardHandlerInvoker handler() {
        return (KeyboardHandlerInvoker) Minecraft.getInstance().keyboardHandler;
    }
}
