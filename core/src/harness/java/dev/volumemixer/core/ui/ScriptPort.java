package dev.volumemixer.core.ui;

public interface ScriptPort {
    boolean waiting();

    UiCommand poll();

    void fail(String reason);

    void realClick(int[] guiPosition);
}
