package dev.volumemixer.core.dev;

import dev.volumemixer.core.Keys;

final class HarnessKeyCommands {
    private final HarnessHost host;

    HarnessKeyCommands(HarnessHost host) {
        this.host = host;
    }

    void tap(String keyName) {
        String key = Keys.idOf(keyName);
        if (key == null) throw new IllegalArgumentException("unknown key: " + keyName);
        host.key(key, true);
        host.key(key, false);
    }

    void type(String text) {
        int dropped = 0;
        for (char c : text.toCharArray()) {
            String key = c < 128 && Character.isLetterOrDigit(c) ? Keys.idOf(String.valueOf(c)) : null;
            if (key != null) host.key(key, true);
            if (!host.character(c)) dropped++;
            if (key != null) host.key(key, false);
        }
        if (dropped > 0) HarnessLog.fail("the window dropped " + dropped + " of " + text.length() + " typed characters");
    }
}
