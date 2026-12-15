package dev.volumemixer.modern;

import dev.volumemixer.core.Platform;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.settingsui.game.SettingsMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
//? if >=1.18 {
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
//?} else {
/*import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
*///?}

import java.io.File;
import java.util.Collection;
import java.util.stream.Collectors;

final class ModernPlatform implements Platform {
    private static final String MINECRAFT = /*$ minecraft*/ "26.3";
    //? if >=1.18 {
    private static final Logger LOG = LoggerFactory.getLogger(VolumeMixer.MOD_ID);
    //?} else {
    /*private static final Logger LOG = LogManager.getLogger(VolumeMixer.MOD_ID);
    *///?}

    private static boolean volumesStale;
    private static SoundInstance preview;

    private final String loader;
    private final File configDir;

    ModernPlatform(String loader, File configDir) {
        this.loader = loader;
        this.configDir = configDir;
    }

    @Override public String describe() { return loader + " " + MINECRAFT; }

    @Override public File configDir() { return configDir; }

    @Override public void info(String message) { LOG.info(message); }

    @Override public void warn(String message, Throwable error) { LOG.warn(message, error); }

    @Override
    public void showMessage(String message) {
        Minecraft mc = Minecraft.getInstance();
        //? if >=26.1 {
        if (mc.player != null) mc.player.sendOverlayMessage(Component.literal(message));
        //?} elif >=1.19 {
        /*mc.gui.setOverlayMessage(Component.literal(message), false);
        *///?} else {
        /*mc.gui.setOverlayMessage(new net.minecraft.network.chat.TextComponent(message), false);
        *///?}
    }

    @Override public boolean isKeyDown(String id) { return SettingsMenu.isDown(id); }

    // The library polls only keys. button: as GLFW counts, where SDL has the middle button before the right one.
    @Override
    public boolean isMouseButtonDown(int button) {
        //? if >=26.3 {
        int sdlButton = button == 1 ? 3 : button == 2 ? 2 : button + 1;
        int down = org.lwjgl.sdl.SDLMouse.SDL_GetMouseState((java.nio.FloatBuffer) null, (java.nio.FloatBuffer) null);
        return sdlButton <= Integer.SIZE && (down & 1 << (sdlButton - 1)) != 0;
        //?} elif >=1.21.9 {
        /*long window = Minecraft.getInstance().getWindow().handle();
        return button <= org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LAST
            && org.lwjgl.glfw.GLFW.glfwGetMouseButton(window, button) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        *///?} else {
        /*long window = Minecraft.getInstance().getWindow().getWindow();
        return button <= org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LAST
            && org.lwjgl.glfw.GLFW.glfwGetMouseButton(window, button) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        *///?}
    }

    @Override public void takeMenuKey(String id) { SettingsMenu.takeKey(id); }

    @Override
    public Collection<String> soundIds() {
        return Minecraft.getInstance().getSoundManager().getAvailableSounds().stream().map(id -> SoundId.shorten(id.toString()))
                .collect(Collectors.toList());
    }

    @Override
    public String subtitle(String id) {
        WeighedSoundEvents sound = Minecraft.getInstance().getSoundManager().getSoundEvent(gameId(id));
        return sound == null || sound.getSubtitle() == null ? null : sound.getSubtitle().getString();
    }

    //? if >=1.21.11 {
    private static net.minecraft.resources.Identifier gameId(String id) {
        return net.minecraft.resources.Identifier.parse(id);
    }
    //?} elif >=1.21 {
    /*private static net.minecraft.resources.ResourceLocation gameId(String id) {
        return net.minecraft.resources.ResourceLocation.parse(id);
    }
    *///?} else {
    /*private static net.minecraft.resources.ResourceLocation gameId(String id) {
        return new net.minecraft.resources.ResourceLocation(id);
    }
    *///?}

    // SoundEngineMixin refreshes them in the next tick of the sounds, which also comes while the game is paused.
    @Override
    public void refreshVolumes() {
        volumesStale = true;
    }

    static boolean takeVolumesStale() {
        boolean stale = volumesStale;
        volumesStale = false;
        return stale;
    }

    @Override
    public void preview(String id) {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        if (preview != null) sounds.stop(preview);
        preview = id == null ? null : new SimpleSoundInstance(gameId(id), SoundSource.MASTER, 1f, 1f,
                //? if >=1.19
                net.minecraft.util.RandomSource.create(),
                false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
        if (preview != null) sounds.play(preview);
    }

    @Override
    public boolean previewing() {
        return preview != null && Minecraft.getInstance().getSoundManager().isActive(preview);
    }

    static boolean isPreview(SoundInstance sound) {
        return sound == preview;
    }
}
