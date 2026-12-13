package dev.volumemixer.core.ui;

public interface ScreenInput {
    ScreenInput NONE = new ScreenInput() {
        @Override public boolean active() { return false; }

        @Override public Canvas beginFrame(Canvas canvas, Ui ui) { return canvas; }

        @Override public int x(int mouseX) { return mouseX; }

        @Override public int y(int mouseY) { return mouseY; }

        @Override public void endFrame(Ui ui) {}
    };

    boolean active();

    Canvas beginFrame(Canvas canvas, Ui ui);

    int x(int mouseX);

    int y(int mouseY);

    void endFrame(Ui ui);
}
