package dev.volumemixer.core.sounds;

import dev.volumemixer.core.config.SoundId;
import dev.volumemixer.core.config.SoundSets;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.UnaryOperator;

// The sounds that this game has: their names, the groups and sets that they are in, and the rows that a page shows of them.
public final class Catalog {
    public static final class Row {
        // A page at depth 0, and under it a group or a sound.
        public final String key;
        public final String name;
        public final int depth;
        // A page or group with sounds that a click shows or hides.
        public final boolean folds, open;

        private Row(String key, String name, int depth, boolean folds, boolean open) {
            this.key = key;
            this.name = name;
            this.depth = depth;
            this.folds = folds;
            this.open = open;
        }
    }

    private static final class Node {
        final String key, name;
        final List<Node> children = new ArrayList<Node>();
        int sounds;

        Node(String key, String name) {
            this.key = key;
            this.name = name;
        }
    }

    // First words of ids that say no more than the page does.
    private static final Set<String> KINDS = new HashSet<String>(Arrays.asList("block.*", "entity.*", "item.*", "mob.*", "game.*", "dig.*", "step.*",
            "tile.*", "ui.*", "gui.*", "event.*", "enchant.*", "particle.*", "music.*"));
    private static final Set<String> PLAYER = new HashSet<String>(Arrays.asList("entity.player.*", "game.player.*"));
    private static final Comparator<Node> BY_NAME = Comparator.<Node, Boolean>comparing(node -> node.key.indexOf(':') >= 0)
            .thenComparing(node -> node.name, String.CASE_INSENSITIVE_ORDER).thenComparing(node -> node.key);
    private static final Comparator<Node> PLAYER_FIRST = Comparator.<Node, Boolean>comparing(node -> !PLAYER.contains(node.key))
            .thenComparing(BY_NAME);

    private final Map<String, String> names;
    private final Map<String, String> searched = new HashMap<String, String>();
    private final Map<String, List<String>> members = new HashMap<String, List<String>>();
    private final Map<String, Node> trees = new HashMap<String, Node>();

    public Catalog(Collection<String> ids, UnaryOperator<String> subtitle) {
        Set<String> sounds = new TreeSet<String>(ids);
        names = SoundNames.of(sounds, subtitle);
        for (String sound : sounds) {
            String said = subtitle.apply(sound);
            searched.put(sound, (sound + ' ' + name(sound) + (said == null ? "" : ' ' + said)).toLowerCase(Locale.ROOT));
            for (String key : SoundSets.around(sound)) members.computeIfAbsent(key, any -> new ArrayList<String>()).add(sound);
        }
    }

    public boolean has(String key) { return members.containsKey(key); }

    // The known sounds whose level the key can give. For a sound that is the sound.
    public List<String> sounds(String key) {
        List<String> sounds = members.get(key);
        return sounds == null ? Collections.<String>emptyList() : Collections.unmodifiableList(sounds);
    }

    // Of a sound or a group, also when this game does not have it. The menu has the words for sets and for all sounds.
    public String name(String key) {
        if (SoundId.isGroup(key)) return SoundNames.ofGroup(key);
        String name = names.get(key);
        return name == null ? SoundNames.ofId(key) : name;
    }

    // Each word is a part of the id, the name or the subtitle.
    public List<String> find(String text) {
        String[] words = text.trim().toLowerCase(Locale.ROOT).split("\\s+");
        List<Node> found = new ArrayList<Node>();
        for (Map.Entry<String, String> sound : searched.entrySet()) {
            boolean matches = true;
            for (String word : words) matches &= sound.getValue().contains(SoundId.shorten(word));
            if (matches) found.add(new Node(sound.getKey(), name(sound.getKey())));
        }
        found.sort(BY_NAME);
        List<String> sounds = new ArrayList<String>();
        for (Node sound : found) sounds.add(sound.key);
        return sounds;
    }

    // Every sound, under the page that it is in.
    public List<Row> rows(Set<String> open) {
        List<Row> rows = new ArrayList<Row>();
        for (String page : SoundSets.PAGES) {
            if (!has(page)) continue;
            rows.add(new Row(page, page, 0, true, open.contains(page)));
            if (open.contains(page)) addRows(trees.computeIfAbsent(page, this::tree), 1, open, rows);
        }
        return rows;
    }

    private Node tree(String page) {
        Map<String, Node> nodes = new HashMap<String, Node>();
        Node root = new Node(SoundId.ALL, "");
        nodes.put(root.key, root);
        for (String sound : sounds(page)) {
            Node added = new Node(sound, name(sound));
            for (String key = SoundId.wider(sound); key != null; key = SoundId.wider(key)) {
                Node group = nodes.get(key), created = null;
                if (group == null) {
                    created = group = new Node(key, name(key));
                    nodes.put(key, group);
                }
                if (added != null) group.children.add(added);
                group.sounds++;
                added = created;
            }
        }
        return root;
    }

    private void addRows(Node parent, int depth, Set<String> openGroups, List<Row> rows) {
        List<Node> shown = new ArrayList<Node>();
        for (Node child : parent.children) addShown(child, shown);
        if (depth == 1 && shown.size() == 1 && SoundId.isGroup(shown.get(0).key)) {
            Node only = shown.remove(0);
            for (Node child : only.children) addShown(child, shown);
        }
        shown.sort(PLAYER_FIRST);
        for (Node node : shown) {
            boolean group = SoundId.isGroup(node.key), open = group && openGroups.contains(node.key);
            rows.add(new Row(node.key, nameInside(parent, node), depth, group, open));
            if (open) addRows(node, depth + 1, openGroups, rows);
        }
    }

    // A group has a row when all its sounds are on the page, because its level counts for all of them. Otherwise its children take its place,
    // and also when it has only one.
    private void addShown(Node node, List<Node> shown) {
        boolean choice = node.key.endsWith(":*") || node.children.size() > 1 && !KINDS.contains(node.key);
        if (!SoundId.isGroup(node.key) || choice && node.sounds == sounds(node.key).size()) shown.add(node);
        else for (Node child : node.children) addShown(child, shown);
    }

    // "Break" in the group "Wool" for "Wool: break", and "Main menu" on the page "Music" for "Music: main menu".
    private String nameInside(Node parent, Node node) {
        String kind = node.key.substring(0, node.key.indexOf('.') + 1) + '*';
        String start = (KINDS.contains(kind) && parent.key.equals(SoundId.ALL) ? name(kind) : parent.name) + ": ";
        return node.name.startsWith(start) ? SoundNames.human(Collections.singletonList(node.name.substring(start.length()))) : node.name;
    }
}
