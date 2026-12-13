package dev.volumemixer.core.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextFieldTest {
    @Test
    void aPlainFieldTakesNoFormatCodeNoHalfCharacterAndNoControlCharacter() {
        TextField field = new TextField(48);
        assertTrue(field.insert("a\u00a7c\ud83d\ude00b\u007f\n\u00e9"));
        assertEquals("acb\u00e9", field.text());
        assertFalse(field.insert("\ud83d\ude00"), "an emoji arrives as two halves and none of them is kept");
        assertEquals("acb\u00e9", field.text());
    }

    @Test
    void theKeysEditAtTheCursor() {
        TextField field = new TextField(5);
        field.insert("abcd");
        field.key(UiKey.LEFT);
        assertTrue(field.key(UiKey.BACKSPACE));
        assertEquals("abd", field.text());
        assertEquals(2, field.cursor());
        assertTrue(field.key(UiKey.DELETE));
        assertEquals("ab", field.text());
        assertFalse(field.key(UiKey.DELETE), "nothing is after the cursor");
        field.key(UiKey.HOME);
        assertFalse(field.key(UiKey.BACKSPACE), "nothing is before the cursor");
        field.insert("x");
        assertEquals("xab", field.text());
        assertEquals(1, field.cursor());
        assertFalse(field.insert("123"), "a text that would be too long changes nothing");
        assertEquals("xab", field.text());
    }

    @Test
    void theNextEditReplacesASelectedText() {
        TextField field = new TextField(5);
        field.insert("abc");
        field.key(UiKey.SELECT_ALL);
        assertTrue(field.allSelected());
        assertFalse(field.insert("123456"), "a replacement that is too long keeps the text and the selection");
        assertTrue(field.allSelected());
        assertTrue(field.insert("xy"));
        assertEquals("xy", field.text());
        field.key(UiKey.SELECT_ALL);
        assertTrue(field.key(UiKey.BACKSPACE));
        assertEquals("", field.text());
    }
}
