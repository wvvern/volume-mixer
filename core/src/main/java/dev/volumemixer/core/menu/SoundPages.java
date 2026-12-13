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
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

final class SoundPages implements Pages {
    private static final String MAIN = "main", RECENT = "recent", ALL = "all", KEYS = "keys", FILTER = "filter", RESULTS = "results";
    private static final String PAGE_MARK = "#page.", FAMILY_MARK = "#";
    private static final Set<String> PAGES_WITHOUT_A_ROW_FOR_ALL = new HashSet<String>(Arrays.asList("#page.music", SoundSets.OTHER));
    private static final Set<String> DISCS = new HashSet<String>(Arrays.asList("music_disc.*", "record.*", "records.*"));

    private final VolumeMixer mod;
    private final Menu menu;
    private final Catalog catalog;
    // No row moves under the pointer while the menu is open.
    private final List<String> heard;
    private final Map<String, Value<String>> filters = new HashMap<String, Value<String>>();
    private final Set<String> openGroups = new HashSet<String>();
    private String foundFor = "";
    private List<String> found = Collections.emptyList();
    private String previewed;
    // A row of the page Changes stays while the player uses it, also when its entry is gone.
    private String usedChange;

    SoundPages(VolumeMixer mod, Menu menu) {
        this.mod = mod;
        this.menu = menu;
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
        for (String page : SoundSets.PAGES) {
            Place place = Place.of(word("page." + withoutMark(page)), withoutMark(page));
            places.add(page.equals(SoundSets.PAGES.get(0)) ? place.gap() : place);
        }
        places.add(Place.changes().gap());
        places.add(Place.of(word(KEYS), KEYS));
        return places;
    }

    @Override
    public Page page(List<String> path) {
        String place = path.get(0);
        switch (place) {
            case MAIN:
                return main();
            case RECENT:
                return heard.isEmpty() ? Page.of(Row.note(word("no_sound"))) : Page.of(list(heard));
            case ALL:
                return sounds(place, SoundId.ALL);
            case KEYS:
                return Page.of(Row.key(word("toggle"), SoundMenu.USE_OF_THE_KEY, SoundMenu.toggleKey(mod)));
            default:
                return SoundSets.PAGES.contains(PAGE_MARK + place) ? sounds(place, PAGE_MARK + place) : null;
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

    private Page sounds(String place, String set) {
        Value<String> filter = filters.computeIfAbsent(place, any -> Value.of(""));
        Row field = Row.filter(word("filter"), filter).id(FILTER);
        if (!filter.get().trim().isEmpty()) return results(field, find(filter.get()));
        Page page = Page.of(field);
        if (!set.equals(SoundId.ALL) && !PAGES_WITHOUT_A_ROW_FOR_ALL.contains(set)) page.add(row(set));
        // Music, discs and mods begin a part of the page.
        List<Catalog.Row> part = new ArrayList<Catalog.Row>();
        boolean mods = false;
        for (Catalog.Row row : catalog.rows(set, openGroups)) {
            boolean ofMod = row.key.indexOf(':') >= 0;
            if ((row.heads || ofMod && !mods) && !part.isEmpty()) {
                page.add(tree(part));
                part = new ArrayList<Catalog.Row>();
            }
            mods = ofMod;
            part.add(row);
        }
        return part.isEmpty() ? page : page.add(tree(part));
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
        if (sounds.size() > 1) page.add(level(word("results", sounds.size()), sounds).id(RESULTS));
        return page.add(list(sounds).section());
    }

    private Row list(List<String> sounds) {
        return Row.list(sounds.size(), index -> row(sounds.get(index)));
    }

    private Row tree(List<Catalog.Row> rows) {
        return Row.list(rows.size(), index -> {
            Catalog.Row at = rows.get(index);
            Row row = row(at.key, at.heads ? name(at.key) : Text.data(at.name)).depth(at.depth);
            return at.folds ? row.opens(at.open, () -> fold(at.key)) : row;
        }).section();
    }

    private void fold(String group) {
        if (!openGroups.remove(group)) openGroups.add(group);
    }

    private Text name(String key) {
        if (key.equals(SoundId.ALL)) return word("all_sounds");
        if (key.equals("music.*")) return word("all.music");
        if (DISCS.contains(key)) return word("all.discs");
        if (SoundSets.FAMILIES.contains(key)) return word("family." + key.substring(FAMILY_MARK.length()));
        if (PAGES_WITHOUT_A_ROW_FOR_ALL.contains(key)) return word("page." + withoutMark(key));
        if (SoundSets.PAGES.contains(key)) return word("all." + withoutMark(key));
        return Text.data(SoundSets.isSet(key) ? key : catalog.name(key));
    }

    private Row row(String key) { return row(key, name(key)); }

    private Row row(String key, Text name) {
        Row row = level(name, Collections.singletonList(key)).id(key);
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

    private Row level(Text name, List<String> keys) {
        Mix.State state = mix().state(keys);
        Value<Integer> volume = value(() -> state.level.volume, next -> mix().volume(keys, next), keys);
        Value<Boolean> muted = value(() -> state.level.muted, next -> mix().muted(keys, next), keys);
        return Row.slider(name, volume, 0, 100).shown(Text::percent).mixed(state.mixed).mute(muted)
                .changed(state.changed, () -> set(mix().reset(keys), null));
    }

    private Mix mix() { return new Mix(catalog, mod.config().levels); }

    private <T> Value<T> value(Supplier<T> get, Function<T, Levels> change, Collection<String> keys) {
        return new Value<T>() {
            @Override public T get() { return get.get(); }

            @Override public void set(T next) { SoundPages.this.set(change.apply(next), keys.iterator().next()); }
        };
    }

    private void set(Levels levels, String key) {
        usedChange = key != null && mod.config().levels.has(key) ? key : null;
        mod.store().edit(config -> config.withLevels(levels));
    }

    @Override
    public List<Row> changes(List<Row> all) {
        List<String> keys = mix().changes();
        if (usedChange != null && !keys.contains(usedChange)) keys.add(usedChange);
        List<Row> rows = new ArrayList<Row>();
        if (!keys.isEmpty()) rows.add(Row.heading(word("sounds")));
        for (String key : keys) rows.add(row(key));
        return rows;
    }
}
