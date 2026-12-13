package dev.volumemixer.fabric;

import dev.volumemixer.modern.ModernHooks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class VolumeMixerFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModernHooks.bootstrap("Fabric", FabricLoader.getInstance().getConfigDir().toFile());
    }
}
