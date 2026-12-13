package dev.volumemixer.core.sounds;

import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.SoundSets;
import dev.volumemixer.core.config.TestLevels;
import dev.volumemixer.core.sounds.Mix.State;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
        levels = mix().muted(Arrays.asList(keys), true);
    }

    private void unmute(String... keys) {
        levels = mix().muted(Arrays.asList(keys), false);
    }

    private void volume(String key, int volume) {
        levels = mix().volume(Collections.singleton(key), volume);
    }

    private void reset(String key) {
        levels = mix().reset(Collections.singleton(key));
    }

    private void set(int volume, String... keys) {
        levels = TestLevels.with(levels, Arrays.asList(keys), level -> level.withVolume(volume));
    }

    private void assertPlays(String sound, int volume) {
        assertEquals(Level.FULL.withVolume(volume), levels.of(sound), sound);
    }

    private void assertSilent(String... sounds) {
        for (String sound : sounds) assertTrue(levels.of(sound).muted, sound);
    }

    private State state(String key) {
        return mix().state(key);
    }

    private void assertChanges(String... keys) {
        assertEquals(Arrays.asList(keys), mix().changes());
    }

    private void assertState(String key, int volume, boolean muted, boolean mixed, boolean changed) {
        State state = state(key);
        assertEquals(Level.FULL.withVolume(volume).withMuted(muted), state.level, key);
        assertEquals(mixed, state.mixed, key + " is mixed");
        assertEquals(changed, state.changed, key + " is changed");
    }

    @Test
    void aMutedFamilyIsOneChangeAlsoForLaterSounds() {
        mute("#footsteps");
        assertChanges("#footsteps");
        assertState("#footsteps", 100, true, false, true);
        assertState("block.wool.*", 100, false, true, false);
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
                assertTrue(state(key).level.muted, key);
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
            assertState(key, 70, false, true, true);
            reset(key);
            assertChanges("block.wool.step");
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
        assertState("#footsteps", 70, false, false, true);
    }

    @Test
    void aRowWhoseSoundsAllHaveTheirOwnLevelStillMoves() {
        for (String key : new String[]{"#footsteps", "block.sand.*", "#page.blocks", "*"}) {
            levels = Levels.NONE;
            for (String sound : CATALOG.sounds(key)) volume(sound, 20);
            volume(key, 70);
            assertState(key, 70, false, false, true);
            for (String sound : CATALOG.sounds(key)) assertPlays(sound, 20);
            volume(key, 100);
            assertState(key, 20, false, false, false);
        }
    }

    @Test
    void aWiderMuteEndsTheExceptionsInside() {
        mute("#footsteps");
        unmute("block.wool.step");
        mute("*");
        unmute("*");
        assertSilent("block.wool.step", "block.sand.step");
        assertChanges("#footsteps");
    }

    @Test
    void aSoundCanPlayWhileItsFamilyIsMuted() {
        volume("block.sand.step", 30);
        mute("#footsteps");
        unmute("block.wool.step", "block.sand.step");
        assertPlays("block.wool.step", 100);
        assertPlays("block.sand.step", 30);
        assertSilent("block.stone.step");
        assertChanges("#footsteps", "block.sand.step", "block.wool.step");
        assertState("#footsteps", 100, false, true, true);
        mute("#footsteps");
        assertChanges("#footsteps", "block.sand.step");
        assertSilent("block.wool.step", "block.sand.step");
        unmute("#footsteps");
        assertChanges("block.sand.step");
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
    void aMuteIsNoLevelSoTheSoundFollowsItsFamilyAfterwards() {
        mute("block.wool.step");
        volume("#footsteps", 50);
        unmute("block.wool.step");
        assertPlays("block.wool.step", 50);
        assertChanges("#footsteps");
    }

    @Test
    void whenAllSoundsAreMutedOneByOneTheRowTakesTheMutesOff() {
        levels = TestLevels.with(Levels.NONE, CATALOG.sounds("#footsteps"), level -> level.withMuted(true));
        assertState("#footsteps", 100, true, false, false);
        unmute("#footsteps");
        assertEquals(Levels.NONE, levels);
        for (String page : SoundSets.PAGES) mute(page);
        assertTrue(state("*").level.muted);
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
    void aPageIsOneChangeAlthoughItsSoundsHaveNoCommonGroup() {
        mute("#page.items");
        assertChanges("#page.items");
        assertSilent("entity.arrow.shoot", "item.of_a_later_version.use");
        assertPlays("entity.player.hurt", 100);
    }

    @Test
    void allResultsOfAFilterChangeTogether() {
        List<String> found = CATALOG.find("sand");
        levels = mix().volume(found, 40);
        assertChanges("block.sand.break", "block.sand.fall", "block.sand.step");
        State state = mix().state(found);
        assertTrue(state.level.volume == 40 && state.changed && !state.mixed);
        assertTrue(mix().state(CATALOG.find("block")).mixed);
        levels = mix().reset(found);
        assertEquals(Levels.NONE, levels);
    }

    @Test
    void entriesOfOtherVersionsStayAndCount() {
        set(20, "step.cloth", "mob.bat.idle", "mob.bat.*", "#set.of.a.later.version");
        assertChanges("#set.of.a.later.version", "mob.bat.*", "mob.bat.idle", "step.cloth");
        mute("#footsteps");
        assertSilent("step.cloth");
        unmute("#footsteps");
        assertPlays("step.cloth", 20);
        assertState("mob.bat.*", 20, false, false, true);
        volume("mob.bat.*", 30);
        assertFalse(levels.entries().get("mob.bat.*").forced);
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
            boolean wasMuted = state(key).level.muted;
            boolean exceptions = before.entries().values().stream().anyMatch(entry -> entry.forced && !entry.muted);
            if (!wasMuted && !exceptions) {
                mute(key);
                unmute(key);
                assertEquals(before.entries(), levels.entries(), key + " is as before its mute");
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
                boolean own = around.subList(0, around.indexOf(key)).stream().anyMatch(at -> before.has(at) && before.entry(at).volume != null);
                assertEquals(action == 0 && !own ? volume : was.volume, now.volume, sound + " in " + key);
                if (action == 1) assertTrue(now.muted, sound + " in " + key);
                if (action == 2 && !was.muted) assertFalse(now.muted, sound + " in " + key);
            }
            if (action == 2) assertFalse(state(key).level.muted, key);
        }
    }
}
