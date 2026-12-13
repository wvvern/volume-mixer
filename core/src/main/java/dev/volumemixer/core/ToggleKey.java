package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;

import java.util.function.Predicate;

final class ToggleKey {
    private boolean wasDown;

    // isDown: for the id of a key.
    boolean pressed(Config config, Predicate<String> isDown) {
        String key = Keys.idOf(config.toggleKey);
        boolean down = key != null && isDown.test(key), pressed = down && !wasDown;
        wasDown = down;
        return pressed;
    }
}
