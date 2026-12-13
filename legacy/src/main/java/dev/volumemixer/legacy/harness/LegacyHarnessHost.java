package dev.volumemixer.legacy.harness;

import dev.volumemixer.core.Keys;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.dev.Harness;
import dev.volumemixer.core.dev.HarnessHost;
import dev.volumemixer.core.dev.HarnessLog;
import dev.volumemixer.settingsui.game.MenuScreen;
import dev.volumemixer.settingsui.game.SettingsMenu;
import dev.volumemixer.settingsui.harness.LegacyMenuGame;
import dev.volumemixer.settingsui.harness.MenuGame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.IntBuffer;
import java.util.List;
import java.util.function.Consumer;

public final class LegacyHarnessHost implements HarnessHost {
    private static final int OPAQUE = 0xFF000000;
    private boolean leftButtonDown;

    @Override
    public boolean inWorld() {
        return HarnessGame.inWorld();
    }

    @Override
    public void openWorld(String name) {
        HarnessGame.openFlatWorld(name);
    }

    @Override
    public void runCommand(String command) {
        MinecraftServer server = Minecraft.getMinecraft().getIntegratedServer();
        if (server == null) {
            HarnessLog.fail("no singleplayer server");
            return;
        }
        server.addScheduledTask(() -> {
            List<EntityPlayerMP> players = HarnessGame.players(server);
            if (players.isEmpty()) HarnessLog.fail("no player for: " + command);
            else server.getCommandManager().executeCommand(players.get(0), command);
        });
    }

    @Override
    public void openSettings() {
        SettingsMenu.host().open(null);
    }

    @Override
    public void closeScreen() {
        Minecraft.getMinecraft().displayGuiScreen(null);
    }

    @Override
    public void mouseButton(int guiX, int guiY, boolean down) {
        int scale = new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
        int x = guiX * scale + scale / 2, y = guiY * scale + scale / 2;
        boolean drag = down && leftButtonDown;
        leftButtonDown = down;
        if (drag) HarnessInput.pointer(x, y);
        else HarnessInput.leftButton(x, y, down);
    }

    @Override
    public void key(Keys.Key key, boolean down) {
        HarnessInput.key(key.lwjgl2, down);
    }

    @Override
    public boolean character(char c) {
        HarnessInput.character(c);
        return true;
    }

    @Override
    public boolean settingsOpen() {
        return SettingsMenu.current() instanceof MenuScreen;
    }

    @Override
    public MenuGame menu() {
        return new LegacyMenuGame(VolumeMixer.get().platform()::warn);
    }

    @Override
    public void quit() {
        Minecraft.getMinecraft().shutdown();
    }

    @Override
    public void quiet() {
        Minecraft.getMinecraft().gameSettings.pauseOnLostFocus = false;
    }

    @Override
    public void channelGain(String shortId, Consumer<Float> done) {
        done.accept(HarnessSounds.channelGain(shortId));
    }

    @Override
    public void framePixels(Harness.FramePixels done) {
        Minecraft mc = Minecraft.getMinecraft();
        int width = mc.displayWidth, height = mc.displayHeight;
        if (OpenGlHelper.isFramebufferEnabled()) mc.getFramebuffer().bindFramebuffer(true);
        IntBuffer bottomUp = BufferUtils.createIntBuffer(width * height);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
        GL11.glReadPixels(0, 0, width, height, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, bottomUp);
        int[] argb = new int[width * height];
        for (int y = 0; y < height; y++) {
            bottomUp.position((height - 1 - y) * width);
            bottomUp.get(argb, y * width, width);
        }
        for (int i = 0; i < argb.length; i++) argb[i] |= OPAQUE;
        done.accept(width, height, argb);
    }
}
