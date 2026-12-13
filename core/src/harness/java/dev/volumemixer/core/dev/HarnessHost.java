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

    // id: such as "key.keyboard.f6".
    void key(String id, boolean down);

    // False when the window takes no text now.
    boolean character(char c);

    boolean settingsOpen();

    MenuGame menu();

    void quit();

    // Calls done with the gain of the channel that plays the sound, or with null when none does, on any thread, now or some ticks later.
    void channelGain(String shortId, Consumer<Float> done);

    // Runs in every tick, so it sets only what differs; it also stops the pause without focus, which would halt the queue in a hidden window.
    void quiet();

    // Calls done with the last frame that the game drew, on any thread, now or some frames later.
    void framePixels(Harness.FramePixels done);
}
