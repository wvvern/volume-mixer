package dev.volumemixer.core.ui;

final class TextField {
    private String text = "";
    private int cursor;
    private boolean allSelected;
    private final int maxLength;

    TextField(int maxLength) {
        this.maxLength = maxLength;
    }

    String text() { return text; }

    boolean isBlank() { return text.trim().isEmpty(); }

    int cursor() { return cursor; }

    boolean allSelected() { return allSelected; }

    void selectAll() {
        allSelected = true;
    }

    void cursorToEnd() {
        allSelected = false;
        cursor = text.length();
    }

    void set(String value) {
        text = value;
        cursorToEnd();
    }

    // The font of the game reads U+00A7 as a format code, and half of a surrogate pair would stay after an edit of single chars.
    private static boolean accepts(char c) {
        return c != '\u00a7' && !Character.isISOControl(c) && !Character.isSurrogate(c);
    }

    boolean insert(String s) {
        StringBuilder accepted = new StringBuilder();
        for (char ch : s.toCharArray()) if (accepts(ch)) accepted.append(ch);
        if (accepted.length() == 0) return false;
        String before = allSelected ? "" : text.substring(0, cursor);
        String after = allSelected ? "" : text.substring(cursor);
        String next = before + accepted + after;
        if (next.length() > maxLength) return false;
        allSelected = false;
        text = next;
        cursor = before.length() + accepted.length();
        return true;
    }

    boolean key(UiKey key) {
        if (key == UiKey.SELECT_ALL) {
            selectAll();
            return false;
        }
        boolean wasAllSelected = allSelected;
        allSelected = false;
        switch (key) {
            case BACKSPACE: return wasAllSelected ? clear() : delete(cursor - 1);
            case DELETE: return wasAllSelected ? clear() : delete(cursor);
            case LEFT: cursor = Math.max(0, cursor - 1); return false;
            case RIGHT: cursor = Math.min(text.length(), cursor + 1); return false;
            case HOME: cursor = 0; return false;
            case END: cursor = text.length(); return false;
            default: return false;
        }
    }

    private boolean clear() {
        set("");
        return true;
    }

    private boolean delete(int index) {
        if (index < 0 || index >= text.length()) return false;
        text = text.substring(0, index) + text.substring(index + 1);
        cursor = index;
        return true;
    }
}
