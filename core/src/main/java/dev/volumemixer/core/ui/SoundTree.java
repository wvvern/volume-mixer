package dev.volumemixer.core.ui;

import dev.volumemixer.core.config.SoundId;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.UnaryOperator;

// The sounds of the game as a tree, where the groups of SoundId are the branches, and the rows that a list shows of it.
final class SoundTree {
    enum Kind { SOUND, GROUP, RESULTS }

    static final class Row {
        final Kind kind;
        // The level of the row belongs to each of them. Only results have more than one.
        final List<String> keys;
        final String label;
        final int depth;
        final int sounds, found;
        final boolean folds, open;

        private Row(Kind kind, List<String> keys, String label, int depth, int sounds, int found, boolean folds, boolean open) {
            this.kind = kind;
            this.keys = keys;
            this.label = label;
            this.depth = depth;
            this.sounds = sounds;
            this.found = found;
            this.folds = folds;
            this.open = open;
        }

        String key() { return keys.get(0); }

        // The level of a group counts for each sound in it, so a group with only a part of the found sounds is a heading.
        boolean isHeading() { return found < sounds; }
    }

    private static final class Node {
        final String key;
        final String subtitle;
        final String searched;
        final List<Node> children = new ArrayList<Node>();
        int sounds, found;

        Node(String key, String subtitle) {
            this.key = key;
            this.subtitle = subtitle;
            this.searched = (subtitle == null ? key : key + " " + subtitle).toLowerCase(Locale.ROOT);
        }
    }

    private static final Comparator<String> MODS_LAST = Comparator.<String, Boolean>comparing(id -> id.contains(":")).thenComparing(id -> id);

    private final Map<String, Node> nodes = new HashMap<String, Node>();
    private final Node root = new Node(SoundId.ALL, null);

    SoundTree(Collection<String> ids, UnaryOperator<String> subtitle) {
        nodes.put(root.key, root);
        Set<String> sorted = new TreeSet<String>(MODS_LAST);
        sorted.addAll(ids);
        for (String id : sorted) add(new Node(id, subtitle.apply(id)));
    }

    private void add(Node sound) {
        sound.sounds = 1;
        nodes.put(sound.key, sound);
        Node added = sound;
        for (String key = SoundId.wider(sound.key); key != null; key = SoundId.wider(key)) {
            Node group = nodes.get(key), created = null;
            if (group == null) {
                created = group = new Node(key, null);
                nodes.put(key, group);
            }
            if (added != null) group.children.add(added);
            group.sounds++;
            added = created;
        }
    }

    static String name(String key) { return key.equals(SoundId.ALL) ? "All sounds" : key; }

    boolean has(String key) { return nodes.containsKey(key); }

    String subtitle(String key) {
        Node node = nodes.get(key);
        return node == null ? null : node.subtitle;
    }

    List<Row> rows(String search, Set<String> open) {
        List<String> words = words(search), found = new ArrayList<String>();
        boolean searching = !words.isEmpty();
        find(root, words, found);
        List<Row> rows = new ArrayList<Row>();
        if (!searching) rows.add(row(root, name(root.key), 0, false, false));
        else if (found.size() > 1) {
            rows.add(new Row(Kind.RESULTS, found, "All " + found.size() + " results", 0, found.size(), found.size(), false, false));
        }
        for (Node child : root.children) addRows(child, root.key, 0, searching ? null : open, rows);
        return rows;
    }

    List<Row> rows(Collection<String> keys, String search) {
        List<String> words = words(search);
        List<Row> rows = new ArrayList<Row>();
        for (String key : keys) {
            Node known = nodes.get(key), node = known == null ? new Node(key, null) : known;
            node.found = node.sounds;
            if (matches(node, words)) rows.add(row(node, name(key), 0, false, false));
        }
        return rows;
    }

    private static List<String> words(String search) {
        List<String> words = new ArrayList<String>();
        for (String word : search.trim().toLowerCase(Locale.ROOT).split(" +")) if (!word.isEmpty()) words.add(SoundId.shorten(word));
        return words;
    }

    private static boolean matches(Node node, List<String> words) {
        for (String word : words) if (!node.searched.contains(word)) return false;
        return true;
    }

    private static int find(Node node, List<String> words, List<String> found) {
        if (node.children.isEmpty()) {
            boolean matches = node.sounds == 1 && matches(node, words);
            if (matches) found.add(node.key);
            return node.found = matches ? 1 : 0;
        }
        node.found = 0;
        for (Node child : node.children) node.found += find(child, words, found);
        return node.found;
    }

    // Without a set of open groups each group is open. A group in which only one child has a sound to show gives its place to that child.
    private static void addRows(Node node, String parentKey, int depth, Set<String> openGroups, List<Row> rows) {
        List<Node> shown = new ArrayList<Node>();
        for (Node child : node.children) if (child.found > 0) shown.add(child);
        if (shown.size() == 1) {
            addRows(shown.get(0), parentKey, depth, openGroups, rows);
        } else if (node.found > 0) {
            boolean folds = openGroups != null && !shown.isEmpty(), open = folds && openGroups.contains(node.key);
            rows.add(row(node, labelInside(parentKey, node.key), depth, folds, open));
            if (openGroups == null || open) for (Node child : shown) addRows(child, node.key, depth + 1, openGroups, rows);
        }
    }

    private static Row row(Node node, String label, int depth, boolean folds, boolean open) {
        Kind kind = SoundId.isGroup(node.key) ? Kind.GROUP : Kind.SOUND;
        return new Row(kind, Collections.singletonList(node.key), label, depth, node.sounds, node.found, folds, open);
    }

    private static String labelInside(String parentKey, String key) {
        String name = SoundId.name(key);
        String prefix = parentKey.substring(0, parentKey.length() - 1);
        return name.startsWith(prefix) ? name.substring(prefix.length()) : name.substring(name.lastIndexOf('.') + 1);
    }
}
