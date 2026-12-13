package dev.volumemixer.core.ui;

import dev.volumemixer.core.RecordingPlatform;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Config;
import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Rows of a closed tree: 0 All sounds, 1 block (anvil.use, sand.step), 2 entity (zombie: hurt, step; pig.step), 3 create:saw (start, stop).
class SettingsEditorTest {
    @TempDir
    File dir;
    private RecordingPlatform platform;
    private VolumeMixer mod;

    @BeforeEach
    void startMod() {
        platform = new RecordingPlatform(dir).withSounds("block.anvil.use", "block.sand.step", "entity.pig.step", "entity.zombie.hurt",
                "entity.zombie.step", "create:saw.start", "create:saw.stop");
        platform.subtitles.put("block.sand.step", "Footsteps");
        platform.subtitles.put("entity.pig.step", "Footsteps");
        mod = platform.start();
    }

    private EditorDriver open() {
        return EditorDriver.open(mod, 480, 270);
    }

    private Level level(String key) {
        return mod.config().levels.of(key);
    }

    private void assertOwn(String... keys) {
        assertEquals(new HashSet<String>(Arrays.asList(keys)), mod.config().levels.keys());
    }

    private void mute(String... keys) {
        Levels levels = mod.config().levels.with(Arrays.asList(keys), level -> level.withMuted(true));
        mod.apply(mod.config().withLevels(levels));
    }

    @Test
    void aGroupSliderSetsAllItsSoundsButThoseWithTheirOwnLevel() {
        mute("entity.zombie.hurt");
        EditorDriver d = open();
        d.click("entity");
        d.slide("row.2.level", 0.4f);
        assertOwn("entity.*", "entity.zombie.hurt");
        assertEquals(40, level("entity.zombie.step").volume);
        assertTrue(level("entity.zombie.hurt").muted);
        assertEquals(Level.FULL, level("block.sand.step"));
        assertEquals(3, Collections.frequency(d.texts(), "40%"), "the group and the two groups in it show the level: " + d.texts());
        assertNotNull(d.find("+1"), "and that a sound inside has its own");
    }

    @Test
    void aMuteKeepsTheVolumeAndTheSliderEndsIt() {
        EditorDriver d = open();
        d.slide("row.1.level", 0.5f);
        d.clickWidget("row.1.mute");
        assertTrue(level("block.*").muted);
        assertEquals(50, level("block.*").volume);
        d.clickWidget("row.1.mute");
        assertEquals(new HashSet<String>(Collections.singleton("block.*")), mod.config().levels.keys());
        assertFalse(level("block.*").muted);
        d.clickWidget("row.1.mute");
        d.slide("row.1.level", 0.5f);
        assertFalse(level("block.*").muted, "a click at the volume of before unmutes too");
        assertEquals(50, level("block.*").volume);
    }

    @Test
    void onlyARowWithItsOwnLevelHasAReset() {
        mute("block.*");
        EditorDriver d = open();
        assertFalse(d.hasWidget("row.2.reset"));
        d.clickWidget("row.1.reset");
        assertOwn();
        assertFalse(d.hasWidget("row.1.level.reset"));
    }

    @Test
    void theRowOfTheResultsSetsAndResetsEachFoundSound() {
        EditorDriver d = open();
        d.clickWidget("search");
        d.type("footsteps");
        assertNotNull(d.find("All 2 results"), d.texts().toString());
        d.clickWidget("row.1.mute");
        assertNotNull(d.find("mixed"), "one of the two is muted: " + d.texts());
        d.slide("row.0.level", 0.3f);
        assertOwn("block.sand.step", "entity.pig.step");
        assertEquals(new Level[]{level("block.sand.step")}[0], level("entity.pig.step"));
        assertEquals(30, level("entity.pig.step").volume);
        assertFalse(level("block.sand.step").muted);
        d.clickWidget("row.0.mute");
        assertTrue(level("block.sand.step").muted && level("entity.pig.step").muted);
        d.clickWidget("row.0.reset");
        assertOwn();
    }

    @Test
    void aSearchWithoutAResultSaysSo() {
        EditorDriver d = open();
        d.clickWidget("search");
        d.type("xyz");
        assertNotNull(d.find("No sound matches \"xyz\"."), d.texts().toString());
        assertFalse(d.hasWidget("row.0.level"));
    }

