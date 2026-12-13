package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HotKeysTest {
    private static final Config CONFIG = new Config(true, Config.defaults().levels, "F8", "F7");

    private final HotKeys hotKeys = new HotKeys();
    private final Set<Keys.Key> down = new HashSet<Keys.Key>();

    private Set<HotKeys.Action> poll(Config config) {
        return hotKeys.pressed(config, down::contains);
    }

    @Test
    void aKeyThatGoesDownIsOnePress() {
        assertEquals(Collections.emptySet(), poll(CONFIG));
        down.add(Keys.byName("F8"));
        assertEquals(EnumSet.of(HotKeys.Action.SETTINGS), poll(CONFIG));
        assertEquals(Collections.emptySet(), poll(CONFIG), "a held key is not pressed again");
        down.clear();
        assertEquals(Collections.emptySet(), poll(CONFIG));
        down.add(Keys.byName("F8"));
        assertEquals(EnumSet.of(HotKeys.Action.SETTINGS), poll(CONFIG));
    }

    @Test
    void eachActionFollowsItsOwnKey() {
        down.add(Keys.byName("F7"));
        assertEquals(EnumSet.of(HotKeys.Action.TOGGLE), poll(CONFIG));
        down.add(Keys.byName("F8"));
        assertEquals(EnumSet.of(HotKeys.Action.SETTINGS), poll(CONFIG));
    }

    @Test
    void anActionWithoutAKeyIsNeverPressed() {
        down.add(Keys.byName("F8"));
        down.add(Keys.byName("F7"));
        assertEquals(Collections.emptySet(), poll(new Config(true, Config.defaults().levels, Config.NO_KEY, "no such key")));
    }

    @Test
    void aKeyBoundWhileItIsDownIsAPress() {
        down.add(Keys.byName("K"));
        assertEquals(Collections.emptySet(), poll(CONFIG));
        assertEquals(EnumSet.of(HotKeys.Action.TOGGLE), poll(new Config(true, Config.defaults().levels, "F8", "k")));
    }
}
