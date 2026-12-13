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
import java.util.Optional;

final class ConfigFile {
    private static final long MAX_BYTES = 1 << 24;

    private final Platform platform;
    private final File file;
    private final File invalidCopy;
    private long lastModified;

    ConfigFile(File dir, Platform platform) {
        this.platform = platform;
        this.file = new File(dir, "config.json");
        this.invalidCopy = new File(dir, "config.invalid.json");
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
        if (file.length() > MAX_BYTES) {
            platform.warn("Config file " + file + " has more than " + MAX_BYTES + " bytes and was not loaded; no copy of it is kept", null);
            return Optional.empty();
        }
        try {
            return Optional.of(ConfigCodec.decode(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)));
        } catch (IOException | RuntimeException e) {
            platform.warn("Config file " + file + " is not valid and was not loaded", e);
            keepInvalidCopy();
            return Optional.empty();
        }
    }

    boolean changedOnDisk() {
        return file.isFile() && file.lastModified() != lastModified;
    }

    void save(Config config) {
        byte[] json = ConfigCodec.encode(config).getBytes(StandardCharsets.UTF_8);
        try {
            Files.createDirectories(file.toPath().getParent());
            if (!replace(json)) Files.write(file.toPath(), json);
            lastModified = file.lastModified();
        } catch (IOException e) {
            platform.warn("Cannot save " + file, e);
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

    private void keepInvalidCopy() {
        if (!file.isFile()) return;
        try {
            Files.copy(file.toPath(), invalidCopy.toPath(), StandardCopyOption.REPLACE_EXISTING);
            platform.warn("A copy of the config file that is not valid is in " + invalidCopy, null);
        } catch (IOException e) {
            platform.warn("Cannot copy " + file, e);
        }
    }
}
