package dev.volumemixer.core.sounds;

import dev.volumemixer.core.config.Entry;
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
// A volume or a mute is an entry of its key alone. The entries inside stay as they are, so all is as before when a mute is taken off.
// A sound that is unmuted in a muted family is an exception to the mute of that family alone, so any other mute still silences it.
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
        for (String key : keys) {
            change(key, next, entry -> entry.withVolume(volume).withMuted(false));
            if (isSilentAround(key, next)) exceptFromMutesAround(key, next);
            dropVolumeThatChangesNothing(key, next);
        }
        return levels.withEntries(next);
    }

    public Levels muted(Collection<String> keys, boolean muted) {
        Map<String, Entry> next = levels.entries();
        for (String key : keys) {
            if (muted) mute(key, next);
            else unmute(key, next);
        }
        return levels.withEntries(next);
    }

    private static void mute(String key, Map<String, Entry> entries) {
        // The key can be muted already, with exceptions that still play. Then the click means them.
        for (String own : new ArrayList<String>(entries.keySet())) change(own, entries, entry -> {
            Set<String> others = new HashSet<String>(entry.exceptionTo);
            return others.remove(key) ? entry.withExceptionTo(others) : entry;
        });
        change(key, entries, entry -> entry.withMuted(true));
    }

    private void unmute(String key, Map<String, Entry> entries) {
        change(key, entries, entry -> entry.withMuted(false));
        if (isSilentAround(key, entries)) exceptFromMutesAround(key, entries);
        if (!areAllMuted(key, entries)) return;
        // Nothing but mutes inside is left, so the click means them.
        for (String inside : new ArrayList<String>(entries.keySet())) {
            if (isInside(inside, key)) change(inside, entries, entry -> entry.withMuted(false));
        }
        for (String sound : sounds(key)) exceptFromMutesAround(sound, entries);
    }

    private static void change(String key, Map<String, Entry> entries, UnaryOperator<Entry> change) {
        Entry entry = change.apply(entries.getOrDefault(key, Entry.NOTHING));
        if (entry.isNothing()) entries.remove(key);
        else entries.put(key, entry);
    }

    private boolean areAllMuted(String key, Map<String, Entry> entries) {
        for (String sound : sounds(key)) if (!Levels.level(SoundSets.around(sound), entries).muted) return false;
        return !sounds(key).isEmpty();
    }

    // The wider keys that silence the sound.
    private static List<String> mutesAround(String key, String sound, Map<String, Entry> entries) {
        List<String> around = SoundSets.around(sound), mutes = new ArrayList<String>();
        for (String wider : around.subList(around.indexOf(key) + 1, around.size())) if (Levels.silences(wider, around, entries)) mutes.add(wider);
        return mutes;
    }

    private boolean isSilentAround(String key, Map<String, Entry> entries) {
        for (String sound : sounds(key)) if (mutesAround(key, sound, entries).isEmpty()) return false;
        return !sounds(key).isEmpty();
    }

    private void exceptFromMutesAround(String key, Map<String, Entry> entries) {
        Set<String> mutes = new HashSet<String>();
        for (String sound : sounds(key)) mutes.addAll(mutesAround(key, sound, entries));
        change(key, entries, entry -> {
            mutes.addAll(entry.exceptionTo);
            return entry.withExceptionTo(mutes);
        });
    }

    private boolean isInside(String own, String key) {
        if (own.equals(key) || key.equals(SoundId.ALL) || isSoundIn(own, key)) return true;
        if (isSound(own) || isSound(key)) return false;
        for (String at = own; at != null; at = SoundId.wider(at)) if (at.equals(key)) return true;
        List<String> sounds = catalog.sounds(own);
        return !sounds.isEmpty() && catalog.sounds(key).containsAll(sounds);
    }

    private void dropVolumeThatChangesNothing(String key, Map<String, Entry> entries) {
        if (sounds(key).isEmpty() || levels.hasOtherSettings(key)) return;
        int volume = entries.get(key).volume;
        for (String sound : sounds(key)) {
            // Without the own levels inside the key, because the slider of the row shows that of the key also when every sound has its own.
            List<String> around = SoundSets.around(sound);
            if (Levels.level(around.subList(around.indexOf(key) + 1, around.size()), entries).volume != volume) return;
        }
        Map<String, Entry> without = new HashMap<String, Entry>(entries);
        change(key, without, entry -> entry.withVolume(null));
        // Without it the row can show the level of most sounds in it, and the slider would jump there.
        if (new Mix(catalog, levels.withEntries(without)).state(key).level.volume == volume) change(key, entries, entry -> entry.withVolume(null));
    }

    // The entries inside the key stay.
    public Levels reset(Collection<String> keys) { return levels.without(keys); }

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
