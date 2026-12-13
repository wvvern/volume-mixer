package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;
import dev.volumemixer.core.config.ConfigCodec;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

final class ConfigFile {
    private static final long MAX_BYTES = 1 << 24;

    private final Platform platform;
    private final File file;
    private long lastModified;
    // What the name of a copy says about the file, or null when a save may replace the file without one.
    private String copyAs;
    private Set<String> problems = new LinkedHashSet<String>();
    private boolean unsaved;

    ConfigFile(File dir, Platform platform) {
        this.platform = platform;
        this.file = new File(dir, "config.json");
    }

    Config loadOrCreate() {
        if (file.isFile()) return load().orElseGet(Config::defaults);
        Config defaults = Config.defaults();
        save(defaults);
        return defaults;
    }

    Optional<Config> load() {
        // Stamped before the read, so that a write during the read counts as a new change and a file that does not load is read once.
        lastModified = file.lastModified();
        copyAs = "invalid";
        if (file.length() > MAX_BYTES) {
            platform.warn("Config file " + file + " has more than " + MAX_BYTES + " bytes and was not loaded", null);
            return Optional.empty();
        }
        try {
            String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            Set<String> found = new LinkedHashSet<String>();
            Config config = ConfigCodec.decode(text, found::add);
            String newer = "format-" + config.format();
            boolean savedByThisVersion = copy(newer, 1).exists() && ConfigCodec.encode(config).equals(text);
            copyAs = config.format() > ConfigCodec.FORMAT && !savedByThisVersion ? newer : null;
            warnOfNew(found);
            unsaved = false;
            return Optional.of(config);
        } catch (IOException | RuntimeException e) {
            platform.warn("Config file " + file + " is not valid and was not loaded", e);
            return Optional.empty();
        }
    }

    private void warnOfNew(Set<String> found) {
        Set<String> unseen = new LinkedHashSet<String>(found);
        unseen.removeAll(problems);
        problems = found;
        if (unseen.isEmpty()) return;
        platform.warn("This version does not understand all of " + file + ". It stays in the file:\n  "
                + String.join("\n  ", unseen), null);
    }

    boolean understood() { return problems.isEmpty(); }

    // The last save failed: the settings last until the game stops.
    boolean unsaved() { return unsaved; }

    boolean changedOnDisk() {
        return file.isFile() && file.lastModified() != lastModified;
    }

    void save(Config config) {
        byte[] json = ConfigCodec.encode(config).getBytes(StandardCharsets.UTF_8);
        try {
            if (copyAs != null && file.length() > 0) copyFile();
            copyAs = null;
            Files.createDirectories(file.toPath().getParent());
            if (!replace(json)) Files.write(file.toPath(), json);
            lastModified = file.lastModified();
            unsaved = false;
        } catch (IOException e) {
            if (!unsaved) platform.warn("Cannot save " + file, e);
            unsaved = true;
        }
    }

    // False when no new file can be put beside the old one or moved over it: the caller then writes in place.
    // An IOException means that the new content could not be written, and the old file is still whole.
    private boolean replace(byte[] json) throws IOException {
        Path path = file.toPath();
        if (Files.exists(path) && !Files.isWritable(path)) return false;
        Path target;
        Path part;
        try {
            target = Files.isSymbolicLink(path) ? path.toRealPath() : path;
            part = emptyPartFile(target);
        } catch (IOException e) {
            return false;
        }
        try {
            Files.write(part, json);
            return moved(part, target);
        } finally {
            Files.deleteIfExists(part);
        }
    }

    private static Path emptyPartFile(Path target) throws IOException {
        Path part = target.resolveSibling(target.getFileName() + ".part");
        Files.write(part, new byte[0]);
        PosixFileAttributeView old = Files.getFileAttributeView(target, PosixFileAttributeView.class);
        if (old != null && Files.exists(target)) Files.setPosixFilePermissions(part, old.readAttributes().permissions());
        return part;
    }

    private static boolean moved(Path part, Path target) {
        try {
            Files.move(part, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private void copyFile() throws IOException {
        int number = 1;
        while (copy(copyAs, number).exists()) number++;
        File copy = copy(copyAs, number);
        try {
            Files.copy(file.toPath(), copy.toPath());
        } catch (IOException e) {
            Files.deleteIfExists(copy.toPath());
            throw e;
        }
        platform.warn("A copy of the config file from before this save is in " + copy, null);
    }

    private File copy(String kind, int number) {
        return new File(file.getParentFile(), "config." + kind + (number == 1 ? "" : "-" + number) + ".json");
    }
}
