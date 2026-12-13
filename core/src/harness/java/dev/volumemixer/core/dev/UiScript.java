package dev.volumemixer.core.dev;

import dev.volumemixer.core.ui.ScriptPort;
import dev.volumemixer.core.ui.UiCommand;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

final class UiScript implements ScriptPort {
    private final Queue<UiCommand> commands = new ConcurrentLinkedQueue<>();
    private final RealClick realClick = new RealClick();

    void add(UiCommand command) {
        commands.add(command);
    }

    int commandsLeft() {
        return commands.size();
    }

    void tick(HarnessHost host) {
        realClick.tick(host);
    }

    @Override public boolean waiting() { return !commands.isEmpty(); }

    @Override public UiCommand poll() { return commands.poll(); }

    @Override public void fail(String reason) { HarnessLog.fail(reason); }

    @Override public void realClick(int[] guiPosition) { realClick.request(guiPosition); }
}
