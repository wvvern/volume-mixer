package dev.volumemixer.core.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

// The sets of sounds that the menu shows as one thing: a family such as "#footsteps" and a page such as "#page.blocks",
// which is a row of the first level on the page "All".
// Patterns define them, so the sounds of a later version or of a mod are in their sets at once.
public final class SoundSets {
    private static final String MARK = "#", PAGE_MARK = "#page.";
    private static final int MOST_REMEMBERED = 1 << 13;

    private static final Map<String, Pattern> PAGE_PATTERNS, FAMILY_PATTERNS;
    // In the order of the menu.
    public static final List<String> PAGES, FAMILIES;
    public static final String OTHER = PAGE_MARK + "other";

    private static final Map<String, List<String>> AROUND = new ConcurrentHashMap<String, List<String>>();

    static {
        Map<?, ?> sets = Json.resource(SoundSets.class, "sound-sets.json");
        PAGE_PATTERNS = patterns(PAGE_MARK, (Map<?, ?>) sets.get("pages"));
        FAMILY_PATTERNS = patterns(MARK, (Map<?, ?>) sets.get("families"));
        List<String> pages = new ArrayList<String>();
        for (Object page : (List<?>) sets.get("pagesInTheMenu")) pages.add(PAGE_MARK + page);
        PAGES = Collections.unmodifiableList(pages);
        FAMILIES = Collections.unmodifiableList(new ArrayList<String>(FAMILY_PATTERNS.keySet()));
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

    // Null when the sound is in no family.
    public static String family(String sound) {
        return firstMatch(FAMILY_PATTERNS, sound.substring(sound.indexOf(':') + 1));
    }

    public static String page(String sound) {
        String page = sound.indexOf(':') >= 0 ? null : firstMatch(PAGE_PATTERNS, sound);
        return page == null ? OTHER : page;
    }

    private static String firstMatch(Map<String, Pattern> patterns, String sound) {
        for (Map.Entry<String, Pattern> set : patterns.entrySet()) if (set.getValue().matcher(sound).find()) return set.getKey();
        return null;
    }

    // The keys whose level can count for a sound, from the one that wins: itself, its family, its groups, its page, all sounds.
    public static List<String> around(String sound) {
        List<String> keys = AROUND.get(sound);
        if (keys != null) return keys;
        keys = new ArrayList<String>();
        keys.add(sound);
        String family = family(sound);
        if (family != null) keys.add(family);
        for (String group = SoundId.wider(sound); !group.equals(SoundId.ALL); group = SoundId.wider(group)) keys.add(group);
        keys.add(page(sound));
        keys.add(SoundId.ALL);
        // A server can send any id.
        if (AROUND.size() >= MOST_REMEMBERED) AROUND.clear();
        AROUND.put(sound, Collections.unmodifiableList(keys));
        return keys;
    }
}
