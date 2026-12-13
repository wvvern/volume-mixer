package dev.volumemixer.core.dev;

import dev.volumemixer.core.Keys;
import dev.volumemixer.settingsui.harness.MenuGame;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

final class FakeHost implements HarnessHost {
    boolean inWorld;
    boolean loading;
    boolean settingsOpen;
    boolean holdsFrames;
    boolean dropsCharacters;
    boolean throwsForFrames;
    boolean quit;
    boolean holdsGains;
    Float gain;
    final List<String> calls = new ArrayList<>();
    private final Deque<Harness.FramePixels> heldFrames = new ArrayDeque<>();

    void giveHeldFrame() {
        give(heldFrames.remove());
    }

    private void give(Harness.FramePixels done) {
        done.accept(2, 2, new int[4]);
    }

    @Override public boolean inWorld() { return inWorld; }

    @Override public boolean loading() { return loading; }

    @Override public void openWorld(String name) { calls.add("world " + name); }

    @Override public void runCommand(String command) { calls.add("run " + command); }

    @Override public void openSettings() { calls.add("open settings"); }

    @Override public void closeScreen() { calls.add("close screen"); }

    @Override
    public void mouseButton(int guiX, int guiY, boolean down) {
        calls.add("mouse " + guiX + "," + guiY + (down ? " down" : " up"));
    }

    @Override
    public void key(Keys.Key key, boolean down) {
        calls.add(key.minecraftName + (down ? " down" : " up"));
    }

    @Override
    public boolean character(char c) {
        calls.add("character " + c);
        return !dropsCharacters;
    }

    @Override public boolean settingsOpen() { return settingsOpen; }

    @Override public MenuGame menu() { return null; }

    @Override public void quit() { quit = true; }

    @Override public void quiet() {}

    @Override
    public void framePixels(Harness.FramePixels done) {
        if (throwsForFrames) throw new IllegalStateException("no frame");
        if (holdsFrames) heldFrames.add(done);
        else give(done);
    }

    @Override
    public void channelGain(String shortId, Consumer<Float> done) {
        calls.add("gain of " + shortId);
        if (!holdsGains) done.accept(gain);
    }
}
