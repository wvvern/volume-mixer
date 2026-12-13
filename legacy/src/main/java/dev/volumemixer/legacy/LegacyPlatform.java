package dev.volumemixer.legacy;

import dev.volumemixer.core.Keys;
import dev.volumemixer.core.Platform;
import dev.volumemixer.core.VolumeMixer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.ForgeVersion;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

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

    @Override
    public boolean isKeyDown(Keys.Key key) {
        return Keyboard.isCreated() && Keyboard.isKeyDown(key.lwjgl2);
    }

    @Override
    public void openSettings() {
        Minecraft mc = Minecraft.getMinecraft();
        mc.displayGuiScreen(new GuiSettings(mc.currentScreen));
    }

    @Override
    public String clipboard() {
        return GuiScreen.getClipboardString();
    }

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
