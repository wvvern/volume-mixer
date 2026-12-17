package dev.volumemixer.core.dev;

import dev.volumemixer.core.dev.HarnessQueue.Command;
import dev.volumemixer.core.dev.HarnessQueue.Outcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HarnessQueueTest {
    @TempDir
    File dir;

    private final HarnessQueue queue = new HarnessQueue();
    private final List<String> ran = new ArrayList<>();
    private boolean inWorld;
    private long frames;

    private Outcome run(Command command) {
        ran.add(command.verb + (command.arg.isEmpty() ? "" : " " + command.arg) + (command.retries() > 0 ? " again" : ""));
        switch (command.verb) {
            case "wait": queue.waitTicks(Integer.parseInt(command.arg)); return Outcome.DONE;
            case "waitworld": queue.waitWorld(); return Outcome.DONE;
            case "load":
                if (command.retries() < Integer.parseInt(command.arg)) return Outcome.RETRY;
                HarnessLog.fail("load: gave up");
                return Outcome.DONE;
            case "boom": throw new IllegalStateException("boom");
            case "wrong": throw new IllegalArgumentException("wrong <name>");
            default: return Outcome.DONE;
        }
    }

    @BeforeEach
    void openLog() {
        HarnessLog.open(dir);
    }

    private List<String> log() throws IOException {
        File log = new File(dir, "log.txt");
        return log.isFile() ? Files.readAllLines(log.toPath(), StandardCharsets.UTF_8) : Collections.<String>emptyList();
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) {
            frames++;
            ticksOfOneFrame(1);
        }
    }

    private void ticksOfOneFrame(int count) {
        for (int i = 0; i < count; i++) queue.advance(inWorld, frames, this::run);
    }

    @Test
    void blankAndCommentLinesDoNotRun() throws IOException {
        queue.addAll(Arrays.asList("", "   ", "# note", "  a  x ", "b"));
        ticks(1);
        assertEquals(Arrays.asList("a x", "b"), ran);
        assertEquals(Arrays.asList("> a  x", "> b"), log());
    }

    @Test
    void waitHoldsTheNextCommandsForItsTicks() {
        queue.addAll(Arrays.asList("wait 2", "a"));
        ticks(1);
        ticks(2);
        assertEquals(Collections.singletonList("wait 2"), ran);
        ticks(1);
        assertEquals(Arrays.asList("wait 2", "a"), ran);
    }

    @Test
    void theTicksOfOneFrameCountAsOneTickOfAWait() {
        queue.addAll(Arrays.asList("wait 2", "a", "b"));
        ticks(1);
        ticksOfOneFrame(10);
        assertEquals(Collections.singletonList("wait 2"), ran, "the frame of the wait drew nothing after it");
        frames++;
        ticksOfOneFrame(10);
        assertEquals(Collections.singletonList("wait 2"), ran);
        frames += 3;
        ticksOfOneFrame(2);
        assertEquals(Arrays.asList("wait 2", "a", "b"), ran, "a slow tick after many frames counts once");
    }

    @Test
    void waitZeroDoesNotHoldTheQueue() {
        queue.addAll(Arrays.asList("wait 0", "a"));
        ticks(1);
        assertEquals(Arrays.asList("wait 0", "a"), ran);
    }

    @Test
    void waitWorldRunsTheNextCommandsInTheTickOfTheWorld() {
        queue.addAll(Arrays.asList("waitworld", "a"));
        ticks(3);
        inWorld = true;
        ticks(1);
        assertEquals(Arrays.asList("waitworld", "a"), ran);
    }

    @Test
    void aRetryRunsOnTheNextTickAndHoldsTheCommandsAfterIt() throws IOException {
        queue.addAll(Arrays.asList("load 2", "a"));
        ticks(1);
        assertEquals(Collections.singletonList("load 2"), ran);
        ticks(1);
        assertEquals(Arrays.asList("load 2", "load 2 again"), ran);
        ticks(1);
        assertEquals(Arrays.asList("load 2", "load 2 again", "load 2 again", "a"), ran);
        assertEquals(Arrays.asList("> load 2", "! load: gave up", "> a"), log());
    }

    @Test
    void anExceptionFailsItsCommandAndTheNextOnesRun() throws IOException {
        queue.addAll(Arrays.asList("boom", "wrong", "wait x", "a"));
        ticks(1);
        assertEquals(
                Arrays.asList(
                        "> boom", "! java.lang.IllegalStateException: boom", "> wrong", "! wrong <name>",
                        "> wait x", "! java.lang.NumberFormatException: For input string: \"x\"", "> a"),
                log());
    }
}
