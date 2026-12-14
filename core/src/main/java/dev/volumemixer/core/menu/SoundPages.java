package dev.volumemixer.core.menu;

import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.SoundSets;
import dev.volumemixer.core.sounds.Catalog;
import dev.volumemixer.core.sounds.Mix;
import dev.volumemixer.settingsui.api.Block;
import dev.volumemixer.settingsui.api.Button;
import dev.volumemixer.settingsui.api.Control;
import dev.volumemixer.settingsui.api.Icon;
import dev.volumemixer.settingsui.api.Page;
import dev.volumemixer.settingsui.api.Pages;
import dev.volumemixer.settingsui.api.Place;
import dev.volumemixer.settingsui.api.Row;
import dev.volumemixer.settingsui.api.Store;
import dev.volumemixer.settingsui.api.Text;
import dev.volumemixer.settingsui.api.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

final class SoundPages implements Pages {
    private static final String MAIN = "main", RECENT = "recent", ALL = "all", KEYS = "keys";
    private static final Map<String, Icon> ICONS = new HashMap<String, Icon>();

    static {
        ICONS.put("#page.blocks", Icon.BOX);
        ICONS.put("#page.mobs", Icon.GHOST);
        ICONS.put("#page.items", Icon.SWORD);
        ICONS.put("#page.music", Icon.MUSIC);
        ICONS.put("#page.ambience", Icon.CLOUD);
        ICONS.put("#page.other", Icon.BELL);
    }

    private final VolumeMixer mod;
    private final Map<String, Mute> mutes;
    private final Catalog catalog;
    // No row moves under the pointer while the menu is open.
    private final List<String> heard;
    private final Value<String> search = Value.of("");
    private final Random random = new Random();
    private String foundFor;
    private List<String> found;
    // A sound, or the family that a sound was played of.
    private String previewed;

    SoundPages(VolumeMixer mod, Map<String, Mute> mutes) {
        this.mod = mod;
        this.mutes = mutes;
        this.catalog = new Catalog(mod.platform().soundIds(), mod.platform()::subtitle);
        this.heard = mod.recentlyHeard().newestFirst();
    }

    private static Text word(String key) { return SoundMenu.word(key); }

    // "set.footsteps" for "#footsteps".
    private static Text nameOfSet(String set) { return word("set." + set.substring(1)); }

    @Override public Store<?> store() { return mod.store(); }

    @Override
    public List<Place> places() {
        return Arrays.asList(Place.of(word(MAIN), Icon.SLIDERS, MAIN), Place.of(word(RECENT), Icon.CLOCK, RECENT),
                Place.of(word(ALL), Icon.LIST, ALL), Place.of(word(KEYS), Icon.KEYBOARD, KEYS).gap());
    }

    @Override
    public Page page(List<String> path) {
        switch (path.get(0)) {
            case MAIN:
                return main();
            case RECENT:
                return Page.of(sounds(heard, "nothing_heard")).bottom();
            case ALL:
                return Page.of(sounds(found(), "nothing_found")).top(Block.bar(Control.search(word("search"), search))).bottom();
            case KEYS:
                return Page.of(Block.card(Row.of(word("toggle"), Control.key(SoundMenu.USE_OF_THE_KEY, SoundMenu.toggleKey(mod)))));
            default:
                return null;
        }
    }

    private Page main() {
        List<Block> kinds = new ArrayList<Block>();
        for (String kind : SoundSets.KINDS) {
            List<Row> families = new ArrayList<Row>();
            for (String family : SoundSets.families(kind)) families.add(row(family, nameOfSet(family), play(family, catalog.sounds(family))));
            kinds.add(Block.card(row(kind, nameOfSet(kind)).icon(ICONS.get(kind)).inside(families.toArray(new Row[0]))));
        }
        return Page.of(kinds);
    }

    private List<String> found() {
        if (!search.get().equals(foundFor)) {
            foundFor = search.get();
            found = catalog.find(foundFor);
        }
        return found;
    }

    private Block sounds(List<String> sounds, String without) {
        return sounds.isEmpty() ? Block.empty(word(without)) : Block.rows(sounds.size(), index -> sound(sounds.get(index)));
    }

    private Row sound(String sound) {
        return row(sound, Text.data(catalog.name(sound)), play(sound, catalog.sounds(sound))).detail(sound);
    }

    private Row row(String key, Text name, Button... play) {
        Level level = mix().level(key);
        boolean silent = gain(level) == 0;
        Button mute = silent ? Button.of(word("unmute"), () -> set(unmuted(key, level))).small(Icon.MUTE).red()
                : Button.of(word("mute"), () -> set(muted(key))).small(Icon.VOLUME);
        List<Control> controls = new ArrayList<Control>(Arrays.asList(Control.slider(volume(key), 0, Level.MAX, Text::percent), mute));
        controls.addAll(Arrays.asList(play));
        Row row = Row.of(name, controls.toArray(new Control[0])).id(key);
        return silent ? row.quiet() : row;
    }

    private static int gain(Level level) { return level.muted ? 0 : level.volume; }

    private Value<Integer> volume(String key) {
        return new Value<Integer>() {
            @Override public Integer get() { return gain(mix().level(key)); }

            @Override public void set(Integer next) { SoundPages.this.set(mix().volume(key, next)); }

            @Override public Integer base() { return gain(mix().levelAround(key)); }
        };
    }

    // One of the sounds that are not silent. A second click ends it, because a song is long.
    private Button play(String key, List<String> sounds) {
        if (key.equals(previewed) && mod.platform().previewing()) return Button.of(word("stop"), () -> preview(null, null)).small(Icon.PLAY);
        boolean silent = sounds.isEmpty() || gain(mix().level(key)) == 0;
        return Button.of(word("play"), silent ? null : () -> preview(key, any(sounds))).small(Icon.PLAY);
    }

    private String any(List<String> sounds) {
        List<String> playing = new ArrayList<String>();
        for (String sound : sounds) if (mod.gainOf(sound) > 0) playing.add(sound);
        return playing.isEmpty() ? null : playing.get(random.nextInt(playing.size()));
    }

    private void preview(String key, String sound) {
        previewed = key;
        mod.platform().preview(sound);
    }

    private Levels muted(String key) {
        Levels now = mod.config().levels, next = mix().muted(key, true);
        mutes.put(key, new Mute(now, next));
        return next;
    }

    // Without a change in between, all is as before the mute, also the sounds that played although the row was muted.
    private Levels unmuted(String key, Level level) {
        Mute last = mutes.get(key);
        if (last != null && mod.config().levels.equals(last.after)) return last.before;
        return level.volume == 0 ? mix().volume(key, Level.MAX) : mix().muted(key, false);
    }

    static final class Mute {
        final Levels before, after;

        Mute(Levels before, Levels after) {
            this.before = before;
            this.after = after;
        }
    }

    private Mix mix() { return new Mix(catalog, mod.config().levels); }

    private void set(Levels levels) { mod.store().edit(config -> config.withLevels(levels)); }
}
