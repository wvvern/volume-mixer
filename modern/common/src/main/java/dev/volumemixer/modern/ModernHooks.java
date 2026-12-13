package dev.volumemixer.modern;

import dev.volumemixer.core.DevMode;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.menu.SoundMenu;
import dev.volumemixer.settingsui.game.SettingsMenu;
import net.minecraft.client.resources.sounds.SoundInstance;

import java.io.File;

public final class ModernHooks {
    private ModernHooks() {}

    public static void bootstrap(String loader, File configDir) {
        VolumeMixer mod = VolumeMixer.init(new ModernPlatform(loader, configDir));
        SettingsMenu.join(new SoundMenu(mod), mod.platform()::warn);
    }

    public static void clientTick() {
        VolumeMixer mod = VolumeMixer.get();
        if (mod != null) mod.clientTick(SettingsMenu.current() != null);
        SettingsMenu.tick();
    }

    // Also on the sound thread from 1.21.4 to 1.21.10, where a fade of the music asks for the volume.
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
