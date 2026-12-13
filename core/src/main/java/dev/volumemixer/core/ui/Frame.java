package dev.volumemixer.core.ui;

import java.util.ArrayList;
import java.util.List;

final class Frame implements Canvas {
    private Canvas target;
    private final List<Runnable> calls = new ArrayList<Runnable>();

    Frame begin(Canvas target) {
        this.target = target;
        calls.clear();
        return this;
    }

    void show() {
        for (Runnable call : calls) call.run();
    }

    @Override public int width() { return target.width(); }
    @Override public int height() { return target.height(); }
    @Override public int textWidth(String text) { return target.textWidth(text); }

    @Override
    public void fill(int x0, int y0, int x1, int y1, int argb) {
        calls.add(() -> target.fill(x0, y0, x1, y1, argb));
    }

    @Override
    public void text(String text, int x, int y, int argb) {
        calls.add(() -> target.text(text, x, y, argb));
    }
}
