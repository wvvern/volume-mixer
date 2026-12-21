package dev.volumemixer.neoforge;

import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.modern.ModernHooks;
import dev.volumemixer.settingsui.game.SettingsMenu;
import net.neoforged.api.distmarker.Dist;
//? if >=1.20.5 {
import net.neoforged.fml.ModContainer;
//?} else {
/*import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.ConfigScreenHandler;
*///?}
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
//? if >=1.20.5 {
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
//?}
import org.spongepowered.asm.service.IGlobalPropertyService;
import org.spongepowered.asm.service.IPropertyKey;
import org.spongepowered.asm.service.MixinService;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

//? if >=1.20.5 {
@Mod(value = VolumeMixer.MOD_ID, dist = Dist.CLIENT)
public final class VolumeMixerNeoForge {
    public VolumeMixerNeoForge(ModContainer container) {
        shareMenu();
        ModernHooks.bootstrap("NeoForge", FMLPaths.CONFIGDIR.get().toFile());
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> SettingsMenu.screen(parent));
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
//?} else {
/*@Mod(VolumeMixer.MOD_ID)
public final class VolumeMixerNeoForge {
    public VolumeMixerNeoForge() {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        shareMenu();
        ModernHooks.bootstrap("NeoForge", FMLPaths.CONFIGDIR.get().toFile());
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> SettingsMenu.screen(parent)));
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
*///?}
