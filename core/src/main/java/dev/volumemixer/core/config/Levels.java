package dev.volumemixer.core.config;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

// The own levels of sounds and groups. The entry nearest to a sound counts alone: levels are not multiplied.
public final class Levels {
    public static final Levels NONE = new Levels(Collections.emptyMap());

    private final TreeMap<String, Level> own;

    Levels(Map<String, Level> own) {
        this.own = new TreeMap<String, Level>(own);
    }

    public Level of(String key) {
        String source = source(key);
        return source == null ? Level.FULL : own.get(source);
    }

    // The key whose entry gives the level, or null when no entry does.
    public String source(String key) {
        String at = key;
        while (at != null && !own.containsKey(at)) at = SoundId.wider(at);
        return at;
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

    // An entry that gives a key the level that the key has without it is dropped.
    public Levels with(Collection<String> keys, UnaryOperator<Level> change) {
        Levels next = new Levels(own);
        for (String key : keys) {
            Level level = change.apply(of(key));
            next.own.remove(key);
            if (!next.of(key).equals(level)) next.own.put(key, level);
        }
        return next;
    }

    public Levels without(Collection<String> keys) {
        Levels next = new Levels(own);
        for (String key : keys) next.own.remove(key);
        return next;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Levels && ((Levels) o).own.equals(own);
    }

    @Override
    public int hashCode() {
        return own.hashCode();
    }
}
