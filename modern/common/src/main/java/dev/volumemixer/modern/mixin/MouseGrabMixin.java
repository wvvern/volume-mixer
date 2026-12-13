package dev.volumemixer.modern.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.volumemixer.core.dev.Harness;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MouseHandler.class)
public abstract class MouseGrabMixin {
    //? if >=26.3 {
    @Redirect(method = "grabMouse", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/InputConstants;grabMouse(Lcom/mojang/blaze3d/platform/Window;DD)V"))
    private void volumemixer$grab(com.mojang.blaze3d.platform.Window window, double x, double y) {
        if (!Harness.skipMouseGrab()) InputConstants.grabMouse(window, x, y);
    }

    @Redirect(method = "releaseMouse", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/InputConstants;releaseMouse(Lcom/mojang/blaze3d/platform/Window;DD)V"))
    private void volumemixer$release(com.mojang.blaze3d.platform.Window window, double x, double y) {
        if (!Harness.skipMouseRelease()) InputConstants.releaseMouse(window, x, y);
    }
    //?} elif >=1.21.10 {
    /*@Redirect(method = "grabMouse", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/InputConstants;grabOrReleaseMouse(Lcom/mojang/blaze3d/platform/Window;IDD)V"))
    private void volumemixer$grab(com.mojang.blaze3d.platform.Window window, int mode, double x, double y) {
        if (!Harness.skipMouseGrab()) InputConstants.grabOrReleaseMouse(window, mode, x, y);
    }

    @Redirect(method = "releaseMouse", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/InputConstants;grabOrReleaseMouse(Lcom/mojang/blaze3d/platform/Window;IDD)V"))
    private void volumemixer$release(com.mojang.blaze3d.platform.Window window, int mode, double x, double y) {
        if (!Harness.skipMouseRelease()) InputConstants.grabOrReleaseMouse(window, mode, x, y);
    }
    *///?} else {
    /*@Redirect(method = "grabMouse", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/InputConstants;grabOrReleaseMouse(JIDD)V"))
    private void volumemixer$grab(long window, int mode, double x, double y) {
        if (!Harness.skipMouseGrab()) InputConstants.grabOrReleaseMouse(window, mode, x, y);
    }

    @Redirect(method = "releaseMouse", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/InputConstants;grabOrReleaseMouse(JIDD)V"))
    private void volumemixer$release(long window, int mode, double x, double y) {
        if (!Harness.skipMouseRelease()) InputConstants.grabOrReleaseMouse(window, mode, x, y);
    }
    *///?}
}
