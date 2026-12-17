package dev.volumemixer.core.config;

public final class Level {
    public static final int MAX = 100;
    public static final Level FULL = new Level(MAX, false);

    public final int volume;
    public final boolean muted;

    Level(int volume, boolean muted) {
        this.volume = volume;
        this.muted = muted;
    }

    public Level withVolume(int value) { return new Level(value, muted); }

    public Level withMuted(boolean value) { return new Level(volume, value); }

    public float gain() { return muted ? 0f : volume / (float) MAX; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Level && ((Level) o).volume == volume && ((Level) o).muted == muted;
    }

    @Override
    public int hashCode() {
        return muted ? ~volume : volume;
    }
}
