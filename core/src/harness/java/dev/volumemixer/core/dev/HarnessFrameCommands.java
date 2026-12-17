package dev.volumemixer.core.dev;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

final class HarnessFrameCommands {
    private final HarnessHost host;
    private final File dir;
    private final ExecutorService pngWriter = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "harness-screenshot");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicInteger framesWithoutResult = new AtomicInteger();

    HarnessFrameCommands(HarnessHost host, File dir) {
        this.host = host;
        this.dir = dir;
    }

    int framesWithoutResult() {
        return framesWithoutResult.get();
    }

    void screenshot(String name) {
        String file = name.endsWith(".png") ? name : name + ".png";
        if (file.equals(".png")) throw new IllegalArgumentException("screenshot <name>");
        framesWithoutResult.incrementAndGet();
        try {
            host.framePixels((width, height, argb) -> pngWriter.execute(() -> save(argb, width, height, file)));
        } catch (RuntimeException noFrame) {
            framesWithoutResult.decrementAndGet();
            throw noFrame;
        }
    }

    private void save(int[] argb, int width, int height, String file) {
        try {
            Png.saveRgb(argb, width, height, new File(dir, file));
            HarnessLog.log("saved " + file);
        } catch (IOException e) {
            HarnessLog.fail("cannot save " + file + ": " + e);
        } finally {
            framesWithoutResult.decrementAndGet();
        }
    }
}
