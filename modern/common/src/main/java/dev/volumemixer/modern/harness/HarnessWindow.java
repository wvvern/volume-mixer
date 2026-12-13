package dev.volumemixer.modern.harness;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

final class HarnessWindow {
    //? if >=1.17 {
    static final int PRESS = InputConstants.PRESS, RELEASE = InputConstants.RELEASE;
    //?} else {
    /*static final int PRESS = org.lwjgl.glfw.GLFW.GLFW_PRESS, RELEASE = org.lwjgl.glfw.GLFW.GLFW_RELEASE;
    *///?}

    private HarnessWindow() {}

    static long handle() {
        //? if >=1.21.9 {
        return Minecraft.getInstance().getWindow().handle();
        //?} else {
        /*return Minecraft.getInstance().getWindow().getWindow();
        *///?}
    }
}
