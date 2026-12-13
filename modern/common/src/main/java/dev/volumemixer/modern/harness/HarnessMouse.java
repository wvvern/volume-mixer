package dev.volumemixer.modern.harness;

import com.mojang.blaze3d.platform.Window;
import dev.volumemixer.modern.mixin.MouseHandlerInvoker;
import net.minecraft.client.Minecraft;

final class HarnessMouse {
    //? if >=1.17 {
    private static final int LEFT = com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;
    //?} else {
    /*private static final int LEFT = org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;
    *///?}

    private HarnessMouse() {}

    static void leftButton(int guiX, int guiY, boolean down) {
        Minecraft mc = Minecraft.getInstance();
        Window window = mc.getWindow();
        MouseHandlerInvoker mouse = (MouseHandlerInvoker) mc.mouseHandler;
        double x = centerInWindowPixels(guiX, window.getScreenWidth(), window.getGuiScaledWidth());
        double y = centerInWindowPixels(guiY, window.getScreenHeight(), window.getGuiScaledHeight());
        int action = down ? HarnessWindow.PRESS : HarnessWindow.RELEASE;
        long handle = HarnessWindow.handle();
        //? if >=26.3 {
        mouse.volumemixer$onMove(handle, x, y, 0, 0);
        //?} else {
        /*mouse.volumemixer$onMove(handle, x, y);
        *///?}
        //? if >=1.21.9 {
        mouse.volumemixer$onButton(handle, new net.minecraft.client.input.MouseButtonInfo(LEFT, 0), action);
        //?} else {
        /*mouse.volumemixer$onPress(handle, LEFT, action, 0);
        *///?}
    }

    private static double centerInWindowPixels(int guiPixel, int windowSize, int guiSize) {
        return (guiPixel + 0.5) * windowSize / guiSize;
    }
}
