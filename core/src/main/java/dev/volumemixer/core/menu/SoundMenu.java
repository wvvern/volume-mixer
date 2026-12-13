package dev.volumemixer.core.menu;

import dev.volumemixer.core.Keys;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Config;
import dev.volumemixer.settingsui.api.InstalledMod;
import dev.volumemixer.settingsui.api.Menu;
import dev.volumemixer.settingsui.api.Pages;
import dev.volumemixer.settingsui.api.Text;
import dev.volumemixer.settingsui.api.Value;

import java.util.Collections;
import java.util.Map;

// Volume Mixer on the home page of the settings menu.
public final class SoundMenu implements InstalledMod {
    static final Text USE_OF_THE_KEY = word("toggle.use");

    private final VolumeMixer mod;

    public SoundMenu(VolumeMixer mod) {
        this.mod = mod;
    }

    static Text word(String key, Object... args) {
        return Text.of(VolumeMixer.MOD_ID + '.' + key, args);
    }

    @Override public String id() { return VolumeMixer.MOD_ID; }

    @Override public Text name() { return word("name"); }

    @Override public boolean isOn() { return mod.config().enabled; }

    @Override public void turn(boolean on) { mod.store().edit(config -> config.withEnabled(on)); }

    @Override public Pages pages(Menu menu) { return new SoundPages(mod, menu); }

    @Override public Map<Text, String> keys() { return Collections.singletonMap(USE_OF_THE_KEY, toggleKey(mod).get()); }

    static Value<String> toggleKey(VolumeMixer mod) {
        return mod.store().part(SoundMenu::toggleKey, (config, key) -> {
            String name = key == null ? Config.NO_KEY : Keys.nameOf(key);
            return name == null ? config : config.withToggleKey(name);
        });
    }

    private static String toggleKey(Config config) {
        Keys.Key key = Keys.byName(config.toggleKey);
        return key == null ? null : key.minecraftName;
    }
}
