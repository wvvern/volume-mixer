package dev.volumemixer.legacy.mixin;

import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.client.audio.SoundPoolEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Map;

@Mixin(SoundManager.class)
public interface SoundManagerAccessor {
    @Accessor("playingSounds")
    Map<String, ISound> volumemixer$playing();

    @Accessor("playingSoundPoolEntries")
    Map<ISound, SoundPoolEntry> volumemixer$poolEntries();

    @Invoker("getNormalizedVolume")
    float volumemixer$volume(ISound sound, SoundPoolEntry entry, SoundCategory category);
}
