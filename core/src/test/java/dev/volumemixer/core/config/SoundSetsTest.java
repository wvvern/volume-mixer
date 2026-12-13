package dev.volumemixer.core.config;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundSetsTest {
    private static void assertSets(String page, String family, String... sounds) {
        for (String sound : sounds) {
            assertEquals("#page." + page, SoundSets.page(sound), sound);
            assertEquals(family == null ? null : "#" + family, SoundSets.family(sound), sound);
        }
    }

    @Test
    void theNamesInTheSettingsFilesStay() {
        assertEquals(Arrays.asList("#footsteps", "#building", "#hits", "#explosions", "#pickups", "#notes", "#doors", "#redstone", "#anvils",
                "#portals", "#villagers", "#bosses", "#rain", "#music"), SoundSets.FAMILIES);
        assertEquals(Arrays.asList("#page.blocks", "#page.mobs", "#page.items", "#page.music", "#page.ambience", "#page.other"), SoundSets.PAGES);
        for (String set : SoundSets.FAMILIES) assertTrue(SoundSets.isSet(set) && SoundId.isKey(set), set);
    }

    @Test
    void aSoundIsInTheSameSetsUnderItsOldAndItsNewName() {
        assertSets("blocks", "footsteps", "step.cloth", "block.cloth.step", "block.wool.step", "block.wool.fall");
        assertSets("blocks", "building", "dig.cloth", "block.wool.break", "block.wool.place");
        assertSets("mobs", "hits", "game.player.hurt", "entity.player.hurt", "entity.player.attack.crit");
        assertSets("items", "hits", "random.successful_hit", "entity.arrow.hit_player");
        assertSets("blocks", "explosions", "random.explode", "entity.generic.explode");
        assertSets("items", "pickups", "random.orb", "entity.experience_orb.pickup");
        assertSets("blocks", "notes", "note.pling", "block.note.pling", "block.note_block.pling");
        assertSets("blocks", "doors", "random.chestopen", "block.enderchest.open", "block.ender_chest.open");
        assertSets("blocks", "redstone", "random.click", "tile.piston.in", "block.piston.contract", "block.stone_button.click_on");
        assertSets("mobs", "bosses", "mob.enderdragon.growl", "entity.enderdragon.growl", "entity.ender_dragon.growl");
        assertSets("ambience", "rain", "ambient.weather.rain", "weather.rain", "weather.rain.above", "entity.lightning_bolt.thunder");
        assertSets("music", "music", "music.game", "music.overworld.forest");
        assertSets("music", null, "records.13", "record.13", "music_disc.13");
    }

    @Test
    void theStepsAndCallsOfMobsAreNoFootstepsAndNoHits() {
        assertSets("mobs", null, "mob.zombie.step", "entity.zombie.step", "entity.zombie.hurt", "entity.wither_skeleton.hurt", "creeper.primed");
    }

    @Test
    void soundsOfModsAndOfNoKnownKindAreOnThePageOther() {
        assertSets("other", "footsteps", "create:block.saw.step");
        assertSets("other", null, "create:saw.start", "lobby.ding", "ui.button.click", "gui.button.press", "note");
    }

    @Test
    void theKeysAroundASoundGoFromTheNearestToAll() {
        assertEquals(Arrays.asList("block.wool.step", "#footsteps", "block.wool.step.*", "block.wool.*", "block.*", "#page.blocks", "*"),
                SoundSets.around("block.wool.step"));
        assertEquals(Arrays.asList("create:saw", "create:saw.*", "create:*", "#page.other", "*"), SoundSets.around("create:saw"));
    }

    @Test
    void manyStrangeIdsDoNotDisturbTheOthers() {
        for (int i = 0; i < 20000; i++) SoundSets.around("server.sound." + i);
        assertEquals("#footsteps", SoundSets.around("step.cloth").get(1));
    }
}
