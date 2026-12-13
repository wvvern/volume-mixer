package dev.volumemixer.modern;

import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.ui.SettingsEditor;
import dev.volumemixer.core.ui.UiKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class SettingsScreen extends Screen {
    private final Screen parent;
    private final SettingsEditor editor = new SettingsEditor(VolumeMixer.get());

    public SettingsScreen(Screen parent) {
        super(ModernScreens.text(VolumeMixer.NAME));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        ModernScreens.setScreen(parent);
    }

    // Not in the frame that closed the editor: the game still draws this screen after the render call returns.
    @Override
    public void tick() {
        if (editor.isClosed()) onClose();
    }

    //? if >=26.1 {
    @Override
    public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        editor.render(new ExtractorCanvas(g, font, width, height), mouseX, mouseY);
        //? if >=26.3 {
        followTextCursor();
        //?}
    }

    @Override
    public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {}
    //?} elif >=1.20 {
    /*@Override
    public void render(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        editor.render(new GraphicsCanvas(g, font, width, height), mouseX, mouseY);
    }
    *///?} else {
    /*@Override
    public void render(com.mojang.blaze3d.vertex.PoseStack pose, int mouseX, int mouseY, float partialTick) {
        editor.render(new PoseStackCanvas(pose, font, width, height), mouseX, mouseY);
    }
    *///?}

    //? if >=1.20.2 && <26.1 {
    /*@Override
    public void renderBackground(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, float partialTick) {}
    *///?}

    //? if >=26.3 {
    // An SDL window sends typed text only between startTextInput and stopTextInput.
    private void followTextCursor() {
        com.mojang.blaze3d.platform.TextInputManager input = Minecraft.getInstance().textInputManager();
        int[] cursor = editor.textCursor();
        if (cursor == null) {
            input.stopTextInput(this);
            return;
        }
        int left = cursor[0], top = cursor[1], right = left + cursor[2], bottom = top + cursor[3];
        input.setTextInputArea(left, top, right, bottom);
        input.startTextInput(this);
    }
    //?}

    @Override
    public void removed() {
        editor.removed();
        //? if >=26.3 {
        Minecraft.getInstance().textInputManager().stopTextInput(this);
        //?}
        super.removed();
    }

    //? if >=1.20.2 {
    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        editor.mouseScrolled(vertical);
        return true;
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double x, double y, double vertical) {
        editor.mouseScrolled(vertical);
        return true;
    }
    *///?}

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == KeyCodes.MOUSE_BUTTON_LEFT) editor.mousePressed();
        return true;
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (event.button() == KeyCodes.MOUSE_BUTTON_LEFT) editor.mouseReleased();
        return true;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        press(event.isSelectAll() ? UiKey.SELECT_ALL : event.isPaste() ? UiKey.PASTE : uiKey(event.key()));
        return true;
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        for (char c : Character.toChars(event.codepoint())) editor.charTyped(c);
        return true;
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == KeyCodes.MOUSE_BUTTON_LEFT) editor.mousePressed();
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button == KeyCodes.MOUSE_BUTTON_LEFT) editor.mouseReleased();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean shortcut = isShortcut(modifiers);
        press(shortcut && keyCode == KeyCodes.KEY_A ? UiKey.SELECT_ALL : shortcut && keyCode == KeyCodes.KEY_V ? UiKey.PASTE : uiKey(keyCode));
        return true;
    }

    private static boolean isShortcut(int modifiers) {
        int command = Minecraft.ON_OSX ? org.lwjgl.glfw.GLFW.GLFW_MOD_SUPER : org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL;
        int others = org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT | org.lwjgl.glfw.GLFW.GLFW_MOD_ALT;
        return (modifiers & command) != 0 && (modifiers & others) == 0;
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        editor.charTyped(c);
        return true;
    }
    *///?}

    private void press(UiKey key) {
        if (key != null) editor.keyPressed(key);
    }

    private static UiKey uiKey(int keyCode) {
        switch (keyCode) {
            case KeyCodes.KEY_BACKSPACE: return UiKey.BACKSPACE;
            case KeyCodes.KEY_DELETE: return UiKey.DELETE;
            case KeyCodes.KEY_LEFT: return UiKey.LEFT;
            case KeyCodes.KEY_RIGHT: return UiKey.RIGHT;
            case KeyCodes.KEY_UP: return UiKey.UP;
            case KeyCodes.KEY_DOWN: return UiKey.DOWN;
            case KeyCodes.KEY_HOME: return UiKey.HOME;
            case KeyCodes.KEY_END: return UiKey.END;
            case KeyCodes.KEY_RETURN: case KeyCodes.KEY_NUMPADENTER: return UiKey.ENTER;
            case KeyCodes.KEY_ESCAPE: return UiKey.ESCAPE;
            case KeyCodes.KEY_TAB: return UiKey.TAB;
            default: return null;
        }
    }
}
