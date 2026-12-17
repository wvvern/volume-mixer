package dev.volumemixer.legacy.mixin;

import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Map;

@Mixin(SoundManager.class)
public interface SoundManagerAccessor {
    @Accessor("playingSounds")
    Map<String, ISound> volumemixer$playing();

    @Invoker("getClampedVolume")
    float volumemixer$volume(ISound sound);
}
