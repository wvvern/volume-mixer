package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;

import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;

final class HotKeys {
    enum Action { SETTINGS, TOGGLE }

    private final Set<Action> held = EnumSet.noneOf(Action.class);

    Set<Action> pressed(Config config, Predicate<Keys.Key> isDown) {
        Set<Action> pressed = EnumSet.noneOf(Action.class);
        for (Action action : Action.values()) {
            Keys.Key key = Keys.byName(action == Action.SETTINGS ? config.settingsKey : config.toggleKey);
            if (key == null || !isDown.test(key)) held.remove(action);
            else if (held.add(action)) pressed.add(action);
        }
        return pressed;
    }
}
