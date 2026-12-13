package dev.volumemixer.legacy;

import dev.volumemixer.core.VolumeMixer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

@Mod(modid = VolumeMixer.MOD_ID, name = VolumeMixer.NAME, useMetadata = true, clientSideOnly = true,
        acceptedMinecraftVersions = "[" + net.minecraftforge.common.ForgeVersion.mcVersion + "]",
        guiFactory = "dev.volumemixer.legacy.GuiFactory")
public class VolumeMixerForge {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        LegacyHooks.bootstrap();
    }
}
