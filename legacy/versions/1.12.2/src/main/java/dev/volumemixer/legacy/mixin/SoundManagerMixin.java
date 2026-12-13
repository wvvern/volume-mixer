package dev.volumemixer.legacy.mixin;

import dev.volumemixer.legacy.LegacyHooks;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A hook that another mod takes away leaves the volume of the game, so none of them is required.
// Of two mods that redirect one call only the higher priority gets it, and the game stops when the other one needs it. So this one gives way.
@Mixin(value = SoundManager.class, priority = 1)
public abstract class SoundManagerMixin {
    // A callback at the return would end the method for the callbacks of other mods, and theirs for this one.
    @Redirect(method = "getClampedVolume", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;clamp(FFF)F"))
    private float volumemixer$gain(float volume, float min, float max, ISound sound) {
        return MathHelper.clamp(volume, min, max) * LegacyHooks.gain(sound);
    }

    @Inject(method = "playSound", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/audio/SoundManager;getClampedVolume(Lnet/minecraft/client/audio/ISound;)F"))
    private void volumemixer$start(ISound sound, CallbackInfo ci) {
        LegacyHooks.start(sound);
    }
}
