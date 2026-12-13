package dev.volumemixer.core.sounds;

import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.core.config.SoundSets;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

// What the menu shows of the levels, and how it changes them. A key is a sound, a group, a family, a page or "*".
// A change of a key counts for every sound in it, also for one with a level of its own, and for no other sound.
public final class Mix {
    // What a row shows for all its sounds together.
    public static final class State {
        public final Level level;
        // The sounds do not play alike, so no one level is right.
        public final boolean mixed;
        // The row has something to reset.
        public final boolean changed;

        private State(Level level, boolean mixed, boolean changed) {
            this.level = level;
            this.mixed = mixed;
            this.changed = changed;
        }
    }

    private final Catalog catalog;
    private final Levels levels;

    public Mix(Catalog catalog, Levels levels) {
        this.catalog = catalog;
        this.levels = levels;
    }

    public State state(String key) {
        return state(Collections.singletonList(key));
    }

    // The volume is that of the loudest, and only a key with all sounds muted is muted.
    public State state(Collection<String> keys) {
        int loudest = 0;
        boolean allMuted = true, mixed = false, changed = false;
        Level first = null;
        for (String key : keys) {
            changed |= isChanged(key);
            for (Level level : levelsIn(key)) {
                if (first == null) first = level;
                loudest = Math.max(loudest, level.volume);
                allMuted &= level.muted;
                mixed |= !level.equals(first);
            }
        }
        if (first == null) return new State(Level.FULL, false, changed);
        return new State(first.withVolume(loudest).withMuted(allMuted), mixed && !allMuted, changed);
    }

    private List<Level> levelsIn(String key) {
        List<Level> found = new ArrayList<Level>();
        for (String sound : catalog.sounds(key)) found.add(levels.of(sound));
        if (found.isEmpty()) found.add(levels.of(key));
        return found;
    }

    private boolean isChanged(String key) {
        if (levels.has(key)) return true;
        if (!SoundSets.FAMILIES.contains(key)) return false;
        for (String own : levels.keys()) if (isSoundIn(own, key)) return true;
        return false;
    }

    private static boolean isSound(String key) {
        return !SoundId.isGroup(key) && !SoundSets.isSet(key);
    }

    private static boolean isSoundIn(String key, String set) {
        return isSound(key) && SoundSets.around(key).contains(set);
    }

    public Levels change(String key, UnaryOperator<Level> change) {
        return change(Collections.singletonList(key), change);
    }

    public Levels change(Collection<String> keys, UnaryOperator<Level> change) {
        Map<String, Level> next = levels.entries();
        Set<String> touched = new LinkedHashSet<String>(), inside = new LinkedHashSet<String>();
        for (String key : keys) {
            touched.add(key);
            next.put(key, change.apply(startOf(key)));
            inside.addAll(catalog.sounds(key));
            if (isSound(key)) inside.add(key);
            else for (String own : levels.keys()) {
                if (isSoundIn(own, key)) inside.add(own);
                else if (isInside(own, key) && touched.add(own)) next.put(own, change.apply(levels.of(own)));
            }
        }
        Map<String, Level> wished = new LinkedHashMap<String, Level>();
        for (String own : touched) if (!isSound(own)) for (String sound : catalog.sounds(own)) wished.put(sound, levels.of(sound));
        for (String sound : inside) wished.put(sound, change.apply(levels.of(sound)));
        for (Map.Entry<String, Level> sound : wished.entrySet()) {
            if (!levels.hasOtherSettings(sound.getKey())) next.remove(sound.getKey());
            if (!sound.getValue().equals(at(sound.getKey(), next))) next.put(sound.getKey(), sound.getValue());
        }
        touched.addAll(wished.keySet());
        dropWhatChangesNothing(next, touched);
        return levels.withEntries(next);
    }

    // The level that a sound of a later version has in the key now: the own one, or else that of the most known sounds.
    private Level startOf(String key) {
        if (levels.has(key) || isSound(key)) return levels.of(key);
        Map<Level, Integer> counts = new LinkedHashMap<Level, Integer>();
        Level most = null;
        for (String sound : catalog.sounds(key)) {
            Level level = levels.of(sound);
            counts.merge(level, 1, Integer::sum);
            int more = most == null ? 1 : counts.get(level) - counts.get(most);
            if (more > 0 || more == 0 && level.volume > most.volume) most = level;
        }
        return most == null ? levels.of(key) : most;
    }

