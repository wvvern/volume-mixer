package dev.volumemixer.core;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Keys {
    private static final String ID_START = "key.keyboard.", MOUSE = "key.mouse.";
    private static final List<String> MOUSE_BUTTONS = Arrays.asList("left", "right", "middle");
    // As many as the controls of 1.8.9 name.
    private static final int MAX_MOUSE_BUTTONS = 16;
    private static final int FUNCTION_KEYS = 12;

    private static final Map<String, String> IDS = new HashMap<String, String>();

    static {
        for (int i = 1; i <= FUNCTION_KEYS; i++) put("F" + i, "f" + i);
        for (char letter = 'a'; letter <= 'z'; letter++) put(String.valueOf(letter).toUpperCase(Locale.ROOT), String.valueOf(letter));
        for (int i = 0; i <= 9; i++) {
            put(String.valueOf(i), String.valueOf(i));
            put("KP_" + i, "keypad." + i);
        }
        put("KP_MULTIPLY", "keypad.multiply");
        put("KP_DIVIDE", "keypad.divide");
        put("KP_SUBTRACT", "keypad.subtract");
        put("KP_ADD", "keypad.add");
        put("KP_DECIMAL", "keypad.decimal");
        put("KP_ENTER", "keypad.enter");
        put("SPACE", "space");
        put("MINUS", "minus");
        put("EQUAL", "equal");
        put("LEFT_BRACKET", "left.bracket");
        put("RIGHT_BRACKET", "right.bracket");
        put("BACKSLASH", "backslash");
        put("SEMICOLON", "semicolon");
        put("APOSTROPHE", "apostrophe");
        put("COMMA", "comma");
        put("PERIOD", "period");
        put("SLASH", "slash");
        put("LEFT_SHIFT", "left.shift");
        put("RIGHT_SHIFT", "right.shift");
        put("CAPS_LOCK", "caps.lock");
        put("SCROLL_LOCK", "scroll.lock");
        put("NUM_LOCK", "num.lock");
        put("PAUSE", "pause");
        put("RIGHT_ALT", "right.alt");
        put("LEFT_ALT", "left.alt");
        put("LEFT_CONTROL", "left.control");
        put("RIGHT_CONTROL", "right.control");
        put("BACKSPACE", "backspace");
        put("ENTER", "enter");
        put("ESCAPE", "escape");
        put("TAB", "tab");
        put("LEFT", "left");
        put("RIGHT", "right");
        put("UP", "up");
        put("DOWN", "down");
        put("GRAVE", "grave.accent");
        put("INSERT", "insert");
        put("DELETE", "delete");
        put("HOME", "home");
        put("END", "end");
        put("PAGE_UP", "page.up");
        put("PAGE_DOWN", "page.down");
    }

    private Keys() {}

    private static void put(String name, String idEnd) {
        IDS.put(name, ID_START + idEnd);
    }

    // What the settings file holds for the key with this id. A key without a name, such as one of another keyboard, stands there with its id.
    public static String nameOf(String id) {
        for (Map.Entry<String, String> key : IDS.entrySet()) if (key.getValue().equals(id)) return key.getKey();
        return id;
    }

    // Such as "key.keyboard.f6", which the game gives a key on every version since 1.13. Null for what is no key.
    public static String idOf(String name) {
        String id = IDS.get(name.trim().toUpperCase(Locale.ROOT));
        return id != null ? id : name.trim().startsWith(ID_START) || mouseButton(name.trim()) >= 0 ? name.trim() : null;
    }

    // The button of an id such as "key.mouse.4", counted from 0 as the game does, or -1 for no button.
    public static int mouseButton(String id) {
        if (!id.startsWith(MOUSE)) return -1;
        int named = MOUSE_BUTTONS.indexOf(id.substring(MOUSE.length()));
        if (named >= 0) return named;
        try {
            int button = Integer.parseInt(id.substring(MOUSE.length())) - 1;
            return button >= MOUSE_BUTTONS.size() && button < MAX_MOUSE_BUTTONS ? button : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
