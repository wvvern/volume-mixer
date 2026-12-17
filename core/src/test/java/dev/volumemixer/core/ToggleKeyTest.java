package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToggleKeyTest {
    private final ToggleKey toggleKey = new ToggleKey();
    private final Set<String> down = new HashSet<String>();

    private boolean poll(String key) {
        return toggleKey.pressed(Config.defaults().withToggleKey(key), down::contains);
    }

    @Test
    void aKeyThatGoesDownIsOnePress() {
        assertFalse(poll("F7"));
        down.add("key.keyboard.f7");
        assertTrue(poll("F7"));
        assertFalse(poll("F7"), "a held key is not pressed again");
        down.clear();
        assertFalse(poll("F7"));
        down.add("key.keyboard.f7");
        assertTrue(poll("F7"));
    }

    @Test
    void withoutAKeyNothingIsPressed() {
        down.add("key.keyboard.f7");
        assertFalse(poll(Config.NO_KEY));
        assertFalse(poll("no such key"));
    }

    @Test
    void aKeyWithoutANameIsFoundByItsId() {
        down.add("key.keyboard.world.1");
        assertTrue(poll("key.keyboard.world.1"));
    }

    @Test
    void aKeyBoundWhileItIsDownIsAPress() {
        down.add("key.keyboard.k");
        assertFalse(poll("F7"));
        assertTrue(poll("k"));
    }
}
