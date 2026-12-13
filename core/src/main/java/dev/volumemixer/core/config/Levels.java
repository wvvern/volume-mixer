package dev.volumemixer.core.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

// What the player set for sounds, groups and sets. The volume is that of the entry nearest to a sound alone: levels are not multiplied.
public final class Levels {
    public static final Levels NONE = new Levels(Collections.<String, Entry>emptyMap(), Collections.<String, Object>emptyMap());

    private final TreeMap<String, Entry> own;
    // What this version does not understand: an object with the other settings of an entry, or a whole entry.
    final Map<String, Object> kept;

    Levels(Map<String, Level> own) {
        this(entriesOf(own), Collections.<String, Object>emptyMap());
    }

    Levels(Map<String, Entry> own, Map<String, Object> kept) {
        this.own = new TreeMap<String, Entry>(own);
        this.kept = new LinkedHashMap<String, Object>(kept);
    }

    private static Map<String, Entry> entriesOf(Map<String, Level> levels) {
        Map<String, Entry> entries = new TreeMap<String, Entry>();
        for (Map.Entry<String, Level> level : levels.entrySet()) entries.put(level.getKey(), Entry.of(level.getValue()));
        return entries;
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

    // The keys go from the nearest to the widest. The nearest entry decides, but a forced mute further out silences an entry
    // that is not forced itself.
    public static Level level(List<String> keys, Map<String, Entry> entries) {
        Integer volume = null;
        Boolean muted = null;
        boolean decided = false;
        for (String key : keys) {
            Entry entry = entries.get(key);
            if (entry == null) continue;
            if (volume == null) volume = entry.volume;
            if (!decided && (muted == null || entry.forced)) muted = entry.muted;
            decided |= entry.forced || muted;
            if (decided && volume != null) break;
        }
        return new Level(volume == null ? Level.MAX : volume, muted != null && muted);
    }

    // The key whose entry gives the volume, or null when no entry does.
    public String source(String key) {
        for (String at : around(key)) if (own.containsKey(at) && own.get(at).volume != null) return at;
        return null;
    }

    public boolean has(String key) { return own.containsKey(key); }

    public Set<String> keys() { return Collections.unmodifiableSet(own.keySet()); }

    public int countInside(String group) {
        String start = group.substring(0, group.length() - SoundId.ALL.length());
        int inside = own.subMap(start, start + Character.MAX_VALUE).size();
        if (has(group)) inside--;
        // The sound "a.b" is in the group "a.b.*".
        return group.endsWith(".*") && has(SoundId.name(group)) ? inside + 1 : inside;
    }

    // An entry that gives a key the level that the key has without it is dropped, unless the file has more settings for it.
    public Levels with(Collection<String> keys, UnaryOperator<Level> change) {
        Levels next = new Levels(own, kept);
        for (String key : keys) {
            Level before = of(key), level = change.apply(before);
            next.own.remove(key);
            Object others = next.kept.remove(key);
            if (others instanceof Map) next.keepUnchanged(key, (Map<?, ?>) others, before, level);
            if (next.kept.containsKey(key) || !next.of(key).equals(level)) next.own.put(key, Entry.of(level));
        }
        return next;
    }

    public Map<String, Entry> entries() { return new TreeMap<String, Entry>(own); }

    // Null without one.
    public Entry entry(String key) { return own.get(key); }

    // The file has more for this key than this version understands.
    public boolean hasOtherSettings(String key) { return kept.containsKey(key); }

    public Levels withEntries(Map<String, Entry> entries) {
        Levels next = new Levels(entries, kept);
        for (String key : own.keySet()) if (!entries.containsKey(key)) next.kept.remove(key);
        for (String key : entries.keySet()) {
            if (entries.get(key).equals(own.get(key))) continue;
            Object others = next.kept.remove(key);
            if (others instanceof Map) next.keepUnchanged(key, (Map<?, ?>) others, of(key), next.of(key));
        }
        return next;
    }

    private void keepUnchanged(String key, Map<?, ?> others, Level before, Level now) {
        Map<Object, Object> unchanged = new LinkedHashMap<Object, Object>(others);
        if (now.volume != before.volume) unchanged.remove("volume");
        if (now.muted != before.muted) {
            unchanged.remove("muted");
            unchanged.remove("forced");
        }
        if (!unchanged.isEmpty()) kept.put(key, unchanged);
    }

    public Levels without(Collection<String> keys) {
        Levels next = new Levels(own, kept);
        for (String key : keys) {
            next.own.remove(key);
            next.kept.remove(key);
        }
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