    // An entry of a group or a set that counts before the key, with all or most of its sounds in the key.
    // The sounds of it that are not in the key then get their old level back.
    private boolean isInside(String own, String key) {
        if (own.equals(key)) return false;
        if (key.equals(SoundId.ALL)) return true;
        if (isSound(own) || isSound(key)) return false;
        if (SoundSets.FAMILIES.contains(key) || SoundSets.PAGES.contains(own)) return false;
        if (SoundId.isGroup(own) && SoundId.isGroup(key)) return isGroupIn(own, key);
        List<String> sounds = catalog.sounds(own);
        int inside = 0;
        Set<String> inKey = new HashSet<String>(catalog.sounds(key));
        for (String sound : sounds) if (inKey.contains(sound)) inside++;
        return inside * 2 > sounds.size();
    }

    private static boolean isGroupIn(String own, String group) {
        for (String at = own; at != null; at = SoundId.wider(at)) if (at.equals(group)) return true;
        return false;
    }

    private static Level at(String sound, Map<String, Level> entries) {
        for (String key : SoundSets.around(sound)) if (entries.containsKey(key)) return entries.get(key);
        return Level.FULL;
    }

    // From the widest key to the sounds, so that the entry of a family wins over those of its sounds.
    private void dropWhatChangesNothing(Map<String, Level> entries, Collection<String> keys) {
        Map<String, Integer> widths = new HashMap<String, Integer>();
        for (String key : keys) widths.put(key, isSound(key) ? 0 : catalog.sounds(key).size());
        List<String> widestFirst = new ArrayList<String>(keys);
        widestFirst.sort((a, b) -> widths.get(b) - widths.get(a));
        for (String key : widestFirst) {
            Level level = entries.get(key);
            if (level == null || levels.hasOtherSettings(key)) continue;
            Collection<String> sounds = isSound(key) ? Collections.singleton(key) : catalog.sounds(key);
            if (sounds.isEmpty()) {
                if (SoundId.isGroup(key) && level.equals(aroundAnUnknown(key, entries))) entries.remove(key);
                continue;
            }
            Map<String, Level> before = new HashMap<String, Level>();
            for (String sound : sounds) before.put(sound, at(sound, entries));
            entries.remove(key);
            for (String sound : sounds) {
                if (before.get(sound).equals(at(sound, entries))) continue;
                entries.put(key, level);
                break;
            }
        }
    }

    // Null when this game cannot tell: the sounds of a group of another version can be on any page.
    private static Level aroundAnUnknown(String group, Map<String, Level> entries) {
        for (String key = SoundId.wider(group); key != null; key = SoundId.wider(key)) {
            if (key.equals(SoundId.ALL)) for (String page : SoundSets.PAGES) if (entries.containsKey(page)) return null;
            if (entries.containsKey(key)) return entries.get(key);
        }
        return Level.FULL;
    }

    // Takes back the own change of the key. A family has no page on which its sounds are, so they are reset with it.
    public Levels reset(String key) {
        List<String> keys = new ArrayList<String>();
        keys.add(key);
        if (SoundSets.FAMILIES.contains(key)) for (String own : levels.keys()) if (isSoundIn(own, key)) keys.add(own);
        return without(keys);
    }

    // For the list of changes, where each entry has its own row.
    public Levels resetEntry(String key) {
        return without(Collections.singletonList(key));
    }

    private Levels without(Collection<String> keys) {
        Levels without = levels.without(keys);
        Map<String, Level> next = without.entries();
        Set<String> inside = new LinkedHashSet<String>();
        for (String own : next.keySet()) for (String key : keys) if (isSoundIn(own, key) || isInside(own, key)) inside.add(own);
        dropWhatChangesNothing(next, inside);
        return without.withEntries(next);
    }

    // Every own entry: that for all sounds, the families, each with its sounds that differ, the pages, and the rest.
    public List<String> changes() {
        Set<String> left = new LinkedHashSet<String>(levels.keys()), changes = new LinkedHashSet<String>();
        if (left.remove(SoundId.ALL)) changes.add(SoundId.ALL);
        for (String family : SoundSets.FAMILIES) {
            if (!left.contains(family)) continue;
            changes.add(family);
            for (String own : left) if (isSoundIn(own, family)) changes.add(own);
        }
        for (String page : SoundSets.PAGES) if (left.contains(page)) changes.add(page);
        changes.addAll(left);
        return new ArrayList<String>(changes);
    }
}
