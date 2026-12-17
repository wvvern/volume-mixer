package dev.volumemixer.forge;

//? if <1.19 {
/*import dev.volumemixer.settingsui.game.SettingsMenu;
import net.minecraftforge.fml.ModLoadingContext;
//? if >=1.18 {
import net.minecraftforge.client.ConfigGuiHandler;
import net.minecraftforge.fml.IExtensionPoint;
//?} elif >=1.17 {
/^import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fmlclient.ConfigGuiHandler;
^///?} else {
/^import net.minecraftforge.fml.ExtensionPoint;
import org.apache.commons.lang3.tuple.Pair;
^///?}

//? if >=1.18 {
import static net.minecraftforge.network.NetworkConstants.IGNORESERVERONLY;
//?} elif >=1.17 {
/^import static net.minecraftforge.fmllegacy.network.FMLNetworkConstants.IGNORESERVERONLY;
^///?} else {
/^import static net.minecraftforge.fml.network.FMLNetworkConstants.IGNORESERVERONLY;
^///?}

final class ForgeOldConfig {
    private ForgeOldConfig() {}

    static void register() {
        //? if >=1.17 {
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> IGNORESERVERONLY, (remote, isServer) -> true));
        ModLoadingContext.get().registerExtensionPoint(ConfigGuiHandler.ConfigGuiFactory.class,
                () -> new ConfigGuiHandler.ConfigGuiFactory((mc, parent) -> SettingsMenu.screen(parent)));
        //?} else {
        /^ModLoadingContext.get().registerExtensionPoint(ExtensionPoint.DISPLAYTEST,
                () -> Pair.of(() -> IGNORESERVERONLY, (version, network) -> true));
        ModLoadingContext.get().registerExtensionPoint(ExtensionPoint.CONFIGGUIFACTORY, () -> (mc, parent) -> SettingsMenu.screen(parent));
        ^///?}
    }
}
*///?}
