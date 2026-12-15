package dev.volumemixer.core.sounds;

import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.core.config.SoundSets;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.UnaryOperator;

// The sounds that this game has: their names, and the groups and sets that they are in.
public final class Catalog {
    private final Map<String, String> names;
    private final Map<String, String> searched = new HashMap<String, String>();
    private final Map<String, List<String>> members = new HashMap<String, List<String>>();
    // By name, those of mods at the end.
    private final List<String> sorted;

    public Catalog(Collection<String> ids, UnaryOperator<String> subtitle) {
        Set<String> sounds = new TreeSet<String>(ids);
        // Each one is a lookup and a translation in the game.
        Map<String, String> subtitles = new HashMap<String, String>();
        for (String sound : sounds) subtitles.put(sound, subtitle.apply(sound));
        names = SoundNames.of(sounds, subtitles::get);
        for (String sound : sounds) {
            String said = subtitles.get(sound);
            searched.put(sound, (sound + ' ' + name(sound) + (said == null ? "" : ' ' + said)).toLowerCase(Locale.ROOT));
            for (String key : SoundSets.around(sound)) members.computeIfAbsent(key, any -> new ArrayList<String>()).add(sound);
        }
        sorted = new ArrayList<String>(sounds);
        sorted.sort(Comparator.<String, Boolean>comparing(sound -> sound.indexOf(':') >= 0).thenComparing(this::name, String.CASE_INSENSITIVE_ORDER));
    }

    // The known sounds whose level the key can give. For a sound that is the sound.
    public List<String> sounds(String key) {
        List<String> sounds = members.get(key);
        return sounds == null ? Collections.<String>emptyList() : Collections.unmodifiableList(sounds);
    }

    // Also of a sound that this game does not have.
    public String name(String sound) {
        String name = names.get(sound);
        return name == null ? SoundNames.ofId(sound) : name;
    }

    // Each word is a part of the id, the name or the subtitle. Every sound without a word.
    public List<String> find(String text) {
        String[] words = text.trim().toLowerCase(Locale.ROOT).split("\\s+");
        List<String> found = new ArrayList<String>();
        for (String sound : sorted) {
            String searchedIn = searched.get(sound);
            boolean matches = true;
            for (String word : words) matches &= searchedIn.contains(SoundId.shorten(word));
            if (matches) found.add(sound);
        }
        return found;
    }
}
