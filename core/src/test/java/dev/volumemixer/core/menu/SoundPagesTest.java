package dev.volumemixer.core.menu;

import dev.volumemixer.core.RecordingPlatform;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Json;
import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.SoundSets;
import dev.volumemixer.settingsui.testing.TestMenu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundPagesTest {
    private static final String CAVE = "ambient.cave", WOOL = "block.wool.step", STONE = "block.stone.step", NOTE = "block.note_block.harp",
            BLOCKS = "#page.blocks", FOOTSTEPS = "#footsteps", ARROW = "/inside", SLIDER = "/0", MUTE = "/1", PLAY = "/2";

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
        menu = at(1280, 720);
    }

    private TestMenu at(int width, int height) { return new TestMenu(folder, width, height, 1, new SoundMenu(mod)); }

    private void show(String... path) { menu.open(VolumeMixer.MOD_ID, path); }

    private void search(String text) {
        show("all");
        menu.click("volumemixer.search/0").keys("ctrl a").type(text);
    }

    private boolean has(String part) { return menu.menu().middleOf(part) != null; }

    private String words(String part) { return menu.menu().parts().get(part); }

    private void slide(String key, int volume) {
        menu.click(key + SLIDER);
        Matcher now = Pattern.compile("(\\d+)%$").matcher(words(key + SLIDER));
        assertTrue(now.find());
        int steps = volume - Integer.parseInt(now.group(1));
        for (int i = 0; i < Math.abs(steps); i++) menu.keys(steps > 0 ? "right" : "left");
    }

    private Level level(String sound) { return mod.config().levels.of(sound); }

    private int volume(String sound) { return level(sound).volume; }

    private void openKind(String kind) {
        show("main");
        if (!has(SoundSets.families(kind).get(0) + SLIDER)) menu.click(kind + ARROW);
    }

    @Test
    void aKindOpensToItsFamilies() {
        show("main");
        for (String kind : SoundSets.KINDS) {
            assertTrue(has(kind + SLIDER) && !has(SoundSets.families(kind).get(0) + SLIDER), kind);
            assertFalse(has(kind + PLAY), kind);
        }
        menu.click(BLOCKS + ARROW);
        assertTrue(has(FOOTSTEPS + PLAY));
        menu.click(BLOCKS);
        assertFalse(has(FOOTSTEPS + PLAY));
    }

    @Test
    void everySetHasAName() {
        Map<?, ?> words = Json.resource(SoundMenu.class, "/assets/volumemixer/lang/en_us.json");
        for (String kind : SoundSets.KINDS) {
            assertTrue(words.containsKey("volumemixer.set." + kind.substring(1)), kind);
            for (String family : SoundSets.families(kind)) assertTrue(words.containsKey("volumemixer.set." + family.substring(1)), family);
        }
    }

    @Test
    void aFamilyIsOneSettingAndKeepsOwnLevels() {
        search("wool step");
        slide(WOOL, 70);
        openKind(BLOCKS);
        slide(FOOTSTEPS, 30);
        assertEquals(30, volume(STONE));
        assertEquals(70, volume(WOOL));
        menu.click(FOOTSTEPS + MUTE);
        assertEquals("Footsteps, slider, 0%", words(FOOTSTEPS + SLIDER));
        assertTrue(level(STONE).muted && level(WOOL).muted);
        menu.click(FOOTSTEPS + MUTE);
        assertEquals("Footsteps, slider, 30%", words(FOOTSTEPS + SLIDER));
        assertEquals(70, volume(WOOL));
        assertFalse(level(WOOL).muted);
    }

    @Test
    void aFamilyFollowsItsKindUntilItHasItsOwnLevel() {
        openKind(BLOCKS);
        slide(BLOCKS, 60);
        assertEquals("Footsteps, slider, 60%", words(FOOTSTEPS + SLIDER));
        menu.click(BLOCKS + MUTE);
        assertEquals("Footsteps, slider, 0%", words(FOOTSTEPS + SLIDER));
        menu.click(FOOTSTEPS + MUTE);
        assertEquals("Footsteps, slider, 60%", words(FOOTSTEPS + SLIDER));
        assertTrue(level("block.wool.break").muted);
        assertFalse(level(STONE).muted);
    }

    @Test
    void oneSoundPlaysInASilentFamily() {
        openKind(BLOCKS);
        menu.click(FOOTSTEPS + MUTE);
        search("wool step");
        menu.click(WOOL + MUTE);
        assertFalse(level(WOOL).muted);
        assertTrue(level(STONE).muted);
    }

    @Test
    void twoClicksOnTheMuteOfARowGiveBackItsExceptions() {
        openKind(BLOCKS);
        menu.click(FOOTSTEPS + MUTE);
        search("wool step");
        menu.click(WOOL + MUTE);
        Levels before = mod.config().levels;
        openKind(BLOCKS);
        menu.click(FOOTSTEPS + MUTE);
        assertTrue(level(WOOL).muted);
        menu.click(BLOCKS + MUTE).click(BLOCKS + MUTE);
        menu.click(FOOTSTEPS + MUTE);
        assertEquals(before, mod.config().levels);
    }

    @Test
    void aRowAtZeroIsMutedAndComesBackAtFull() {
        show("main");
        slide(BLOCKS, 0);
        assertEquals("Unmute, button", words(BLOCKS + MUTE));
        menu.click(BLOCKS + MUTE);
        assertEquals(100, volume(WOOL));
        assertTrue(mod.config().levels.keys().isEmpty());
    }

    @Test
    void theSearchFindsSoundsAmongAll() {
        show("all");
        assertTrue(has(CAVE + SLIDER));
        search("zombie");
        assertTrue(has("entity.zombie.hurt" + SLIDER));
        assertFalse(has(CAVE + SLIDER));
        search("nothing like this");
        assertFalse(has("entity.zombie.hurt" + SLIDER));
    }

    @Test
    void thousandsOfSoundsCostOnlyTheRowsInView() {
        String[] sounds = new String[20000];
        for (int i = 0; i < sounds.length; i++) sounds[i] = "server.sound" + i;
        mod = platform.withSounds(sounds).start();
        menu = at(1280, 720);
        show("all");
        assertTrue(menu.menu().parts().size() < 100, "parts");
        menu.wheel(99999);
        assertTrue(menu.menu().parts().size() < 100, "parts at the end");
    }

    @Test
    void aSoundPlaysUntilASecondClickOrTheEndOfTheMenu() {
        search("cave");
        menu.click(CAVE + PLAY);
        assertEquals(CAVE, platform.previewed);
        menu.click(CAVE + PLAY);
        assertNull(platform.previewed);
        menu.click(CAVE + PLAY).click("close");
        assertNull(platform.previewed);
    }

    @Test
    void aFamilyPlaysOneOfItsSoundsThatIsNotSilent() {
        search("wool step");
        menu.click(WOOL + MUTE);
        openKind(BLOCKS);
        menu.click(FOOTSTEPS + PLAY);
        assertEquals(STONE, platform.previewed);
    }

    @Test
    void aSilentSoundDoesNotPlay() {
        search("cave");
        menu.click(CAVE + MUTE).click(CAVE + PLAY);
        assertNull(platform.previewed);
    }

    @Test
    void recentKeepsItsOrderWhileItIsOpen() {
        show("recent");
        assertFalse(has(CAVE + SLIDER));
        RecordingPlatform.hear(mod, CAVE, WOOL);
        show("recent");
        float[] wool = menu.menu().middleOf(WOOL + SLIDER);
        assertTrue(wool[1] < menu.menu().middleOf(CAVE + SLIDER)[1]);
        RecordingPlatform.hear(mod, STONE, CAVE);
        menu.tick().tick();
        assertEquals(wool[1], menu.menu().middleOf(WOOL + SLIDER)[1]);
        assertFalse(has(STONE + SLIDER));
    }

    @Test
    void undoTakesEachChangeBack() {
        show("main");
        slide(BLOCKS, 50);
        menu.click("#page.mobs" + MUTE).click("undo");
        assertFalse(level("entity.zombie.hurt").muted);
        while (!mod.config().levels.keys().isEmpty()) menu.click("undo");
        assertEquals(100, volume(WOOL));
    }

    @Test
    void theKeyForOnAndOffIsChosenAndTakenAway() {
        show("keys");
        menu.click("volumemixer.toggle/0").keys("f6");
        assertEquals("F6", mod.config().toggleKey);
        menu.click("volumemixer.toggle/0").keys("escape");
        assertEquals("NONE", mod.config().toggleKey);
    }

    @Test
    void aFailedSaveIsToldAndTheNextChangeSavesBoth() throws IOException {
        Path home = folder.resolve("volumemixer"), away = folder.resolve("away");
        Files.move(home, away);
        Files.write(home, new byte[0]);
        show("main");
        menu.click(BLOCKS + MUTE);
        assertFalse(mod.store().get().levels.keys().isEmpty());
        assertTrue(mod.unsaved());
        Files.delete(home);
        Files.move(away, home);
        menu.click("#page.mobs" + MUTE);
        assertFalse(mod.unsaved());
        assertEquals(mod.config(), new RecordingPlatform(folder.toFile()).start().config());
    }

    @ParameterizedTest
    @CsvSource({"640,480", "854,480", "1280,720", "1920,1080"})
    void allFits(int width, int height) throws IOException {
        Set<String> problems = new TreeSet<String>();
        menu = at(width, height);
        show("recent");
        check("recent-empty", width, problems);
        RecordingPlatform.hear(mod, CAVE, WOOL, "lamps:lamp.hum");
        openKind(BLOCKS);
        menu.click(FOOTSTEPS + MUTE);
        check("main", width, problems);
        for (String page : new String[]{"recent", "all", "keys"}) {
            show(page);
            check(page, width, problems);
        }
        search("none of these");
        check("nothing-found", width, problems);
        assertEquals(Collections.emptySet(), problems);
        assertEquals(Collections.emptyList(), menu.log);
    }

    private void check(String name, int width, Set<String> problems) throws IOException {
        menu.time += 200;
        menu.move(-1, -1).save(name + "-" + width);
        for (int i = 0; i < 4; i++) {
            for (String overlap : menu.menu().overlaps()) problems.add(name + ": " + overlap);
            for (String cut : menu.menu().cuts()) problems.add(name + ": cut: " + cut);
            menu.wheel(6);
        }
        menu.wheel(-9999);
    }
}
