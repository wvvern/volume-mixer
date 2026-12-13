package dev.volumemixer.core.dev;

import java.util.concurrent.atomic.AtomicReference;

final class RealClick {
    private final AtomicReference<int[]> requestedAt = new AtomicReference<>();
    private int[] pressedAt;

    void request(int[] guiPosition) {
        requestedAt.set(guiPosition);
    }

    void tick(HarnessHost host) {
        if (pressedAt != null) {
            host.mouseButton(pressedAt[0], pressedAt[1], false);
            pressedAt = null;
            return;
        }
        int[] at = requestedAt.getAndSet(null);
        if (at == null) return;
        host.mouseButton(at[0], at[1], true);
        pressedAt = at;
        HarnessLog.log("realclick at " + at[0] + "," + at[1]);
    }
}
