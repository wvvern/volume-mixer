package dev.volumemixer.core;

import dev.volumemixer.core.dev.Harness;
import dev.volumemixer.core.dev.HookRuns;

import java.io.File;

public final class DevMode {
    private static final String DIR = System.getProperty(VolumeMixer.MOD_ID + ".harness", "").trim();
    private static final boolean ENABLED = !DIR.isEmpty();
    private static volatile DevHooks hooks = DevHooks.NONE;

    private DevMode() {}

    public static boolean enabled() {
        return ENABLED;
    }

    public static DevHooks hooks() {
        return hooks;
    }

    public static void hookRan(String hook) {
        if (ENABLED) HookRuns.GAME.count(hook);
    }

    static void install(VolumeMixer volumemixer) {
        if (ENABLED) hooks = Harness.start(volumemixer, new File(DIR));
    }
}
