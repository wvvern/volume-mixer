package dev.volumemixer.core.ui;

import dev.volumemixer.core.RecordingPlatform;
import dev.volumemixer.core.VolumeMixer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyboardTest {
    private static final int SOUNDS = 60;

    @TempDir
    File dir;
    private RecordingPlatform platform;
    private VolumeMixer mod;

    @BeforeEach
    void startMod() {
        platform = new RecordingPlatform(dir);
        List<String> sounds = new ArrayList<String>();
        for (int i = 0; i < SOUNDS; i++) sounds.add("sound" + (char) ('a' + i / 10) + i % 10);
        platform.sounds = sounds;
        mod = platform.start();
    }

    private static String focused(EditorDriver d) {
        for (String id : d.editor.ui.widgets().keySet()) if (d.editor.ui.isFocused(id)) return id;
        return null;
    }

    private static void keys(EditorDriver d, UiKey key, int times) {
        for (int i = 0; i < times; i++) d.key(key);
    }

    private static boolean ringAround(EditorDriver d, String id) {
        Rect r = d.widget(id);
        return d.canvas.filled(r.x + r.w / 2, r.y - 1, Ui.TEXT) && d.canvas.filled(r.x - 1, r.y + r.h / 2, Ui.TEXT)
                && d.canvas.filled(r.x + r.w / 2, r.bottom(), Ui.TEXT) && d.canvas.filled(r.right(), r.y + r.h / 2, Ui.TEXT);
    }

    @Test
    void tabGoesFromGroupToGroupInTheOrderOfReading() {
        EditorDriver d = EditorDriver.open(mod, 480, 270);
        assertEquals("search", focused(d), "the search takes text when the screen opens");
        for (String stop : new String[]{"row.0.level", "enabled", "done", "page.ALL", "search"}) {
            d.key(UiKey.TAB);
            assertEquals(stop, focused(d));
            assertTrue(ringAround(d, stop), "the widget with the focus has a ring: " + stop);
        }
    }

    @Test
    void theArrowsReachEachRowAndItsWidgets() {
        EditorDriver d = EditorDriver.open(mod, 320, 240);
        d.key(UiKey.TAB);
        assertEquals("row.0.level", focused(d));
        for (int row = 1; row <= SOUNDS; row++) {
            keys(d, UiKey.DOWN, 2);
            assertEquals("row." + row + ".play", focused(d), "past the end of the rows in view");
            d.key(UiKey.DOWN);
            assertEquals("row." + row + ".level", focused(d));
        }
        keys(d, UiKey.UP, 3 * SOUNDS);
        assertEquals("row.0.level", focused(d), "and back up");
        assertTrue(mod.config().levels.keys().isEmpty(), "the walk changed nothing");
    }

    @Test
    void theArrowsAndEnterChangeALevel() {
        EditorDriver d = EditorDriver.open(mod, 480, 270);
        d.key(UiKey.TAB);
        keys(d, UiKey.LEFT, 3);
        assertEquals(97, mod.config().levels.of("*").volume);
        d.key(UiKey.RIGHT);
        assertEquals(98, mod.config().levels.of("*").volume);
        d.key(UiKey.DOWN);
        d.type(" ");
        assertTrue(mod.config().levels.of("*").muted, "Space presses a button");
        d.key(UiKey.DOWN);
        assertEquals("row.0.reset", focused(d));
        d.key(UiKey.ENTER);
        assertTrue(mod.config().levels.keys().isEmpty());
        assertEquals("row.0.reset", focused(d), "the focus stays on a button that its press switched off");
        d.key(UiKey.DOWN);
        assertEquals("row.1.play", focused(d), "and goes on from there");
        assertFalse(d.hasWidget("row.0.reset"));
    }

    @Test
    void enterInTheSearchGoesToTheResults() {
        EditorDriver d = EditorDriver.open(mod, 480, 270);
        d.type("soundb");
        d.key(UiKey.ENTER);
        assertEquals("row.0.level", focused(d));
        assertTrue(ringAround(d, "row.0.level"));
        d.key(UiKey.LEFT);
        assertEquals(10, mod.config().levels.keys().size());
    }

    @Test
    void theArrowsPassHeadingsAndKeepTheirRowInView() {
        List<String> sounds = new ArrayList<String>();
        for (int i = 0; i < SOUNDS; i++) {
            sounds.add("group" + i / 10 + i % 10 + ".found");
            sounds.add("group" + i / 10 + i % 10 + ".found.more");
            sounds.add("group" + i / 10 + i % 10 + ".other");
        }
        platform.sounds = sounds;
        EditorDriver d = EditorDriver.open(platform.start(), 320, 240);
        d.type("found");
        d.key(UiKey.ENTER);
        String last = "row.0.level";
        for (int i = 0; i < 12 * SOUNDS; i++) {
            d.key(UiKey.DOWN);
            if (focused(d).endsWith(".level")) last = focused(d);
        }
        int rows = Integer.parseInt(last.substring("row.".length(), last.lastIndexOf('.')));
        assertTrue(rows > 2 * SOUNDS, last);
        for (int i = 0; i < 12 * SOUNDS && !focused(d).equals("row.0.level"); i++) d.key(UiKey.UP);
        assertEquals("row.0.level", focused(d));
    }

    @Test
    void theKeysOfOneFrameActOneAfterAnother() {
        EditorDriver d = EditorDriver.open(mod, 480, 270);
        d.editor.keyPressed(UiKey.TAB);
        for (int i = 0; i < 3; i++) d.editor.keyPressed(UiKey.LEFT);
        d.render();
        d.render();
        assertEquals(97, mod.config().levels.of("*").volume);
    }

    @Test
    void aPressOfTheMouseTakesTheRingAway() {
        EditorDriver d = EditorDriver.open(mod, 480, 270);
        keys(d, UiKey.TAB, 2);
        d.slide("row.1.level", 0.5f);
        assertEquals("row.1.level", focused(d), "a clicked slider has the focus");
        assertFalse(ringAround(d, "row.1.level"));
        assertFalse(ringAround(d, "done"));
    }

    @Test
    void theWheelAndTheBarScrollTheList() {
        EditorDriver d = EditorDriver.open(mod, 320, 240);
        Rect list = d.editor.regions().get("list");
        d.scrollDownAt(list.x + 20, list.y + 20);
        assertFalse(d.hasWidget("row.2.level"));
        assertTrue(d.hasWidget("row.3.level"));
        Rect bar = d.widget("rows.bar");
        d.clickAt(bar.x + 2, bar.bottom() - 1);
        assertTrue(d.hasWidget("row." + SOUNDS + ".level"), "the last row is in view");
        assertNotNull(d.find("soundf9"), d.texts().toString());
    }
}
