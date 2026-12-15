package dev.volumemixer.core.config;

import dev.volumemixer.core.Keys;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class ConfigCodec {
    // Left out of the file while it is 1. A change of the format that an older version would misread makes it higher.
    public static final int FORMAT = 1;
    static final String FORMAT_KEY = "format";
    private static final List<String> ROOT_KEYS = Arrays.asList(FORMAT_KEY, "enabled", "levels", "keys");
    private static final String OLD_MENU_KEY = "settings", OLD_MENU_KEY_DEFAULT = "F10";
    private static final List<String> KEY_KEYS = Arrays.asList(OLD_MENU_KEY, "toggle");
    private static final List<String> LEVEL_KEYS = Arrays.asList("volume", "muted", "exceptionTo");
    private static final String KEY_HINT = "expected a sound such as \"entity.zombie.hurt\" or a group such as \"entity.zombie.*\","
            + " \"create:*\" or \"*\", without \"minecraft:\"";

    private ConfigCodec() {}

    // The report gets each setting that this version does not understand. The config keeps these settings for the next save.
    @SuppressWarnings("unchecked")
    public static Config decode(String json, Consumer<String> report) {
        Object config = Json.parse(json);
        if (!(config instanceof Map)) throw new IllegalArgumentException("config: expected an object");
        Fields root = new Fields((Map<?, ?>) config, "", report);
        root.keepUnknown(ROOT_KEYS);
        keepNewerFormat(root);
        Config defaults = Config.defaults();
        Fields keys = root.object("keys");
        keys.keepUnknown(KEY_KEYS);
        String toggle = toggleKey(keys, defaults.toggleKey);
        if (!keys.kept.isEmpty()) root.kept.put("keys", without((Map<String, Object>) keys.values, OLD_MENU_KEY));
        String oldMenuKey = oldMenuKey(keys.values.get(OLD_MENU_KEY));
        return new Config(root.bool("enabled", defaults.enabled), levels(root.object("levels")), toggle, oldMenuKey, root.kept);
    }

    public static String encode(Config config) {
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("enabled", config.enabled);
        root.put("levels", levels(config.levels));
        Map<String, Object> keys = new LinkedHashMap<String, Object>();
        keys.put("toggle", config.toggleKey);
        root.put("keys", keys);
        root.putAll(config.kept);
        StringBuilder json = new StringBuilder();
        Json.write(json, root, "");
        return json.append('\n').toString();
    }

    private static void keepNewerFormat(Fields root) {
        Number format = root.value(FORMAT_KEY, Number.class, "expected a number", FORMAT);
        if (format.doubleValue() <= FORMAT) return;
        root.keep(FORMAT_KEY, "a newer version of the mod wrote this file, and this version knows format " + FORMAT);
    }

    private static Levels levels(Fields json) {
        Map<String, Entry> levels = new LinkedHashMap<String, Entry>();
        List<String> notMuted = new ArrayList<String>();
        for (Object name : json.values.keySet()) {
            String key = (String) name;
            if (!SoundId.isKey(key)) {
                json.keep(key, KEY_HINT);
                continue;
            }
            Fields level = json.object(key);
            if (json.kept.containsKey(key)) continue;
            level.keepUnknown(LEVEL_KEYS);
            boolean muted = level.bool("muted", Level.FULL.muted);
            List<String> exceptionTo = level.strings("exceptionTo");
            // An entry with nothing but a missing volume has 100, as in the first release. One that has more lost its volume to a change.
            boolean withoutVolume = !level.values.containsKey("volume") && (muted || !exceptionTo.isEmpty() || !level.kept.isEmpty());
            levels.put(key, Entry.NOTHING.withVolume(withoutVolume ? null : (Integer) volume(level)).withMuted(muted).withExceptionTo(exceptionTo));
            // A sound that the first release wrote with "muted": false plays although its group is muted.
            if (Boolean.FALSE.equals(level.values.get("muted"))) notMuted.add(key);
            if (!level.kept.isEmpty()) json.kept.put(key, level.kept);
        }
        for (String key : notMuted) {
            Set<String> exceptionTo = Levels.mutesAround(key, levels);
            exceptionTo.addAll(levels.get(key).exceptionTo);
            levels.put(key, levels.get(key).withExceptionTo(exceptionTo));
        }
        return new Levels(levels, json.kept);
    }

    private static Map<String, Object> levels(Levels levels) {
        Map<String, Object> json = new LinkedHashMap<String, Object>();
        for (Map.Entry<String, Entry> own : levels.entries().entrySet()) {
            String key = own.getKey();
            Entry level = own.getValue();
            Map<Object, Object> entry = new LinkedHashMap<Object, Object>();
            if (level.volume != null) entry.put("volume", level.volume);
            if (level.muted) entry.put("muted", true);
            if (!level.exceptionTo.isEmpty()) entry.put("exceptionTo", new ArrayList<String>(level.exceptionTo));
            if (levels.kept.containsKey(key)) entry.putAll((Map<?, ?>) levels.kept.get(key));
            json.put(key, entry);
        }
        for (Map.Entry<String, Object> other : levels.kept.entrySet()) if (!levels.has(other.getKey())) json.put(other.getKey(), other.getValue());
        return json;
    }

    private static int volume(Fields level) {
        double volume = level.number("volume", Level.FULL.volume);
        if (volume == Math.rint(volume) && volume >= 0 && volume <= Level.MAX) return (int) volume;
        level.keep("volume", "expected a whole number from 0 to " + Level.MAX);
        return Level.FULL.volume;
    }

    private static String toggleKey(Fields keys, String absent) {
        String name = keys.string("toggle", absent);
        if (Keys.idOf(name) != null || Config.NO_KEY.equalsIgnoreCase(name.trim())) return name;
        keys.keep("toggle", "unknown key \"" + name + "\"");
        return absent;
    }

    private static String oldMenuKey(Object name) {
        String key = name instanceof String ? Keys.idOf((String) name) : null;
        return Keys.idOf(OLD_MENU_KEY_DEFAULT).equals(key) ? null : key;
    }

    static Map<String, Object> without(Map<String, Object> kept, String key) {
        if (!kept.containsKey(key)) return kept;
        Map<String, Object> others = new LinkedHashMap<String, Object>(kept);
        others.remove(key);
        return others;
    }

    private static final class Fields {
        final Map<?, ?> values;
        final Map<String, Object> kept = new LinkedHashMap<String, Object>();
        private final String placePrefix;
        private final Consumer<String> report;

        Fields(Map<?, ?> values, String placePrefix, Consumer<String> report) {
            this.values = values;
            this.placePrefix = placePrefix;
            this.report = report;
        }

        String place(String key) {
            return placePrefix + key;
        }

        void keep(String key) {
            kept.put(key, values.get(key));
        }

        void keep(String key, String problem) {
            keep(key);
            report.accept(place(key) + ": " + problem);
        }

        void keepUnknown(List<String> known) {
            for (Object key : values.keySet()) if (!known.contains(key)) keep((String) key, "unknown setting");
        }

        boolean bool(String key, boolean absent) {
            return value(key, Boolean.class, "expected true or false", absent);
        }

        String string(String key, String absent) {
            return value(key, String.class, "expected a string", absent);
        }

        List<String> strings(String key) {
            List<String> strings = new ArrayList<String>();
            for (Object each : value(key, List.class, "expected a list", Collections.emptyList())) {
                if (each instanceof String) strings.add((String) each);
                else keep(key, "expected a list of names");
            }
            return strings;
        }

        double number(String key, double absent) {
            return value(key, Number.class, "expected a number", absent).doubleValue();
        }

        Fields object(String key) {
            return new Fields(value(key, Map.class, "expected an object", Collections.emptyMap()), place(key) + ".", report);
        }

        <T> T value(String key, Class<T> type, String expectation, T absent) {
            if (!values.containsKey(key)) return absent;
            Object value = values.get(key);
            if (type.isInstance(value)) return type.cast(value);
            keep(key, expectation);
            return absent;
        }
    }
}
