package dev.volumemixer.core.dev;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Function;

final class HarnessQueue {
    private enum Phase { RUN, WAIT_TICKS, WAIT_WORLD }

    enum Outcome { DONE, RETRY }

    static final class Command {
        final String line;
        final String verb;
        final String arg;
        private int retries;

        private Command(String line) {
            int space = line.indexOf(' ');
            this.line = line;
            this.verb = space < 0 ? line : line.substring(0, space);
            this.arg = space < 0 ? "" : line.substring(space + 1).trim();
        }

        int retries() {
            return retries;
        }
    }

    private final Deque<Command> commands = new ArrayDeque<>();
    private Phase phase = Phase.RUN;
    private int ticksLeft;
    private long frames, framesAtLastTick;

    void addAll(List<String> lines) {
        for (String text : lines) {
            String line = text.trim();
            if (!line.isEmpty() && !line.startsWith("#")) commands.add(new Command(line));
        }
    }

    void waitTicks(int ticks) {
        if (ticks <= 0) return;
        phase = Phase.WAIT_TICKS;
        ticksLeft = ticks;
        framesAtLastTick = frames;
    }

    void waitWorld() {
        phase = Phase.WAIT_WORLD;
    }

    // frames: how many frames began until now. After a stall the game runs up to ten ticks in one frame, and a wait counts them as one,
    // so that the game has drawn what the commands before the wait did.
    void advance(boolean inWorld, long frames, Function<Command, Outcome> run) {
        this.frames = frames;
        if (phase == Phase.WAIT_TICKS) {
            if (frames == framesAtLastTick) return;
            framesAtLastTick = frames;
            if (--ticksLeft == 0) phase = Phase.RUN;
            return;
        }
        if (phase == Phase.WAIT_WORLD && inWorld) phase = Phase.RUN;
        while (phase == Phase.RUN && !commands.isEmpty()) {
            Command command = commands.poll();
            if (command.retries == 0) HarnessLog.log("> " + command.line);
            if (outcome(run, command) == Outcome.RETRY) {
                command.retries++;
                commands.addFirst(command);
                return;
            }
        }
    }

    private static Outcome outcome(Function<Command, Outcome> run, Command command) {
        try {
            return run.apply(command);
        } catch (RuntimeException e) {
            HarnessLog.fail(e.getClass() == IllegalArgumentException.class ? e.getMessage() : e.toString());
            return Outcome.DONE;
        }
    }
}
