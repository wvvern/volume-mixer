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
import dev.volumemixer.settingsui.internal.theme.Preset;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The home page with the installed mods, and the page Theme with the look and the key of the menu. */
final class HomePages implements Pages, Settings<HomePages.Home> {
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
        int most = ((MenuView) menu).mostScale();
        Value<Preset> theme = look.part(now -> Preset.of(now.theme), (now, next) -> now.withTheme(next.name));
        Value<Integer> scale = look.part(now -> Math.min(most, now.scale), Look::withScale);
        return Page.of(
            Row.dropdown(Text.of("volumemixer.ui.theme"), theme.withBase(() -> null), Preset.ALL, each -> Text.data(each.name)),
            Row.slider(Text.of("volumemixer.ui.scale"), scale, 0, most).shown(pixels -> pixels == 0 ? Text.of("volumemixer.ui.auto") : Text.number(pixels)),
            Row.slider(Text.of("volumemixer.ui.opacity"), look.part(now -> now.opacity, Look::withOpacity), Look.MIN_OPACITY, Look.MAX_OPACITY)
                .shown(Text::percent),
            Row.key(Text.of("volumemixer.ui.key"), null, store.part(home -> home.key, Home::withKey))).back();
    }
}
