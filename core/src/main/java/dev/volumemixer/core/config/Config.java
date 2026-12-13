package dev.volumemixer.core.config;

import java.util.Objects;

public final class Config {
    public static final String NO_KEY = "NONE";

    public final boolean enabled;
    public final Levels levels;
    public final String settingsKey, toggleKey;

    public Config(boolean enabled, Levels levels, String settingsKey, String toggleKey) {
        this.enabled = enabled;
        this.levels = levels;
        this.settingsKey = settingsKey;
        this.toggleKey = toggleKey;
    }

    public static Config defaults() {
        return new Config(true, Levels.NONE, "F10", NO_KEY);
    }

    public Config withEnabled(boolean value) { return new Config(value, levels, settingsKey, toggleKey); }

    public Config withLevels(Levels value) { return new Config(enabled, value, settingsKey, toggleKey); }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Config)) return false;
        Config other = (Config) o;
        return enabled == other.enabled && levels.equals(other.levels) && settingsKey.equals(other.settingsKey) && toggleKey.equals(other.toggleKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(enabled, levels, settingsKey, toggleKey);
    }
}
