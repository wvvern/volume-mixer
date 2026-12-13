package dev.volumemixer.core.ui;

import java.util.ArrayList;
import java.util.List;

final class Tooltip {
    private static final int MAX_TEXT_W = 230;
    private static final int EDGE = 2, CLEARANCE = 3;
    private static final int POINTER_W = 12, POINTER_H = 18;
    private static final int MIN_ROOM_BESIDE = 70;
    private static final int COST_PER_PIXEL_AWAY = 12;
    private static final int MAX_SLIDE_STEPS = 8;

    int delayMs = 400;
    private String wanted;
    private Rect widget;
    private String shown;
    private long restingSince;
    private boolean hiddenUntilMove;
    private Rect bounds;

    void begin(boolean pointerMoved, Rect screen) {
        if (pointerMoved) {
            restingSince = Ui.now();
            hiddenUntilMove = false;
        }
        wanted = null;
        widget = null;
        bounds = screen;
    }

    void bounds(Rect area) { bounds = area; }

    void tip(Rect of, String text) {
        wanted = text;
        widget = of;
    }

    void hideUntilMove() { hiddenUntilMove = true; }

    boolean showsNow() {
        if (wanted == null) {
            shown = null;
            return false;
        }
        if (!wanted.equals(shown)) {
            shown = wanted;
            restingSince = Ui.now();
        }
        return !hiddenUntilMove && Ui.now() - restingSince >= delayMs;
    }

    void draw(Ui ui, int px, int py, List<Rect> drawn) {
        Box box = place(ui, new Rect(px, py, POINTER_W, POINTER_H), drawn);
        ui.panel(box.area, Ui.BORDER, Ui.TOOLTIP);
        for (int i = 0; i < box.lines.size(); i++) {
            ui.text(box.lines.get(i), box.area.x + Ui.INSET, box.area.y + 3 + i * Ui.LINE_PITCH, Ui.TEXT);
        }
    }

    private static final class Box {
        final List<String> lines;
        final int w, h;
        final boolean cut;
        Rect area;

        Box(Box other) {
            lines = other.lines;
            w = other.w;
            h = other.h;
            cut = other.cut;
        }

        Box(Ui ui, String text, int room) {
            lines = ui.wrap(text, Math.min(MAX_TEXT_W, room - 2 * Ui.INSET));
            int widest = 0;
            boolean anyCut = false;
            for (String line : lines) {
                widest = Math.max(widest, ui.width(line));
                anyCut |= line.endsWith(Ui.ELLIPSIS);
            }
            cut = anyCut;
            w = widest + 2 * Ui.INSET;
            h = lines.size() * Ui.LINE_PITCH + 5;
        }

        Box at(int x, int y) {
            area = new Rect(x, y, w, h);
            return this;
        }
    }

    private Box place(Ui ui, Rect pointer, List<Rect> drawn) {
        Box wide = new Box(ui, wanted, bounds.w - 2 * EDGE);
        int alongX = clamp(pointer.x - Ui.INSET, bounds.x + EDGE, bounds.right() - EDGE - wide.w);
        boolean underPointer = alongX < pointer.right() && pointer.x < alongX + wide.w;
        List<Box> sides = new ArrayList<Box>();
        sides.add(wide.at(alongX, Math.max(widget.bottom(), underPointer ? pointer.bottom() : 0) + CLEARANCE));
        sides.add(new Box(ui, wanted, bounds.w - 2 * EDGE).at(alongX, widget.y - CLEARANCE - wide.h));
        Box column = new Box(ui, wanted, Math.max(widget.w, MIN_ROOM_BESIDE));
        for (int columnX : new int[]{widget.x, widget.right() - column.w}) {
            int inBounds = clamp(columnX, bounds.x + EDGE, bounds.right() - EDGE - column.w);
            sides.add(new Box(column).at(inBounds, Math.max(widget.bottom(), pointer.bottom()) + CLEARANCE));
            sides.add(new Box(column).at(inBounds, widget.y - CLEARANCE - column.h));
        }
        int roomLeft = widget.x - CLEARANCE - bounds.x - EDGE, roomRight = bounds.right() - EDGE - widget.right() - CLEARANCE;
        if (roomLeft >= MIN_ROOM_BESIDE) {
            Box left = new Box(ui, wanted, roomLeft);
            slidAlongside(sides, left, widget.x - CLEARANCE - left.w, Ui.LINE_PITCH);
        }
        if (roomRight >= MIN_ROOM_BESIDE) {
            Box right = new Box(ui, wanted, roomRight);
            slidAlongside(sides, right, widget.right() + CLEARANCE, Ui.LINE_PITCH);
        }
        if (!wide.cut) sides.removeIf(side -> side.cut);
        Box best = leastCovering(sides, pointer, drawn);
        if (best != null) return best;
        int below = pointer.bottom() + CLEARANCE, above = pointer.y - CLEARANCE - wide.h;
        return wide.at(alongX, below + wide.h <= bounds.bottom() - EDGE ? below : Math.max(bounds.y + EDGE, above));
    }

    private Box leastCovering(List<Box> sides, Rect pointer, List<Rect> drawn) {
        Box best = null;
        int leastCost = Integer.MAX_VALUE;
        for (Box side : sides) {
            if (!side.area.inside(bounds) || side.area.sharedArea(pointer) > 0) continue;
            int covered = 0;
            for (Rect other : drawn) if (other.sharedArea(widget) == 0) covered += other.sharedArea(side.area);
            int cost = covered + COST_PER_PIXEL_AWAY * (Math.abs(side.area.x + side.area.w / 2 - widget.x - widget.w / 2)
                + Math.abs(side.area.y + side.area.h / 2 - widget.y - widget.h / 2));
            if (cost < leastCost) {
                best = side;
                leastCost = cost;
            }
        }
        return best;
    }

    private void slidAlongside(List<Box> sides, Box box, int x, int step) {
        int top = bounds.y + EDGE, bottom = bounds.bottom() - EDGE - box.h;
        int centered = clamp(widget.y + (widget.h - box.h) / 2, top, bottom);
        sides.add(new Box(box).at(x, centered));
        for (int shift = step; shift <= MAX_SLIDE_STEPS * step; shift += step) {
            if (centered - shift >= top) sides.add(new Box(box).at(x, centered - shift));
            if (centered + shift <= bottom) sides.add(new Box(box).at(x, centered + shift));
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }
}
