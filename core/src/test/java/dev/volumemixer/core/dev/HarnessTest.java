package dev.volumemixer.core.dev;

import dev.volumemixer.core.RecordingPlatform;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.ui.Canvas;
import dev.volumemixer.core.ui.ScreenInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HarnessTest {
    private static final long SCREENSHOT_WAIT_NANOS = 10_000_000_000L;
    private static final String EXPECT_USAGE = "! expect open|closed|heard <id>|volume <id> <percent>|silent <id>";
    private static final int LETTER_WIDTH = 6;
    private static final Canvas SETTINGS_SCREEN = new Canvas() {
        @Override public int width() { return 480; }

        @Override public int height() { return 270; }

        @Override public void fill(int x0, int y0, int x1, int y1, int argb) {}

        @Override public void text(String text, int x, int y, int argb) {}

        @Override public int textWidth(String text) { return text.length() * LETTER_WIDTH; }
    };

    @TempDir
    File dir;

    private final FakeHost host = new FakeHost();
    private final HookRuns hookRuns = new HookRuns();
    private VolumeMixer mod;
    private Harness harness;
    private ScreenInput settingsInput;

    @BeforeEach
    void startHarness() {
        HarnessLog.open(dir);
        mod = new RecordingPlatform(dir).start();
        harness = new Harness(dir, mod, host, hookRuns);
        settingsInput = harness.screenInput();
    }

    private void drawSettingsFrame() {
        if (!settingsInput.active()) return;
        // Only the ui package can name the type of the widgets, and the ui commands of these tests do not touch them.
        Canvas canvas = settingsInput.beginFrame(SETTINGS_SCREEN, null);
        canvas.text("Done", 100, 50, 0xFFFFFFFF);
        settingsInput.endFrame(null);
    }

    private void drawSettingsFrames(int count) {
        for (int i = 0; i < count; i++) drawSettingsFrame();
    }

    private void tickWith(String... commands) throws IOException {
        Files.write(new File(dir, "commands.txt").toPath(), Arrays.asList(commands), StandardCharsets.UTF_8);
        tick(1);
    }

    private void tick(int count) {
        for (int i = 0; i < count; i++) {
            hookRuns.count(Harness.FRAME);
            harness.tick();
        }
    }

    private List<String> log() throws IOException {
        File log = new File(dir, "log.txt");
        return log.isFile() ? Files.readAllLines(log.toPath(), StandardCharsets.UTF_8) : Collections.<String>emptyList();
    }

    private List<String> results() throws IOException {
        List<String> results = log();
        results.removeIf(line -> line.startsWith("> "));
        return results;
    }

    @Test
    void theCommandFileIsTakenAndItsLinesRunInOrder() throws IOException {
        tickWith("world Test", "# a note", "waitworld", "run say hi", "fnt");
        assertFalse(new File(dir, "commands.txt").exists());
        assertEquals(Arrays.asList("world Test", "# a note", "waitworld", "run say hi", "fnt"),
                Files.readAllLines(new File(dir, "commands.taken").toPath(), StandardCharsets.UTF_8));
        assertEquals(Collections.singletonList("world Test"), host.calls);
        host.inWorld = true;
        tick(1);
        assertEquals(Arrays.asList("world Test", "run say hi"), host.calls);
        assertEquals(Arrays.asList("> world Test", "> waitworld", "> run say hi", "> fnt", "! unknown command: fnt"), log());
    }

    @Test
    void noCommandRunsWhileTheGameLoads() throws IOException {
        host.loading = true;
        tickWith("run say hello");
        tick(3);
        assertEquals(Collections.emptyList(), host.calls);
        host.loading = false;
        tick(1);
        assertEquals(Collections.singletonList("run say hello"), host.calls);
    }

    @Test
    void theKeyVerbsPressAndLetGo() throws IOException {
        tickWith("key F10", "type a!", "key NO_SUCH_KEY");
        assertEquals(Arrays.asList("key.keyboard.f10 down", "key.keyboard.f10 up", "key.keyboard.a down", "character a", "key.keyboard.a up",
                "character !"), host.calls);
        assertEquals(Collections.singletonList("! unknown key: NO_SUCH_KEY"), results());
    }

    @Test
    void mouseVerbsPressAndReleaseAtGuiPositions() throws IOException {
        tickWith("mousedown 10 20", "mouseup 10 20", "mousedown 10", "mouseup x y");
        assertEquals(Arrays.asList("mouse 10,20 down", "mouse 10,20 up"), host.calls);
        assertEquals(Arrays.asList("! mousedown|mouseup <gui x> <gui y>", "! java.lang.NumberFormatException: For input string: \"x\""),
                results());
    }

    @Test
    void charactersThatTheWindowDropsFailTheTyping() throws IOException {
        host.dropsCharacters = true;
        tickWith("type ab");
        assertEquals(Collections.singletonList("! the window dropped 2 of 2 typed characters"), results());
    }

    @Test
    void expectComparesTheSettingsScreen() throws IOException {
        host.settingsOpen = true;
        tickWith("expect open", "expect closed", "expect", "expect loud", "expect volume a", "settings close", "settings shut");
        assertEquals(Arrays.asList("PASS the settings screen is open", "! the settings screen is open, expected closed",
                EXPECT_USAGE, EXPECT_USAGE, EXPECT_USAGE,
                "! settings open|close"), results());
        assertEquals(Collections.singletonList("close screen"), host.calls);
    }

    @Test
    void aScreenshotIsSavedUnderItsNameOffTheGameThread() throws IOException, InterruptedException {
        tickWith("screenshot");
        assertEquals(Collections.singletonList("! screenshot <name>"), results());
        tickWith("screenshot title");
        long deadline = System.nanoTime() + SCREENSHOT_WAIT_NANOS;
        while (results().size() < 2 && System.nanoTime() - deadline < 0) Thread.sleep(5);
        assertEquals(Arrays.asList("! screenshot <name>", "saved title.png"), results());
        assertTrue(new File(dir, "title.png").isFile());
        tickWith("quit");
        assertTrue(host.quit, "a saved screenshot does not hold quit");
    }

    @Test
    void quitWaitsForAScreenshot() throws IOException {
        host.holdsFrames = true;
        tickWith("screenshot late", "quit");
        tick(5);
        assertFalse(host.quit);
        host.giveHeldFrame();
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
            while (!host.quit) harness.tick();
        });
        assertEquals(Arrays.asList("> screenshot late", "> quit", "saved late.png"), log());
    }

    @Test
    void quitFailsForAFrameThatNeverComes() throws IOException {
        host.holdsFrames = true;
        tickWith("screenshot lost", "quit");
        tick(Harness.QUIT_TICKS - 1);
        assertFalse(host.quit);
        tick(1);
        assertTrue(host.quit);
        assertEquals(Collections.singletonList("! quit: 1 screenshots still have no result"), results());
    }

    @Test
    void aFrameRequestThatThrowsFailsItsCommandAndDoesNotHoldQuit() throws IOException {
        host.throwsForFrames = true;
        tickWith("screenshot thrown", "quit");
        assertTrue(host.quit);
        assertEquals(Collections.singletonList("! java.lang.IllegalStateException: no frame"), results());
    }

    @Test
    void quitWaitsForAFrameOfTheSettingsScreenToTakeEachUiCommand() throws IOException {
        tickWith("ui scroll 0 Done", "ui scroll 0 Done", "quit");
        drawSettingsFrames(2);
        tick(5);
        assertFalse(host.quit, "the second command waits for the next frame");
        drawSettingsFrames(1);
        tick(1);
        assertTrue(host.quit);
        assertEquals(Collections.emptyList(), results());
    }

    @Test
    void quitFailsForUiCommandsThatNoFrameTook() throws IOException {
        tickWith("ui click Done", "ui click Done", "quit");
        tick(Harness.QUIT_TICKS - 1);
        assertFalse(host.quit);
        tick(1);
        assertTrue(host.quit);
        assertEquals(Collections.singletonList("! quit: 2 ui commands never ran"), results());
    }

    @Test
    void aRealClickPressesTheMouseOnTheLabelInOneTickAndLetsGoInTheNext() throws IOException {
        tickWith("ui realclick Don", "ui realclick Cancel");
        drawSettingsFrames(2);
        assertEquals(Collections.emptyList(), host.calls, "the game takes mouse input in its tick");
        tick(1);
        assertEquals(Collections.singletonList("mouse 112,54 down"), host.calls);
        drawSettingsFrames(1);
        tick(1);
        assertEquals(Arrays.asList("mouse 112,54 down", "mouse 112,54 up"), host.calls);
        assertEquals(Arrays.asList("realclick at 112,54", "! no such control: Cancel"), results());
    }

    @Test
    void theScriptedPointerStaysOnTheLabelUntilARealClickGivesTheMouseBack() throws IOException {
        assertFalse(settingsInput.active());
        tickWith("ui scroll 0 Done");
        drawSettingsFrames(2);
        assertTrue(settingsInput.active());
        assertEquals(Arrays.asList(112, 54), Arrays.asList(settingsInput.x(300), settingsInput.y(200)));
        tickWith("ui realclick Done");
        drawSettingsFrames(1);
        assertFalse(settingsInput.active());
        assertEquals(Arrays.asList(300, 200), Arrays.asList(settingsInput.x(300), settingsInput.y(200)));
    }

    @Test
    void aUiCommandThatCannotBeReadFailsAtOnce() throws IOException {
        tickWith("ui wibble", "ui click", "ui scroll Size", "ui scroll far Size", "quit");
        assertTrue(host.quit);
        assertEquals(Arrays.asList("! unknown ui command: wibble", "! ui click <label>", "! ui scroll <steps> <label>",
                "! java.lang.NumberFormatException: For input string: \"far\""), results());
    }

    @Test
    void hooksLogsTheCounters() throws IOException {
        hookRuns.count("start");
        tickWith("hooks");
        assertEquals(Collections.singletonList("hooks: frame=1 start=1"), results());
    }

    @Test
    void levelAndModChangeTheConfig() throws IOException {
        tickWith("level entity.* 40", "level entity.zombie.hurt mute", "mod off", "mod maybe", "level entity.*");
        Levels levels = mod.config().levels;
        assertEquals(new HashSet<>(Arrays.asList("entity.*", "entity.zombie.hurt")), levels.keys());
        assertEquals(40, levels.of("entity.zombie.step").volume);
        assertTrue(levels.of("entity.zombie.hurt").muted);
        assertFalse(mod.config().enabled);
        assertEquals(Arrays.asList("! on|off, not: maybe", "! level <sound or group> <volume>|mute|reset"), results());
        tickWith("level entity.zombie.hurt 70", "level entity.* reset");
        assertEquals(70, mod.config().levels.of("entity.zombie.hurt").volume);
        assertFalse(mod.config().levels.of("entity.zombie.hurt").muted);
        assertFalse(mod.config().levels.has("entity.*"));
    }

    @Test
    void expectComparesWhatWasHeardAndTheGainOfTheChannel() throws IOException {
        RecordingPlatform.hear(mod, "ambient.cave");
        host.gain = 0.4f;
        tickWith("expect heard ambient.cave", "expect heard other", "expect volume ambient.cave 40", "expect volume ambient.cave 50",
                "expect silent ambient.cave");
        host.gain = null;
        tickWith("expect silent ambient.cave", "expect volume ambient.cave 40");
        assertEquals(Arrays.asList("PASS heard ambient.cave", "! other was not heard, only [ambient.cave]", "PASS ambient.cave has gain 0.4",
                "! ambient.cave has gain 0.4, expected 0.5", "! ambient.cave has gain 0.4, expected 0.0", "PASS ambient.cave has no channel",
                "! ambient.cave has no channel, expected 0.4"), results());
    }

    @Test
    void aGainThatTheGameNeverTellsFailsAfterAWhile() throws IOException {
        host.holdsGains = true;
        tickWith("expect volume ambient.cave 40", "quit");
        tick(HarnessSoundCommands.MAX_TICKS_TO_AN_ANSWER - 1);
        assertFalse(host.quit);
        tick(1);
        assertEquals(Collections.singletonList("! no answer about the channel of ambient.cave"), results());
        assertEquals(Collections.singletonList("gain of ambient.cave"), host.calls, "the game is asked once");
        assertTrue(host.quit);
    }
}
