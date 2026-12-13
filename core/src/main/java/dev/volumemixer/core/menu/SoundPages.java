package dev.volumemixer.core.menu;

import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.core.config.SoundSets;
import dev.volumemixer.core.sounds.Catalog;
import dev.volumemixer.core.sounds.Mix;
import dev.volumemixer.settingsui.api.Menu;
import dev.volumemixer.settingsui.api.Page;
import dev.volumemixer.settingsui.api.Pages;
import dev.volumemixer.settingsui.api.Place;
import dev.volumemixer.settingsui.api.Row;
import dev.volumemixer.settingsui.api.Store;
import dev.volumemixer.settingsui.api.Text;
import dev.volumemixer.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

final class SoundPages implements Pages {
    private static final String MAIN = "main", RECENT = "recent", ALL = "all", KEYS = "keys", FILTER = "filter", RESULTS = "results";
    private static final String PAGE_MARK = "#page.", FAMILY_MARK = "#";

    private final VolumeMixer mod;
    private final Menu menu;
    private final Catalog catalog;
    // No row moves under the pointer while the menu is open.
    private final List<String> heard;
    private final Value<String> filter = Value.of("");
    private final Set<String> openGroups = new HashSet<String>();
    private String foundFor = "";
    private List<String> found = Collections.emptyList();
    private String previewed;
    private final Map<List<String>, Mute> mutes;
    // A row of the page Changes stays after the player used it there, also when its entry is gone, until the next change.
    private String usedChange;

    SoundPages(VolumeMixer mod, Menu menu, Map<List<String>, Mute> mutes) {
        this.mod = mod;
        this.menu = menu;
        this.mutes = mutes;
        this.catalog = new Catalog(mod.platform().soundIds(), mod.platform()::subtitle);
        this.heard = mod.recentlyHeard().newestFirst();
    }

    private static Text word(String key, Object... args) { return SoundMenu.word(key, args); }

    private static String withoutMark(String page) { return page.substring(PAGE_MARK.length()); }

    @Override public Store<?> store() { return mod.store(); }

    @Override
    public List<Place> places() {
        List<Place> places = new ArrayList<Place>();
        for (String place : new String[]{MAIN, RECENT, ALL}) places.add(Place.of(word(place), place));
        places.add(Place.changes().gap());
        places.add(Place.of(word(KEYS), KEYS));
        return places;
    }

    @Override
    public Page page(List<String> path) {
        switch (path.get(0)) {
            case MAIN:
                return main();
            case RECENT:
                return heard.isEmpty() ? Page.of(Row.note(word("no_sound"))) : Page.of(list(heard));
            case ALL:
                return all();
            case KEYS:
                return Page.of(Row.key(word("toggle"), SoundMenu.USE_OF_THE_KEY, SoundMenu.toggleKey(mod)));
            default:
                return null;
        }
    }

    private Page main() {
        Page page = Page.of(row(SoundId.ALL));
        for (String family : SoundSets.FAMILIES) {
            Row row = row(family);
            page.add(family.equals(SoundSets.FAMILIES.get(0)) ? row.section() : row);
        }
        return page;
    }

    private Page all() {
        Row field = Row.filter(word("filter"), filter).id(FILTER);
        if (!filter.get().trim().isEmpty()) return results(field, find(filter.get()));
        List<Catalog.Row> rows = catalog.rows(openGroups);
        return Page.of(field, Row.list(rows.size(), index -> {
            Catalog.Row at = rows.get(index);
            Text name = SoundSets.isSet(at.key) ? word("page." + withoutMark(at.key)) : Text.data(at.name);
            Row row = row(at.key, name, false).depth(at.depth);
            return at.folds ? row.opens(at.open, () -> fold(at.key)) : row;
        }));
    }

    private List<String> find(String text) {
        if (!text.equals(foundFor)) {
            found = catalog.find(text);
            foundFor = text;
        }
        return found;
    }

    private Page results(Row field, List<String> sounds) {
        if (sounds.isEmpty()) return Page.of(field, Row.note(word("no_sound")));
        Page page = Page.of(field.enter(() -> menu.start(sounds.size() > 1 ? RESULTS : sounds.get(0))));
        if (sounds.size() > 1) page.add(level(word("results", sounds.size()), sounds, null).id(RESULTS));
        return page.add(list(sounds).section());
    }

    private Row list(List<String> sounds) {
        return Row.list(sounds.size(), index -> row(sounds.get(index)));
    }

    private void fold(String group) {
        if (!openGroups.remove(group)) openGroups.add(group);
    }

    private Text name(String key) {
        if (key.equals(SoundId.ALL)) return word("all_sounds");
        if (SoundSets.FAMILIES.contains(key)) return word("family." + key.substring(FAMILY_MARK.length()));
        if (SoundSets.PAGES.contains(key)) return word("all." + withoutMark(key));
        return Text.data(SoundSets.isSet(key) ? key : catalog.name(key));
    }

    private Row row(String key) { return row(key, name(key), false); }

    private Row row(String key, Text name, boolean amongChanges) {
        Row row = level(name, Collections.singletonList(key), amongChanges ? key : null).id(key);
        if (SoundSets.isSet(key) || key.equals(SoundId.ALL)) return row;
        row.detail(key);
        if (SoundId.isGroup(key) || !catalog.has(key)) return row;
        boolean plays = key.equals(previewed) && mod.platform().previewing();
        return plays || mod.gainOf(key) > 0 ? row.action(word(plays ? "stop" : "play"), plays, () -> preview(plays ? null : key)) : row;
    }

    private void preview(String sound) {
        previewed = sound;
        mod.platform().preview(sound);
    }

    private Row level(Text name, List<String> keys, String usedChange) {
        Mix.State state = keys.size() == 1 ? mix().state(keys.get(0)) : mix().state(keys);
        Value<Integer> volume = value(() -> state.level.volume, next -> mix().volume(keys, next), usedChange);
        Value<Boolean> muted = value(() -> state.level.muted, next -> muted(keys, next), usedChange);
        return Row.slider(name, volume, 0, 100).shown(Text::percent).mixed(state.mixed).mute(muted)
                .changed(state.changed, () -> set(mix().reset(keys), null));
    }

    // Without a change in between, the click after a mute gives back all that was before it: the sounds that played although the row
    // was muted, and which results of a filter were muted.
    private Levels muted(List<String> keys, boolean muted) {
        Levels now = mod.config().levels;
        Mute last = mutes.get(keys);
        if (!muted && last != null && now.equals(last.after)) return last.before;
        Levels next = mix().muted(keys, muted);
        if (muted) mutes.put(keys, new Mute(now, next));
        return next;
    }

    static final class Mute {
        final Levels before, after;

        Mute(Levels before, Levels after) {
            this.before = before;
            this.after = after;
        }
    }

    private Mix mix() { return new Mix(catalog, mod.config().levels); }

    private <T> Value<T> value(Supplier<T> get, Function<T, Levels> change, String usedChange) {
        return new Value<T>() {
            @Override public T get() { return get.get(); }

            @Override public void set(T next) { SoundPages.this.set(change.apply(next), usedChange); }
        };
    }

    private void set(Levels levels, String usedChange) {
        this.usedChange = usedChange;
        mod.store().edit(config -> config.withLevels(levels));
    }

    @Override
    public List<Row> changes(List<Row> all) {
        List<String> keys = mix().changes();
        if (usedChange != null && !keys.contains(usedChange)) keys.add(usedChange);
        List<Row> rows = new ArrayList<Row>();
        for (String key : keys) rows.add(row(key, name(key), true));
        return rows;
    }
}
