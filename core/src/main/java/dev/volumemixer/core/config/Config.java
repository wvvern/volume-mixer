package dev.volumemixer.core.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class Config {
    public static final String NO_KEY = "NONE";

    public final boolean enabled;
    public final Levels levels;
    public final String toggleKey;
    final Map<String, Object> kept;

    public Config(boolean enabled, Levels levels, String toggleKey) {
        this(enabled, levels, toggleKey, Collections.<String, Object>emptyMap());
    }

    Config(boolean enabled, Levels levels, String toggleKey, Map<String, Object> kept) {
        this.enabled = enabled;
        this.levels = levels;
        this.toggleKey = toggleKey;
        this.kept = kept;
    }

    public static Config defaults() {
        return new Config(true, Levels.NONE, NO_KEY);
    }

    public int format() {
        Object format = kept.get(ConfigCodec.FORMAT_KEY);
        return format instanceof Number ? (int) ((Number) format).doubleValue() : ConfigCodec.FORMAT;
    }

    public Config withEnabled(boolean value) {
        return new Config(value, levels, toggleKey, ConfigCodec.without(kept, "enabled"));
    }

    public Config withLevels(Levels value) {
        return new Config(enabled, value, toggleKey, ConfigCodec.without(kept, "levels"));
    }

    public Config withToggleKey(String value) {
        Map<String, Object> others = ConfigCodec.without(kept, "keys");
        if (kept.get("keys") instanceof Map) {
            Map<String, Object> keys = new LinkedHashMap<String, Object>();
            for (Map.Entry<?, ?> key : ((Map<?, ?>) kept.get("keys")).entrySet()) keys.put((String) key.getKey(), key.getValue());
            keys.put("toggle", value);
            others = new LinkedHashMap<String, Object>(kept);
            others.put("keys", keys);
        }
        return new Config(enabled, levels, value, others);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Config)) return false;
        Config other = (Config) o;
        return enabled == other.enabled && levels.equals(other.levels) && toggleKey.equals(other.toggleKey) && kept.equals(other.kept);
    }

    @Override
    public int hashCode() {
        return Objects.hash(enabled, levels, toggleKey, kept);
    }
}
