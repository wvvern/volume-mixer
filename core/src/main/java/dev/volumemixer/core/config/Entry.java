package dev.volumemixer.core.config;

import java.util.Collection;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

// What the player set for one key: a volume, a mute, and the wider mutes that do not count for it.
public final class Entry {
    public static final Entry NOTHING = new Entry(null, false, Collections.<String>emptySet());

    // Null when the key has no own volume.
    public final Integer volume;
    public final boolean muted;
    // The keys whose mute does not silence the sounds of this key. Any other mute still does.
    public final Set<String> exceptionTo;

    private Entry(Integer volume, boolean muted, Set<String> exceptionTo) {
        this.volume = volume;
        this.muted = muted;
        this.exceptionTo = exceptionTo;
    }

    public Entry withVolume(Integer value) { return new Entry(value, muted, exceptionTo); }

    public Entry withMuted(boolean value) { return new Entry(volume, value, exceptionTo); }

    public Entry withExceptionTo(Collection<String> keys) {
        return new Entry(volume, muted, Collections.unmodifiableSet(new TreeSet<String>(keys)));
    }

    public boolean isNothing() { return equals(NOTHING); }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Entry)) return false;
        Entry other = (Entry) o;
        return Objects.equals(other.volume, volume) && other.muted == muted && other.exceptionTo.equals(exceptionTo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(volume, muted, exceptionTo);
    }
}
