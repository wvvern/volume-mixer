package dev.volumemixer.core;

public final class DevMode {
    private DevMode() {}

    public static DevHooks hooks() {
        return DevHooks.NONE;
    }

    public static void hookRan(String hook) {}

    static void install(VolumeMixer volumemixer) {}
}
