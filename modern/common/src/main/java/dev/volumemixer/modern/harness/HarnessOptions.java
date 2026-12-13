package dev.volumemixer.modern.harness;

import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Options;

final class HarnessOptions {
    private HarnessOptions() {}

    static void quiet() {
        Options options = Minecraft.getInstance().options;
        //? if >=1.19 {
        if (options.narrator().get() != NarratorStatus.OFF) options.narrator().set(NarratorStatus.OFF);
        //?} else {
        /*options.narratorStatus = NarratorStatus.OFF;
        *///?}
        options.pauseOnLostFocus = false;
    }
}
