package dev.volumemixer.core.ui;

// Lengths are GUI pixels and colors are 0xAARRGGBB.
public interface Canvas {
    int width();

    int height();

    // Covers [x0, x1) x [y0, y1).
    void fill(int x0, int y0, int x1, int y1, int argb);

    // x, y is the top left corner. The font of the game draws the text, so section-sign format codes apply.
    void text(String text, int x, int y, int argb);

    int textWidth(String text);
}