    @Test
    void theChangedPageHoldsItsRowsWhileItIsOpen() {
        mute("entity.zombie.hurt", "random.orb");
        EditorDriver d = open();
        assertNotNull(d.find("Changed 2"));
        d.clickWidget("page.CHANGED");
        assertNotNull(d.find("entity.zombie.hurt"), d.texts().toString());
        assertNotNull(d.find("random.orb"), "an entry of another version is listed too");
        assertFalse(d.hasWidget("row.1.name") || d.hasWidget("row.1.play"), "and leads nowhere");
        d.clickWidget("row.0.reset");
        assertOwn("random.orb");
        assertNotNull(d.find("entity.zombie.hurt"), "a row stays after its reset, so that no other row gets under the pointer");
        d.clickWidget("page.CHANGED");
        assertNull(d.find("entity.zombie.hurt"), "until the page opens again");
        d.clickWidget("row.0.reset");
        d.clickWidget("page.CHANGED");
        assertNotNull(d.find("Nothing changed yet"), d.texts().toString());
    }

    @Test
    void theHeardPageListsTheNewestFirstAndHoldsItsRows() {
        EditorDriver d = open();
        d.clickWidget("page.HEARD");
        assertNotNull(d.find("No sounds heard yet"), d.texts().toString());
        RecordingPlatform.hear(mod, "entity.pig.step", "create:saw.stop");
        d.render();
        assertFalse(d.hasWidget("row.0.level"));
        d.clickWidget("page.HEARD");
        assertTrue(d.find("create:saw.stop")[1] < d.find("entity.pig.step")[1]);
    }

    @Test
    void aNameOnTheHeardPageLeadsToItsPlaceInTheTree() {
        RecordingPlatform.hear(mod, "entity.zombie.step");
        EditorDriver d = open();
        d.clickWidget("search");
        d.type("zombie");
        d.clickWidget("page.HEARD");
        d.click("entity.zombie.step");
        assertNotNull(d.find("All sounds"), "the search ended: " + d.texts());
        assertNotNull(d.canvas.centers.get("hurt"), "the groups around the sound are open: " + d.texts());
        assertTrue(d.editor.ui.isFocused("row.6.level"), "and its slider has the focus");
        d.key(UiKey.LEFT);
        assertOwn("entity.zombie.step");
    }

    @Test
    void aChangedGroupWithOneChildLeadsToThatChild() {
        mute("block.sand.*");
        EditorDriver d = open();
        d.clickWidget("page.CHANGED");
        d.click("block.sand.*");
        assertTrue(d.editor.ui.isFocused("row.3.level"), d.texts().toString());
        assertNotNull(d.find("sand.step"));
    }

    @Test
    void thePlayButtonStartsAndStopsAPreview() {
        RecordingPlatform.hear(mod, "entity.zombie.step", "entity.pig.step");
        EditorDriver d = open();
        d.clickWidget("page.HEARD");
        d.clickWidget("row.1.play");
        assertEquals("entity.zombie.step", platform.previewed);
        d.clickWidget("row.0.play");
        assertEquals("entity.pig.step", platform.previewed);
        d.clickWidget("row.0.play");
        assertNull(platform.previewed);
        d.clickWidget("row.0.play");
        platform.previewed = null;
        d.clickWidget("row.0.play");
        assertEquals("entity.pig.step", platform.previewed, "a preview that ended by itself plays again");
        d.editor.removed();
        assertNull(platform.previewed, "a closed screen plays nothing");
        mute("entity.pig.step");
        d.render();
        d.clickWidget("row.0.play");
        assertNull(platform.previewed, "a muted sound has no preview");
    }

    @Test
    void aFailedSaveSaysSoInTheHeader() {
        File json = new File(new File(dir, "volumemixer"), "config.json");
        assertTrue(json.delete() && json.mkdir());
        EditorDriver d = open();
        d.click("Enabled");
        mod.clientTick(true);
        d.render();
        assertNotNull(d.find("Not saved"), d.texts().toString());
        assertTrue(json.delete());
        d.click("Enabled");
        mod.clientTick(true);
        d.render();
        assertNull(d.find("Not saved"), d.texts().toString());
    }

    @Test
    void theSwitchTurnsTheModOffAndOn() {
        EditorDriver d = open();
        d.click("Enabled");
        assertFalse(mod.config().enabled);
        assertNotNull(d.find("Off"));
        d.click("Enabled");
        assertTrue(mod.config().enabled);
    }

    @Test
    void aChangeFromOutsideShowsInTheNextFrame() {
        EditorDriver d = open();
        mod.apply(Config.defaults().withLevels(Levels.NONE.with(Collections.singleton("*"), level -> level.withVolume(25))));
        d.render();
        assertEquals(4, Collections.frequency(d.texts(), "25%"), d.texts().toString());
    }

