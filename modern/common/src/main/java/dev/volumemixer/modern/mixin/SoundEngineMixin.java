package dev.volumemixer.modern.mixin;

import dev.volumemixer.modern.ModernHooks;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

// priority = 1 yields to other mods redirecting SoundEngine so optional hooks never crash on conflict.
@Mixin(value = SoundEngine.class, priority = 1)
public abstract class SoundEngineMixin {
    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Shadow
    private float calculateVolume(SoundInstance sound) {
        throw new AssertionError();
    }

    //? if >=1.19 {
    @Shadow
    private float calculateVolume(float volume, net.minecraft.sounds.SoundSource source) {
        throw new AssertionError();
    }

    // Mixin 0.8.5 crashes if another mod uses a required indexed @ModifyArg on this call.
    @Redirect(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
    private float volumemixer$gain(SoundEngine engine, float volume, net.minecraft.sounds.SoundSource source, SoundInstance sound) {
        return calculateVolume(volume, source) * ModernHooks.gain(sound);
    }

    // Local slot 8 in play() (or playWithoutEvent() on NeoForge 26.3.0.119+) holds the initial volume; 0 skips sound playback.
    //? if >=26.3 {
    @ModifyVariable(method = {"play", "playWithoutEvent"}, index = 8, require = 0, at = @At(value = "INVOKE_ASSIGN",
            target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
    //?} else {
    /*@ModifyVariable(method = "play", index = 8, require = 0, at = @At(value = "INVOKE_ASSIGN",
            target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
    *///?}
    private float volumemixer$start(float volume, SoundInstance sound) {
        return volume * ModernHooks.start(sound);
    }
    //?} else {
    /*@Redirect(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/Mth;clamp(FFF)F"))
    private float volumemixer$gain(float volume, float min, float max, SoundInstance sound) {
        return net.minecraft.util.Mth.clamp(volume, min, max) * ModernHooks.gain(sound);
    }

    @ModifyVariable(method = "play", index = 8, require = 0, at = @At(value = "INVOKE_ASSIGN",
            target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F"))
    private float volumemixer$start(float volume, SoundInstance sound) {
        ModernHooks.start(sound);
        return volume; // volumemixer$gain is already in it.
    }
    *///?}

    @Inject(method = "tick", require = 0, at = @At("HEAD"))
    private void volumemixer$refresh(boolean paused, CallbackInfo ci) {
        if (!ModernHooks.takeVolumesStale()) return;
        instanceToChannel.forEach((sound, handle) -> {
            float volume = calculateVolume(sound);
            handle.execute(channel -> channel.setVolume(volume));
        });
    }
}
