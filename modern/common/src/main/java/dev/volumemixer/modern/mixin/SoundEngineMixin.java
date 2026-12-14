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

// A hook that another mod takes away leaves the volume of the game, so none of them is required.
// Of two mods that redirect one call only the higher priority gets it, and the game stops when the other one needs it. So this one gives way.
@Mixin(value = SoundEngine.class, priority = 1)
public abstract class SoundEngineMixin {
    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

    @Shadow
    private float calculateVolume(SoundInstance sound) {
        throw new AssertionError();
    }

    // The volume of a sound that plays: ticking sounds, the sliders of the game, the fades of the music and volumemixer$refresh.
    // A callback at the return would end the method for the callbacks of other mods, and theirs for this one.
    // Local 8 of play is the volume of a new sound, and the game skips a sound at 0. Forge may have replaced the argument of play before this.
    //? if >=1.19 {
    @Shadow
    private float calculateVolume(float volume, net.minecraft.sounds.SoundSource source) {
        throw new AssertionError();
    }

    // With Mixin 0.8.5 (Forge up to 1.20.4, old Fabric Loaders) the game stops when another mod has a required @ModifyArg with an index on this call.
    @Redirect(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
    private float volumemixer$gain(SoundEngine engine, float volume, net.minecraft.sounds.SoundSource source, SoundInstance sound) {
        return calculateVolume(volume, source) * ModernHooks.gain(sound);
    }

    @ModifyVariable(method = "play", index = 8, require = 0, at = @At(value = "INVOKE_ASSIGN",
            target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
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
