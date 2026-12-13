package dev.volumemixer.core.ui;

import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.config.Level;
import dev.volumemixer.core.config.Levels;
import dev.volumemixer.core.ui.SoundTree.Kind;
import dev.volumemixer.core.ui.SoundTree.Row;

import java.util.function.UnaryOperator;

// Draws one row of the list and changes the level that it shows.
final class SoundRow {
    static final String NAME = ".name", PLAY = ".play", LEVEL = ".level", MUTE = ".mute", RESET = ".reset";
    private static final String MIXED = "mixed";
    private static final int INDENT = 8, MARK_W = 3, BUTTON_W = 13;
    private static final int MIN_TRACK_W = 60, MAX_TRACK_W = 160;
    private static final int MIN_W_WITH_SUBTITLES = 395;

    // What a row shows for all its keys together. Results can have thousands, so it stays until the levels or the row change.
    private static final class Summary {
        final Row row;
        final Levels levels;
        final Level level;
        final boolean mixed, own;

        Summary(Row row, Levels levels) {
            this.row = row;
            this.levels = levels;
            int loudest = 0;
            boolean allMuted = true, mixed = false, own = false;
            Level first = levels.of(row.key());
            for (String key : row.keys) {
                Level level = levels.of(key);
                loudest = Math.max(loudest, level.volume);
                allMuted &= level.muted;
                mixed |= !level.equals(first);
                own |= levels.has(key);
            }
            this.level = first.withVolume(loudest).withMuted(allMuted);
            this.mixed = mixed;
            this.own = own;
        }
    }

    private final VolumeMixer mod;
    private final Ui ui;
    private final SoundTree tree;
    private final Runnable relayout;
    private Summary results;
    private String previewed;

    SoundRow(VolumeMixer mod, Ui ui, SoundTree tree, Runnable relayout) {
        this.mod = mod;
        this.ui = ui;
        this.tree = tree;
        this.relayout = relayout;
    }

    private Summary summary(Row row) {
        Levels levels = mod.config().levels;
        if (row.kind != Kind.RESULTS) return new Summary(row, levels);
        if (results == null || results.row != row || results.levels != levels) results = new Summary(row, levels);
        return results;
    }

    private void change(Row row, UnaryOperator<Level> change) {
        setLevels(mod.config().levels.with(row.keys, change));
    }

    private void setLevels(Levels levels) {
        if (levels.equals(mod.config().levels)) return;
        mod.apply(mod.config().withLevels(levels));
        relayout.run();
    }

    // True when the name was clicked. It is a button only when it leads somewhere.
    boolean draw(Row row, String id, Rect area, boolean leads) {
        Summary now = summary(row);
        boolean known = row.kind == Kind.RESULTS || tree.has(row.key());
        int y = area.y, textY = y + 2, h = area.h;
        if (now.own && !row.isHeading()) ui.fill(area.x, y + 1, 2, h - 2, Ui.ACCENT);

        int resetX = area.right() - BUTTON_W, muteX = resetX - BUTTON_W, valueRight = muteX - 2;
        int trackW = Math.max(MIN_TRACK_W, Math.min(area.w / 4, MAX_TRACK_W));
        int trackX = valueRight - Math.max(ui.width("100%"), ui.width(MIXED)) - 4 - trackW;

        int x = area.x + MARK_W + row.depth * INDENT;
        if (row.kind == Kind.SOUND && known) play(row.key(), id, now, x, y, h);
        int nameX = x + BUTTON_W, right = trackX - Ui.GAP;
        String note = note(row);
        int noteW = note.isEmpty() ? 0 : ui.width(note) + Ui.GAP;
        ui.textRight(note, right, textY, Ui.FAINT);
        String tip = tip(row, now, known);
        boolean clicked = false;
        int buttonX = row.folds ? x : nameX;
        if (leads && known) clicked = ui.area(id + NAME, buttonX, y, right - noteW - buttonX, h, tip);
        else ui.tip(nameX, y, right - noteW - nameX, h, tip);
        if (row.folds) {
            Icon arrow = row.open ? Icon.DOWN : Icon.OPEN;
            arrow.draw(ui, x + (BUTTON_W - arrow.w) / 2, y + (h - arrow.h + 1) / 2, Ui.MUTED);
        }

        int labelX = nameX + 2, room = right - noteW - labelX;
        ui.text(ui.ellipsize(row.label, room), labelX, textY, !known ? Ui.FAINT : now.own && !row.isHeading() ? Ui.TEXT : Ui.MUTED);
        // The end of an id tells two sounds apart, so a subtitle never shortens it. The tooltip has the subtitle too.
        boolean fits = area.w >= MIN_W_WITH_SUBTITLES && ui.width(row.label) <= room / 2 - Ui.GAP;
        String subtitle = fits && row.kind == Kind.SOUND ? tree.subtitle(row.key()) : null;
        if (subtitle != null) ui.text(ui.ellipsize(subtitle, right - labelX - room / 2), labelX + room / 2, textY, Ui.FAINT);

        if (row.isHeading()) return clicked;
        level(row, id, now, trackX, y, trackW, valueRight);
        mute(row, id, now, muteX, y, h);
        reset(row, id, now, resetX, y, h);
        return clicked;
    }

