package dev.volumemixer.core.config;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundSetsTest {
    private static void assertSets(String kind, String family, String... sounds) {
        for (String sound : sounds) {
            assertEquals("#page." + kind, SoundSets.kind(sound), sound);
            assertEquals(family == null ? null : "#" + family, SoundSets.family(sound), sound);
        }
    }

    @Test
    void theNamesInTheSettingsFilesStay() {
        Set<String> families = new TreeSet<String>();
        for (String kind : SoundSets.KINDS) families.addAll(SoundSets.families(kind));
        assertEquals(new TreeSet<String>(Arrays.asList("#footsteps", "#building", "#doors", "#redstone", "#anvils", "#monsters", "#animals",
                "#villagers", "#bosses", "#hits", "#bows", "#eating", "#pickups", "#music", "#menu_music", "#discs", "#rain", "#caves", "#water",
                "#portals", "#explosions", "#notes", "#clicks")), families);
        assertEquals(Arrays.asList("#page.blocks", "#page.mobs", "#page.items", "#page.music", "#page.ambience", "#page.other"), SoundSets.KINDS);
        for (String set : families) assertTrue(SoundSets.isSet(set) && SoundId.isKey(set), set);
    }

    @Test
    void aSoundIsInTheSameSetsUnderItsOldAndItsNewName() {
        assertSets("blocks", "footsteps", "step.cloth", "block.cloth.step", "block.wool.step", "block.wool.fall");
        assertSets("blocks", "building", "dig.cloth", "block.wool.break", "block.wool.place");
        assertSets("blocks", "doors", "random.chestopen", "block.enderchest.open", "block.ender_chest.open");
        assertSets("blocks", "redstone", "random.click", "tile.piston.in", "block.piston.contract", "block.stone_button.click_on");
        assertSets("mobs", "monsters", "mob.zombie.say", "entity.zombie.ambient", "mob.endermen.portal",
                "entity.endermen.teleport", "entity.enderman.teleport");
        assertSets("mobs", "animals", "mob.cow.say", "entity.cow.ambient", "entity.wolf_big.ambient");
        assertSets("mobs", "bosses", "mob.enderdragon.growl", "entity.enderdragon.growl", "entity.ender_dragon.growl");
        assertSets("items", "hits", "game.player.hurt", "entity.player.hurt", "entity.player.attack.crit");
        assertSets("items", "bows", "random.successful_hit", "entity.arrow.hit_player", "random.bow", "entity.arrow.shoot");
        assertSets("items", "eating", "random.eat", "entity.generic.eat");
        assertSets("items", "pickups", "random.orb", "entity.experience_orb.pickup");
        assertSets("ambience", "rain", "ambient.weather.rain", "weather.rain", "weather.rain.above", "entity.lightning_bolt.thunder");
        assertSets("ambience", "caves", "ambient.cave.cave", "ambient.cave");
        assertSets("ambience", "water", "liquid.water", "block.water.ambient", "game.player.swim", "entity.player.swim");
        assertSets("ambience", "portals", "portal.travel", "block.portal.travel");
        assertSets("music", "music", "music.game", "music.overworld.forest");
        assertSets("music", "menu_music", "music.menu");
        assertSets("music", "discs", "records.13", "record.13", "music_disc.13");
        assertSets("other", "explosions", "random.explode", "entity.generic.explode");
        assertSets("other", "notes", "note.pling", "block.note.pling", "block.note_block.pling");
        assertSets("other", "clicks", "gui.button.press", "ui.button.click");
    }

    @Test
    void theStepsAndCallsOfMobsAreNoFootstepsAndNoHits() {
        assertSets("mobs", "monsters", "mob.zombie.step", "entity.zombie.step", "entity.zombie.hurt",
                "entity.wither_skeleton.hurt", "creeper.primed");
        assertSets("mobs", null, "mob.irongolem.walk", "entity.iron_golem.step", "entity.mob_of_a_later_version.step");
    }

    @Test
    void aSoundOfAModIsInTheKindOfItsFamilyAndElseInOther() {
        assertSets("blocks", "footsteps", "create:block.saw.step");
        assertSets("other", null, "create:saw.start", "create:block.saw.start", "lobby.ding", "note");
    }

    @Test
    void theKeysAroundASetAreTheWiderSets() {
        assertEquals(Arrays.asList("#footsteps", "#page.blocks", "*"), SoundSets.around("#footsteps"));
        assertEquals(Arrays.asList("#page.blocks", "*"), SoundSets.around("#page.blocks"));
        assertEquals(Arrays.asList("entity.zombie.*", "entity.*", "*"), SoundSets.around("entity.zombie.*"));
        assertEquals(Arrays.asList("#set.of.a.later.version", "*"), SoundSets.around("#set.of.a.later.version"));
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
