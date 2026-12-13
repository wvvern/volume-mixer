package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class KeysTest {
    @Test
    void aNameGivesTheKeyOfTheGameAndOfLwjgl2() {
        assertEquals("key.keyboard.f8", Keys.byName("F8").minecraftName);
        assertEquals(0x42, Keys.byName("F8").lwjgl2);
        assertEquals("key.keyboard.keypad.5", Keys.byName("KP_5").minecraftName);
        assertEquals("key.keyboard.right.alt", Keys.byName("RIGHT_ALT").minecraftName);
        assertEquals("key.keyboard.q", Keys.byName("Q").minecraftName);
        assertEquals(0x10, Keys.byName("Q").lwjgl2);
        assertEquals(0x0B, Keys.byName("0").lwjgl2);
    }

    @Test
    void aNameReadsInAnyCaseAndWithSpacesAround() {
        assertNotNull(Keys.byName("PAGE_UP"));
        assertSame(Keys.byName("PAGE_UP"), Keys.byName(" page_up "));
    }

    @Test
    void noKeyAndAnUnknownNameGiveNoKey() {
        assertNull(Keys.byName(Config.NO_KEY));
        assertNull(Keys.byName("F13"));
        assertNull(Keys.byName(""));
    }

    @Test
    void theMenuFindsTheNameOfAPressedKey() {
        assertEquals("F8", Keys.nameOf("key.keyboard.f8"));
        assertEquals("LEFT_BRACKET", Keys.nameOf("key.keyboard.left.bracket"));
        assertEquals("key.keyboard.world.1", Keys.nameOf("key.keyboard.world.1"));
        assertEquals("key.keyboard.world.1", Keys.idOf("key.keyboard.world.1"));
        assertEquals("key.keyboard.f8", Keys.idOf(" f8 "));
        assertNull(Keys.idOf("NONE"));
    }
}
