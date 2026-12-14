package dev.volumemixer.core.sounds;

import dev.volumemixer.core.config.Entry;
import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.core.config.SoundSets;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

// What the menu shows of the levels, and how it changes them. A key is a sound, a group, a family, a kind or "*".
// A volume or a mute is an entry of its key alone. The entries inside stay as they are, so all is as before when a mute is taken off.
// A sound that is unmuted in a muted family is an exception to the mute of that family alone, so any other mute still silences it.
public final class Mix {
    private final Catalog catalog;
    private final Levels levels;

    public Mix(Catalog catalog, Levels levels) {
        this.catalog = catalog;
        this.levels = levels;
    }

    private static boolean isSound(String key) {
        return !SoundId.isGroup(key) && !SoundSets.isSet(key);
    }

    // The sounds of the game in the key. A sound is there also when this game does not have it.
    private List<String> sounds(String key) {
        return isSound(key) ? Collections.singletonList(key) : catalog.sounds(key);
    }

    // The volume is that of the sounds without an own one. Muted means that no sound of the key plays.
    public Level level(String key) {
        Level level = levels.of(key);
        if (sounds(key).isEmpty()) return level;
        if (SoundSets.KINDS.contains(key)) level = level.withVolume(volumeWithGroups(key, level.volume));
        for (String sound : sounds(key)) if (!levels.of(sound).muted) return level.withMuted(false);
        return level.withMuted(true);
    }

    // When groups of an old file give all sounds of the kind the same volume, that is the one that the player hears.
    private int volumeWithGroups(String kind, int own) {
        Map<String, Entry> entries = levels.entries();
        if (entries.keySet().stream().noneMatch(key -> SoundId.isGroup(key) && !key.equals(SoundId.ALL))) return own;
        Integer common = null;
        for (String sound : sounds(kind)) {
            List<String> around = new ArrayList<String>(SoundSets.around(sound));
            around.removeIf(key -> !SoundId.isGroup(key) && !key.equals(kind));
            int volume = Levels.level(around, entries).volume;
            if (common != null && common != volume) return own;
            common = volume;
        }
        return common;
    }

    // The level that the key has without an own entry.
    public Level levelAround(String key) {
        List<String> around = SoundSets.around(key);
        return Levels.level(around.subList(1, around.size()), levels.entries());
    }

    // It counts for the sounds without an own volume, and takes the mute off the key.
    public Levels volume(String key, int volume) {
        Map<String, Entry> next = levels.entries();
        if (SoundSets.KINDS.contains(key)) takeFromGroups(key, next);
        change(key, next, entry -> entry.withVolume(volume).withMuted(false));
        if (isSilentAround(key, next)) exceptFromMutesAround(key, next);
        dropVolumeThatChangesNothing(key, next);
        return levels.withEntries(next);
    }

    public Levels muted(String key, boolean muted) {
        Map<String, Entry> next = levels.entries();
        if (muted) mute(key, next);
        else unmute(key, next);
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

    // The volume of a group in the file wins over that of a kind, and no row shows it. So the slider of a kind ends it for the sounds
    // of the kind. The other sounds of the group keep it, as a volume of the widest groups that have no sound of the kind.
    private void takeFromGroups(String kind, Map<String, Entry> entries) {
        List<String> groups = new ArrayList<String>(entries.keySet());
        groups.removeIf(key -> !SoundId.isGroup(key) || key.equals(SoundId.ALL) || entries.get(key).volume == null || !hasSoundOf(kind, key));
        // The narrow ones first, because the volume of a wider group does not count in them.
        groups.sort(Comparator.comparing(String::length).reversed());
        for (String group : groups) {
            Integer volume = entries.get(group).volume;
            for (String sound : sounds(group)) {
                if (SoundSets.around(sound).contains(kind)) continue;
                change(widestWithout(kind, sound), entries, entry -> entry.volume == null ? entry.withVolume(volume) : entry);
            }
            change(group, entries, entry -> entry.withVolume(null));
        }
    }

    private boolean hasSoundOf(String kind, String group) {
        for (String sound : sounds(group)) if (SoundSets.around(sound).contains(kind)) return true;
        return false;
    }

    private String widestWithout(String kind, String sound) {
        String widest = sound;
        for (String group = SoundId.wider(sound); !hasSoundOf(kind, group); group = SoundId.wider(group)) widest = group;
        return widest;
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
        if (own.equals(key) || key.equals(SoundId.ALL) || SoundSets.around(own).contains(key)) return true;
        if (isSound(own) || isSound(key)) return false;
        List<String> sounds = catalog.sounds(own);
        return !sounds.isEmpty() && catalog.sounds(key).containsAll(sounds);
    }

    private void dropVolumeThatChangesNothing(String key, Map<String, Entry> entries) {
        if (sounds(key).isEmpty() || levels.hasOtherSettings(key)) return;
        int volume = entries.get(key).volume;
        for (String sound : sounds(key)) {
            // Without the own levels inside the key, because the slider of the row shows that of the key also when every sound has its own.
            List<String> wider = SoundSets.around(sound);
            if (Levels.level(wider.subList(wider.indexOf(key) + 1, wider.size()), entries).volume != volume) return;
        }
        // A group between a family and its kind counts for the sounds, but the row of the family shows the volume of its kind.
        List<String> around = SoundSets.around(key);
        if (Levels.level(around.subList(1, around.size()), entries).volume == volume) change(key, entries, entry -> entry.withVolume(null));
    }
}
