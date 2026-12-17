package dev.volumemixer.core;

import java.io.File;
import java.util.Collection;

public interface Platform {
    String describe();

    File configDir();

    void info(String message);

    void warn(String message, Throwable error);

    void showMessage(String message);

    boolean isKeyDown(String id);

    Collection<String> soundIds();

    String subtitle(String id);

    void refreshVolumes();

    void preview(String id);

    boolean previewing();
}
