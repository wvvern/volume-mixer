package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;
import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.settingsui.api.Settings;
import dev.volumemixer.settingsui.api.Store;

import java.io.File;
import java.util.Optional;

// Client thread owns the mod; only get(), gain(), and heard() are thread-safe.
public final class VolumeMixer {
    public static final String MOD_ID = "volumemixer";
    public static final String NAME = "Volume Mixer";
    private static final int TICKS_BETWEEN_FILE_CHECKS = 20;

    private static volatile VolumeMixer instance;

    private final Platform platform;
    private final ConfigFile file;
    private final ToggleKey toggleKey = new ToggleKey();
    private final Heard heard = new Heard();
    private final Store<Config> store = Store.of(new Settings<Config>() {
        @Override public Config now() { return config; }

        @Override public void show(Config next) { apply(next); }

        @Override
        public boolean keep() {
            save();
            return !unsaved();
        }

        @Override public void left() { platform.preview(null); }
    });
    private volatile Config config;
    private Config inFile;
    private boolean volumesStale;
    private int ticks;

    VolumeMixer(Platform platform) {
        this.platform = platform;
        this.file = new ConfigFile(new File(platform.configDir(), MOD_ID), platform);
        this.inFile = file.loadOrCreate();
        this.config = inFile;
    }

    public static synchronized VolumeMixer init(Platform platform) {
        if (instance == null) {
            instance = new VolumeMixer(platform);
            DevMode.install(instance);
            platform.info(NAME + " ready on " + platform.describe());
        }
        return instance;
    }

    public static VolumeMixer get() {
        return instance;
    }

    public static float gain(String id) {
        VolumeMixer mod = instance;
        return mod == null ? 1f : mod.gainOf(SoundId.shorten(id));
    }

    public static void heard(String id) {
        VolumeMixer mod = instance;
        if (mod != null) mod.heard.add(SoundId.shorten(id));
    }

    public float gainOf(String shortId) {
        Config now = config;
        return now.enabled ? now.levels.of(shortId).gain() : 1f;
    }

    public Heard recentlyHeard() { return heard; }

    public Store<Config> store() { return store; }

    public Platform platform() { return platform; }

    public Config config() { return config; }

    public boolean unsaved() { return file.unsaved(); }

    public void apply(Config next) {
        if (next.equals(config)) return;
        volumesStale |= next.enabled != config.enabled || !next.levels.equals(config.levels);
        config = next;
    }

    public void clientTick(boolean screenOpen) {
        DevMode.hooks().tick();
        if (++ticks % TICKS_BETWEEN_FILE_CHECKS == 0) loadFileEdit();
        if (toggleKey.pressed(config, platform::isKeyDown) && !screenOpen) toggle();
        save();
        if (volumesStale) {
            volumesStale = false;
            platform.refreshVolumes();
        }
    }

    private void save() {
        if (config != inFile) loadFileEdit();
        if (config == inFile) return;
        file.save(config);
        inFile = config;
    }

    private void loadFileEdit() {
        if (!file.changedOnDisk()) return;
        Optional<Config> edited = file.load();
        if (!edited.isPresent()) {
            platform.showMessage(NAME + ": invalid config file, see log");
        } else if (!edited.get().equals(inFile)) {
            inFile = edited.get();
            apply(inFile);
            platform.showMessage(NAME + ": config reloaded" + (file.understood() ? "" : " (unknown settings ignored, see log)"));
        }
    }

    private void toggle() {
        loadFileEdit();
        store.edit(now -> now.withEnabled(!now.enabled));
        platform.showMessage(NAME + (config.enabled ? " enabled" : " disabled") + (unsaved() ? " (not saved, see log)" : ""));
    }
}
