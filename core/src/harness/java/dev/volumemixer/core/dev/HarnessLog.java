package dev.volumemixer.core.dev;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;

public final class HarnessLog {
    private static volatile File file;

    private HarnessLog() {}

    static void open(File dir) {
        file = new File(dir, "log.txt");
    }

    public static void log(String line) {
        File to = file;
        if (to != null) append(to, line + System.lineSeparator());
    }

    public static void fail(String reason) {
        log("! " + reason);
    }

    private static synchronized void append(File to, String text) {
        try {
            Files.write(to.toPath(), text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }
}
