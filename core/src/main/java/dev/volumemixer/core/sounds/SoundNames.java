package dev.volumemixer.core.sounds;

import dev.volumemixer.core.config.Json;
import dev.volumemixer.core.config.SoundId;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

// The name of each sound, once in a game: a subtitle in the language of the player, or else English words.
final class SoundNames {
    private static final Map<?, ?> SOUNDS, GROUPS;
    // The subtitles of these are the same for all blocks, such as "Block broken".
    private static final Pattern OF_A_BLOCK = Pattern.compile("block\\.\\w+\\.(break|place|step|fall|hit)");
    private static final Pattern NO_LETTERS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Set<String> DULL = words("ambient", "generic");
    private static final Set<String> ROOTS_THAT_TELL_NOTHING = words("ui", "entity", "block", "item", "weather", "particle");
    private static final Map<String, String> BEFORE_THE_NAME = new HashMap<String, String>(), WORDS_OF_AMBIENCE = new HashMap<String, String>();

    static {
        Map<?, ?> names = Json.resource(SoundNames.class, "names.json");
        SOUNDS = (Map<?, ?>) names.get("sounds");
        GROUPS = (Map<?, ?>) names.get("groups");
        BEFORE_THE_NAME.put("music", "Music: ");
        for (String discs : new String[]{"music_disc", "record", "records"}) BEFORE_THE_NAME.put(discs, "Disc ");
        WORDS_OF_AMBIENCE.put("loop", "background");
        WORDS_OF_AMBIENCE.put("additions", "noises");
        WORDS_OF_AMBIENCE.put("mood", "eerie noise");
    }

    private SoundNames() {}

    private static Set<String> words(String... words) {
        return new HashSet<String>(Arrays.asList(words));
    }

    static Map<String, String> of(Collection<String> sounds, UnaryOperator<String> subtitle) {
        Map<String, String> subtitles = new HashMap<String, String>(), names = new HashMap<String, String>();
        Map<String, List<String>> sharing = new HashMap<String, List<String>>();
        for (String sound : sounds) {
            String text = subtitle.apply(sound);
            if (text == null || text.isEmpty()) continue;
            subtitles.put(sound, text);
            sharing.computeIfAbsent(text, any -> new ArrayList<String>()).add(sound);
        }
        Map<String, Set<String>> common = new HashMap<String, Set<String>>();
        for (Map.Entry<String, List<String>> shared : sharing.entrySet()) {
            if (shared.getValue().size() > 1) common.put(shared.getKey(), commonWords(shared.getValue()));
        }
        for (String sound : sounds) {
            String text = subtitles.get(sound);
            if (text == null || OF_A_BLOCK.matcher(sound).matches()) names.put(sound, ofId(sound));
            else names.put(sound, common.containsKey(text) ? apart(text, sound, common.get(text)) : text);
        }
        return withWholeIdsWhereEqual(names);
    }

    private static Set<String> commonWords(List<String> sounds) {
        Set<String> common = new HashSet<String>(wordsOfId(sounds.get(0)));
        for (String sound : sounds) common.retainAll(wordsOfId(sound));
        return common;
    }

    // "Note Block plays (harp)": with the words of the id that the others with this subtitle do not have.
    private static String apart(String subtitle, String sound, Set<String> common) {
        String[] said = NO_LETTERS.split(subtitle.toLowerCase(Locale.ROOT));
        Set<String> rest = new LinkedHashSet<String>();
        for (String word : wordsOfId(sound)) if (!common.contains(word) && !DULL.contains(word) && !isSaid(word, said)) rest.add(word);
        return rest.isEmpty() ? subtitle : subtitle + " (" + String.join(" ", rest) + ")";
    }

    private static boolean isSaid(String word, String[] said) {
        for (String other : said) if (other.length() > 2 && (other.startsWith(word) || word.startsWith(other))) return true;
        return false;
    }

    private static Map<String, String> withWholeIdsWhereEqual(Map<String, String> names) {
        Map<String, List<String>> sharing = new HashMap<String, List<String>>();
        for (Map.Entry<String, String> name : names.entrySet()) {
            sharing.computeIfAbsent(name.getValue(), any -> new ArrayList<String>()).add(name.getKey());
        }
        for (Map.Entry<String, List<String>> shared : sharing.entrySet()) {
            if (shared.getValue().size() == 1) continue;
            String start = shared.getKey().split(" \\(")[0];
            for (String sound : shared.getValue()) names.put(sound, start + " (" + String.join(" ", wordsOfId(sound)) + ")");
        }
        return names;
    }

    private static List<String> wordsOfId(String sound) {
        List<String> words = new ArrayList<String>();
        List<String> path = path(sound);
        for (String part : path.subList(1, path.size())) words.addAll(Arrays.asList(part.split("_")));
        return words;
    }

    private static List<String> path(String sound) {
        return Arrays.asList(sound.substring(sound.indexOf(':') + 1).split("\\."));
    }

    static String ofId(String sound) {
        if (SOUNDS.containsKey(sound)) return (String) SOUNDS.get(sound);
        List<String> path = path(sound);
        if (path.size() == 1) return human(path);
        String root = path.get(0);
        boolean ofMod = sound.indexOf(':') >= 0;
        String before = ofMod ? null : BEFORE_THE_NAME.get(root);
        if (before != null) return before + human(path.subList(1, path.size())).toLowerCase(Locale.ROOT);
        boolean whole = ofMod || path.size() == 2 && !ROOTS_THAT_TELL_NOTHING.contains(root);
        List<String> told = whole ? path : path.subList(1, path.size());
        if (told.size() == 1) return human(told);
        String last = told.get(told.size() - 1);
        if (root.equals("block") && last.equals("hit")) last = "dig";
        if (root.equals("ambient") && WORDS_OF_AMBIENCE.containsKey(last)) last = WORDS_OF_AMBIENCE.get(last);
        return human(told.subList(0, told.size() - 1)) + ": " + last.replace('_', ' ');
    }

    // "Iron golem" for "entity.iron_golem.*", "Create" for "create:*" and "Block saw" for "create:block.saw.*".
    static String ofGroup(String group) {
        if (GROUPS.containsKey(group)) return (String) GROUPS.get(group);
        String name = SoundId.name(group);
        if (group.endsWith(":*")) return human(Collections.singletonList(name));
        List<String> path = path(name);
        return human(path.size() > 1 && name.indexOf(':') < 0 ? path.subList(1, path.size()) : path);
    }

    static String human(List<String> words) {
        String text = String.join(" ", words).replace('_', ' ').trim();
        return text.isEmpty() ? text : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }
}
