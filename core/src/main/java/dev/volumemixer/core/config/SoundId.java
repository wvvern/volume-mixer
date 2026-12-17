package dev.volumemixer.core.config;

public final class SoundId {
    public static final String ALL = "*";
    private static final String GAME_NAMESPACE = "minecraft:";
    private static final int GROUP_ENDING = 2;

    private SoundId() {}

    public static String shorten(String id) {
        return id.startsWith(GAME_NAMESPACE) ? id.substring(GAME_NAMESPACE.length()) : id;
    }

    public static boolean isGroup(String key) {
        return key.endsWith(ALL);
    }

    public static String wider(String key) {
        if (key.equals(ALL)) return null;
        if (key.endsWith(":*")) return ALL;
        if (!isGroup(key)) return key + ".*";
        String parent = name(key);
        int dot = parent.lastIndexOf('.'), colon = parent.indexOf(':');
        if (dot > colon) return parent.substring(0, dot) + ".*";
        return colon >= 0 ? parent.substring(0, colon) + ":*" : ALL;
    }

    public static String name(String key) {
        return key.endsWith(".*") || key.endsWith(":*") ? key.substring(0, key.length() - GROUP_ENDING) : key;
    }

    static boolean isKey(String key) {
        if (key.equals(ALL)) return true;
        String name = name(key);
        return !name.isEmpty() && !name.contains(ALL) && !key.startsWith(GAME_NAMESPACE);
    }
}
