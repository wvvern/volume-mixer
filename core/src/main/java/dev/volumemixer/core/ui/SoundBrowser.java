package dev.volumemixer.core.ui;

import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.core.ui.SoundTree.Row;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// The three pages of sounds and their search.
final class SoundBrowser {
    static final String SEARCH = "search", ROWS = "rows", ROW = "row.", PAGE = "page.";
    static final String NOTHING_CHANGED = "Nothing changed yet. Every sound plays as the game sets it.";
    static final String NOTHING_HEARD = "No sounds heard yet. Play a while, then look here.";
    private static final String RESET_ALL = "Reset all", RESET_ALL_QUESTION = "Sure?";
    private static final int ROWS_ABOVE_THE_SHOWN_SOUND = 3;
    private static final int MAX_SEARCH = 256;

    enum Page { ALL, CHANGED, HEARD }

    private final VolumeMixer mod;
    private final Ui ui;
    private final Runnable relayout;
    private final SoundTree tree;
    private final SoundRow row;
    private final TextField search = new TextField(MAX_SEARCH);
    private final Set<String> open = new HashSet<String>();
    private Page page;
    // The keys of the pages Changed and Heard stay as they were when the page opened, so no row moves under the pointer.
    private Collection<String> listed;
    private Levels levelsAfterDraw;
    private List<Row> rows;

    SoundBrowser(VolumeMixer mod, Ui ui, Runnable relayout) {
        this.mod = mod;
        this.ui = ui;
        this.relayout = relayout;
        this.tree = new SoundTree(mod.platform().soundIds(), mod.platform()::subtitle);
        this.row = new SoundRow(mod, ui, tree, relayout);
        this.levelsAfterDraw = mod.config().levels;
        show(Page.ALL);
        ui.focus(SEARCH);
    }

    private void show(Page next) {
        page = next;
        ui.scrollTo(ROWS, 0);
        list();
    }

    private void list() {
        listed = page == Page.CHANGED ? new ArrayList<String>(mod.config().levels.keys())
                : page == Page.HEARD ? mod.recentlyHeard().newestFirst() : Collections.<String>emptyList();
        refresh();
    }

    private void refresh() {
        rows = page == Page.ALL ? tree.rows(search.text(), open) : tree.rows(listed, search.text());
        relayout.run();
    }

    void draw(Rect bar, Rect list) {
        if (page == Page.CHANGED && mod.config().levels != levelsAfterDraw) {
            ui.forget(ROW);
            list();
        }
        keysOfTheSearch();
        int changed = mod.config().levels.keys().size();
        int x = tab(Page.ALL, "All", "Every sound of this game, its mods and its resource packs", bar.x, bar);
        x = tab(Page.CHANGED, changed == 0 ? "Changed" : "Changed " + changed, "Sounds and groups with their own level", x, bar);
        x = tab(Page.HEARD, "Heard", "The last sounds that played, the newest first. Click again to update.", x, bar) + Ui.GAP;
        if (ui.searchField(SEARCH, search, x, bar.y, bar.right() - x, bar.h, "Search sounds",
                "Words of an id or of a subtitle, such as: zombie step")) {
            ui.scrollTo(ROWS, 0);
            refresh();
        }
        ui.round(list.x, list.y, list.w, list.h, Ui.PANEL);
        if (page == Page.CHANGED && !listed.isEmpty() && search.isBlank()) list = belowResetAll(list, changed);
        if (rows.isEmpty()) ui.paragraph(whyEmpty(), list.x + Ui.INSET, list.y + Ui.INSET, list.w - 2 * Ui.INSET, Ui.MUTED);
        else rows(new Rect(list.x + 1, list.y + 1, list.w - 2, list.h - 2));
        levelsAfterDraw = mod.config().levels;
    }

    private Rect belowResetAll(Rect list, int changed) {
        int w = Math.max(ui.buttonWidth(RESET_ALL), ui.buttonWidth(RESET_ALL_QUESTION));
        ui.text(changed + (changed == 1 ? " entry" : " entries"), list.x + Ui.INSET, Ui.centered(list.y + 1, Ui.BUTTON_H), Ui.MUTED);
        if (changed > 0 && ui.confirmButton("resetAll", list.right() - w - 1, list.y + 1, w, Ui.BUTTON_H, RESET_ALL, RESET_ALL_QUESTION,
                "Removes every entry, also those of other versions")) {
            mod.apply(mod.config().withLevels(Levels.NONE));
            list();
        }
        int h = Ui.BUTTON_H + 1;
        return new Rect(list.x, list.y + h, list.w, list.h - h);
    }

    private int tab(Page target, String label, String tip, int x, Rect bar) {
        int w = ui.buttonWidth(label);
        if (ui.tab(PAGE + target, x, bar.y, w, bar.h, label, page == target, tip)) show(target);
        return x + w + 2;
    }

    private void keysOfTheSearch() {
        if (!ui.isFocused(SEARCH)) return;
        if (!search.text().isEmpty() && ui.takeKey(UiKey.ESCAPE)) {
            search.set("");
            refresh();
        } else if (!rows.isEmpty() && ui.takeKey(UiKey.ENTER)) {
            ui.scrollTo(ROWS, 0);
            ui.focusWithKeys(ROW + 0 + SoundRow.LEVEL);
            relayout.run();
        }
    }

    private String whyEmpty() {
        if (!search.isBlank()) return "No sound matches \"" + search.text().trim() + "\".";
        return page == Page.CHANGED ? NOTHING_CHANGED : NOTHING_HEARD;
    }

    private void rows(Rect area) {
        int visible = Math.max(1, area.h / Ui.ROW_H), first = ui.scroll(ROWS, area, rows.size(), Ui.ROW_H);
        int w = rows.size() > visible ? area.w - Ui.SCROLLBAR : area.w;
        Row clicked = null;
        for (int i = first; i < Math.min(rows.size(), first + visible); i++) {
            Row at = rows.get(i);
            Rect place = new Rect(area.x, area.y + (i - first) * Ui.ROW_H, w, Ui.ROW_H);
            if (row.draw(at, ROW + i, place, page != Page.ALL || at.folds)) clicked = at;
        }
        ui.revealFocusedRow(ROWS, ROW, first, visible, rows.size());
        if (clicked == null) return;
        if (page == Page.ALL) fold(clicked.key());
        else showInAll(clicked.key());
    }

    private void fold(String group) {
        if (!open.remove(group)) open.add(group);
        refresh();
    }

    private void showInAll(String key) {
        search.set("");
        for (String group = SoundId.wider(key); group != null; group = SoundId.wider(group)) open.add(group);
        show(Page.ALL);
        int index = 0;
        while (!isInside(rows.get(index).key(), key)) index++;
        ui.scrollTo(ROWS, Math.max(0, index - ROWS_ABOVE_THE_SHOWN_SOUND));
        ui.focusWithKeys(ROW + index + SoundRow.LEVEL);
    }

    // A group with one child has no row, and its child stands for it.
    private static boolean isInside(String key, String group) {
        String at = key;
        while (at != null && !at.equals(group)) at = SoundId.wider(at);
        return at != null;
    }
}
