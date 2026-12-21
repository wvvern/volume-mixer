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

public final class Catalog {
    private final Map<String, String> names;
    private final Map<String, String> searched = new HashMap<String, String>();
    private final Map<String, List<String>> members = new HashMap<String, List<String>>();
    private final List<String> sorted;

    public Catalog(Collection<String> ids, UnaryOperator<String> subtitle) {
        Set<String> sounds = new TreeSet<String>(ids);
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

    public List<String> sounds(String key) {
        List<String> sounds = members.get(key);
        return sounds == null ? Collections.<String>emptyList() : Collections.unmodifiableList(sounds);
    }

    public String name(String sound) {
        String name = names.get(sound);
        return name == null ? SoundNames.ofId(sound) : name;
    }

    public List<String> find(String text) {
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return new ArrayList<String>(sorted);
        String[] words = trimmed.toLowerCase(Locale.ROOT).split("\\s+");
        for (int i = 0; i < words.length; i++) words[i] = SoundId.shorten(words[i]);
        List<String> found = new ArrayList<String>();
        for (String sound : sorted) {
            if (matchesAll(searched.get(sound), words)) found.add(sound);
        }
        return found;
    }

    private static boolean matchesAll(String text, String[] words) {
        for (String word : words) {
            if (!text.contains(word)) return false;
        }
        return true;
    }
}
