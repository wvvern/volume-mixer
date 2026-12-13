package dev.volumemixer.core.config;

import dev.volumemixer.core.Keys;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ConfigCodec {
    private static final String KEY_HINT = "expected a sound such as \"entity.zombie.hurt\" or a group such as \"entity.zombie.*\","
            + " \"create:*\" or \"*\", without \"minecraft:\"";

    private ConfigCodec() {}

    public static Config decode(String json) {
        Object config = Json.parse(json);
        if (!(config instanceof Map)) throw invalid("config", "expected an object");
        Fields root = new Fields((Map<?, ?>) config, "");
        Config defaults = Config.defaults();
        Fields keys = root.object("keys");
        return new Config(root.bool("enabled", defaults.enabled), levels(root.object("levels")),
                keyName(keys, "settings", defaults.settingsKey), keyName(keys, "toggle", defaults.toggleKey));
    }

    public static String encode(Config config) {
        StringBuilder json = new StringBuilder("{\n  \"enabled\": ").append(config.enabled).append(",\n  \"levels\": {");
        String separator = "\n    ";
        for (String key : config.levels.keys()) {
            Level level = config.levels.of(key);
            json.append(separator);
            Json.quote(json, key);
            json.append(": { \"volume\": ").append(level.volume).append(", \"muted\": ").append(level.muted).append(" }");
            separator = ",\n    ";
        }
        json.append(config.levels.keys().isEmpty() ? "},\n" : "\n  },\n").append("  \"keys\": { \"settings\": ");
        Json.quote(json, config.settingsKey);
        json.append(", \"toggle\": ");
        Json.quote(json, config.toggleKey);
        return json.append(" }\n}\n").toString();
    }

    private static Levels levels(Fields json) {
        Map<String, Level> levels = new LinkedHashMap<String, Level>();
        for (Object name : json.values.keySet()) {
            String key = (String) name;
            if (!SoundId.isKey(key)) {
                throw invalid(json.place(key), KEY_HINT);
            }
            Fields level = json.object(key);
            levels.put(key, new Level(volume(level), level.bool("muted", Level.FULL.muted)));
        }
        return new Levels(levels);
    }

    private static int volume(Fields level) {
        double volume = level.number("volume", Level.FULL.volume);
        if (volume != Math.rint(volume) || volume < 0 || volume > Level.MAX) {
            throw invalid(level.place("volume"), "expected a whole number from 0 to " + Level.MAX);
        }
        return (int) volume;
    }

    private static String keyName(Fields keys, String action, String absent) {
        String name = keys.string(action, absent);
        boolean known = Keys.byName(name) != null || Config.NO_KEY.equalsIgnoreCase(name.trim());
        if (!known) throw invalid(keys.place(action), "unknown key \"" + name + "\"");
        return name;
    }

    private static IllegalArgumentException invalid(String place, String problem) {
        return new IllegalArgumentException(place + ": " + problem);
    }

    private static final class Fields {
        private final Map<?, ?> values;
        private final String placePrefix;

        Fields(Map<?, ?> values, String placePrefix) {
            this.values = values;
            this.placePrefix = placePrefix;
        }

        String place(String key) {
            return placePrefix + key;
        }

        boolean bool(String key, boolean absent) {
            return value(key, Boolean.class, "expected true or false", absent);
        }

        String string(String key, String absent) {
            return value(key, String.class, "expected a string", absent);
        }

        double number(String key, double absent) {
            return value(key, Double.class, "expected a number", absent);
        }

        Fields object(String key) {
            return new Fields(value(key, Map.class, "expected an object", Collections.emptyMap()), place(key) + ".");
        }

        private <T> T value(String key, Class<T> type, String expectation, T absent) {
            if (!values.containsKey(key)) return absent;
            Object value = values.get(key);
            if (!type.isInstance(value)) throw invalid(place(key), expectation);
            return type.cast(value);
        }
    }
}
