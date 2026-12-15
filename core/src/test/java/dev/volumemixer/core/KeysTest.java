package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class KeysTest {
    @Test
    void aNameGivesTheIdOfTheKeyInAnyCase() {
        assertEquals("key.keyboard.f12", Keys.idOf("F12"));
        assertEquals("key.keyboard.keypad.5", Keys.idOf("KP_5"));
        assertEquals("key.keyboard.right.alt", Keys.idOf("RIGHT_ALT"));
        assertEquals("key.keyboard.q", Keys.idOf("Q"));
        assertEquals("key.keyboard.0", Keys.idOf("0"));
        assertEquals("key.keyboard.page.up", Keys.idOf(" page_up "));
    }

    @Test
    void noKeyAndAnUnknownNameGiveNoKey() {
        assertNull(Keys.idOf(Config.NO_KEY));
        assertNull(Keys.idOf("F13"));
        assertNull(Keys.idOf(""));
    }

    @Test
    void theMenuFindsTheNameOfAPressedKey() {
        assertEquals("F8", Keys.nameOf("key.keyboard.f8"));
        assertEquals("LEFT_BRACKET", Keys.nameOf("key.keyboard.left.bracket"));
        assertEquals("key.keyboard.world.1", Keys.nameOf("key.keyboard.world.1"));
        assertEquals("key.keyboard.world.1", Keys.idOf("key.keyboard.world.1"));
        assertEquals("key.mouse.4", Keys.nameOf("key.mouse.4"));
        assertEquals("key.mouse.4", Keys.idOf("key.mouse.4"));
        assertEquals("key.mouse.middle", Keys.idOf("key.mouse.middle"));
        assertNull(Keys.idOf("key.mouse.99"));
    }

    @Test
    void aMouseButtonCountsFromZero() {
        assertEquals(2, Keys.mouseButton("key.mouse.middle"));
        assertEquals(3, Keys.mouseButton("key.mouse.4"));
        assertEquals(-1, Keys.mouseButton("key.keyboard.f8"));
    }
}
