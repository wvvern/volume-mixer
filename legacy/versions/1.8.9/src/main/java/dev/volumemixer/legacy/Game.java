package dev.volumemixer.legacy;

import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.legacy.mixin.SoundHandlerAccessor;
import dev.volumemixer.legacy.mixin.SoundManagerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.audio.SoundEventAccessorComposite;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import paulscode.sound.SoundSystem;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class Game {
    private static ISound preview;

    private Game() {}

    public static FontRenderer font() {
        return Minecraft.getMinecraft().fontRendererObj;
    }

    public static File gameDir() {
        return Minecraft.getMinecraft().mcDataDir;
    }

    public static boolean inWorld() {
        return Minecraft.getMinecraft().theWorld != null;
    }

    public static void showMessage(String message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI != null) mc.ingameGUI.setRecordPlaying(message, false);
    }

    static List<String> soundIds() {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : ((SoundHandlerAccessor) sounds()).volumemixer$registry().getKeys()) ids.add(SoundId.shorten(id.toString()));
        return ids;
    }

    // Minecraft 1.8.9 has no subtitles.
    static String subtitle(String id) {
        return null;
    }

    // The game's own way, setSoundLevel of each category, ends every sound at 0, also a minecart that stands, and leaves out MASTER.
    static void refreshVolumes() {
        SoundManagerAccessor manager = playing();
        SoundSystem system = soundSystem();
        manager.volumemixer$playing().forEach((source, sound) -> {
            SoundEventAccessorComposite event = sounds().getSound(sound.getSoundLocation());
            if (event == null) return;
            system.setVolume(source, manager.volumemixer$volume(sound, manager.volumemixer$poolEntries().get(sound), event.getSoundCategory()));
        });
    }

    public static SoundManagerAccessor playing() {
        return (SoundManagerAccessor) ((SoundHandlerAccessor) sounds()).volumemixer$manager();
    }

    // The class of the field is private to the game's package, so no mixin can name it.
    public static SoundSystem soundSystem() {
        SoundManager manager = ((SoundHandlerAccessor) sounds()).volumemixer$manager();
        return ReflectionHelper.getPrivateValue(SoundManager.class, manager, "sndSystem", "field_148620_e");
    }

    static void preview(String id) {
        if (preview != null) sounds().stopSound(preview);
        preview = id == null ? null : PositionedSoundRecord.create(new ResourceLocation(id));
        if (preview != null) sounds().playSound(preview);
    }

    static boolean previewing() {
        return preview != null && sounds().isSoundPlaying(preview);
    }

    public static boolean isPreview(ISound sound) {
        return sound == preview;
    }

    private static SoundHandler sounds() {
        return Minecraft.getMinecraft().getSoundHandler();
    }
}
