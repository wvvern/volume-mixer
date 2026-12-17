package dev.volumemixer.legacy.mixin;

import dev.volumemixer.legacy.Game;
import dev.volumemixer.legacy.LegacyHooks;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.client.audio.SoundPoolEntry;
import net.minecraft.util.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// priority = 1 yields to other mods redirecting SoundManager.
@Mixin(value = SoundManager.class, priority = 1)
public abstract class SoundManagerMixin {
    @Shadow private float getSoundCategoryVolume(SoundCategory category) { return 0f; }

    @Redirect(method = "getNormalizedVolume", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/MathHelper;clamp_double(DDD)D"))
    private double volumemixer$gain(double volume, double min, double max, ISound sound, SoundPoolEntry entry, SoundCategory category) {
        return MathHelper.clamp_double(volume, min, max) * LegacyHooks.gain(sound);
    }

    @Redirect(method = "getNormalizedVolume", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/audio/SoundManager;getSoundCategoryVolume(Lnet/minecraft/client/audio/SoundCategory;)F"))
    private float volumemixer$category(SoundManager manager, SoundCategory category, ISound sound, SoundPoolEntry entry, SoundCategory same) {
        return Game.isPreview(sound) ? 1f : getSoundCategoryVolume(category);
    }

    @Inject(method = "playSound", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/audio/SoundManager;getNormalizedVolume("
            + "Lnet/minecraft/client/audio/ISound;Lnet/minecraft/client/audio/SoundPoolEntry;Lnet/minecraft/client/audio/SoundCategory;)F"))
    private void volumemixer$start(ISound sound, CallbackInfo ci) {
        LegacyHooks.start(sound);
    }
}
