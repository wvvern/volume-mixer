package dev.volumemixer.core.config;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LevelsTest {
    private static Levels set(Levels levels, String key, int volume) {
        return levels.with(Collections.singleton(key), level -> level.withVolume(volume));
    }

    private static Levels mute(Levels levels, String key, boolean muted) {
        return levels.with(Collections.singleton(key), level -> level.withMuted(muted));
    }

    private static void assertKeys(Levels levels, String... keys) {
        assertEquals(new HashSet<String>(Arrays.asList(keys)), levels.keys());
    }

    @Test
    void theGainFollowsTheVolumeAndAMuteKeepsIt() {
        Level half = Level.FULL.withVolume(50);
        assertEquals(1f, Level.FULL.gain());
        assertEquals(0.5f, half.gain());
        assertEquals(0f, half.withMuted(true).gain());
        assertEquals(half, half.withMuted(true).withMuted(false));
    }

    @Test
    void theNearestEntryCountsAloneForASound() {
        Levels levels = set(set(set(Levels.NONE, "*", 80), "entity.zombie.*", 40), "entity.zombie.hurt", 100);
        assertEquals(100, levels.of("entity.zombie.hurt").volume);
        assertEquals(40, levels.of("entity.zombie.step").volume);
        assertEquals(40, levels.of("entity.zombie.*").volume);
        assertEquals(80, levels.of("entity.zombie_horse.hurt").volume);
        assertEquals(80, levels.of("create:saw.start").volume);
        assertEquals("entity.zombie.*", levels.source("entity.zombie.step"));
        assertNull(Levels.NONE.source("entity.zombie.step"));
        assertEquals(Level.FULL, Levels.NONE.of("no.such.sound"));
    }

    @Test
    void aFamilyCountsBeforeTheGroupsAndAPageAfterThem() {
        Levels levels = mute(set(set(set(Levels.NONE, "*", 90), "#page.blocks", 70), "block.wool.*", 30), "#footsteps", true);
        assertEquals("#footsteps", levels.source("block.wool.step"));
        assertEquals("#footsteps", levels.source("block.of_a_later_version.step"));
        assertEquals("#footsteps", levels.source("create:block.saw.step"));
        assertEquals("block.wool.*", levels.source("block.wool.break"));
        assertEquals("#page.blocks", levels.source("block.sand.break"));
        assertEquals("*", levels.source("entity.zombie.step"));
        assertEquals(55, set(levels, "block.wool.step", 55).of("block.wool.step").volume);
    }

    @Test
    void aGroupHasTheSoundOfItsOwnNameInIt() {
        Levels levels = set(Levels.NONE, "weather.rain.*", 10);
        assertEquals(10, levels.of("weather.rain").volume);
        assertEquals(10, levels.of("weather.rain.above").volume);
        assertEquals(100, levels.of("weather.end_flash").volume);
    }

    @Test
    void aSoundCanPlayInAMutedGroup() {
        Levels levels = mute(mute(Levels.NONE, "block.*", true), "block.anvil.use", false);
        assertKeys(levels, "block.*", "block.anvil.use");
        assertEquals(1f, levels.of("block.anvil.use").gain());
        assertEquals(0f, levels.of("block.anvil.land").gain());
    }

    @Test
    void anEntryThatChangesNothingIsDropped() {
        assertKeys(set(set(Levels.NONE, "ambient.cave", 40), "ambient.cave", 100));
        assertKeys(set(set(Levels.NONE, "ambient.*", 40), "ambient.cave", 40), "ambient.*");
        assertKeys(set(set(set(Levels.NONE, "ambient.cave", 60), "ambient.*", 60), "ambient.*", 30), "ambient.*", "ambient.cave");
    }

    @Test
    void withoutAnEntryTheSoundFollowsItsGroupAgain() {
        Levels levels = set(set(Levels.NONE, "ambient.*", 40), "ambient.cave", 70).without(Collections.singleton("ambient.cave"));
        assertEquals(40, levels.of("ambient.cave").volume);
        assertKeys(levels, "ambient.*");
    }

    @Test
    void oneChangeSetsManySoundsAndKeepsWhatItDoesNotTouch() {
        Collection<String> steps = Arrays.asList("block.sand.step", "block.wood.step");
        Levels before = set(Levels.NONE, "block.sand.step", 30);
        Levels muted = before.with(steps, level -> level.withMuted(true));
        assertEquals(new Level(30, true), muted.of("block.sand.step"));
        assertEquals(new Level(100, true), muted.of("block.wood.step"));
        assertEquals(Level.FULL, muted.of("block.wood.break"));
        assertEquals(Levels.NONE, muted.without(steps));
        assertEquals(30, before.of("block.sand.step").volume, "the levels of before stay as they are");
    }

    @Test
    void entriesInsideAGroupAreCountedWithoutItsOwn() {
        Levels levels = Levels.NONE;
        for (String key : new String[]{"*", "entity.*", "entity.zombie.*", "entity.zombie.hurt", "entity.zombie_horse.hurt", "create:saw",
                "weather.rain", "weather.rain.above"}) {
            levels = mute(levels, key, !levels.of(key).muted);
        }
        assertEquals(7, levels.countInside("*"));
        assertEquals(3, levels.countInside("entity.*"));
        assertEquals(1, levels.countInside("entity.zombie.*"));
        assertEquals(1, levels.countInside("create:*"));
        assertEquals(2, levels.countInside("weather.rain.*"), "the sound with the name of the group is in it");
        assertEquals(0, levels.countInside("block.*"));
        assertTrue(levels.has("*"));
    }
}
