package dev.volumemixer.core.config;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundIdTest {
    private static void assertGroups(String key, String... groups) {
        List<String> wider = new ArrayList<String>();
        for (String at = SoundId.wider(key); at != null; at = SoundId.wider(at)) wider.add(at);
        assertEquals(Arrays.asList(groups), wider, key);
    }

    @Test
    void eachSoundIsInItsGroupsFromTheNearestToAll() {
        assertGroups("entity.zombie.hurt", "entity.zombie.hurt.*", "entity.zombie.*", "entity.*", "*");
        assertGroups("create:saw.start", "create:saw.start.*", "create:saw.*", "create:*", "*");
        assertGroups("create:saw", "create:saw.*", "create:*", "*");
        assertGroups("my.mod:saw", "my.mod:saw.*", "my.mod:*", "*");
        assertGroups("note", "note.*", "*");
        assertGroups("entity.zombie.*", "entity.*", "*");
        assertGroups("*");
    }

    @Test
    void onlyTheNamespaceOfTheGameIsLeftOutAndTheCaseStays() {
        assertEquals("fireworks.largeBlast", SoundId.shorten("minecraft:fireworks.largeBlast"));
        assertEquals("create:saw", SoundId.shorten("create:saw"));
        assertEquals("random.orb", SoundId.shorten("random.orb"));
    }

    @Test
    void aStarIsOnlyTheLastPartOfAKey() {
        for (String key : new String[]{"*", "entity.*", "create:*", "create:saw.*", "random.orb", "create:saw"}) assertTrue(SoundId.isKey(key), key);
        for (String key : new String[]{"", "a*", "*.step", "a.*.b", "a.**", ".*", ":*", "minecraft:*", "minecraft:a"}) {
            assertFalse(SoundId.isKey(key), key);
        }
    }
}
