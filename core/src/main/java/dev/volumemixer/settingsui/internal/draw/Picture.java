// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.volumemixer.settingsui.internal.draw;

import dev.volumemixer.settingsui.api.Canvas;
import dev.volumemixer.settingsui.api.Image;
import dev.volumemixer.settingsui.internal.port.Surface;

/** Where a mod draws, see Drawing. */
final class Picture implements Canvas {
    private final Sheet sheet;
    private final Images images;
    private final Surface surface;
    private final float scale;
    private final int pixel;
    private final int left, top;

    /** left, top: the real pixel that is (0, 0) for the mod. */
    Picture(Sheet sheet, Images images, Pen pen, int left, int top) {
        this.sheet = sheet;
        this.images = images;
        surface = pen.surface;
        scale = pen.scale;
        pixel = pen.step();
        this.left = left;
        this.top = top;
    }

    @Override public float scale() { return scale; }

    @Override public int pixel() { return pixel; }

    @Override public void fill(int x, int y, int w, int h, int argb) { images.fill(sheet, left + x, top + y, left + x + w, top + y + h, argb); }

    @Override
    public void image(Image image, int x, int y, int w, int h, int argb) {
        images.draw(sheet, image, left + x, top + y, left + x + w, top + y + h, argb);
    }

    @Override
    public void gameText(String text, int x, int y, int size, int argb, boolean shadow) {
        sheet.gameText(text, shadow, left + x, top + y, size, argb);
    }

    @Override public int gameTextWidth(String text) { return surface.textWidth(text); }
}
