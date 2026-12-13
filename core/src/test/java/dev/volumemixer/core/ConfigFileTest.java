package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;
import dev.volumemixer.core.config.ConfigCodec;
import dev.volumemixer.core.config.TestLevels;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class ConfigFileTest {
    private static final Config QUIET = Config.defaults().withLevels(
            TestLevels.with(Config.defaults().levels, Collections.singleton("ambient.cave"), level -> level.withVolume(30)));
    private static final Config OFF = QUIET.withEnabled(false);

    @TempDir
    Path dir;
    private Path json, invalidCopy;
    private RecordingPlatform platform;
    private ConfigFile file;

    @BeforeEach
    void open() {
        json = dir.resolve("config.json");
        invalidCopy = dir.resolve("config.invalid.json");
        platform = new RecordingPlatform(dir.toFile());
        file = new ConfigFile(dir.toFile(), platform);
    }

    private static void write(Path path, String text) throws IOException {
        Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private void linkConfigTo(Path target) {
        try {
            Files.createSymbolicLink(json, target);
        } catch (IOException | UnsupportedOperationException e) {
            assumeTrue(false, "no symbolic links here: " + e);
        }
    }

    private static boolean hasPosixModes() {
        return FileSystems.getDefault().supportedFileAttributeViews().contains("posix");
    }

    private void writeAsAnotherProgram(String text) throws IOException {
        FileTime before = Files.exists(json) ? Files.getLastModifiedTime(json) : FileTime.fromMillis(0);
        write(json, text);
        Files.setLastModifiedTime(json, FileTime.fromMillis(before.toMillis() + 5000));
    }

    @Test
    void aMissingFileIsCreatedWithTheDefaults() throws IOException {
        ConfigFile inNewFolder = new ConfigFile(dir.resolve("volumemixer").toFile(), platform);
        assertEquals(Config.defaults(), inNewFolder.loadOrCreate());
        assertEquals(ConfigCodec.encode(Config.defaults()), read(dir.resolve("volumemixer").resolve("config.json")));
        assertFalse(inNewFolder.changedOnDisk());
        assertEquals(Collections.emptyList(), platform.warnings);
    }

    @Test
    void aSavedConfigLoadsAgain() throws IOException {
        file.save(QUIET);
        assertEquals(ConfigCodec.encode(QUIET), read(json));
        assertEquals(QUIET, new ConfigFile(dir.toFile(), platform).loadOrCreate());
        assertEquals(Collections.singletonList("config.json"), Arrays.asList(dir.toFile().list()), "a save leaves no other file");
    }

    @Test
    void onlyAWriteOfAnotherProgramCountsAsAChange() throws IOException {
        file.save(QUIET);
        assertFalse(file.changedOnDisk());
        writeAsAnotherProgram(ConfigCodec.encode(OFF));
        assertTrue(file.changedOnDisk());
        assertEquals(Optional.of(OFF), file.load());
        assertFalse(file.changedOnDisk());
    }

    @Test
    void aSaveReplacesTheFileAndNeverRewritesIt() throws IOException {
        assumeTrue(hasPosixModes(), "an open file cannot be replaced here");
        file.save(QUIET);
        try (InputStream openBeforeTheSave = Files.newInputStream(json)) {
            file.save(OFF);
            byte[] seen = new byte[1 << 16];
            int length = Math.max(0, openBeforeTheSave.read(seen));
            assertEquals(ConfigCodec.encode(QUIET), new String(seen, 0, length, StandardCharsets.UTF_8),
                    "the file of before stays whole until the new one takes its place");
        }
        assertEquals(ConfigCodec.encode(OFF), read(json));
    }

    @Test
    void aSaveGoesThroughASymbolicLink() throws IOException {
        Path shared = Files.createDirectory(dir.resolve("shared")).resolve("volumemixer.json");
        write(shared, ConfigCodec.encode(QUIET));
        linkConfigTo(shared);
        assertEquals(QUIET, file.loadOrCreate());
        file.save(OFF);
        assertTrue(Files.isSymbolicLink(json));
        assertEquals(ConfigCodec.encode(OFF), read(shared));
        assertFalse(file.changedOnDisk());
    }

    @Test
    void aSaveCreatesTheMissingTargetOfASymbolicLink() throws IOException {
        Path shared = Files.createDirectory(dir.resolve("shared")).resolve("volumemixer.json");
        linkConfigTo(shared);
        assertEquals(Config.defaults(), file.loadOrCreate());
        assertTrue(Files.isSymbolicLink(json));
        assertEquals(ConfigCodec.encode(Config.defaults()), read(shared));
        assertEquals(Collections.emptyList(), platform.warnings);
    }

    @Test
    void aSaveKeepsTheModeOfTheFile() throws IOException {
        assumeTrue(hasPosixModes());
        file.save(QUIET);
        Files.setPosixFilePermissions(json, PosixFilePermissions.fromString("rw-------"));
        file.save(OFF);
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(json)));
        assertEquals(ConfigCodec.encode(OFF), read(json));
    }

    @Test
    void aSaveIntoAFolderThatTakesNoNewFileWritesTheOldOne() throws IOException {
        assumeTrue(hasPosixModes());
        file.save(QUIET);
        Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("r-xr-xr-x"));
        try {
            assumeFalse(Files.isWritable(dir), "this user writes everywhere");
            file.save(OFF);
        } finally {
            Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
        assertEquals(ConfigCodec.encode(OFF), read(json));
        assertEquals(Collections.emptyList(), platform.warnings);
        assertFalse(file.changedOnDisk());
    }

    @Test
    void aFileThatMayNotBeWrittenIsNotReplaced() throws IOException {
        assumeTrue(hasPosixModes());
        file.save(QUIET);
        Files.setPosixFilePermissions(json, PosixFilePermissions.fromString("r--r--r--"));
        assumeFalse(Files.isWritable(json), "this user writes everywhere");
        file.save(OFF);
        assertEquals(ConfigCodec.encode(QUIET), read(json));
        assertEquals(Collections.singletonList("Cannot save " + json + ": java.nio.file.AccessDeniedException: " + json), platform.warnings);
        assertEquals(Collections.singletonList("config.json"), Arrays.asList(dir.toFile().list()));
    }

    @Test
    void aFolderWithTheNameOfThePartFileStopsNoSave() throws IOException {
        Files.createDirectory(dir.resolve("config.json.part"));
        file.save(QUIET);
        assertEquals(ConfigCodec.encode(QUIET), read(json));
        assertEquals(Collections.emptyList(), platform.warnings);
    }

    @Test
    void aBrokenFileIsCopiedOnceBeforeTheNextSave() throws IOException {
        write(json, "{ \"enabled\": maybe }");
        assertEquals(Config.defaults(), file.loadOrCreate());
        assertEquals("{ \"enabled\": maybe }", read(json), "the file stays until the next save");
        assertFalse(Files.exists(invalidCopy));
        assertTrue(platform.warnings.get(0).contains("line 1, column 14"), platform.warnings.toString());
        assertFalse(file.changedOnDisk(), "a file that does not load is read once");
        file.save(OFF);
        file.save(QUIET);
        assertEquals("{ \"enabled\": maybe }", read(invalidCopy));
        assertFalse(Files.exists(dir.resolve("config.invalid-2.json")));
        assertEquals(ConfigCodec.encode(QUIET), read(json));

        writeAsAnotherProgram("{ broken again");
        assertEquals(Optional.empty(), file.load());
        file.save(OFF);
        assertEquals("{ \"enabled\": maybe }", read(invalidCopy), "an older copy stays");
        assertEquals("{ broken again", read(dir.resolve("config.invalid-2.json")));
    }

    @Test
    void aFileOfANewerVersionIsCopiedOnceBeforeTheFirstSave() throws IOException {
        Path copy = dir.resolve("config.format-3.json"), secondCopy = dir.resolve("config.format-3-2.json");
        String newer = "{ \"format\": 3, \"enabled\": true, \"theme\": [1] }";
        write(json, newer);
        Config config = file.loadOrCreate();
        assertEquals(newer, read(json));
        assertFalse(Files.exists(copy));
        file.save(config.withEnabled(false));
        file.save(config);
        ConfigFile nextStart = new ConfigFile(dir.toFile(), platform);
        nextStart.save(nextStart.loadOrCreate().withEnabled(false));
        assertEquals(newer, read(copy));
        assertFalse(Files.exists(secondCopy), "the file of this version needs no copy");
        assertTrue(read(json).contains("\"format\": 3") && read(json).contains("\"theme\": [1]"), read(json));

        writeAsAnotherProgram("{ \"format\": 3, \"theme\": [2] }");
        nextStart.save(nextStart.load().get());
        assertEquals("{ \"format\": 3, \"theme\": [2] }", read(secondCopy));
    }

    @Test
    void withoutItsCopyAFileStaysAndEachFurtherTryIsSilent() throws IOException {
        assumeTrue(hasPosixModes());
        write(json, "{ broken");
        file.loadOrCreate();
        Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("r-xr-xr-x"));
        try {
            assumeFalse(Files.isWritable(dir), "this user writes everywhere");
            for (int i = 0; i < 5; i++) file.save(OFF);
        } finally {
            Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("rwxr-xr-x"));
        }
        assertTrue(file.unsaved());
        assertEquals("{ broken", read(json));
        assertEquals(2, platform.warnings.size(), platform.warnings.toString());
        file.save(OFF);
        assertFalse(file.unsaved());
        assertEquals("{ broken", read(invalidCopy));
        assertEquals(ConfigCodec.encode(OFF), read(json));
    }

    @Test
    void aSettingThatIsNotUnderstoodIsLoggedOnce() throws IOException {
        write(json, "{ \"enabeld\": false }");
        file.loadOrCreate();
        for (int i = 0; i < 5; i++) file.load();
        assertEquals(1, platform.warnings.size(), platform.warnings.toString());
        assertTrue(platform.warnings.get(0).endsWith("\n  enabeld: unknown setting"), platform.warnings.get(0));
        write(json, "{ \"enabeld\": false, \"theme\": 1 }");
        file.load();
        assertEquals(2, platform.warnings.size());
        assertTrue(platform.warnings.get(1).endsWith(":\n  theme: unknown setting"), platform.warnings.get(1));
        assertFalse(file.understood());
    }

    @Test
    void aFileThatWasDeletedIsNoChangeAndNoCopy() throws IOException {
        file.save(QUIET);
        Files.delete(json);
        assertFalse(file.changedOnDisk());
        assertEquals(Optional.empty(), file.load());
        assertFalse(Files.exists(invalidCopy));
        assertEquals(1, platform.warnings.size(), platform.warnings.toString());
    }

    @Test
    void aFileLargerThanAnyConfigIsNotRead() throws IOException {
        char[] padding = new char[1 << 24];
        Arrays.fill(padding, ' ');
        write(json, ConfigCodec.encode(QUIET) + new String(padding));
        assertEquals(Config.defaults(), file.loadOrCreate());
        assertEquals(1, platform.warnings.size(), platform.warnings.toString());
        assertTrue(platform.warnings.get(0).contains("more than 16777216 bytes"), platform.warnings.toString());
        file.save(OFF);
        assertEquals(ConfigCodec.encode(QUIET) + new String(padding), read(invalidCopy));
    }

    @Test
    void aFileWithAByteOrderMarkLoads() throws IOException {
        write(json, "\uFEFF" + ConfigCodec.encode(QUIET));
        assertEquals(QUIET, file.loadOrCreate());
        assertEquals(Collections.emptyList(), platform.warnings);
    }

    @Test
    void aFileNestedTooDeepIsNotValidAndDoesNotEndTheGame() throws IOException {
        StringBuilder nested = new StringBuilder("{ \"extra\": ");
        for (int i = 0; i < 100000; i++) nested.append('[');
        write(json, nested.toString());
        assertEquals(Config.defaults(), file.loadOrCreate());
    }
}
