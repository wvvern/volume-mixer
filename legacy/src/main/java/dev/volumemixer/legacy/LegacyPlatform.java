package dev.volumemixer.legacy;

import dev.volumemixer.core.Platform;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.settingsui.game.SettingsMenu;
import net.minecraftforge.common.ForgeVersion;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.util.Collection;

final class LegacyPlatform implements Platform {
    private static final Logger LOG = LogManager.getLogger(VolumeMixer.MOD_ID);

    @Override
    public String describe() {
        return "Forge " + ForgeVersion.mcVersion;
    }

    @Override
    public File configDir() {
        return new File(Game.gameDir(), "config");
    }

    @Override public void info(String message) { LOG.info(message); }

    @Override public void warn(String message, Throwable error) { LOG.warn(message, error); }

    @Override
    public void showMessage(String message) {
        Game.showMessage(message);
    }

    @Override public boolean isKeyDown(String id) { return SettingsMenu.isDown(id); }

    @Override
    public boolean isMouseButtonDown(int button) {
        return org.lwjgl.input.Mouse.isCreated() && button < org.lwjgl.input.Mouse.getButtonCount() && org.lwjgl.input.Mouse.isButtonDown(button);
    }

    @Override public void takeMenuKey(String id) { SettingsMenu.takeKey(id); }

    @Override
    public Collection<String> soundIds() {
        return Game.soundIds();
    }

    @Override
    public String subtitle(String id) {
        return Game.subtitle(id);
    }

    @Override
    public void refreshVolumes() {
        Game.refreshVolumes();
    }

    @Override
    public void preview(String id) {
        Game.preview(id);
    }

    @Override
    public boolean previewing() {
        return Game.previewing();
    }
}
