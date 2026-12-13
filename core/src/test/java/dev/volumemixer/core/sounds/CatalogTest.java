package dev.volumemixer.core.sounds;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogTest {
    private static Catalog of(String... sounds) {
        return new Catalog(Arrays.asList(sounds), sound -> null);
    }

    private static Catalog withSubtitles(String... soundsAndSubtitles) {
        Map<String, String> subtitles = new HashMap<String, String>();
        for (int i = 0; i < soundsAndSubtitles.length; i += 2) subtitles.put(soundsAndSubtitles[i], soundsAndSubtitles[i + 1]);
        return new Catalog(subtitles.keySet(), subtitles::get);
    }

    @Test
    void theSoundsOf189HaveNamesFromTheTable() {
        Catalog catalog = of("step.cloth", "random.successful_hit", "records.13", "gui.button.press");
        assertEquals("Wool: step, dig", catalog.name("step.cloth"));
        assertEquals("Your arrow hits a player", catalog.name("random.successful_hit"));
        assertEquals("Disc 13", catalog.name("records.13"));
    }

    @Test
    void theWoolOf1122HasItsNameOfToday() {
        Catalog catalog = withSubtitles("block.cloth.step", "Footsteps");
        assertEquals("Wool: step", catalog.name("block.cloth.step"));
        assertEquals(Collections.singletonList("block.cloth.step"), catalog.find("wool"));
    }

    @Test
    void aSubtitleIsTheNameAndTheIdTellsEqualOnesApart() {
        Catalog catalog = withSubtitles("entity.zombie.ambient", "Zombie groans",
                "block.wool.break", "Block broken",
                "block.sand.break", "Block broken", "block.note_block.harp", "Note Block plays",
                "block.note_block.bass", "Note Block plays", "block.wool.hit", null);
        assertEquals("Zombie groans", catalog.name("entity.zombie.ambient"));
        assertEquals("Wool: break", catalog.name("block.wool.break"));
        assertEquals("Wool: dig", catalog.name("block.wool.hit"));
        assertEquals("Note Block plays (harp)", catalog.name("block.note_block.harp"));
    }

    @Test
    void withoutASubtitleTheIdGivesTheName() {
        Catalog catalog = of();
        assertEquals("Iron golem: hurt", catalog.name("entity.iron_golem.hurt"));
        assertEquals("Saw: start", catalog.name("create:saw.start"));
        assertEquals("Ding", catalog.name("lobby:ding"));
        assertEquals("Lobby: ding", catalog.name("lobby.ding"));
        assertEquals("Music: overworld forest", catalog.name("music.overworld.forest"));
    }

    @Test
    void twoSoundsNeverHaveTheSameName() {
        Catalog catalog = withSubtitles("entity.cat.ambient", "Meow", "entity.generic.cat", "Meow", "entity.cat.generic", "Meow");
        Set<String> names = new HashSet<String>();
        for (String sound : catalog.sounds("*")) assertTrue(names.add(catalog.name(sound)), catalog.name(sound));
    }

    @Test
    void withoutWordsEverySoundIsFoundByNameAndThoseOfModsLast() {
        Catalog catalog = of("create:belt", "ui.button.click", "block.wool.step", "block.anvil.use");
        assertEquals(Arrays.asList("block.anvil.use", "ui.button.click", "block.wool.step", "create:belt"), catalog.find(" "));
    }

    @Test
    void theSearchLooksInIdsNamesAndSubtitles() {
        Catalog catalog = withSubtitles("entity.zombie.ambient", "Zombie groans", "entity.zombie.hurt", "Zombie hurts",
                "step.cloth", null, "create:saw", null);
        assertEquals(Arrays.asList("entity.zombie.ambient", "entity.zombie.hurt"), catalog.find(" ZOMBIE  entity"));
        assertEquals(Collections.singletonList("entity.zombie.ambient"), catalog.find("groan"));
        assertEquals(Collections.singletonList("step.cloth"), catalog.find("wool step"));
        assertEquals(Collections.singletonList("entity.zombie.hurt"), catalog.find("minecraft:entity.zombie.hurt"));
        assertEquals(Collections.singletonList("create:saw"), catalog.find("create:"));
        assertEquals(Collections.emptyList(), catalog.find("nothing"));
    }

    @Test
    void theSoundsOfASetAreThoseOfTheGame() {
        Catalog catalog = of("block.wool.step", "create:block.saw.step", "entity.zombie.step");
        assertEquals(Arrays.asList("block.wool.step", "create:block.saw.step"), catalog.sounds("#footsteps"));
        assertTrue(catalog.has("#footsteps"));
        assertFalse(catalog.has("#rain"));
        assertEquals(Collections.emptyList(), catalog.sounds("#rain"));
    }
}
