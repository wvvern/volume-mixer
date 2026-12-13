// From settings-ui (Apache License 2.0), renamed by its sync tool. Do not edit: the next sync replaces this file.
package dev.volumemixer.settingsui.internal.menu;

import dev.volumemixer.settingsui.api.Button;
import dev.volumemixer.settingsui.api.Menu;
import dev.volumemixer.settingsui.api.Page;
import dev.volumemixer.settingsui.api.Pages;
import dev.volumemixer.settingsui.api.Place;
import dev.volumemixer.settingsui.api.Row;
import dev.volumemixer.settingsui.api.Settings;
import dev.volumemixer.settingsui.api.Store;
import dev.volumemixer.settingsui.api.Text;
import dev.volumemixer.settingsui.api.Value;
import dev.volumemixer.settingsui.internal.meet.Meeting;
import dev.volumemixer.settingsui.internal.page.RowData;
import dev.volumemixer.settingsui.internal.theme.Look;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The home page with the installed mods, and the page Theme with the look and the key of the menu. */
final class HomePages implements Pages, Settings<HomePages.Home> {
    private static final int OPAQUE = 0xFF000000, RGB = 0xFFFFFF;
    private static final List<Preset> PRESETS = Arrays.asList(
        new Preset("volumemixer.ui.theme.default", Look.DEFAULT.ground, Look.DEFAULT.accent),
        new Preset("volumemixer.ui.theme.black", 0x000000, 0x4D8EFF),
        new Preset("volumemixer.ui.theme.gray", 0x1C1C1C, 0xC8C8C8),
        new Preset("volumemixer.ui.theme.brown", 0x1C1713, 0xE0A050),
        new Preset("volumemixer.ui.theme.light", 0xF2F4F7, 0x1F5FCC));

    private static final class Preset {
        final String name;
        final int ground, accent;

        Preset(String name, int ground, int accent) {
            this.name = name;
            this.ground = ground;
            this.accent = accent;
        }

        boolean is(Look look) { return look.ground == ground && look.accent == accent; }
    }

    /** Everything that these two pages change. */
    static final class Home {
        final Look look;
        final String key;
        /** Without the mods that cannot tell. */
        final Map<String, Boolean> on;

        Home(Look look, String key, Map<String, Boolean> on) {
            this.look = look;
            this.key = key;
            this.on = on;
        }

        Home withLook(Look next) { return new Home(next, key, on); }

        Home withKey(String next) { return new Home(look, next, on); }

        Home with(String mod, boolean isOn) {
            Map<String, Boolean> next = new HashMap<>(on);
            next.put(mod, isOn);
            return new Home(look, key, next);
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Home)) return false;
            Home home = (Home) other;
            return home.look.equals(look) && Objects.equals(home.key, key) && home.on.equals(on);
        }

        @Override public int hashCode() { return Objects.hash(look, key, on); }
    }

    private final Host host;
    private final Store<Home> store = Store.of(this);
    private Menu menu;

    HomePages(Host host) {
        this.host = host;
    }

    Pages in(Menu open) {
        menu = open;
        return this;
    }

    // ---- settings

    @Override
    public Home now() {
        Map<String, Boolean> on = new HashMap<>();
        for (Meeting.Mod mod : host.meeting.mods()) {
            Boolean isOn = mod.isOn();
            if (isOn != null) on.put(mod.id, isOn);
        }
        return new Home(host.looks.now(), host.game.menuKey(), on);
    }

    @Override
    public void show(Home next) {
        Home now = now();
        host.looks.show(next.look);
        if (!Objects.equals(now.key, next.key)) host.game.setMenuKey(next.key);
        for (Meeting.Mod mod : host.meeting.mods()) {
            Boolean is = now.on.get(mod.id), wanted = next.on.get(mod.id);
            if (is != null && wanted != null && !is.equals(wanted) && !mod.turn(wanted)) failed(mod);
        }
    }

    private void failed(Meeting.Mod mod) { ((MenuView) menu).notice(Text.of("volumemixer.ui.mod_failed", mod.name), true); }

    @Override public boolean keep() { return host.looks.keep(); }

    // ---- pages

    @Override public Store<?> store() { return store; }

    @Override public List<Place> places() { return Collections.emptyList(); }

    @Override
    public Page page(List<String> path) {
        return path.isEmpty() ? home() : path.equals(Collections.singletonList("theme")) ? theme() : null;
    }

    private Page home() {
        Page page = Page.of();
        for (Meeting.Mod mod : host.meeting.mods()) {
            Value<Boolean> on = store.part(home -> home.on.get(mod.id), (home, isOn) -> home.with(mod.id, isOn));
            page.add(RowData.mod(mod.id, Text.data(mod.name), on.get() == null ? null : on, () -> {
                if (!mod.open(host.meeting::openHome)) failed(mod);
            }));
        }
        return page.button(Button.of(Text.of("volumemixer.ui.theme"), () -> menu.go("theme")));
    }

    private Page theme() {
        Value<Look> look = store.<Look>part(home -> home.look, Home::withLook).withBase(() -> Look.DEFAULT);
        // A ready theme is no change of its two colors.
        boolean isReady = preset(look.get()) != null;
        Value<Preset> preset = look.part(HomePages::preset, (now, next) -> now.withColors(next.ground, next.accent));
        Value<Integer> accent = look.part(now -> OPAQUE | now.accent, (now, argb) -> now.withColors(now.ground, argb & RGB));
        Value<Integer> ground = look.part(now -> OPAQUE | now.ground, (now, argb) -> now.withColors(argb & RGB, now.accent));
        Value<Integer> opacity = look.part(now -> now.opacity, Look::withOpacity);
        Row ready = Row.choice(Text.of("volumemixer.ui.theme"), withoutBase(preset), PRESETS, each -> Text.of(each.name));
        return Page.of(
            ready,
            Row.color(Text.of("volumemixer.ui.accent"), isReady ? withoutBase(accent) : accent),
            Row.color(Text.of("volumemixer.ui.background"), isReady ? withoutBase(ground) : ground),
            Row.slider(Text.of("volumemixer.ui.opacity"), opacity, Look.MIN_OPACITY, Look.MAX_OPACITY).shown(Text::percent),
            Row.key(Text.of("volumemixer.ui.key"), null, store.part(home -> home.key, Home::withKey)).section()
        ).back();
    }

    private static Preset preset(Look look) {
        for (Preset each : PRESETS) if (each.is(look)) return each;
        return null;
    }

    private static <T> Value<T> withoutBase(Value<T> value) { return value.withBase(() -> null); }
}
