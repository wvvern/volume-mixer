package dev.volumemixer.core;

import java.io.File;
import java.util.Collection;

// info and warn come from any thread, every other call from the client thread.
public interface Platform {
    String describe();

    File configDir();

    void info(String message);

    void warn(String message, Throwable error);

    void showMessage(String message);

    // id: such as "key.keyboard.f6".
    boolean isKeyDown(String id);

    // button: counted from 0, as GLFW does it.
    boolean isMouseButtonDown(int button);

    // Makes the key the one that opens the settings menu of all mods, unless the player chose one for it already.
    void takeMenuKey(String id);

    // Every sound that the loaded resource packs, the game and its mods define.
    Collection<String> soundIds();

    // In the language of the player, or null when the sound has none.
    String subtitle(String id);

    // The game asks VolumeMixer.gain again for the sounds that play now.
    void refreshVolumes();

    // Stops the last preview and plays the sound at its level. With null it only stops.
    void preview(String id);

    boolean previewing();
}
