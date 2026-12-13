package dev.volumemixer.core;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HeardTest {
    private final Heard heard = new Heard();

    @Test
    void eachSoundIsListedOnceAndTheNewestFirst() {
        for (String id : new String[]{"a", "b", "a", "c"}) heard.add(id);
        assertEquals(Arrays.asList("c", "a", "b"), heard.newestFirst());
    }

    @Test
    void theOldestSoundMakesRoomForTheNewest() {
        for (int i = 0; i <= Heard.LIMIT; i++) heard.add("sound." + i);
        assertEquals(Heard.LIMIT, heard.newestFirst().size());
        assertEquals("sound." + Heard.LIMIT, heard.newestFirst().get(0));
        assertEquals("sound.1", heard.newestFirst().get(Heard.LIMIT - 1));
    }

    @Test
    void twoThreadsCanAddSounds() throws InterruptedException {
        Thread other = new Thread(() -> addMany("other."));
        other.start();
        addMany("this.");
        other.join();
        assertEquals(Heard.LIMIT, heard.newestFirst().size());
    }

    private void addMany(String prefix) {
        for (int i = 0; i < 10000; i++) heard.add(prefix + i);
    }
}
