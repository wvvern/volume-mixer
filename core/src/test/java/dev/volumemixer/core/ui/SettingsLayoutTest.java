package dev.volumemixer.core.ui;

import dev.volumemixer.core.RecordingPlatform;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Levels;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsLayoutTest {
    private static final int[][] SIZES = {{320, 240}, {427, 240}, {480, 270}, {640, 360}, {1920, 1080}};
    private static final int POINTER_W = 12, POINTER_H = 18;
    private static final String LONG_MOD = "a_mod_with_a_name_of_sixty_characters_and_not_one_less_00001:door";

    @TempDir
    File dir;
    private VolumeMixer mod;

    @BeforeEach
    void startMod() {
        RecordingPlatform platform = new RecordingPlatform(dir);
        List<String> sounds = new ArrayList<String>(Arrays.asList(LONG_MOD + ".open", LONG_MOD + ".close", "entity.zombie.hurt", "entity.zombie.step",
                "block.trial_spawner.about_to_spawn_item", "block.trial_spawner.ambient_ominous"));
        for (int i = 0; i < 40; i++) sounds.add("block.number" + i + ".break");
        for (String id : sounds) platform.subtitles.put(id, "Something with a subtitle of many words makes the sound of " + id);
        platform.sounds = sounds;
        mod = platform.start();
        Levels levels = mod.config().levels.with(Arrays.asList("block.*", LONG_MOD + ".open", "entity.zombie.hurt", "of_another.version"),
                level -> level.withMuted(true));
        mod.apply(mod.config().withLevels(levels).withEnabled(false));
        RecordingPlatform.hear(mod, sounds.toArray(new String[0]));
    }

    @Test
    void everyPageFitsAtEverySize() {
        for (int[] size : SIZES) {
            for (int charWidth : new int[]{6, 9}) {
                EditorDriver d = EditorDriver.open(mod, new RecordingCanvas(size[0], size[1], charWidth));
                LayoutCheck.check(d, "all");
                for (String label : new String[]{"Volume Mixer", "Enabled", "Done", "All", "Changed 4", "Heard"}) assertNotNull(d.find(label), label);
                d.clickWidget("row.1.name");
                LayoutCheck.check(d, "an open group");
                d.clickWidget("search");
                d.type("door");
                LayoutCheck.check(d, "a search");
                d.type("no such sound");
                LayoutCheck.check(d, "a search without a result");
                d.key(UiKey.ESCAPE);
                for (String page : new String[]{"page.CHANGED", "page.HEARD"}) {
                    d.clickWidget(page);
                    LayoutCheck.check(d, page);
                }
            }
        }
    }

    @Test
    void aLargeScreenHasRoomForSubtitles() {
        for (int[] size : SIZES) {
            EditorDriver d = EditorDriver.open(mod, size[0], size[1]);
            d.type("entity.zombie");
            assertNotNull(d.find("zombie"), d.texts().toString());
            assertEquals(size[0] > 320, d.find("Somethi") != null, size[0] + ": " + d.texts());
        }
    }

    private static Rect tooltip(EditorDriver d) {
        for (RecordingCanvas.Fill f : d.canvas.fills) {
            if (f.argb == Ui.TOOLTIP) return new Rect(f.x0 - 1, f.y0 - 1, f.x1 - f.x0 + 2, f.y1 - f.y0 + 2);
        }
        return null;
    }

    @Test
    void theTooltipOfEachWidgetIsInThePanelAndClearOfThePointerAndTheWidget() {
        for (int[] size : SIZES) {
            EditorDriver d = EditorDriver.open(mod, size[0], size[1]);
            d.editor.ui.tipDelay(0);
            for (String page : new String[]{"page.ALL", "page.CHANGED", "page.HEARD"}) {
                d.clickWidget(page);
                for (String id : new ArrayList<String>(d.editor.ui.widgets().keySet())) {
                    Rect widget = d.widget(id);
                    int x = widget.x + widget.w / 2, y = widget.y + widget.h / 2;
                    d.renderAt(x, y);
                    Rect tip = tooltip(d);
                    assertEquals(!id.endsWith(".level") && !id.endsWith(".bar"), tip != null, id + " has a tooltip, and only a slider has none");
                    if (tip == null) continue;
                    String what = "the tooltip of " + id + " at " + size[0] + "x" + size[1];
                    assertTrue(tip.inside(d.editor.regions().get("panel")), what + " stays in the panel");
                    assertEquals(0, tip.sharedArea(new Rect(x, y, POINTER_W, POINTER_H)), what + " is clear of the pointer");
                    assertEquals(0, tip.sharedArea(widget), what + " is clear of the widget");
                }
            }
        }
    }
}
