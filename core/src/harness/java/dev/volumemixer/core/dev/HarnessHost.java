package dev.volumemixer.core.dev;

import dev.volumemixer.settingsui.harness.MenuGame;

import java.util.function.Consumer;

public interface HarnessHost {
    boolean inWorld();

    default boolean loading() { return false; }

    void openWorld(String name);

    void runCommand(String command);

    void openSettings();

    void closeScreen();

    void mouseButton(int guiX, int guiY, boolean down);

    void key(String id, boolean down);

    boolean character(char c);

    boolean settingsOpen();

    MenuGame menu();

    void quit();

    void channelGain(String shortId, Consumer<Float> done);

    void quiet();

    void framePixels(Harness.FramePixels done);
}
