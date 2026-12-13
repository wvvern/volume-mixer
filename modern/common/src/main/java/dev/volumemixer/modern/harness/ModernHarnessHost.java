package dev.volumemixer.modern.harness;

import dev.volumemixer.core.Keys;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.dev.Harness;
import dev.volumemixer.core.dev.HarnessHost;
import dev.volumemixer.core.dev.HarnessLog;
import dev.volumemixer.modern.ModernScreens;
import dev.volumemixer.settingsui.game.MenuScreen;
import dev.volumemixer.settingsui.game.SettingsMenu;
import dev.volumemixer.settingsui.harness.MenuGame;
import dev.volumemixer.settingsui.harness.ModernMenuGame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;

import java.util.function.Consumer;

public final class ModernHarnessHost implements HarnessHost {
    @Override
    public boolean inWorld() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null;
    }

    @Override
    public boolean loading() {
        //? if >=26.2 {
        return Minecraft.getInstance().gui.overlay() != null;
        //?} else {
        /*return Minecraft.getInstance().getOverlay() != null;
        *///?}
    }

    @Override
    public void openWorld(String name) {
        HarnessWorlds.open(name);
    }

    @Override
    public void runCommand(String command) {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            HarnessLog.fail("no singleplayer server");
            return;
        }
        //? if >=1.19 {
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
        //?} else {
        /*server.execute(() -> server.getCommands().performCommand(server.createCommandSourceStack(), command));
        *///?}
    }

    @Override
    public void framePixels(Harness.FramePixels done) {
        HarnessShots.read(done);
    }

    @Override
    public void openSettings() {
        SettingsMenu.host().open(null);
    }

    @Override
    public void closeScreen() {
        ModernScreens.setScreen(null);
    }

    @Override
    public void mouseButton(int guiX, int guiY, boolean down) {
        HarnessMouse.leftButton(guiX, guiY, down);
    }

    @Override
    public void key(Keys.Key key, boolean down) {
        HarnessKeyboard.key(key, down);
    }

    @Override
    public boolean character(char c) {
        return HarnessKeyboard.character(c);
    }

    @Override
    public boolean settingsOpen() {
        return SettingsMenu.current() instanceof MenuScreen;
    }

    @Override
    public MenuGame menu() {
        return new ModernMenuGame(VolumeMixer.get().platform()::warn);
    }

    @Override
    public void quit() {
        exitWhenThisThreadEnds();
        Minecraft.getInstance().stop();
    }

    @Override
    public void channelGain(String shortId, Consumer<Float> done) {
        HarnessSounds.channelGain(shortId, done);
    }

    // The dev run of Architectury keeps two thread pools that are not daemons, so the JVM does not stop with the game thread.
    private static void exitWhenThisThreadEnds() {
        Thread game = Thread.currentThread();
        Thread exit = new Thread(() -> {
            try {
                game.join();
            } catch (InterruptedException e) {
                return;
            }
            System.exit(0);
        }, "harness-exit");
        exit.setDaemon(true);
        exit.start();
    }

    @Override
    public void quiet() {
        HarnessOptions.quiet();
    }
}
