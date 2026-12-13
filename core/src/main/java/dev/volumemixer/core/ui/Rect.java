package dev.volumemixer.core.ui;

final class Rect {
    final int x, y, w, h;

    Rect(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    boolean contains(int px, int py) {
        return px >= x && py >= y && px < x + w && py < y + h;
    }

    boolean inside(Rect outer) {
        return x >= outer.x && y >= outer.y && right() <= outer.right() && bottom() <= outer.bottom();
    }

    int sharedArea(Rect other) {
        int sharedW = Math.min(right(), other.right()) - Math.max(x, other.x);
        int sharedH = Math.min(bottom(), other.bottom()) - Math.max(y, other.y);
        return sharedW > 0 && sharedH > 0 ? sharedW * sharedH : 0;
    }

    int right() { return x + w; }

    int bottom() { return y + h; }
}