    @Test
    void doneAndEscapeCloseTheScreen() {
        EditorDriver d = open();
        d.click("Done");
        assertTrue(d.editor.isClosed());
        EditorDriver e = open();
        e.type("pig");
        e.key(UiKey.ESCAPE);
        assertNotNull(e.find("All sounds"), "the first Esc empties the search");
        assertFalse(e.editor.isClosed());
        e.key(UiKey.ESCAPE);
        assertTrue(e.editor.isClosed());
    }

    @Test
    void theSearchTakesTextFromTheClipboard() {
        EditorDriver d = open();
        assertNotNull(d.editor.textCursor(), "the search has the focus from the start");
        d.key(UiKey.PASTE);
        assertNotNull(d.find("pasted"), d.texts().toString());
    }

    @Test
    void aGroupInASearchActsOnlyWhenAllItsSoundsAreFound() {
        mute("entity.*");
        EditorDriver d = open();
        d.type("step");
        assertNotNull(d.find("2 of 3"), d.texts().toString());
        assertFalse(d.hasWidget("row.2.level") || d.hasWidget("row.2.mute") || d.hasWidget("row.2.reset"), "entity holds sounds that were not found");
        d.key(UiKey.ESCAPE);
        d.type("zombie");
        assertTrue(d.hasWidget("row.1.level"), "all sounds of entity.zombie were found: " + d.texts());
    }

    @Test
    void resetAllAsksOnceAndRemovesEveryEntry() {
        mute("entity.zombie.hurt", "random.orb");
        EditorDriver d = open();
        assertFalse(d.hasWidget("resetAll"));
        d.clickWidget("page.CHANGED");
        assertNotNull(d.find("2 entries"));
        d.clickWidget("resetAll");
        assertNotNull(d.find("Sure?"), d.texts().toString());
        d.key(UiKey.ESCAPE);
        assertFalse(d.editor.isClosed(), "Esc takes the question back first");
        assertNull(d.find("Sure?"));
        d.clickWidget("resetAll");
        d.clickWidget("row.0.reset");
        assertNull(d.find("Sure?"), "a press elsewhere too");
        assertNotNull(d.find("1 entry"));
        d.clickWidget("resetAll");
        assertEquals(1, mod.config().levels.keys().size());
        d.clickWidget("resetAll");
        assertOwn();
        assertNotNull(d.find("Nothing changed yet"), d.texts().toString());
        assertFalse(d.hasWidget("resetAll"));
    }

    @Test
    void aSearchOnTheChangedPageHasNoResetForWhatItHides() {
        mute("entity.zombie.hurt", "random.orb");
        EditorDriver d = open();
        d.clickWidget("page.CHANGED");
        d.clickWidget("search");
        d.type("orb");
        assertFalse(d.hasWidget("resetAll"));
    }

    @Test
    void theChangedPageListsAgainAfterAChangeFromOutside() {
        mute("entity.zombie.hurt");
        EditorDriver d = open();
        d.clickWidget("page.CHANGED");
        d.clickWidget("resetAll");
        d.clickWidget("search");
        mute("random.orb");
        d.render();
        assertNotNull(d.find("random.orb"), d.texts().toString());
        assertTrue(d.editor.ui.isFocused("search"), "typing goes on");
        Rect track = d.widget("row.0.level");
        d.press(d.along("row.0.level", 0.5f), track.y + track.h / 2);
        mute("ambient.cave");
        Levels changed = mod.config().levels;
        d.renderAt(d.along("row.0.level", 0.2f), track.y + track.h / 2);
        assertSame(changed, mod.config().levels, "a drag does not go on in another row");
        d.release();
    }

    @Test
    void aHeldSliderWritesOnlyWhenTheLevelChanges() {
        EditorDriver d = open();
        Rect track = d.widget("row.1.level");
        d.press(d.along("row.1.level", 0.5f), track.y + track.h / 2);
        Config changed = mod.config();
        for (int i = 0; i < 3; i++) d.renderAt(d.along("row.1.level", 0.5f), track.y + track.h / 2);
        assertSame(changed, mod.config());
        d.release();
    }

    @Test
    void theSearchHoldsTheLongestIdAndTakesTheNamespaceOfTheGame() {
        EditorDriver d = open();
        d.type("minecraft:entity.zombie.hurt");
        assertNotNull(d.find("entity.zombie.hurt"), d.texts().toString());
        d.key(UiKey.ESCAPE);
        StringBuilder longId = new StringBuilder("mod:");
        while (longId.length() < 120) longId.append("long.");
        d.type(longId.toString());
        assertNotNull(d.find("No sound matches"), d.texts().toString());
        for (int i = 0; i < longId.length(); i++) d.key(UiKey.BACKSPACE);
        assertNotNull(d.find("All sounds"), "every character went in and out");
    }
}
