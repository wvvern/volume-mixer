package dev.volumemixer.core.ui;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ScriptedInput implements ScreenInput {
    private static final int HALF_TEXT_HEIGHT = 4;

    private static final class Recorder implements Canvas {
        private final Canvas canvas;
        private final Map<String, int[]> labelCenters = new LinkedHashMap<>();

        Recorder(Canvas canvas) {
            this.canvas = canvas;
        }

        @Override public int width() { return canvas.width(); }

        @Override public int height() { return canvas.height(); }

        @Override public void fill(int x0, int y0, int x1, int y1, int argb) { canvas.fill(x0, y0, x1, y1, argb); }

        @Override public int textWidth(String text) { return canvas.textWidth(text); }

        @Override
        public void text(String text, int x, int y, int argb) {
            canvas.text(text, x, y, argb);
            labelCenters.putIfAbsent(text, new int[]{x + canvas.textWidth(text) / 2, y + HALF_TEXT_HEIGHT});
        }

        int[] centerOf(String label) {
            int[] exact = labelCenters.get(label);
            if (exact != null) return exact;
            for (Map.Entry<String, int[]> drawn : labelCenters.entrySet()) {
                if (drawn.getKey().contains(label)) return drawn.getValue();
            }
            return null;
        }
    }

    private final ScriptPort port;
    private Recorder recorder;
    private Recorder previousFrame;
    private int[] scriptedPointer;
    private boolean releaseAfterFrame;

    public ScriptedInput(ScriptPort port) {
        this.port = port;
    }

    @Override
    public boolean active() {
        return port.waiting() || scriptedPointer != null;
    }

    @Override
    public Canvas beginFrame(Canvas canvas, Ui ui) {
        releaseAfterFrame = false;
        UiCommand command = previousFrame == null ? null : port.poll();
        if (command != null) run(command, ui);
        recorder = new Recorder(canvas);
        return recorder;
    }

    @Override public int x(int mouseX) { return scriptedPointer == null ? mouseX : scriptedPointer[0]; }

    @Override public int y(int mouseY) { return scriptedPointer == null ? mouseY : scriptedPointer[1]; }

    @Override
    public void endFrame(Ui ui) {
        if (releaseAfterFrame) ui.mouseReleased();
        // The editor skips this input while it is not active, so a frame kept past that could be stale for the next command.
        previousFrame = active() ? recorder : null;
    }

    private void run(UiCommand command, Ui ui) {
        switch (command.kind) {
            case CLICK:
                click(command.target, ui);
                break;
            case REAL_CLICK:
                realClick(command.target);
                break;
            case SCROLL:
            default:
                scroll(command.target, command.wheelSteps, ui);
                break;
        }
    }

    private int[] centerOf(String label) {
        int[] center = previousFrame.centerOf(label);
        if (center == null) port.fail("no such control: " + label);
        return center;
    }

    private void click(String label, Ui ui) {
        int[] center = centerOf(label);
        if (center == null) return;
        scriptedPointer = center;
        ui.mousePressed();
        releaseAfterFrame = true;
    }

    private void realClick(String label) {
        int[] center = centerOf(label);
        if (center == null) return;
        scriptedPointer = null;
        port.realClick(center);
    }

    private void scroll(String label, int steps, Ui ui) {
        int[] center = centerOf(label);
        if (center == null) return;
        scriptedPointer = center;
        for (int step = 0; step < Math.abs(steps); step++) ui.scrolled(Integer.signum(steps));
    }
}
