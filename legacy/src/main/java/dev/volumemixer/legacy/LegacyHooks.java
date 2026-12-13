package dev.volumemixer.legacy;

import dev.volumemixer.core.DevMode;
import dev.volumemixer.core.VolumeMixer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;

public final class LegacyHooks {
    private LegacyHooks() {}

    public static void bootstrap() {
        VolumeMixer.init(new LegacyPlatform());
    }

    public static void clientTick() {
        VolumeMixer mod = VolumeMixer.get();
        if (mod != null) mod.clientTick(Minecraft.getMinecraft().currentScreen != null);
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
