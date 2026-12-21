package dev.volumemixer.modern;

import dev.volumemixer.core.DevMode;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.menu.SoundMenu;
//? if >=1.21.6 {
import dev.volumemixer.modern.mixin.GuiGraphicsAccessor;
import dev.volumemixer.settingsui.game.GameSurface;
//?}
import dev.volumemixer.settingsui.game.SettingsMenu;
import net.minecraft.client.resources.sounds.SoundInstance;

import java.io.File;

public final class ModernHooks {
    private ModernHooks() {}

    public static void bootstrap(String loader, File configDir) {
        //? if >=1.21.6
        GameSurface.renderState(graphics -> ((GuiGraphicsAccessor) graphics).volumemixer$guiRenderState());
        VolumeMixer mod = VolumeMixer.init(new ModernPlatform(loader, configDir));
        SettingsMenu.join(new SoundMenu(mod), mod.platform()::warn);
    }

    public static void clientTick() {
        VolumeMixer mod = VolumeMixer.get();
        if (mod != null) mod.clientTick(SettingsMenu.current() != null);
        SettingsMenu.tick();
    }

    // Also called on the sound thread in 1.21.4-1.21.10 during music fades.
    public static float gain(SoundInstance sound) {
        DevMode.hookRan("gain");
        return VolumeMixer.gain(id(sound));
    }

    public static float start(SoundInstance sound) {
        DevMode.hookRan("start");
        if (!ModernPlatform.isPreview(sound)) VolumeMixer.heard(id(sound));
        return VolumeMixer.gain(id(sound));
    }

    public static boolean takeVolumesStale() {
        DevMode.hookRan("refresh");
        return ModernPlatform.takeVolumesStale();
    }

    public static String id(SoundInstance sound) {
        //? if >=1.21.11 {
        return sound.getIdentifier().toString();
        //?} else {
        /*return sound.getLocation().toString();
        *///?}
    }
}
