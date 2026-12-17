package dev.volumemixer.legacy;

import dev.volumemixer.core.DevMode;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.menu.SoundMenu;
import dev.volumemixer.settingsui.game.SettingsMenu;
import net.minecraft.client.audio.ISound;

public final class LegacyHooks {
    private LegacyHooks() {}

    public static void bootstrap() {
        VolumeMixer mod = VolumeMixer.init(new LegacyPlatform());
        SettingsMenu.join(new SoundMenu(mod), mod.platform()::warn);
    }

    public static void clientTick() {
        VolumeMixer mod = VolumeMixer.get();
        if (mod != null) mod.clientTick(SettingsMenu.current() != null);
        SettingsMenu.tick();
    }

    public static float gain(ISound sound) {
        DevMode.hookRan("gain");
        return VolumeMixer.gain(sound.getSoundLocation().toString());
    }

    public static void start(ISound sound) {
        DevMode.hookRan("start");
        if (!Game.isPreview(sound)) VolumeMixer.heard(sound.getSoundLocation().toString());
    }
}
