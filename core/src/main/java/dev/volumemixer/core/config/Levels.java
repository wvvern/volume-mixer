package dev.volumemixer.core.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

// What the player set for sounds, groups and sets. The volume is that of the entry nearest to a sound alone: levels are not multiplied.
public final class Levels {
    public static final Levels NONE = new Levels(Collections.<String, Entry>emptyMap(), Collections.<String, Object>emptyMap());

    private final TreeMap<String, Entry> own;
    // What this version does not understand: an object with the other settings of an entry, or a whole entry.
    final Map<String, Object> kept;

    Levels(Map<String, Entry> own, Map<String, Object> kept) {
        this.own = withoutOldExceptions(own);
        this.kept = new LinkedHashMap<String, Object>(kept);
    }

    // An exception ends with its mute. Otherwise it would count again for the next mute of the same key.
    private static TreeMap<String, Entry> withoutOldExceptions(Map<String, Entry> entries) {
        TreeMap<String, Entry> now = new TreeMap<String, Entry>();
        for (Map.Entry<String, Entry> own : entries.entrySet()) {
            Set<String> mutes = new HashSet<String>(own.getValue().exceptionTo);
            mutes.removeIf(key -> !isMuted(key, entries));
            Entry entry = own.getValue().withExceptionTo(mutes);
            if (!entry.isNothing()) now.put(own.getKey(), entry);
        }
        return now;
    }

    private static boolean isMuted(String key, Map<String, Entry> entries) {
        Entry entry = entries.get(key);
        return entry != null && entry.muted;
    }

    public Level of(String key) {
        return level(around(key), own);
    }

    private static List<String> around(String key) {
        if (!SoundId.isGroup(key) && !SoundSets.isSet(key)) return SoundSets.around(key);
        List<String> keys = new ArrayList<String>();
        for (String at = key; at != null; at = SoundId.wider(at)) keys.add(at);
        return keys;
    }

    // The keys go from the nearest to the widest. The nearest volume counts, and each mute that the sound is no exception to.
    public static Level level(List<String> keys, Map<String, Entry> entries) {
        Integer volume = null;
        boolean muted = false;
        for (String key : keys) {
            Entry entry = entries.get(key);
            if (entry == null) continue;
            if (volume == null) volume = entry.volume;
            muted |= entry.muted && silences(key, keys, entries);
        }
        return new Level(volume == null ? Level.MAX : volume, muted);
    }

    // around: the keys of a sound.
    public static boolean silences(String mute, List<String> around, Map<String, Entry> entries) {
        if (!isMuted(mute, entries)) return false;
        for (String key : around) if (entries.containsKey(key) && entries.get(key).exceptionTo.contains(mute)) return false;
        return true;
    }

    // The muted keys around this one.
    static Set<String> mutesAround(String key, Map<String, Entry> entries) {
        Set<String> mutes = new HashSet<String>();
        for (String at : around(key)) if (!at.equals(key) && isMuted(at, entries)) mutes.add(at);
        return mutes;
    }

    public boolean has(String key) { return own.containsKey(key); }

    public Set<String> keys() { return Collections.unmodifiableSet(own.keySet()); }

    public Map<String, Entry> entries() { return new TreeMap<String, Entry>(own); }

    // Null without one.
    public Entry entry(String key) { return own.get(key); }

    // The file has more for this key than this version understands.
    public boolean hasOtherSettings(String key) { return kept.containsKey(key); }

    public Levels withEntries(Map<String, Entry> entries) {
        Levels next = new Levels(entries, kept);
        for (String key : own.keySet()) if (!next.has(key)) next.kept.remove(key);
        for (String key : next.own.keySet()) {
            if (next.own.get(key).equals(own.get(key))) continue;
            Object others = next.kept.remove(key);
            if (others instanceof Map) next.keepUnchanged(key, (Map<?, ?>) others, own.getOrDefault(key, Entry.NOTHING));
        }
        return next;
    }

    private void keepUnchanged(String key, Map<?, ?> others, Entry before) {
        Entry now = own.get(key);
        Map<Object, Object> unchanged = new LinkedHashMap<Object, Object>(others);
        if (!Objects.equals(now.volume, before.volume)) unchanged.remove("volume");
        if (now.muted != before.muted) unchanged.remove("muted");
        if (!now.exceptionTo.equals(before.exceptionTo)) unchanged.remove("exceptionTo");
        if (!unchanged.isEmpty()) kept.put(key, unchanged);
    }

    public Levels without(Collection<String> keys) {
        Map<String, Entry> entries = entries();
        entries.keySet().removeAll(keys);
        Levels next = withEntries(entries);
        next.kept.keySet().removeAll(keys);
        return next;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Levels && ((Levels) o).own.equals(own) && ((Levels) o).kept.equals(kept);
    }

    @Override
    public int hashCode() {
        return Objects.hash(own, kept);
    }
}
