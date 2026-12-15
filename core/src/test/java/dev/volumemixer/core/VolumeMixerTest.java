package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;
import dev.volumemixer.core.config.ConfigCodec;
import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.TestLevels;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VolumeMixerTest {
    private static final int TICKS_TO_THE_FILE_CHECK = 20;
    private static final Config OFF = Config.defaults().withEnabled(false), EDITED = quieter(30);

    @TempDir
    Path gameConfigDir;
    private Path json, invalidCopy;
    private RecordingPlatform platform;
    private VolumeMixer mod;

    @BeforeEach
    void locateFiles() {
        json = gameConfigDir.resolve("volumemixer").resolve("config.json");
        invalidCopy = gameConfigDir.resolve("volumemixer").resolve("config.invalid.json");
        platform = new RecordingPlatform(gameConfigDir.toFile());
        mod = platform.start();
    }

    private static Config quieter(int volume) {
        return Config.defaults().withLevels(TestLevels.with(Levels.NONE, Collections.singleton("ambient.cave"), level -> level.withVolume(volume)));
    }

    private void tick(int count) {
        for (int i = 0; i < count; i++) mod.clientTick(false);
    }

    private Config onDisk() throws IOException {
        return ConfigCodec.decode(new String(Files.readAllBytes(json), StandardCharsets.UTF_8), ignored -> {});
    }

    private void writeAsAnotherProgram(String text) throws IOException {
        FileTime before = Files.getLastModifiedTime(json);
        Files.write(json, text.getBytes(StandardCharsets.UTF_8));
        Files.setLastModifiedTime(json, FileTime.fromMillis(before.toMillis() + 5000));
    }

    @Test
    void theFirstStartWritesTheDefaults() throws IOException {
        assertEquals(Config.defaults(), mod.config());
        assertEquals(Config.defaults(), onDisk());
    }

    @Test
    void anAppliedConfigCountsAtOnceAndIsSavedInTheNextTick() throws IOException {
        mod.apply(quieter(40));
        assertEquals(0.4f, mod.gainOf("ambient.cave"));
        assertEquals(Config.defaults(), onDisk());
        tick(1);
        assertEquals(quieter(40), onDisk());
    }

    @Test
    void manyChangesBetweenTwoTicksAreOneRefresh() {
        for (int volume = 99; volume > 50; volume--) mod.apply(quieter(volume));
        assertEquals(0, platform.volumeRefreshes);
        tick(3);
        assertEquals(1, platform.volumeRefreshes);
        mod.apply(OFF);
        tick(3);
        assertEquals(2, platform.volumeRefreshes);
    }

    @Test
    void otherKeysAndTheSameLevelsRefreshNothing() {
        mod.apply(new Config(true, Config.defaults().levels, "F7"));
        mod.apply(mod.config().withLevels(Config.defaults().levels));
        tick(1);
        assertEquals(0, platform.volumeRefreshes);
    }

    @Test
    void aMutedSoundHasNoGain() {
        mod.apply(Config.defaults().withLevels(TestLevels.with(Levels.NONE, Collections.singleton("*"), level -> level.withMuted(true))));
        assertEquals(0f, mod.gainOf("ambient.cave"));
        assertEquals(Level.MAX, mod.config().levels.of("ambient.cave").volume);
    }

    @Test
    void anEditOfTheFileIsLoadedAtTheNextCheck() throws IOException {
        writeAsAnotherProgram(ConfigCodec.encode(EDITED));
        tick(TICKS_TO_THE_FILE_CHECK - 1);
        assertEquals(Config.defaults(), mod.config());
        tick(1);
        assertEquals(EDITED, mod.config());
        assertEquals(Collections.singletonList("Volume Mixer: config file loaded"), platform.messages);
    }

    @Test
    void anAppliedConfigNeverWritesOverAnEditOfTheFileThatIsNotLoadedYet() throws IOException {
        writeAsAnotherProgram(ConfigCodec.encode(EDITED));
        mod.apply(OFF);
        tick(1);
        assertEquals(EDITED, mod.config(), "the file wins, and the screen reads it in its next frame");
        assertEquals(EDITED, onDisk());
        assertEquals(Collections.singletonList("Volume Mixer: config file loaded"), platform.messages);
    }

    @Test
    void aFileThatAnotherProgramSavedWithoutAChangeDropsNoAppliedConfig() throws IOException {
        writeAsAnotherProgram(ConfigCodec.encode(Config.defaults()));
        mod.apply(OFF);
        tick(1);
        assertEquals(OFF, mod.config());
        assertEquals(OFF, onDisk());
        assertEquals(Collections.emptyList(), platform.messages);
    }

    @Test
    void anAppliedConfigReplacesAnEditThatDoesNotLoadAndKeepsACopyOfIt() throws IOException {
        writeAsAnotherProgram("{ \"enabled\": fals }");
        mod.apply(OFF);
        tick(1);
        assertEquals(OFF, mod.config());
        assertEquals(OFF, onDisk());
        assertEquals("{ \"enabled\": fals }", new String(Files.readAllBytes(invalidCopy), StandardCharsets.UTF_8));
        assertEquals(Collections.singletonList("Volume Mixer: the config file is not valid, see the log"), platform.messages);
    }

    @Test
    void anEditOfWhatIsNotUnderstoodIsLoadedAndKept() throws IOException {
        writeAsAnotherProgram("{ \"theme\": 5 }");
        tick(TICKS_TO_THE_FILE_CHECK);
        assertEquals(Collections.singletonList("Volume Mixer: config file loaded, but not all of it is understood, see the log"), platform.messages);
        mod.apply(mod.config().withEnabled(false));
        tick(3 * TICKS_TO_THE_FILE_CHECK);
        assertTrue(new String(Files.readAllBytes(json), StandardCharsets.UTF_8).contains("\"theme\": 5"));
        assertFalse(onDisk().enabled);
        assertEquals(1, platform.warnings.size(), platform.warnings.toString());
    }

    @Test
    void aMouseButtonTurnsTheModOffAndOn() {
        mod.apply(new Config(true, Config.defaults().levels, "key.mouse.4"));
        tick(1);
        platform.keysDown.add("key.mouse.4");
        tick(1);
        assertFalse(mod.config().enabled);
        assertEquals(Collections.singletonList("Volume Mixer off"), platform.messages);
    }

    @Test
    void theToggleKeySaysThatNothingWasSaved() throws IOException {
        mod.apply(new Config(true, Config.defaults().levels, "F7"));
        tick(1);
        Files.delete(json);
        Files.createDirectory(json);
        platform.press("F7");
        tick(1);
        platform.release("F7");
        tick(2 * TICKS_TO_THE_FILE_CHECK);
        assertTrue(mod.unsaved());
        assertEquals(Collections.singletonList("Volume Mixer off, not saved, see the log"), platform.messages);
        assertEquals(1, platform.warnings.size(), platform.warnings.toString());
        Files.delete(json);
        platform.press("F7");
        tick(1);
        assertFalse(mod.unsaved());
        assertEquals("Volume Mixer on", platform.messages.get(1));
        assertTrue(onDisk().enabled);
    }

    @Test
    void theToggleKeyBetweenTwoFileChecksTogglesTheEditedFile() throws IOException {
        Config withToggleKey = new Config(true, Config.defaults().levels, "F7");
        mod.apply(withToggleKey);
        tick(3);
        Config edited = withToggleKey.withLevels(EDITED.levels);
        writeAsAnotherProgram(ConfigCodec.encode(edited));
        platform.press("F7");
        tick(1);
        assertEquals(edited.withEnabled(false), mod.config());
        assertEquals(edited.withEnabled(false), onDisk());
        assertEquals(Arrays.asList("Volume Mixer: config file loaded", "Volume Mixer off"), platform.messages);
    }

    @Test
    void theToggleKeyOnTheTickOfTheFileCheckTogglesTheLoadedConfig() throws IOException {
        Config withToggleKey = new Config(true, Config.defaults().levels, "F7");
        mod.apply(withToggleKey);
        Config edited = withToggleKey.withLevels(EDITED.levels);
        tick(TICKS_TO_THE_FILE_CHECK - 1);
        writeAsAnotherProgram(ConfigCodec.encode(edited));
        platform.press("F7");
        tick(1);
        assertEquals(edited.withEnabled(false), mod.config());
        assertEquals(edited.withEnabled(false), onDisk());
        assertEquals(Arrays.asList("Volume Mixer: config file loaded", "Volume Mixer off"), platform.messages);
    }

    @Test
    void anEditThatDoesNotLoadKeepsTheSettingsAndIsCopiedBeforeTheNextSave() throws IOException {
        writeAsAnotherProgram("{ \"enabled\": fals }");
        tick(TICKS_TO_THE_FILE_CHECK);
        assertEquals(Config.defaults(), mod.config());
        assertEquals(Collections.singletonList("Volume Mixer: the config file is not valid, see the log"), platform.messages);
        tick(TICKS_TO_THE_FILE_CHECK);
        assertEquals(1, platform.messages.size(), "the same file is reported once");

        mod.apply(OFF);
        tick(1);
        assertEquals(OFF, onDisk());
        assertEquals("{ \"enabled\": fals }", new String(Files.readAllBytes(invalidCopy), StandardCharsets.UTF_8));
    }

    @Test
    void theToggleKeyTogglesTheMod() {
        mod.apply(Config.defaults().withToggleKey("F7"));
        platform.press("F7");
        tick(2);
        assertFalse(mod.config().enabled);
        platform.release("F7");
        tick(1);
        platform.press("F7");
        tick(1);
        assertTrue(mod.config().enabled);
        assertEquals(Arrays.asList("Volume Mixer off", "Volume Mixer on"), platform.messages);
    }

    @Test
    void theToggleKeyDoesNothingWhileAScreenIsOpen() {
        mod.apply(Config.defaults().withToggleKey("F7"));
        platform.press("F7");
        mod.clientTick(true);
        tick(2);
        assertTrue(mod.config().enabled, "a key that is still down when the screen closes is no new press");
        platform.release("F7");
        tick(1);
        platform.press("F7");
        tick(1);
        assertFalse(mod.config().enabled);
    }

    @Test
    void theMenuKeyOfTheFirstReleaseMovesOnce() throws IOException {
        writeAsAnotherProgram("{ \"keys\": { \"settings\": \"K\", \"toggle\": \"F7\" } }");
        tick(TICKS_TO_THE_FILE_CHECK);
        assertEquals("key.keyboard.k", platform.menuKey);
        assertFalse(new String(Files.readAllBytes(json), StandardCharsets.UTF_8).contains("settings"));
        assertEquals(Config.defaults().withToggleKey("F7"), onDisk());
        platform.menuKey = null;
        tick(2 * TICKS_TO_THE_FILE_CHECK);
        assertNull(platform.menuKey);
    }
}
