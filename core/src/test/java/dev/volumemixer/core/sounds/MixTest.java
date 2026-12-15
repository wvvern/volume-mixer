package dev.volumemixer.core.sounds;

import dev.volumemixer.core.config.Config;
import dev.volumemixer.core.config.ConfigCodec;
import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.core.config.SoundSets;
import dev.volumemixer.core.config.TestLevels;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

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

    private Levels levels = Levels.NONE;

    private Mix mix() {
        return new Mix(CATALOG, levels);
    }

    private void mute(String... keys) {
        for (String key : keys) levels = mix().muted(key, true);
    }

    private void unmute(String... keys) {
        for (String key : keys) levels = mix().muted(key, false);
    }

    private void volume(String key, int volume) {
        levels = mix().volume(key, volume);
    }

    private void reset(String key) {
        levels = TestLevels.without(levels, Collections.singleton(key));
    }

    private void set(int volume, String... keys) {
        levels = TestLevels.with(levels, Arrays.asList(keys), level -> level.withVolume(volume));
    }

    @Test
    void anUnmuteKeepsWhatANewerVersionWrote() {
        Config read = ConfigCodec.decode("{ \"levels\": { \"entity.zombie.hurt\": { \"muted\": true, \"pitch\": 0.5 } } }", ignored -> { });
        levels = read.levels;
        unmute("entity.zombie.hurt");
        String saved = ConfigCodec.encode(read.withLevels(levels));
        assertTrue(saved.contains("\"entity.zombie.hurt\": { \"pitch\": 0.5 }"), saved);
        levels = ConfigCodec.decode(saved, ignored -> { }).levels;
        assertPlays("entity.zombie.hurt", Level.MAX);
        mute("entity.zombie.hurt");
        saved = ConfigCodec.encode(read.withLevels(levels));
        assertTrue(saved.contains("\"entity.zombie.hurt\": { \"muted\": true, \"pitch\": 0.5 }"), saved);
    }

    private void assertPlays(String sound, int volume) {
        assertEquals(Level.FULL.withVolume(volume), levels.of(sound), sound);
    }

    private void assertSilent(String... sounds) {
        for (String sound : sounds) assertTrue(levels.of(sound).muted, sound);
    }

    private void assertEntries(String... keys) {
        assertEquals(new HashSet<String>(Arrays.asList(keys)), levels.keys());
    }

    private void assertLevel(String key, int volume, boolean muted) {
        assertEquals(Level.FULL.withVolume(volume).withMuted(muted), mix().level(key), key);
    }

    private static Levels saved(Levels levels) {
        return ConfigCodec.decode(ConfigCodec.encode(Config.defaults().withLevels(levels)), Assertions::fail).levels;
    }

    @Test
    void aMutedFamilyIsOneEntryAlsoForLaterSounds() {
        mute("#footsteps");
        assertEntries("#footsteps");
        assertLevel("#footsteps", 100, true);
        assertLevel("block.wool.*", 100, false);
        assertSilent("create:block.saw.step", "block.of_a_later_version.step");
        assertPlays("entity.zombie.step", 100);
        unmute("#footsteps");
        assertEquals(Levels.NONE, levels);
    }

    @Test
    void aMuteSilencesSoundsWithAnOwnLevelAndGivesAllBack() {
        volume("block.wool.step", 40);
        volume("block.sand.*", 30);
        mute("block.stone.step");
        for (String key : new String[]{"#footsteps", "#page.blocks", "block.*", "*"}) {
            for (int volume : new int[]{-1, 60, 100}) {
                if (volume >= 0) volume(key, volume);
                Levels before = levels;
                mute(key);
                for (String sound : CATALOG.sounds(key)) assertSilent(sound);
                assertTrue(mix().level(key).muted, key);
                assertEquals(before.has(key) ? before.keys().size() : before.keys().size() + 1, levels.keys().size(), "the mute is one entry");
                unmute(key);
                assertEquals(before, levels, key);
                reset(key);
            }
        }
    }

    @Test
    void aSliderLeavesTheSoundsWithAnOwnLevel() {
        volume("block.wool.step", 40);
        for (String key : new String[]{"#footsteps", "#page.blocks", "block.*", "*"}) {
            volume(key, 70);
            assertPlays("block.wool.step", 40);
            assertPlays("block.sand.step", 70);
            assertLevel(key, 70, false);
            reset(key);
            assertEntries("block.wool.step");
        }
        volume("*", 50);
        volume("#footsteps", 60);
        volume("*", 80);
        assertPlays("block.sand.step", 60);
        assertPlays("entity.zombie.step", 80);
    }

    @Test
    void theKnobShowsTheLevelOfTheRowAlsoWhenMostSoundsHaveTheirOwn() {
        volume("#footsteps", 70);
        for (String sound : CATALOG.sounds("#footsteps")) volume(sound, 20);
        assertLevel("#footsteps", 70, false);
    }

    @Test
    void aRowWhoseSoundsAllHaveTheirOwnLevelStillMoves() {
        for (String key : new String[]{"#footsteps", "block.sand.*", "#page.blocks", "*"}) {
            levels = Levels.NONE;
            for (String sound : CATALOG.sounds(key)) volume(sound, 20);
            volume(key, 70);
            assertLevel(key, 70, false);
            for (String sound : CATALOG.sounds(key)) assertPlays(sound, 20);
            volume(key, 100);
            assertLevel(key, 100, false);
        }
    }

    @Test
    void aWiderMuteLeavesTheExceptionsInside() {
        mute("#footsteps");
        unmute("block.wool.step");
        Levels before = levels;
        for (String wider : new String[]{"block.wool.*", "block.*", "#page.blocks", "*"}) {
            mute(wider);
            assertSilent("block.wool.step", "block.sand.step");
            unmute(wider);
            assertEquals(before, levels, wider);
        }
        assertPlays("block.wool.step", 100);
        assertSilent("block.sand.step");
    }

    @Test
    void anExceptionFromSeveralMutesEndsWithEachOfThem() {
        mute("#footsteps");
        mute("*");
        unmute("block.wool.step");
        assertPlays("block.wool.step", 100);
        unmute("*");
        assertPlays("block.wool.step", 100);
        mute("*");
        assertSilent("block.wool.step");
        unmute("*");
        unmute("#footsteps");
        assertEquals(Levels.NONE, levels);
    }

    @Test
    void aSoundCanPlayWhileItsFamilyIsMuted() {
        volume("block.sand.step", 30);
        mute("#footsteps");
        unmute("block.wool.step", "block.sand.step");
        assertPlays("block.wool.step", 100);
        assertPlays("block.sand.step", 30);
        assertSilent("block.stone.step");
        assertEntries("#footsteps", "block.sand.step", "block.wool.step");
        assertLevel("#footsteps", 100, false);
        mute("#footsteps");
        assertEntries("#footsteps", "block.sand.step");
        assertSilent("block.wool.step", "block.sand.step");
        unmute("#footsteps");
        assertEntries("block.sand.step");
    }

    @Test
    void anExceptionEndsWithItsMute() {
        mute("*");
        unmute("#footsteps");
        assertPlays("block.wool.step", 100);
        assertSilent("block.wool.break");
        unmute("*");
        assertEquals(Levels.NONE, levels);
        mute("#footsteps");
        unmute("block.wool.step");
        reset("#footsteps");
        assertEquals(Levels.NONE, levels);
        mute("#footsteps");
        volume("block.wool.step", 50);
        assertPlays("block.wool.step", 50);
        volume("#footsteps", 80);
        assertPlays("block.sand.step", 80);
        mute("#footsteps");
        assertSilent("block.wool.step");
    }

    @Test
    void aSoundThatThePlayerMutedStaysMuted() {
        mute("block.wool.step");
        mute("#footsteps");
        unmute("#footsteps");
        assertSilent("block.wool.step");
        assertPlays("block.sand.step", 100);
        unmute("block.wool.step");
        assertEquals(Levels.NONE, levels);
    }

    @Test
    void theSliderStaysWhereThePlayerPutsIt() {
        volume("entity.player.*", 0);
        volume("entity.zombie.*", 0);
        volume("entity.*", 100);
        assertLevel("entity.*", 100, false);
        reset("entity.player.*");
        reset("entity.zombie.*");
        volume("entity.*", 50);
        volume("entity.*", 100);
        assertEquals(Levels.NONE, levels);
    }

    @Test
    void aMuteIsNoLevelSoTheSoundFollowsItsFamilyAfterwards() {
        mute("block.wool.step");
        volume("#footsteps", 50);
        unmute("block.wool.step");
        assertPlays("block.wool.step", 50);
        assertEntries("#footsteps");
    }

    @Test
    void whenAllSoundsAreMutedOneByOneTheRowTakesTheMutesOff() {
        for (String sound : CATALOG.sounds("#footsteps")) mute(sound);
        assertLevel("#footsteps", 100, true);
        unmute("#footsteps");
        assertEquals(Levels.NONE, levels);
        for (String kind : SoundSets.KINDS) mute(kind);
        assertTrue(mix().level("*").muted);
        unmute("*");
        assertEquals(Levels.NONE, levels);
    }

    @Test
    void aMutedGroupOfAnOldFileStillLetsItsSoundsPlay() {
        levels = TestLevels.with(Levels.NONE, Collections.singleton("block.*"), level -> level.withMuted(true));
        levels = TestLevels.with(levels, Collections.singleton("block.wool.step"), level -> level.withMuted(false));
        assertPlays("block.wool.step", 100);
        assertSilent("block.wool.break");
        mute("block.*");
        assertSilent("block.wool.step");
    }

    @Test
    void theSliderOfAKindCountsAlsoForTheGroupsOfAnOldFile() {
        set(30, "entity.*");
        assertLevel("#page.mobs", 30, false);
        set(20, "entity.player.*");
        volume("entity.zombie.step", 10);
        volume("#page.mobs", 50);
        assertPlays("entity.zombie.hurt", 50);
        assertPlays("entity.zombie.step", 10);
        assertPlays("entity.arrow.hit", 30);
        assertPlays("entity.player.hurt", 20);
        volume("#page.mobs", 100);
        assertPlays("entity.zombie.hurt", 100);
        assertPlays("entity.arrow.hit", 30);
    }

    @Test
    void aKindIsOneEntryAlthoughItsSoundsHaveNoCommonGroup() {
        mute("#page.items");
        assertEntries("#page.items");
        assertSilent("entity.arrow.shoot", "item.of_a_later_version.use");
        assertPlays("entity.zombie.hurt", 100);
    }

    @Test
    void entriesOfOtherVersionsStayAndCount() {
        set(20, "step.cloth", "mob.bat.idle", "mob.bat.*", "#set.of.a.later.version");
        assertEntries("#set.of.a.later.version", "mob.bat.*", "mob.bat.idle", "step.cloth");
        mute("#footsteps");
        assertSilent("step.cloth");
        unmute("#footsteps");
        assertPlays("step.cloth", 20);
        assertLevel("mob.bat.*", 20, false);
        volume("mob.bat.*", 30);
        assertFalse(levels.entry("mob.bat.*").muted);
    }

    @Test
    void anyMuteSilencesItsKeyAndNoOtherAndAnyVolumeLeavesOwnOnes() {
        List<String> keys = new ArrayList<String>();
        for (String sound : SOUNDS) for (String key : SoundSets.around(sound)) if (!keys.contains(key)) keys.add(key);
        Random random = new Random(1);
        for (int step = 0; step < 20000; step++) {
            if (step % 25 == 0) levels = Levels.NONE;
            String key = keys.get(random.nextInt(keys.size()));
            int volume = random.nextInt(4) * 33;
            Levels before = levels;
            boolean wasMuted = mix().level(key).muted;
            // A row that is muted except for some sounds is no such row: there the click ends the exceptions.
            if (!wasMuted && !(before.has(key) && before.entry(key).muted)) {
                mute(key);
                assertTrue(mix().level(key).muted, key);
                if (step % 2 == 0) levels = saved(levels);
                unmute(key);
                assertEquals(before, levels, key + " is as before its mute");
                assertEquals(before, saved(levels), key + " is as before in the file");
            }
            int action = random.nextInt(3);
            if (action == 0) volume(key, volume);
            if (action == 1) mute(key);
            if (action == 2) unmute(key);
            for (String sound : SOUNDS) {
                List<String> around = SoundSets.around(sound);
                Level was = before.of(sound), now = levels.of(sound);
                if (!around.contains(key)) {
                    assertEquals(was, now, sound + " is not in " + key);
                    continue;
                }
                boolean own = around.subList(0, around.indexOf(key)).stream().anyMatch(at -> before.has(at) && before.entry(at).volume != null
                    && !(SoundSets.KINDS.contains(key) && SoundId.isGroup(at)));
                assertEquals(action == 0 && !own ? volume : was.volume, now.volume, sound + " in " + key);
                if (action == 1) assertTrue(now.muted, sound + " in " + key);
                if (action == 2 && !was.muted) assertFalse(now.muted, sound + " in " + key);
            }
            if (action == 2) assertFalse(mix().level(key).muted, key);
        }
    }
}
