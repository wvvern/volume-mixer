package dev.volumemixer.core.sounds;

import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.core.config.SoundSets;
import dev.volumemixer.core.sounds.Mix.State;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MixTest {
    private static final String[] SOUNDS = {"block.wool.step",
        "block.wool.break", "block.sand.step", "block.sand.break", "block.sand.fall", "block.stone.step",
        "create:block.saw.step", "create:saw", "entity.zombie.step", "entity.zombie.hurt", "entity.player.hurt", "entity.player.death",
        "entity.player.levelup", "entity.arrow.hit", "entity.arrow.shoot", "item.crop.plant", "item.hoe.till", "music.menu", "weather.rain",
        "weather.rain.above", "lobby.ding"};
    private static final Catalog CATALOG = new Catalog(Arrays.asList(SOUNDS), sound -> null);
    private static final UnaryOperator<Level> MUTE = level -> level.withMuted(true), UNMUTE = level -> level.withMuted(false);

    private Levels levels = Levels.NONE;

    private void change(String key, UnaryOperator<Level> change) {
        levels = new Mix(CATALOG, levels).change(key, change);
    }

    private void volume(String key, int volume) {
        change(key, level -> level.withVolume(volume).withMuted(false));
    }

    private State state(String key) {
        return new Mix(CATALOG, levels).state(key);
    }

    private void assertChanges(String... keys) {
        assertEquals(Arrays.asList(keys), new Mix(CATALOG, levels).changes());
    }

    private void assertState(String key, int volume, boolean muted, boolean mixed, boolean changed) {
        State state = state(key);
        assertEquals(Level.FULL.withVolume(volume).withMuted(muted), state.level, key);
        assertEquals(mixed, state.mixed, key + " is mixed");
        assertEquals(changed, state.changed, key + " is changed");
    }

    @Test
    void aMutedFamilyIsOneChange() {
        change("#footsteps", MUTE);
        assertChanges("#footsteps");
        assertState("#footsteps", 100, true, false, true);
        assertState("block.wool.*", 100, false, true, false);
        assertEquals(0f, levels.of("create:block.saw.step").gain());
        assertEquals(0f, levels.of("block.of_a_later_version.step").gain());
        assertEquals(1f, levels.of("entity.zombie.step").gain());
        change("#footsteps", UNMUTE);
        assertEquals(Levels.NONE, levels);
    }

    @Test
    void aSoundThatDiffersFromItsFamilyIsOneMoreChange() {
        change("#footsteps", MUTE);
        change("block.wool.step", UNMUTE);
        assertChanges("#footsteps", "block.wool.step");
        assertState("#footsteps", 100, false, true, true);
        change("#footsteps", MUTE);
        assertChanges("#footsteps");
        assertState("#footsteps", 100, true, false, true);
    }

    @Test
    void aMuteKeepsTheVolumeOfEachSound() {
        volume("block.wool.step", 40);
        volume("block.sand.*", 30);
        change("#footsteps", MUTE);
        assertChanges("#footsteps", "block.sand.fall", "block.sand.step", "block.wool.step", "block.sand.*");
        change("#footsteps", UNMUTE);
        assertChanges("block.sand.*", "block.wool.step");
        assertEquals(30, levels.of("block.sand.step").volume);
        assertEquals(40, levels.of("block.wool.step").volume);
    }

    @Test
    void aSliderSetsEverySoundInItsKey() {
        volume("block.wool.step", 40);
        change("block.sand.step", MUTE);
        volume("#footsteps", 70);
        assertChanges("#footsteps");
        volume("*", 50);
        assertChanges("*");
        for (String sound : SOUNDS) assertEquals(50, levels.of(sound).volume, sound);
    }

    @Test
    void aGroupAlsoChangesItsSoundsInAFamilyAndOnlyThese() {
        volume("#footsteps", 60);
        change("block.wool.*", MUTE);
        assertState("block.wool.*", 100, true, false, true);
        assertChanges("#footsteps", "block.wool.step", "block.wool.*");
        assertEquals(60, levels.of("block.sand.step").volume);
        assertEquals(new HashSet<String>(Arrays.asList("#footsteps", "block.wool.step", "block.wool.*")), levels.keys());
    }

    @Test
    void aFamilyWithMostOfItsSoundsOnAPageChangesWithThePage() {
        volume("#building", 60);
        change("#page.blocks", MUTE);
        assertChanges("#building", "item.crop.plant", "#page.blocks");
        assertEquals(Level.FULL.withVolume(60), levels.of("item.crop.plant"), "it is on another page");
        assertState("#page.blocks", 100, true, false, true);
        change("#page.blocks", UNMUTE);
        assertEquals(60, levels.of("block.wool.break").volume);
        assertFalse(levels.has("#page.blocks"));
    }

    @Test
    void aPageIsOneChangeAlthoughItsSoundsHaveNoCommonGroup() {
        change("#page.items", MUTE);
        assertChanges("#page.items");
        assertEquals(0f, levels.of("entity.arrow.shoot").gain());
        assertEquals(0f, levels.of("item.of_a_later_version.use").gain());
        assertEquals(1f, levels.of("entity.player.hurt").gain());
    }

    @Test
    void allResultsOfAFilterChangeTogether() {
        levels = new Mix(CATALOG, levels).change(CATALOG.find("sand"), MUTE);
        assertChanges("block.sand.break", "block.sand.fall", "block.sand.step");
        State state = new Mix(CATALOG, levels).state(CATALOG.find("sand"));
        assertTrue(state.level.muted && state.changed && !state.mixed);
        assertTrue(new Mix(CATALOG, levels).state(CATALOG.find("block")).mixed);
    }

    @Test
    void theResetOfAFamilyTakesItsSoundsAlongAndThatOfAnEntryDoesNot() {
        volume("#footsteps", 60);
        volume("block.wool.step", 40);
        assertEquals(Levels.NONE, new Mix(CATALOG, levels).reset("#footsteps"));
        levels = new Mix(CATALOG, levels).resetEntry("#footsteps");
        assertChanges("block.wool.step");
        levels = new Mix(CATALOG, levels).resetEntry("block.wool.step");
        assertEquals(Levels.NONE, levels);
    }

    @Test
    void theResetOfAGroupLeavesNoEntryThatChangesNothing() {
        change("block.*", MUTE);
        change("block.wool.*", UNMUTE);
        volume("block.sand.step", 40);
        levels = new Mix(CATALOG, levels).reset("block.*");
        assertChanges("block.sand.step");
    }

    @Test
    void oldFilesWithAnEntryForEachSoundBecomeOneChangeWithTheNextClick() {
        Collection<String> steps = CATALOG.sounds("#footsteps");
        levels = Levels.NONE.with(steps, MUTE);
        assertState("#footsteps", 100, true, false, true);
        volume("#footsteps", 50);
        assertChanges("#footsteps");
    }

    @Test
    void entriesOfOtherVersionsStayAndFollowTheirKeys() {
        levels = Levels.NONE.with(Arrays.asList("step.cloth", "mob.bat.idle", "mob.bat.*", "#set.of.a.later.version"), level -> level.withVolume(20));
        assertChanges("#set.of.a.later.version", "mob.bat.*", "mob.bat.idle", "step.cloth");
        change("entity.zombie.*", MUTE);
        assertEquals(5, levels.keys().size());
        change("#footsteps", MUTE);
        assertTrue(levels.of("step.cloth").muted, "it is a footstep");
        assertState("mob.bat.*", 20, false, false, true);
    }

    @Test
    void aSliderTakesTheGroupsOfOtherVersionsAlong() {
        levels = Levels.NONE.with(Arrays.asList("mob.bat.*", "mob.*"), level -> level.withVolume(20));
        volume("*", 50);
        assertChanges("*");
    }

    @Test
    void anyChangeCountsForTheSoundsOfItsKeyAndForNoOther() {
        List<String> keys = new ArrayList<String>();
        for (String sound : SOUNDS) for (String key : SoundSets.around(sound)) if (!keys.contains(key)) keys.add(key);
        Random random = new Random(1);
        for (int step = 0; step < 20000; step++) {
            if (step % 25 == 0) levels = Levels.NONE;
            String key = keys.get(random.nextInt(keys.size()));
            int volume = random.nextInt(3) * 50;
            boolean mute = random.nextBoolean(), slide = random.nextBoolean();
            UnaryOperator<Level> change = slide ? level -> level.withVolume(volume).withMuted(false) : level -> level.withMuted(mute);
            Map<String, Level> expected = new TreeMap<String, Level>(), actual = new TreeMap<String, Level>();
            for (String sound : SOUNDS) {
                Level before = levels.of(sound);
                expected.put(sound, SoundSets.around(sound).contains(key) ? change.apply(before) : before);
            }
            Levels before = levels;
            change(key, change);
            for (String sound : SOUNDS) actual.put(sound, levels.of(sound));
            assertEquals(expected, actual, key + " after " + before.entries().keySet());
            if (slide) assertFalse(state(key).mixed, key);
            assertTrue(levels.keys().size() <= SOUNDS.length + 1, () -> "too many entries: " + levels.keys());
            if (key.equals(SoundId.ALL) && slide) assertTrue(levels.keys().size() <= 1, () -> "after *: " + levels.keys());
        }
    }
}