    private void play(String sound, String id, Summary now, int x, int y, int h) {
        boolean playing = sound.equals(previewed) && mod.platform().previewing();
        boolean audible = mod.gainOf(sound) > 0f;
        String tip = playing ? "Stop" : audible ? "Play at this level" : now.level.muted ? "Muted" : "The volume is 0";
        if (!ui.iconButton(id + PLAY, x, y, BUTTON_W, h, playing ? Icon.STOP : Icon.PLAY, Ui.MUTED, playing || audible, tip)) return;
        previewed = playing ? null : sound;
        mod.platform().preview(previewed);
    }

    private void level(Row row, String id, Summary now, int x, int y, int w, int valueRight) {
        String value = now.mixed ? MIXED : now.level.volume + "%";
        ui.textRight(value, valueRight, y + 2, now.level.muted ? Ui.FAINT : now.own ? Ui.TEXT : Ui.MUTED);
        int color = now.level.muted ? Ui.BORDER : now.level.volume == Level.MAX ? Ui.FAINT : Ui.ACCENT;
        int volume = ui.slider(id + LEVEL, x, y, w, now.level.volume, Level.MAX, color, now.level.muted);
        if (volume != Ui.UNTOUCHED) change(row, level -> level.withVolume(volume).withMuted(false));
    }

    private void mute(Row row, String id, Summary now, int x, int y, int h) {
        boolean muted = now.level.muted;
        Icon icon = muted ? Icon.MUTED : Icon.SOUND;
        if (ui.iconButton(id + MUTE, x, y, BUTTON_W, h, icon, muted ? Ui.DANGER : Ui.FAINT, true, muted ? "Unmute" : "Mute")) {
            change(row, level -> level.withMuted(!muted));
        }
    }

    private void reset(Row row, String id, Summary now, int x, int y, int h) {
        if (!now.own && !ui.isFocused(id + RESET)) return;
        if (ui.iconButton(id + RESET, x, y, BUTTON_W, h, Icon.RESET, Ui.MUTED, now.own, "Reset")) {
            setLevels(mod.config().levels.without(row.keys));
        }
    }

    private String note(Row row) {
        if (row.kind != Kind.GROUP) return "";
        if (row.isHeading()) return row.found + " of " + row.sounds;
        int inside = mod.config().levels.countInside(row.key());
        return inside == 0 ? "" : "+" + inside;
    }

    private String tip(Row row, Summary now, boolean known) {
        if (row.kind == Kind.RESULTS) return "Sets each sound that the search found.";
        String key = row.key();
        if (!known) return key + " is not in the sound list of this game. Its level counts when it plays all the same.";
        if (row.isHeading()) return key + ": the search found " + row.found + " of " + row.sounds + " sounds.";
        Levels levels = mod.config().levels;
        StringBuilder tip = new StringBuilder(key);
        if (row.kind == Kind.GROUP) {
            tip.append(": ").append(row.sounds).append(row.sounds == 1 ? " sound." : " sounds.");
            int inside = levels.countInside(key);
            if (inside > 0) tip.append(" Own levels inside: ").append(inside).append('.');
        } else if (tree.subtitle(key) != null) {
            tip.append(": ").append(tree.subtitle(key)).append('.');
        }
        String source = levels.source(key);
        if (source != null && !now.own) tip.append(" The level is that of ").append(SoundTree.name(source)).append('.');
        return tip.toString();
    }
}
