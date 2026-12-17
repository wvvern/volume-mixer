// Synced from settings-ui (Apache-2.0).
package dev.volumemixer.settingsui.api;

public interface Settings<S> {
    S now();

    void show(S next);

    boolean keep();

    default void left() {}
}
