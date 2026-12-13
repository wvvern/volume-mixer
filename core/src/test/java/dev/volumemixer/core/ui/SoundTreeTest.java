package dev.volumemixer.core.ui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundTreeTest {
    private static final List<String> SOUNDS = Arrays.asList("create:saw.start", "weather.rain.above", "weather.rain", "entity.zombie.hurt",
            "entity.zombie.step", "entity.zombie_horse.death", "block.note_block.harp", "block.sand.step", "block.sand.break", "create:saw.stop");
    private static final Set<String> NONE = Collections.emptySet();

    private final SoundTree tree = new SoundTree(SOUNDS, id -> id.endsWith("step") ? "Footsteps" : null);

    // Each row as its label, after two spaces for each step of depth. A group that can open has "+" and an open one "-".
    private static List<String> show(List<SoundTree.Row> rows) {
        List<String> shown = new ArrayList<String>();
        for (SoundTree.Row row : rows) {
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < row.depth; i++) line.append("  ");
            line.append(row.folds ? row.open ? "-" : "+" : "").append(row.label);
            if (row.kind == SoundTree.Kind.GROUP) line.append(' ').append(row.found).append('/').append(row.sounds);
            shown.add(line.toString());
        }
        return shown;
    }

    private static Set<String> open(String... groups) {
        return new HashSet<String>(Arrays.asList(groups));
    }

    @Test
    void theClosedTreeShowsAllSoundsAndThenTheGroupsWithModsLast() {
        assertEquals(Arrays.asList("All sounds 10/10", "+block 3/3", "+entity 3/3", "+weather.rain 2/2", "+create:saw 2/2"),
                show(tree.rows("", NONE)));
    }

    @Test
    void aGroupWithOneChildGivesItsPlaceToThatChild() {
        assertEquals(Arrays.asList("All sounds 10/10", "+block 3/3", "-entity 3/3", "  -zombie 2/2", "    hurt", "    step", "  zombie_horse.death",
                "-weather.rain 2/2", "  rain", "  above", "+create:saw 2/2"),
                show(tree.rows("", open("entity.*", "entity.zombie.*", "weather.rain.*"))));
    }

    @Test
    void aSearchFindsWordsOfIdsAndSubtitlesInAnyCaseAndShowsTheOpenTree() {
        assertEquals(Arrays.asList("block.note_block.harp"), show(tree.rows("note block", NONE)));
        assertEquals(Arrays.asList("All 2 results", "block.sand.step", "entity.zombie.step"), show(tree.rows(" FOOTsteps ", NONE)));
        assertEquals(Arrays.asList("All 2 results", "block.sand 2/2", "  break", "  step"), show(tree.rows("sand", NONE)));
        assertEquals(Arrays.asList("All 3 results", "entity 3/3", "  zombie 2/2", "    hurt", "    step", "  zombie_horse.death"),
                show(tree.rows("zombie", NONE)));
        assertEquals(Collections.emptyList(), tree.rows("no such sound", NONE));
    }

    @Test
    void aGroupSaysHowManyOfItsSoundsWereFound() {
        assertEquals(Arrays.asList("All 3 results", "entity 2/3", "  zombie.hurt", "  zombie_horse.death", "weather.rain.above"),
                show(new SoundTree(SOUNDS, id -> id.matches(".*(hurt|death|above)") ? "found" : null).rows("found", NONE)));
    }

    @Test
    void theRowOfTheResultsHasEachFoundSound() {
        assertEquals(Arrays.asList("block.sand.step", "entity.zombie.step"), tree.rows("footsteps", NONE).get(0).keys);
    }

    @Test
    void aListOfKeysKeepsItsOrderAndShowsFullNames() {
        List<String> keys = Arrays.asList("weather.rain", "*", "entity.zombie.*", "random.orb", "old.*");
        assertEquals(Arrays.asList("weather.rain", "All sounds 10/10", "entity.zombie.* 2/2", "random.orb", "old.* 0/0"), show(tree.rows(keys, "")));
        assertEquals(Arrays.asList("random.orb"), show(tree.rows(keys, "orb")));
        assertTrue(tree.has("entity.zombie.*"));
        assertFalse(tree.has("random.orb"));
    }

    @Test
    void noSoundsAreOneRow() {
        SoundTree empty = new SoundTree(Collections.<String>emptyList(), id -> null);
        assertEquals(Arrays.asList("All sounds 0/0"), show(empty.rows("", NONE)));
        assertEquals(Collections.emptyList(), empty.rows("a", NONE));
    }

    @Test
    void twentyThousandSoundsBuildAndSearchFast() {
        List<String> many = new ArrayList<String>();
        for (int i = 0; i < 20000; i++) many.add("mod" + i % 40 + ":entity.thing" + i % 500 + ".sound" + i);
        long start = System.nanoTime();
        SoundTree large = new SoundTree(many, id -> "Something sounds");
        for (String search : new String[]{"t", "th", "thing4", "thing49 sound"}) large.rows(search, NONE);
        long millis = (System.nanoTime() - start) / 1_000_000;
        assertTrue(millis < 3000, "took " + millis + " ms");
    }
}
