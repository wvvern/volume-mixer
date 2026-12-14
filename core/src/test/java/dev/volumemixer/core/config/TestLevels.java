package dev.volumemixer.core.config;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.function.UnaryOperator;

public final class TestLevels {
    private TestLevels() {}

    public static Levels of(Map<String, Level> own) {
        Levels levels = Levels.NONE;
        for (String key : own.keySet()) levels = with(levels, Collections.singleton(key), any -> own.get(key));
        return levels;
    }

    // With entries as the first release writes them, with a volume and a mute in each.
    public static Levels with(Levels levels, Collection<String> keys, UnaryOperator<Level> change) {
        Map<String, Entry> entries = levels.entries();
        for (String key : keys) {
            Level level = change.apply(levels.of(key));
            Entry entry = Entry.NOTHING.withVolume(level.volume).withMuted(level.muted);
            entries.put(key, level.muted ? entry : entry.withExceptionTo(Levels.mutesAround(key, entries)));
        }
        return levels.withEntries(entries);
    }

    public static Levels without(Levels levels, Collection<String> keys) {
        Map<String, Entry> entries = levels.entries();
        entries.keySet().removeAll(keys);
        return levels.withEntries(entries);
    }
}
