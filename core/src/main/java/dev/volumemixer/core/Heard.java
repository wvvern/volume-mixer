package dev.volumemixer.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// The last different sounds that the game played, also those that the mod mutes.
public final class Heard {
    static final int LIMIT = 100;

    private final Set<String> oldestFirst = new LinkedHashSet<String>();

    synchronized void add(String id) {
        oldestFirst.remove(id);
        oldestFirst.add(id);
        if (oldestFirst.size() > LIMIT) oldestFirst.remove(oldestFirst.iterator().next());
    }

    public synchronized List<String> newestFirst() {
        List<String> ids = new ArrayList<String>(oldestFirst);
        Collections.reverse(ids);
        return ids;
    }
}
