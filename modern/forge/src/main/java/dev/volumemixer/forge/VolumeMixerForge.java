package dev.volumemixer.forge;

import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.modern.ModernHooks;
import dev.volumemixer.settingsui.game.SettingsMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
//? if >=1.19 {
import net.minecraftforge.client.ConfigScreenHandler;
//?}
import org.spongepowered.asm.service.IGlobalPropertyService;
import org.spongepowered.asm.service.IPropertyKey;
import org.spongepowered.asm.service.MixinService;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mod(VolumeMixer.MOD_ID)
public final class VolumeMixerForge {
    public VolumeMixerForge() {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        shareMenu();
        ModernHooks.bootstrap("Forge", FMLPaths.CONFIGDIR.get().toFile());
        //? if >=1.19 {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> SettingsMenu.screen(parent)));
        //?} else {
        /*ForgeOldConfig.register();
        *///?}
    }

    @SuppressWarnings("unchecked")
    private static void shareMenu() {
        IGlobalPropertyService board = MixinService.getGlobalPropertyService();
        synchronized (board) {
            IPropertyKey key = board.resolveKey(SettingsMenu.shareKey());
            Object existing = board.getProperty(key);
            if (existing instanceof Map) {
                SettingsMenu.share((Map<Object, Object>) existing);
                return;
            }
            Map<Object, Object> created = new ConcurrentHashMap<>();
            board.setProperty(key, created);
            SettingsMenu.share(created);
        }
    }
}
