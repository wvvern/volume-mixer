package dev.volumemixer.core.dev;

import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.dev.HarnessQueue.Outcome;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;

final class HarnessSoundCommands {
    static final int MAX_TICKS_TO_AN_ANSWER = 100;
    private static final float TOLERANCE = 0.005f;

    private final VolumeMixer mod;
    private final HarnessHost host;
    private AtomicReference<String> answer;

    HarnessSoundCommands(VolumeMixer mod, HarnessHost host) {
        this.mod = mod;
        this.host = host;
    }

    void level(String arg) {
        String[] words = arg.split(" +");
        if (words.length != 2) throw new IllegalArgumentException("level <sound or group> <volume>|mute|reset");
        Levels levels = mod.config().levels;
        mod.apply(mod.config().withLevels(words[1].equals("reset") ? levels.without(Collections.singleton(words[0]))
                : levels.with(Collections.singleton(words[0]), level -> words[1].equals("mute") ? level.withMuted(true)
                        : level.withVolume(Integer.parseInt(words[1])).withMuted(false))));
    }

    void expectHeard(String id) {
        if (mod.recentlyHeard().newestFirst().contains(id)) HarnessLog.log("PASS heard " + id);
        else HarnessLog.fail(id + " was not heard, only " + mod.recentlyHeard().newestFirst());
    }

    Outcome expectGain(String id, int percent, int retries) {
        if (retries == 0) {
            AtomicReference<String> asked = answer = new AtomicReference<>();
            host.channelGain(id, gain -> asked.set(judge(id, percent, gain)));
        }
        String line = answer.get();
        if (line == null && retries < MAX_TICKS_TO_AN_ANSWER) return Outcome.RETRY;
        HarnessLog.log(line == null ? "! no answer about the channel of " + id : line);
        return Outcome.DONE;
    }

    // A sound without a channel is as silent as one at 0.
    private static String judge(String id, int percent, Float gain) {
        float wanted = percent / 100f, heard = gain == null ? 0f : gain;
        boolean right = Math.abs(heard - wanted) <= TOLERANCE;
        return (right ? "PASS " : "! ") + id + (gain == null ? " has no channel" : " has gain " + gain) + (right ? "" : ", expected " + wanted);
    }
}
