package dev.volumemixer.core;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RecordingPlatform implements Platform {
    private final File configDir;
    public final List<String> warnings = new ArrayList<String>();
    public final List<String> messages = new ArrayList<String>();
    public final Set<String> keysDown = new HashSet<String>();
    public final Map<String, String> subtitles = new HashMap<String, String>();
    public Collection<String> sounds = new ArrayList<String>();
    public int settingsOpened;
    public int volumeRefreshes;
    public String previewed, menuKey;

    public RecordingPlatform(File configDir) {
        this.configDir = configDir;
    }

    public RecordingPlatform withSounds(String... ids) {
        sounds = Arrays.asList(ids);
        return this;
    }

    public VolumeMixer start() {
        return new VolumeMixer(this);
    }

    public static void hear(VolumeMixer mod, String... ids) {
        for (String id : ids) mod.recentlyHeard().add(id);
    }

    @Override public String describe() { return "test"; }
    @Override public File configDir() { return configDir; }
    @Override public void info(String message) {}
    @Override public void warn(String message, Throwable error) { warnings.add(error == null ? message : message + ": " + error); }
    @Override public void showMessage(String message) { messages.add(message); }
    @Override public boolean isKeyDown(String id) { return keysDown.contains(id); }
    @Override public void takeMenuKey(String id) { menuKey = id; }
    @Override public void openSettings() { settingsOpened++; }
    @Override public String clipboard() { return "pasted"; }
    @Override public Collection<String> soundIds() { return sounds; }
    @Override public String subtitle(String id) { return subtitles.get(id); }
    @Override public void refreshVolumes() { volumeRefreshes++; }
    @Override public void preview(String id) { previewed = id; }
    @Override public boolean previewing() { return previewed != null; }

    public void press(String keyName) {
        keysDown.add(Keys.byName(keyName).minecraftName);
    }

    public void release(String keyName) {
        keysDown.remove(Keys.byName(keyName).minecraftName);
    }
}
