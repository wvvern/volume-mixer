package dev.volumemixer.core.sounds;

import dev.volumemixer.core.config.Entry;
import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.core.config.SoundSets;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

// What the menu shows of the levels, and how it changes them. A key is a sound, a group, a family, a page or "*".
// A volume or a mute is an entry of its key alone. The volumes and mutes inside stay as they are, so they come back when a mute is taken off.
// Only the sounds that play by exception from a narrower mute lose that: the last mute counts for all.
public final class Mix {
    // What a row shows for all its sounds together.
    public static final class State {
        // The volume is that of the sounds without an own one. Muted means that no sound of the row plays.
        public final Level level;
        // The sounds do not all play at this level.
        public final boolean mixed;
        // The key has an entry to reset.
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

    private static boolean isSound(String key) {
        return !SoundId.isGroup(key) && !SoundSets.isSet(key);
    }

    private static boolean isSoundIn(String key, String set) {
        return isSound(key) && SoundSets.around(key).contains(set);
    }

    // The sounds of the game in the key. A sound is there also when this game does not have it.
    private List<String> sounds(String key) {
        return isSound(key) ? Collections.singletonList(key) : catalog.sounds(key);
    }

    public State state(String key) {
        Entry own = levels.entry(key);
        State state = state(Collections.singletonList(key));
        return own == null || own.volume == null ? state : new State(state.level.withVolume(own.volume), state.mixed, state.changed);
    }

    // For several keys, such as all results of a filter.
    public State state(Collection<String> keys) {
        Map<Level, Integer> counts = new LinkedHashMap<Level, Integer>();
        boolean changed = false;
        for (String key : keys) {
            changed |= levels.has(key);
            if (sounds(key).isEmpty()) counts.merge(levels.of(key), 1, Integer::sum);
            for (String sound : sounds(key)) counts.merge(levels.of(sound), 1, Integer::sum);
        }
        Level most = Level.FULL;
        int count = 0;
        boolean allMuted = !counts.isEmpty();
        for (Map.Entry<Level, Integer> level : counts.entrySet()) {
            allMuted &= level.getKey().muted;
            if (level.getValue() < count || level.getValue() == count && level.getKey().volume <= most.volume) continue;
            most = level.getKey();
            count = level.getValue();
        }
        return new State(most.withMuted(allMuted), counts.size() > 1 && !allMuted, changed);
    }

    // It counts for the sounds without an own volume, and takes the mute off the key.
    public Levels volume(Collection<String> keys, int volume) {
        Map<String, Entry> next = levels.entries();
        for (String key : keys) next.put(key, Entry.of(volume, false, isSilentAround(key, next)));
        dropWhatIsNotNeeded(next);
        for (String key : keys) dropWhenItChangesNothing(key, next);
        return levels.withEntries(next);
    }

    public Levels muted(Collection<String> keys, boolean muted) {
        Map<String, Entry> next = levels.entries();
        for (String key : keys) {
            if (muted) mute(key, next);
            else unmute(key, next);
        }
        dropWhatIsNotNeeded(next);
        return levels.withEntries(next);
    }

    private void mute(String key, Map<String, Entry> entries) {
        if (!isSound(key)) for (String own : new ArrayList<String>(entries.keySet())) {
            Entry entry = entries.get(own);
            if (entry.forced && !entry.muted && isInside(own, key)) set(own, Entry.of(entry.volume, false, false), entries);
        }
        set(key, Entry.of(volumeOf(key, entries), true, true), entries);
        // A family that plays by exception can have some of its sounds in the key.
        for (String sound : sounds(key)) if (!levelOf(sound, entries).muted) set(sound, Entry.of(volumeOf(sound, entries), true, true), entries);
    }

    private void unmute(String key, Map<String, Entry> entries) {
        Entry own = entries.get(key);
        if (own != null && own.muted) set(key, Entry.of(own.volume, false, false), entries);
        if (isSilentAround(key, entries)) set(key, Entry.of(volumeOf(key, entries), false, true), entries);
        if (own != null && own.muted && !own.forced) dropWhenItChangesNothing(key, entries);
        if (!areAllMuted(key, entries)) return;
        // Nothing but mutes inside is left, so the click means them.
        for (String inside : new ArrayList<String>(entries.keySet())) {
            Entry entry = entries.get(inside);
            if (!entry.muted || inside.equals(key) || !isInside(inside, key)) continue;
            set(inside, Entry.of(entry.volume, false, false), entries);
            if (entries.containsKey(inside)) dropWhenItChangesNothing(inside, entries);
        }
        for (String sound : sounds(key)) if (levelOf(sound, entries).muted) set(sound, Entry.of(volumeOf(sound, entries), false, true), entries);
    }

    private static void set(String key, Entry entry, Map<String, Entry> entries) {
        if (entry == null) entries.remove(key);
        else entries.put(key, entry);
    }

    private static Integer volumeOf(String key, Map<String, Entry> entries) {
        Entry own = entries.get(key);
        return own == null ? null : own.volume;
    }

    private static Level levelOf(String sound, Map<String, Entry> entries) {
        return Levels.level(SoundSets.around(sound), entries);
    }

    private boolean areAllMuted(String key, Map<String, Entry> entries) {
        for (String sound : sounds(key)) if (!levelOf(sound, entries).muted) return false;
        return !sounds(key).isEmpty();
    }

    // How many sounds of the key the wider keys would silence if it had no entry.
    private int mutedAround(String key, Map<String, Entry> entries) {
        int muted = 0;
        for (String sound : sounds(key)) {
            List<String> around = SoundSets.around(sound);
            if (Levels.level(around.subList(around.indexOf(key) + 1, around.size()), entries).muted) muted++;
        }
        return muted;
    }

    private boolean isSilentAround(String key, Map<String, Entry> entries) {
        int muted = mutedAround(key, entries);
        return muted > 0 && muted == sounds(key).size();
    }

    private boolean isInside(String own, String key) {
        if (own.equals(key) || key.equals(SoundId.ALL) || isSoundIn(own, key)) return true;
        if (isSound(own) || isSound(key)) return false;
        for (String at = own; at != null; at = SoundId.wider(at)) if (at.equals(key)) return true;
        List<String> sounds = catalog.sounds(own);
        return !sounds.isEmpty() && catalog.sounds(key).containsAll(sounds);
    }

    // An exception from a mute that is gone would count again for the next one.
    private void dropWhatIsNotNeeded(Map<String, Entry> entries) {
        for (String key : new ArrayList<String>(entries.keySet())) {
            Entry entry = entries.get(key);
            boolean exception = entry.forced && !entry.muted && !sounds(key).isEmpty();
            if (exception && mutedAround(key, entries) == 0) set(key, Entry.of(entry.volume, false, false), entries);
        }
    }

    private void dropWhenItChangesNothing(String key, Map<String, Entry> entries) {
        if (sounds(key).isEmpty() || levels.hasOtherSettings(key)) return;
        Map<String, Entry> without = new TreeMap<String, Entry>(entries);
        without.remove(key);
        for (String sound : sounds(key)) {
            // Without the own levels inside the key, because the slider of the row shows that of the key also when every sound has its own.
            List<String> around = SoundSets.around(sound), outside = around.subList(around.indexOf(key), around.size());
            if (!Levels.level(outside, entries).equals(Levels.level(outside, without))) return;
        }
        entries.remove(key);
    }

    // The entries inside the key stay.
    public Levels reset(Collection<String> keys) {
        Levels without = levels.without(keys);
        Map<String, Entry> next = without.entries();
        dropWhatIsNotNeeded(next);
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
