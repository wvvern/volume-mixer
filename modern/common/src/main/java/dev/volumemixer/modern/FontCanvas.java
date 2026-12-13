package dev.volumemixer.modern;

import dev.volumemixer.core.ui.Canvas;
import net.minecraft.client.gui.Font;

abstract class FontCanvas implements Canvas {
    final Font font;
    private final int width;
    private final int height;

    FontCanvas(Font font, int width, int height) {
        this.font = font;
        this.width = width;
        this.height = height;
    }

    @Override public final int width() { return width; }
    @Override public final int height() { return height; }
    @Override public final int textWidth(String text) { return font.width(text); }
}
