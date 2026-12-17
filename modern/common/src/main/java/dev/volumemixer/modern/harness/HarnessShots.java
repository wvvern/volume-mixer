package dev.volumemixer.modern.harness;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import dev.volumemixer.core.dev.Harness;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

final class HarnessShots {
    private HarnessShots() {}

    static void read(Harness.FramePixels done) {
        Minecraft mc = Minecraft.getInstance();
        //? if >=26.2 {
        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        //?} else {
        /*RenderTarget target = mc.getMainRenderTarget();
        *///?}
        //? if >=1.21.5 {
        Screenshot.takeScreenshot(target, image -> give(image, done));
        //?} elif >=1.17 {
        /*give(Screenshot.takeScreenshot(target), done);
        *///?} else {
        /*give(Screenshot.takeScreenshot(mc.getWindow().getWidth(), mc.getWindow().getHeight(), target), done);
        *///?}
    }

    private static void give(NativeImage image, Harness.FramePixels done) {
        try (NativeImage frame = image) {
            int width = frame.getWidth(), height = frame.getHeight();
            int[] argb = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) argb[y * width + x] = argb(frame, x, y);
            }
            done.accept(width, height, argb);
        }
    }

    private static int argb(NativeImage image, int x, int y) {
        //? if >=1.21.2 {
        return image.getPixel(x, y);
        //?} else {
        /*// Before 1.21.2 the image gives 0xAABBGGRR.
        int abgr = image.getPixelRGBA(x, y);
        return abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | abgr >> 16 & 0xFF;
        *///?}
    }
}
