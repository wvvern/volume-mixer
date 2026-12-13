package dev.volumemixer.core;

import dev.volumemixer.core.config.Config;
import dev.volumemixer.core.config.ConfigCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

// The only test that starts the mod of this JVM, so that it also sees the calls before the start.
class GameCallsTest {
    @TempDir
    File dir;

    @Test
    void theHooksWorkBeforeAndAfterTheStart() {
        VolumeMixer.heard("minecraft:ambient.cave");
        assertEquals(1f, VolumeMixer.gain("minecraft:ambient.cave"), "a sound before the start plays as the game sets it");

        VolumeMixer mod = VolumeMixer.init(new RecordingPlatform(dir));
        assertSame(mod, VolumeMixer.init(new RecordingPlatform(dir)));
        Config config = ConfigCodec.decode("{ \"levels\": { \"ambient.*\": { \"volume\": 40 }, \"create:*\": { \"muted\": true } } }", ignored -> {});
        mod.apply(config);
        assertEquals(0.4f, VolumeMixer.gain("minecraft:ambient.cave"));
        assertEquals(0.4f, VolumeMixer.gain("ambient.cave"));
        assertEquals(0f, VolumeMixer.gain("create:saw.start"));
        assertEquals(1f, VolumeMixer.gain("minecraft:block.anvil.use"));

        VolumeMixer.heard("minecraft:ambient.cave");
        assertEquals(Collections.singletonList("ambient.cave"), mod.recentlyHeard().newestFirst());
        mod.apply(config.withEnabled(false));
        assertEquals(1f, VolumeMixer.gain("create:saw.start"), "a mod that is off changes nothing");
        VolumeMixer.heard("create:saw.start");
        assertEquals("create:saw.start", mod.recentlyHeard().newestFirst().get(0), "but it still records");
    }
}
