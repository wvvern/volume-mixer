package dev.volumemixer.core.ui;

import dev.volumemixer.core.DevMode;
import dev.volumemixer.core.VolumeMixer;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SettingsEditor {
    private static final int MAX_W = 640, MAX_H = 400;
    private static final int MAX_DRAWS = 4;
    private static final String ENABLED = "Enabled";
    private static final String OFF = "Off: all sounds play as the game sets them";
    private static final String NOT_SAVED = "Not saved";
    private static final String DONE = "Done";

    final Ui ui;
    private final VolumeMixer mod;
    private final ScreenInput input;
    private final Frame frame = new Frame();
    private final SoundBrowser browser;
    private final Map<String, Rect> regions = new LinkedHashMap<String, Rect>();
    private boolean outdated;
    private boolean closed;

    public SettingsEditor(VolumeMixer mod) {
        this.mod = mod;
        this.input = DevMode.hooks().screenInput();
        this.ui = new Ui(mod.platform()::clipboard);
        this.browser = new SoundBrowser(mod, ui, () -> outdated = true);
    }

    public void mousePressed() { ui.mousePressed(); }

    public void mouseReleased() { ui.mouseReleased(); }

    public void mouseScrolled(double amount) { ui.scrolled(amount); }

    public void keyPressed(UiKey key) { ui.key(key); }

    public void charTyped(char c) { ui.typed(c); }

    public boolean isClosed() { return closed; }

    // The game took the screen away, for any reason.
    public void removed() { mod.platform().preview(null); }

    // {x, y, width, height} in GUI pixels while a text field has the focus, else null.
    public int[] textCursor() {
        Rect r = ui.textCursor();
        return r == null ? null : new int[]{r.x, r.y, r.w, r.h};
    }

    public void render(Canvas canvas, int mouseX, int mouseY) {
        boolean scripted = input.active();
        if (scripted) canvas = input.beginFrame(canvas, ui);
        int x = input.x(mouseX), y = input.y(mouseY);
        for (int draws = 0; draws == 0 || draws < MAX_DRAWS && (outdated | ui.takeRedraw()); draws++) {
            outdated = false;
            draw(frame.begin(canvas), x, y);
        }
        frame.show();
        if (scripted) input.endFrame(ui);
    }

    Map<String, Rect> regions() {
        return new LinkedHashMap<String, Rect>(regions);
    }

    private void draw(Canvas canvas, int mouseX, int mouseY) {
        ui.begin(canvas, mouseX, mouseY);
        regions.clear();

        int w = canvas.width(), h = canvas.height();
        boolean small = w < 440 || h < 260;
        int margin = small ? 4 : 10, pad = small ? 6 : 8;
        int panelW = Math.min(w - 2 * margin, MAX_W), panelH = Math.min(h - 2 * margin, MAX_H);
        Rect panel = region("panel", new Rect((w - panelW) / 2, (h - panelH) / 2, panelW, panelH));
        ui.fill(0, 0, w, h, Ui.SCRIM);
        ui.round(panel.x, panel.y, panel.w, panel.h, Ui.BG);
        ui.tipBounds(panel);

        int x = panel.x + pad, contentW = panelW - 2 * pad;
        Rect header = region("header", new Rect(x, panel.y + pad, contentW, Ui.BUTTON_H));
        header(header);
        ui.fill(x, header.bottom() + 2, contentW, 1, Ui.BORDER);
        Rect bar = region("bar", new Rect(x, header.bottom() + 5, contentW, Ui.BUTTON_H));
        int listY = bar.bottom() + Ui.INSET;
        browser.draw(bar, region("list", new Rect(x, listY, contentW, panel.bottom() - pad - listY)));
        if (ui.takeKey(UiKey.ESCAPE) && !ui.disarm()) closed = true;
        ui.end();
    }

    private Rect region(String name, Rect area) {
        regions.put(name, area);
        return area;
    }

    private void header(Rect area) {
        int doneW = Math.max(44, ui.buttonWidth(DONE));
        int switchW = ui.width(ENABLED) + Ui.SWITCH_W + 3 * Ui.INSET, switchX = area.right() - doneW - Ui.GAP - switchW;
        boolean on = mod.config().enabled;
        if (ui.toggleRow("enabled", switchX, area.y + (area.h - Ui.ROW_H) / 2, switchW, ENABLED, on, OFF + ". Your settings stay.") != on) {
            mod.apply(mod.config().withEnabled(!on));
            outdated = true;
        }
        if (ui.mainButton("done", area.right() - doneW, area.y, doneW, area.h, DONE, "Close (Esc)")) closed = true;
        int textY = Ui.centered(area.y, area.h);
        ui.text(VolumeMixer.NAME, area.x, textY, Ui.TEXT);
        int offX = area.x + ui.width(VolumeMixer.NAME) + 8;
        if (mod.unsaved()) ui.textFirstFit(offX, textY, switchX - Ui.GAP - offX, Ui.WARN, NOT_SAVED + ": see the log", NOT_SAVED);
        else if (!on) ui.textFirstFit(offX, textY, switchX - Ui.GAP - offX, Ui.WARN, OFF, "Off");
    }
}
