package dev.volumemixer.core.dev;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HookRunsTest {
    @Test
    void theLineHasEachCounterByName() {
        HookRuns runs = new HookRuns();
        for (int i = 0; i < 12; i++) runs.count("refresh");
        runs.count("gain");
        assertEquals("hooks: gain=1 refresh=12", runs.line());
    }
}
