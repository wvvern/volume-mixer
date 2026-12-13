package dev.volumemixer.legacy;

import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.ui.Canvas;
import dev.volumemixer.core.ui.SettingsEditor;
import dev.volumemixer.core.ui.UiKey;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;

public final class GuiSettings extends GuiScreen implements Canvas {
    private static final int LEFT_BUTTON = 0;
    private final GuiScreen parent;
    private final SettingsEditor editor;

    // Forge 1.8.9 calls this constructor by reflection, for the class that GuiFactory.mainConfigGuiClass returns.
    public GuiSettings(GuiScreen parent) {
        this.parent = parent;
        this.editor = new SettingsEditor(VolumeMixer.get());
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        editor.removed();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // The editor dims what is behind it, and in the menus nothing is: the game leaves the last frame there.
        if (!Game.inWorld()) drawBackground(0);
        editor.render(this, mouseX, mouseY);
    }

    @Override
    public void updateScreen() {
        if (editor.isClosed()) mc.displayGuiScreen(parent);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button == LEFT_BUTTON) editor.mousePressed();
    }

    @Override
    protected void mouseReleased(int x, int y, int button) {
        if (button == LEFT_BUTTON) editor.mouseReleased();
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) editor.mouseScrolled(wheel);
    }

    @Override
    protected void keyTyped(char c, int code) {
        UiKey key = isKeyComboCtrlA(code) ? UiKey.SELECT_ALL : isKeyComboCtrlV(code) ? UiKey.PASTE : uiKey(code);
        if (key != null) editor.keyPressed(key);
        editor.charTyped(c);
    }

    private static UiKey uiKey(int code) {
        switch (code) {
            case Keyboard.KEY_BACK: return UiKey.BACKSPACE;
            case Keyboard.KEY_DELETE: return UiKey.DELETE;
            case Keyboard.KEY_LEFT: return UiKey.LEFT;
            case Keyboard.KEY_RIGHT: return UiKey.RIGHT;
            case Keyboard.KEY_UP: return UiKey.UP;
            case Keyboard.KEY_DOWN: return UiKey.DOWN;
            case Keyboard.KEY_HOME: return UiKey.HOME;
            case Keyboard.KEY_END: return UiKey.END;
            case Keyboard.KEY_RETURN:
            case Keyboard.KEY_NUMPADENTER: return UiKey.ENTER;
            case Keyboard.KEY_ESCAPE: return UiKey.ESCAPE;
            case Keyboard.KEY_TAB: return UiKey.TAB;
            default: return null;
        }
    }

    @Override public int width() { return width; }
    @Override public int height() { return height; }
    @Override public void fill(int x0, int y0, int x1, int y1, int argb) { Gui.drawRect(x0, y0, x1, y1, argb); }
    @Override public void text(String text, int x, int y, int argb) { Game.font().drawString(text, x, y, argb); }
    @Override public int textWidth(String text) { return Game.font().getStringWidth(text); }
}
