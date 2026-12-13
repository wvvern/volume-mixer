package dev.volumemixer.core;

import dev.volumemixer.core.ui.ScreenInput;

public interface DevHooks {
    DevHooks NONE = new DevHooks() {};

    default void tick() {}

    default ScreenInput screenInput() { return ScreenInput.NONE; }
}
