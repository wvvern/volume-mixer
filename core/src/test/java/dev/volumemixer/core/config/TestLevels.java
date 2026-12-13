package dev.volumemixer.core.config;

import java.util.Collection;
import java.util.Map;
import java.util.function.UnaryOperator;

public final class TestLevels {
    private TestLevels() {}

    // With entries as the first version writes them.
    public static Levels with(Levels levels, Collection<String> keys, UnaryOperator<Level> change) {
        Map<String, Entry> entries = levels.entries();
        for (String key : keys) {
            Level level = change.apply(levels.of(key));
            entries.put(key, Entry.of(level.volume, level.muted, false));
        }
        return levels.withEntries(entries);
    }
}
