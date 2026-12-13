package dev.volumemixer.core.menu;

import dev.volumemixer.core.RecordingPlatform;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.TestLevels;
import dev.volumemixer.settingsui.testing.TestMenu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundPagesTest {
    private static final String CAVE = "ambient.cave", WOOL = "block.wool.step", STONE = "block.stone.step", NOTE = "block.note_block.harp";
    private static final List<String> PAGES = Arrays.asList("main", "recent", "all", "keys");

    @TempDir Path folder;
    private RecordingPlatform platform;
    private VolumeMixer mod;
    private TestMenu menu;

    @BeforeEach
    void open() {
        platform = new RecordingPlatform(folder.toFile()).withSounds(CAVE, WOOL, STONE, "block.wool.break", "block.stone.break", NOTE,
                "entity.zombie.ambient", "entity.zombie.hurt", "entity.zombie.step", "entity.cow.ambient", "entity.cow.hurt",
                "item.bucket.fill", "music.game", "music.menu", "music_disc.13", "ui.button.click", "lamps:lamp.hum", "weather.rain");
        mod = platform.start();
        menu = at(480, 270);
    }

    private TestMenu at(int width, int height) { return new TestMenu(folder, width, height, 1, new SoundMenu(mod)); }

    private void show(String... path) { menu.open(VolumeMixer.MOD_ID, path); }

    private boolean has(String part) { return menu.menu().middleOf(part) != null; }

    private void typeVolume(String row, int volume) { menu.click(row + "#n").keys("ctrl a").type("" + volume).keys("enter"); }

    private Level level(String sound) { return mod.config().levels.of(sound); }

    private int volume(String sound) { return level(sound).volume; }

    @Test
    void aFamilyIsOneSettingAndKeepsOwnLevels() {
        show("all");
        menu.click("filter/0").type("wool step");
        typeVolume(WOOL, 70);
        show("main");
        typeVolume("#footsteps", 30);
        assertEquals(30, volume(STONE));
        assertEquals(70, volume(WOOL));
        menu.click("#footsteps#mute");
        assertTrue(level(STONE).muted && level(WOOL).muted);
        menu.click("#footsteps#mute");
        assertEquals(70, volume(WOOL));
        assertFalse(level(WOOL).muted);
    }

    @Test
    void oneSoundPlaysInASilentFamily() {
        show("main");
        menu.click("#footsteps#mute");
        show("all");
        menu.click("filter/0").type("wool step").click(WOOL + "#mute");
        assertFalse(level(WOOL).muted);
        assertTrue(level(STONE).muted);
    }

    @Test
    void theFilterSearchesAllSounds() {
        show("all");
        menu.click("filter/0").type("zombie");
        assertTrue(has("entity.zombie.hurt#track"));
        menu.click("results#mute");
        assertTrue(level("entity.zombie.hurt").muted && level("entity.zombie.ambient").muted);
        assertFalse(level(CAVE).muted);
        menu.click("undo");
        assertFalse(level("entity.zombie.hurt").muted, "the results are one step");
        menu.click("filter/0").keys("ctrl a").type("nothing like this");
        assertFalse(has("results#track"));
    }

    @Test
    void enterInTheFilterGoesToTheResult() {
        show("all");
        menu.click("filter/0").type("zombie").keys("enter");
        assertEquals("results", menu.menu().focus());
        menu.click("filter/0").keys("ctrl a").type("bucket").keys("enter");
        assertEquals("item.bucket.fill", menu.menu().focus());
    }

    @Test
    void aPageAndAGroupOpenAndHaveTheirOwnLevel() {
        show("all");
        assertFalse(has("entity.zombie.*#track"));
        typeVolume("#page.mobs", 60);
        assertEquals(60, volume("entity.zombie.hurt"));
        menu.click("#page.mobs");
        assertFalse(has("entity.zombie.hurt#track"));
        menu.click("entity.zombie.*");
        assertTrue(has("entity.zombie.hurt#track"));
        typeVolume("entity.zombie.*", 40);
        assertEquals(40, volume("entity.zombie.hurt"));
        menu.click("entity.zombie.*");
        assertFalse(has("entity.zombie.hurt#track"));
    }

    @Test
    void aSoundPlaysUntilTheMenuCloses() {
        show("all");
        menu.click("filter/0").type("cave").click(CAVE);
        assertEquals(CAVE, platform.previewed);
        menu.click(CAVE);
        assertNull(platform.previewed);
        menu.click(CAVE).click("done");
        assertNull(platform.previewed);
    }

    @Test
    void aSilentSoundHasNoPlay() {
        show("all");
        menu.click("filter/0").type("cave").click(CAVE + "#mute");
        assertFalse(has(CAVE));
    }

    @Test
    void recentKeepsItsOrderWhileItIsOpen() {
        show("recent");
        assertFalse(has(CAVE + "#track"));
        RecordingPlatform.hear(mod, CAVE, WOOL);
        show("recent");
        float[] wool = menu.menu().middleOf(WOOL + "#track");
        assertTrue(wool[1] < menu.menu().middleOf(CAVE + "#track")[1]);
        RecordingPlatform.hear(mod, STONE, CAVE);
        menu.tick().tick();
        assertEquals(wool[1], menu.menu().middleOf(WOOL + "#track")[1]);
        assertFalse(has(STONE + "#track"));
    }

    @Test
    void theChangesAreListedAndResetAllIsOneStep() {
        show("main");
        typeVolume("*", 50);
        typeVolume("#footsteps", 20);
        menu.click("place/3");
        assertTrue(has("*#track") && has("#footsteps#track"));
        menu.click("#footsteps#word");
        assertEquals(50, volume(STONE));
        menu.click("undo");
        assertEquals(20, volume(STONE));
        menu.click("place/3").click("reset_all/0");
        assertEquals(100, volume(STONE));
        assertTrue(mod.config().levels.keys().isEmpty());
        menu.click("undo");
        assertEquals(20, volume(STONE));
        assertEquals(50, volume(CAVE));
    }

    @Test
    void aRowShowsItsLevelAlsoWhenAllItsSoundsHaveAnother() {
        show("main");
        for (String sound : Arrays.asList(STONE, WOOL)) mod.apply(mod.config().withLevels(TestLevels.with(mod.config().levels,
                Collections.singleton(sound), level -> level.withVolume(20))));
        typeVolume("#footsteps", 70);
        assertEquals("Footsteps, slider, 70%", menu.menu().parts().get("#footsteps#track"));
        assertEquals(20, volume(STONE));
    }

    @Test
    void aMuteOfAllResultsGivesBackWhatWasBefore() {
        show("all");
        menu.click("filter/0").type("zombie hurt").click("entity.zombie.hurt#mute");
        menu.click("filter/0").keys("ctrl a").type("zombie");
        menu.click("results#mute");
        assertTrue(level("entity.zombie.ambient").muted);
        menu.click("results#mute");
        assertFalse(level("entity.zombie.ambient").muted);
        assertTrue(level("entity.zombie.hurt").muted, "it was muted before");
    }

    @Test
    void twoClicksOnTheMuteOfAMixedRowGiveBackItsExceptions() {
        show("main");
        menu.click("#footsteps#mute");
        show("all");
        menu.click("filter/0").type("wool step").click(WOOL + "#mute");
        Levels before = mod.config().levels;
        show("main");
        menu.click("#footsteps#mute");
        assertTrue(level(WOOL).muted);
        menu.click("*#mute").click("*#mute");
        menu.click("#footsteps#mute");
        assertEquals(before, mod.config().levels);
        assertFalse(level(WOOL).muted);
        assertTrue(level(STONE).muted);
    }

    @Test
    void aRowOfChangesStaysWhileItIsUsedThere() {
        show("main");
        typeVolume("#footsteps", 50);
        typeVolume("#footsteps", 60);
        typeVolume("#footsteps", 100);
        assertTrue(mod.config().levels.keys().isEmpty());
        menu.click("place/3");
        assertFalse(has("#footsteps#track"), "nothing is changed any more");
        show("main");
        typeVolume("#footsteps", 50);
        menu.click("place/3");
        typeVolume("#footsteps", 100);
        assertTrue(has("#footsteps#track"));
        assertEquals("Changes, page, open", menu.menu().parts().get("place/3"), "the row is back at 100, so it does not count");
        show("main");
        assertEquals("Changes, page", menu.menu().parts().get("place/3"));
        typeVolume("#hits", 50);
        assertEquals("Changes 1, page", menu.menu().parts().get("place/3"));
        menu.click("place/3");
        assertFalse(has("#footsteps#track"));
    }

    @Test
    void theKeyForOnAndOffIsChosenAndTakenAway() {
        show("keys");
        menu.click("volumemixer.toggle").keys("f6");
        assertEquals("F6", mod.config().toggleKey);
        menu.click("volumemixer.toggle").keys("backspace");
        assertEquals("NONE", mod.config().toggleKey);
    }

    @Test
    void theHomePageTurnsTheModOff() {
        menu.home().click("volumemixer#on");
        assertFalse(mod.config().enabled);
    }

    @Test
    void aFailedSaveIsToldAndTheNextChangeSavesBoth() throws IOException {
        Path home = folder.resolve("volumemixer"), away = folder.resolve("away");
        Files.move(home, away);
        Files.write(home, new byte[0]);
        show("main");
        typeVolume("*", 50);
        assertFalse(mod.store().get().levels.keys().isEmpty());
        assertTrue(mod.unsaved());
        Files.delete(home);
        Files.move(away, home);
        typeVolume("#hits", 20);
        assertFalse(mod.unsaved());
        assertEquals(mod.config(), new RecordingPlatform(folder.toFile()).start().config());
    }

    @ParameterizedTest
    @CsvSource({"320,240", "427,240", "480,270", "640,360", "960,540"})
    void allFits(int width, int height) throws IOException {
        RecordingPlatform.hear(mod, CAVE, WOOL, "lamps:lamp.hum");
        menu = at(width, height);
        Set<String> problems = new TreeSet<String>();
        for (String page : PAGES) {
            show(page);
            check(page, width, problems);
        }
        show("all");
        menu.click("#page.mobs").click("entity.zombie.*");
        check("open", width, problems);
        show("main");
        typeVolume("*", 50);
        menu.click("#footsteps#mute").click("place/3");
        check("changes", width, problems);
        show("all");
        menu.click("filter/0").type("block");
        check("results", width, problems);
        menu.click("filter/0").keys("ctrl a").type("none of these");
        check("no-results", width, problems);
        assertEquals(Collections.emptySet(), problems);
        assertEquals(Collections.emptyList(), menu.log);
    }

    private void check(String name, int width, Set<String> problems) throws IOException {
        menu.move(-1, -1).save(name + "-" + width);
        for (int i = 0; i < 12; i++) {
            for (String overlap : menu.menu().overlaps()) problems.add(name + ": " + overlap);
            for (String cut : menu.menu().cuts()) problems.add(name + ": cut: " + cut);
            menu.wheel(3);
        }
        menu.wheel(-9999);
    }
}
