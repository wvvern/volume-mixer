package dev.volumemixer.legacy.harness;

import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.legacy.Game;
import net.minecraft.client.audio.ISound;

import java.util.Map;

final class HarnessSounds {
    private HarnessSounds() {}

    static Float channelGain(String shortId) {
        for (Map.Entry<String, ISound> playing : Game.playing().volumemixer$playing().entrySet()) {
            if (SoundId.shorten(playing.getValue().getSoundLocation().toString()).equals(shortId)) {
                return Game.soundSystem().getVolume(playing.getKey());
            }
        }
        return null;
    }
}
