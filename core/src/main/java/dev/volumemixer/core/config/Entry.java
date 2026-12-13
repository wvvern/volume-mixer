package dev.volumemixer.core.config;

import java.util.Objects;

// What the player set for one key: a volume, a mute, or both.
public final class Entry {
    // Null when the key has only a mute, or only an exception from one. Its sounds then keep the volume that they have without it.
    public final Integer volume;
    public final boolean muted;
    // The mute counts also for sounds in the key with an own entry. With muted = false: the key plays although a wider key is muted.
    public final boolean forced;

    private Entry(Integer volume, boolean muted, boolean forced) {
        this.volume = volume;
        this.muted = muted;
        this.forced = forced;
    }

    // Null when nothing is set. Without a volume only a forced state says something.
    public static Entry of(Integer volume, boolean muted, boolean forced) {
        return volume == null && !forced ? null : new Entry(volume, muted, forced);
    }

    static Entry of(Level level) {
        return new Entry(level.volume, level.muted, false);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Entry && Objects.equals(((Entry) o).volume, volume) && ((Entry) o).muted == muted && ((Entry) o).forced == forced;
    }

    @Override
    public int hashCode() {
        return Objects.hash(volume, muted, forced);
    }
}
