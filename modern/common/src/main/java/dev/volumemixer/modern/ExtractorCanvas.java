package dev.volumemixer.modern;

//? if >=26.1 {
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class ExtractorCanvas extends FontCanvas {
    private final GuiGraphicsExtractor g;

    ExtractorCanvas(GuiGraphicsExtractor g, Font font, int width, int height) {
        super(font, width, height);
        this.g = g;
    }

    @Override public void fill(int x0, int y0, int x1, int y1, int argb) { g.fill(x0, y0, x1, y1, argb); }
    @Override public void text(String text, int x, int y, int argb) { g.text(font, text, x, y, argb, false); }
}
//?}
