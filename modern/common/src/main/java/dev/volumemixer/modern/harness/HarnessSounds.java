package dev.volumemixer.modern.harness;

import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.modern.ModernHooks;
import dev.volumemixer.modern.mixin.ChannelAccessor;
import dev.volumemixer.modern.mixin.SoundEngineAccessor;
import dev.volumemixer.modern.mixin.SoundManagerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.lwjgl.openal.AL10;

import java.util.Map;
import java.util.function.Consumer;

final class HarnessSounds {
    private HarnessSounds() {}

    static void channelGain(String shortId, Consumer<Float> done) {
        SoundEngine engine = ((SoundManagerAccessor) Minecraft.getInstance().getSoundManager()).volumemixer$engine();
        for (Map.Entry<SoundInstance, ChannelAccess.ChannelHandle> playing : ((SoundEngineAccessor) engine).volumemixer$channels().entrySet()) {
            if (!SoundId.shorten(ModernHooks.id(playing.getKey())).equals(shortId)) continue;
            playing.getValue().execute(channel -> done.accept(AL10.alGetSourcef(((ChannelAccessor) channel).volumemixer$source(), AL10.AL_GAIN)));
            return;
        }
        done.accept(null);
    }
}
