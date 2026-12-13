package dev.volumemixer.core.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

// The sets of sounds that the page Main shows as one thing: a kind such as "#page.blocks", and in it families such as "#footsteps".
// Patterns define them, so the sounds of a later version or of a mod are in their sets at once.
public final class SoundSets {
    private static final String MARK = "#", KIND_MARK = "#page.";
    private static final int MOST_REMEMBERED = 1 << 13;

    // In the order of the menu.
    public static final List<String> KINDS;
    private static final Map<String, List<String>> FAMILIES = new HashMap<String, List<String>>();
    private static final Map<String, String> KIND_OF_FAMILY = new HashMap<String, String>();
    private static final Map<String, Pattern> KIND_PATTERNS, FAMILY_PATTERNS;
    private static final String OTHER = KIND_MARK + "other";

    private static final Map<String, List<String>> AROUND = new ConcurrentHashMap<String, List<String>>();

    static {
        Map<?, ?> sets = Json.resource(SoundSets.class, "sound-sets.json");
        KIND_PATTERNS = patterns(KIND_MARK, (Map<?, ?>) sets.get("kinds"));
        FAMILY_PATTERNS = patterns(MARK, (Map<?, ?>) sets.get("families"));
        List<String> kinds = new ArrayList<String>();
        for (Map.Entry<?, ?> shown : ((Map<?, ?>) sets.get("menu")).entrySet()) {
            String kind = KIND_MARK + shown.getKey();
            List<String> families = new ArrayList<String>();
            for (Object family : (List<?>) shown.getValue()) {
                families.add(MARK + family);
                KIND_OF_FAMILY.put(MARK + family, kind);
            }
            kinds.add(kind);
            FAMILIES.put(kind, Collections.unmodifiableList(families));
        }
        KINDS = Collections.unmodifiableList(kinds);
    }

    private SoundSets() {}

    private static Map<String, Pattern> patterns(String mark, Map<?, ?> json) {
        Map<String, Pattern> patterns = new LinkedHashMap<String, Pattern>();
        for (Map.Entry<?, ?> set : json.entrySet()) {
            StringBuilder any = new StringBuilder();
            for (Object names : ((Map<?, ?>) set.getValue()).values()) {
                for (Object pattern : (Collection<?>) names) any.append(any.length() == 0 ? "" : "|").append("(?:").append(pattern).append(')');
            }
            patterns.put(mark + set.getKey(), Pattern.compile(any.toString()));
        }
        return patterns;
    }

    public static boolean isSet(String key) {
        return key.startsWith(MARK);
    }

    public static List<String> families(String kind) { return FAMILIES.get(kind); }

    // Null when the sound is in no family.
    static String family(String sound) {
        return firstMatch(FAMILY_PATTERNS, sound.substring(sound.indexOf(':') + 1));
    }

    static String kind(String sound) {
        String family = family(sound);
        if (family != null) return KIND_OF_FAMILY.get(family);
        String kind = sound.indexOf(':') >= 0 ? null : firstMatch(KIND_PATTERNS, sound);
        return kind == null ? OTHER : kind;
    }

    private static String firstMatch(Map<String, Pattern> patterns, String sound) {
        for (Map.Entry<String, Pattern> set : patterns.entrySet()) if (set.getValue().matcher(sound).find()) return set.getKey();
        return null;
    }

    // The keys whose level can count for a key, from the one that wins. For a sound: itself, its family, its groups, its kind, all sounds.
    public static List<String> around(String key) {
        List<String> keys = AROUND.get(key);
        if (keys != null) return keys;
        keys = new ArrayList<String>();
        if (isSet(key)) {
            keys.add(key);
            if (KIND_OF_FAMILY.containsKey(key)) keys.add(KIND_OF_FAMILY.get(key));
            keys.add(SoundId.ALL);
        } else if (SoundId.isGroup(key)) {
            for (String at = key; at != null; at = SoundId.wider(at)) keys.add(at);
        } else {
            addAroundSound(key, keys);
        }
        // A server can send any id.
        if (AROUND.size() >= MOST_REMEMBERED) AROUND.clear();
        AROUND.put(key, Collections.unmodifiableList(keys));
        return keys;
    }

    private static void addAroundSound(String sound, List<String> keys) {
        keys.add(sound);
        String family = family(sound);
        if (family != null) keys.add(family);
        for (String group = SoundId.wider(sound); !group.equals(SoundId.ALL); group = SoundId.wider(group)) keys.add(group);
        keys.add(kind(sound));
        keys.add(SoundId.ALL);
    }
}
