package dev.volumemixer.legacy.mixin;

import dev.volumemixer.core.dev.Harness;
import net.minecraft.util.MouseHelper;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MouseHelper.class)
public abstract class MouseGrabMixin {
    @Redirect(method = {"grabMouseCursor", "ungrabMouseCursor"}, require = 0, at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/input/Mouse;setGrabbed(Z)V", remap = false))
    private void volumemixer$grab(boolean grabbed) {
        if (!Harness.skipMouseGrab()) Mouse.setGrabbed(grabbed);
    }

    @Redirect(method = "ungrabMouseCursor", require = 0, at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/input/Mouse;setCursorPosition(II)V", remap = false))
    private void volumemixer$center(int x, int y) {
        if (!Harness.skipMouseGrab()) Mouse.setCursorPosition(x, y);
    }
}
