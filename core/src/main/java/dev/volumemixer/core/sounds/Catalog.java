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
        // A sound or a group.
        public final String key;
        public final String name;
        public final int depth;
        // A group with sounds that a click shows or hides.
        public final boolean folds, open;
        // A group whose sounds always follow it, at the same depth.
        public final boolean heads;

        private Row(String key, String name, int depth, boolean folds, boolean open, boolean heads) {
            this.key = key;
            this.name = name;
            this.depth = depth;
            this.folds = folds;
            this.open = open;
            this.heads = heads;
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
            "tile.*", "ui.*", "gui.*", "event.*", "enchant.*", "particle.*"));
    private static final Set<String> FIRST_OF_A_PAGE = new HashSet<String>(Arrays.asList("entity.player.*", "game.player.*", "music.*"));
    private static final String PAGE_WITH_HEADS = "#page.music";
    private static final Comparator<Node> BY_NAME = Comparator.<Node, Boolean>comparing(node -> node.key.indexOf(':') >= 0)
            .thenComparing(node -> node.name, String.CASE_INSENSITIVE_ORDER).thenComparing(node -> node.key);
    private static final Comparator<Node> OF_A_PAGE = Comparator.<Node, Boolean>comparing(node -> !FIRST_OF_A_PAGE.contains(node.key))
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

    // The set is a page, or "*" for every sound.
    public List<Row> rows(String set, Set<String> open) {
        List<Row> rows = new ArrayList<Row>();
        addRows(trees.computeIfAbsent(set, this::tree), set, 0, true, open, rows);
        return rows;
    }

    private Node tree(String set) {
        Map<String, Node> nodes = new HashMap<String, Node>();
        Node root = new Node(SoundId.ALL, "");
        nodes.put(root.key, root);
        for (String sound : sounds(set)) {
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

    private void addRows(Node parent, String set, int depth, boolean top, Set<String> openGroups, List<Row> rows) {
        List<Node> shown = new ArrayList<Node>();
        for (Node child : parent.children) addShown(child, set, shown);
        if (top && shown.size() == 1 && SoundId.isGroup(shown.get(0).key)) {
            Node only = shown.remove(0);
            for (Node child : only.children) addShown(child, set, shown);
        }
        shown.sort(set.equals(SoundId.ALL) ? BY_NAME : OF_A_PAGE);
        for (Node node : shown) {
            boolean group = SoundId.isGroup(node.key), heads = group && top && set.equals(PAGE_WITH_HEADS);
            boolean open = group && !heads && openGroups.contains(node.key);
            rows.add(new Row(node.key, nameInside(parent, node), depth, group && !heads, open, heads));
            if (heads || open) addRows(node, set, heads ? depth : depth + 1, false, openGroups, rows);
        }
    }

    // A group has a row when all its sounds are on the page, because its level counts for all of them. Otherwise its children take its place,
    // and also when it has only one.
    private void addShown(Node node, String set, List<Node> shown) {
        boolean ofMod = node.key.endsWith(":*");
        boolean choice = ofMod || node.children.size() > 1 && (set.equals(SoundId.ALL) || !KINDS.contains(node.key));
        if (!SoundId.isGroup(node.key) || choice && node.sounds == sounds(node.key).size()) shown.add(node);
        else for (Node child : node.children) addShown(child, set, shown);
    }

    // "Break" in the group "Wool" for "Wool: break".
    private static String nameInside(Node parent, Node node) {
        String start = parent.name + ": ";
        return node.name.startsWith(start) ? SoundNames.human(Collections.singletonList(node.name.substring(start.length()))) : node.name;
    }
}
