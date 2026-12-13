package dev.volumemixer.core.sounds;

import dev.volumemixer.core.sounds.Catalog.Row;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogTest {
    private static final Set<String> SHUT = Collections.<String>emptySet();

    private static Catalog of(String... sounds) {
        return new Catalog(Arrays.asList(sounds), sound -> null);
    }

    private static Catalog withSubtitles(String... soundsAndSubtitles) {
        Map<String, String> subtitles = new HashMap<String, String>();
        for (int i = 0; i < soundsAndSubtitles.length; i += 2) subtitles.put(soundsAndSubtitles[i], soundsAndSubtitles[i + 1]);
        return new Catalog(subtitles.keySet(), subtitles::get);
    }

    // What is under an open page. "  > Wool [block.wool.*]": the depth, and ">" for a group that is shut or "v" for an open one.
    private static void assertRows(Catalog catalog, String page, Set<String> open, String... expected) {
        Set<String> opened = new HashSet<String>(open);
        opened.add(page);
        List<String> rows = new ArrayList<String>();
        for (Row row : catalog.rows(opened)) if (row.depth > 0) rows.add(line(row, row.depth - 1));
        assertEquals(Arrays.asList(expected), rows);
    }

    private static String line(Row row, int depth) {
        return String.join("", Collections.nCopies(depth, "  ")) + (row.open ? "v " : row.folds ? "> " : "") + row.name + " [" + row.key + "]";
    }

    @Test
    void theSoundsOf189HaveNamesFromTheTable() {
        Catalog catalog = of("step.cloth", "random.successful_hit", "records.13", "gui.button.press");
        assertEquals("Wool: step, dig", catalog.name("step.cloth"));
        assertEquals("Your arrow hits a player", catalog.name("random.successful_hit"));
        assertEquals("Disc 13", catalog.name("records.13"));
        assertEquals("Silverfish, endermite", catalog.name("mob.silverfish.*"), "also a group that the game does not have");
    }

    @Test
    void theWoolOf1122HasItsNameOfToday() {
        Catalog catalog = withSubtitles("block.cloth.step", "Footsteps");
        assertEquals("Wool: step", catalog.name("block.cloth.step"));
        assertEquals("Wool", catalog.name("block.cloth.*"));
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
        assertEquals("Iron golem", catalog.name("entity.iron_golem.*"));
        assertEquals("Create", catalog.name("create:*"));
        assertEquals("Block saw", catalog.name("create:block.saw.*"));
        assertEquals("Lobby", catalog.name("lobby.*"));
    }

    @Test
    void twoSoundsNeverHaveTheSameName() {
        Catalog catalog = withSubtitles("entity.cat.ambient", "Meow", "entity.generic.cat", "Meow", "entity.cat.generic", "Meow");
        Set<String> names = new HashSet<String>();
        for (String sound : catalog.sounds("*")) assertTrue(names.add(catalog.name(sound)), catalog.name(sound));
    }

    @Test
    void aPageShowsItsKindsWithoutTheirFirstWord() {
        Catalog catalog = of("block.wool.step", "block.wool.break", "block.lava.pop", "entity.tnt.primed", "entity.zombie.hurt");
        assertRows(catalog, "#page.blocks", SHUT, "Lava: pop [block.lava.pop]", "Tnt: primed [entity.tnt.primed]",
                "> Wool [block.wool.*]");
        assertRows(catalog, "#page.blocks", Collections.singleton("block.wool.*"), "Lava: pop [block.lava.pop]", "Tnt: primed [entity.tnt.primed]",
                "v Wool [block.wool.*]", "  Break [block.wool.break]", "  Step [block.wool.step]");
    }

    @Test
    void aGroupWithSoundsOnOtherPagesHasNoRow() {
        Catalog catalog = of("random.chestopen", "random.click", "random.bow", "game.player.hurt", "game.player.die",
                "game.hostile.hurt", "game.hostile.die", "game.tnt.primed");
        assertRows(catalog, "#page.blocks", SHUT, "Button, lever, dispenser clicks [random.click]", "Chest opens [random.chestopen]",
                "TNT fizzes [game.tnt.primed]");
        assertRows(catalog, "#page.mobs", SHUT, "> Player [game.player.*]", "> Any monster [game.hostile.*]");
    }

    @Test
    void thePagesWithSoundsAreTheFirstLevel() {
        List<String> keys = new ArrayList<String>();
        for (Row row : of("block.wool.step", "item.bucket.fill", "create:saw").rows(SHUT)) keys.add(row.depth + row.key);
        assertEquals(Arrays.asList("0#page.blocks", "0#page.items", "0#page.other"), keys);
    }

    @Test
    void discsAreAGroupAmongTheMusic() {
        assertRows(of("music.menu", "music.nether.a", "music.nether.b", "record.13", "record.cat"), "#page.music", SHUT,
                "> Discs [record.*]", "Main menu [music.menu]", "> Nether [music.nether.*]");
    }

    @Test
    void aModHasOneRowInOtherAndUnknownFirstWordsToo() {
        Catalog catalog = of("ui.button.click", "lobby.ding", "lobby.dong", "create:block.saw.step", "create:belt", "voice:on");
        assertRows(catalog, "#page.other", SHUT, "> Lobby [lobby.*]", "Menu button clicks [ui.button.click]",
                "> Create [create:*]", "> Voice [voice:*]");
        assertRows(catalog, "#page.other", new HashSet<String>(Arrays.asList("create:*", "lobby.*")), "v Lobby [lobby.*]", "  Ding [lobby.ding]",
                "  Dong [lobby.dong]", "Menu button clicks [ui.button.click]", "v Create [create:*]", "  Belt [create:belt]",
                "  Block saw: step [create:block.saw.step]", "> Voice [voice:*]");
    }

    @Test
    void theFilterLooksInIdsNamesAndSubtitles() {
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
