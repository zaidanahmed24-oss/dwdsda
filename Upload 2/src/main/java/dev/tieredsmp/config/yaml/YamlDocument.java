package dev.tieredsmp.config.yaml;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An editable view of a YAML file that keeps every comment, blank line and quote exactly as written.
 *
 * <p>Saving a file through a normal YAML library rewrites the whole file: long lines are wrapped, quotes change and
 * special characters are escaped. This class works on the text instead. It understands block-style YAML mappings
 * (the style used by {@code config.yml}) well enough to change one value, remove one key or copy missing sections
 * from a newer file, and it leaves every other character alone.
 *
 * <p>It is deliberately not a general YAML parser. Reading values is still done by Bukkit; this class only edits.
 */
public final class YamlDocument {

    /** Matches {@code key: value}, with a plain, single-quoted or double-quoted key. */
    private static final Pattern KEY_LINE = Pattern.compile(
            "^(?<indent> *)(?:\"(?<double>(?:[^\"\\\\]|\\\\.)*)\"|'(?<single>(?:[^']|'')*)'"
                    + "|(?<plain>[^\\s#\"'\\[\\]{},&*!|>%@`-][^:#]*?|-[^\\s:#][^:#]*?))\\s*:(?<rest>\\s.*|)$");

    /** Names such as {@code UPGRADE_ONLY} need no quotes, except the ones YAML reads as a boolean or as nothing. */
    private static final Pattern CONSTANT =
            Pattern.compile("(?!(?:Y|N|YES|NO|ON|OFF|TRUE|FALSE|NULL)$)[A-Z][A-Z0-9_]*");

    /** Some editors put this invisible character at the start of a file. */
    private static final String BYTE_ORDER_MARK = "\uFEFF";

    private static final int DEFAULT_INDENT = 2;

    private final Node root;
    private final List<String> footer;

    private YamlDocument(Node root, List<String> footer) {
        this.root = root;
        this.footer = footer;
    }

    /**
     * Reads YAML text.
     *
     * @param text the complete file content
     * @return the editable document
     */
    public static @NotNull YamlDocument parse(@NotNull String text) {
        Node root = new Node("", "", -1);
        Deque<Node> open = new ArrayDeque<>();
        open.push(root);
        List<String> pending = new ArrayList<>();

        for (String line : splitLines(text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text)) {
            Node current = open.peek();

            // Everything inside a block text ("key: |") belongs to that key, even lines that look like comments.
            if (current.isBlockText() && (line.isBlank() || indentOf(line) > current.indent)) {
                current.body.addAll(pending);
                pending.clear();
                current.body.add(line);
                continue;
            }
            if (line.isBlank() || line.stripLeading().startsWith("#")) {
                pending.add(line);
                continue;
            }

            int indent = indentOf(line);
            Matcher matcher = KEY_LINE.matcher(line);
            boolean isKey = matcher.matches();

            // A list item may sit at the same depth as its key, a nested key may not.
            while (open.size() > 1 && (isKey ? open.peek().indent >= indent : open.peek().indent > indent)) {
                open.pop();
            }
            Node owner = open.peek();
            if (!isKey && owner == root) {
                // For example the "---" that may start a YAML file. It is kept like a comment.
                pending.add(line);
                continue;
            }
            if (!isKey || owner.ownsLineAt(indent)) {
                owner.body.addAll(pending);
                pending.clear();
                owner.body.add(line);
                continue;
            }

            Node node = new Node(keyOf(matcher), line, indent);
            node.leading.addAll(pending);
            pending.clear();
            owner.children.add(node);
            open.push(node);
        }
        return new YamlDocument(root, pending);
    }

    /**
     * Turns the document back into text. Without edits this is identical to the parsed text.
     *
     * @return the complete file content
     */
    public @NotNull String render() {
        List<String> lines = new ArrayList<>();
        root.appendTo(lines);
        lines.addAll(footer);
        return lines.isEmpty() ? "" : String.join("\n", lines) + "\n";
    }

    /**
     * Checks whether a key exists.
     *
     * @param path the dotted path, for example {@code animation.speed}
     * @return {@code true} if the key is written in this document
     */
    public boolean contains(@NotNull String path) {
        return find(path).isPresent();
    }

    /**
     * Changes a value, or adds the key when it does not exist yet. A comment behind the value is kept.
     *
     * @param path  the dotted path
     * @param value a number, a boolean, a text or a collection of them
     */
    public void set(@NotNull String path, @NotNull Object value) {
        String[] keys = path.split("\\.");
        Node node = root;
        for (int i = 0; i < keys.length; i++) {
            Node child = node.child(keys[i]);
            if (child == null) {
                int indent = node.childIndent();
                child = new Node(keys[i], " ".repeat(indent) + quoteKey(keys[i]) + ":", indent);
                node.children.add(child);
            }
            node = child;
        }
        node.replaceValue(format(value));
    }

    /**
     * Removes a key together with its comments.
     *
     * @param path the dotted path
     * @return {@code true} if the key existed
     */
    public boolean remove(@NotNull String path) {
        int dot = path.lastIndexOf('.');
        Optional<Node> parent = dot < 0 ? Optional.of(root) : find(path.substring(0, dot));
        String key = path.substring(dot + 1);
        return parent.map(node -> node.children.removeIf(child -> child.key.equals(key))).orElse(false);
    }

    /**
     * Copies every key that only exists in the template into this document, comments included.
     *
     * @param template    the newer file
     * @param ownedByUser sections whose content is up to the user (such as the list of tiers). They are copied when
     *                    they are missing completely, but never filled up.
     * @return the dotted paths that were added, in file order
     */
    public @NotNull List<String> addMissing(@NotNull YamlDocument template, @NotNull Set<String> ownedByUser) {
        List<String> added = new ArrayList<>();
        merge(root, template.root, "", ownedByUser, added);
        return added;
    }

    private static void merge(Node target, Node template, String path, Set<String> ownedByUser, List<String> added) {
        int position = 0;
        for (Node wanted : template.children) {
            String childPath = path.isEmpty() ? wanted.key : path + '.' + wanted.key;
            Node existing = target.child(wanted.key);
            if (existing == null) {
                target.children.add(position, wanted.copy(target.childIndent() - wanted.indent));
                added.add(childPath);
                position++;
                continue;
            }
            position = target.children.indexOf(existing) + 1;
            if (!ownedByUser.contains(childPath) && !wanted.children.isEmpty() && existing.isSection()) {
                merge(existing, wanted, childPath, ownedByUser, added);
            }
        }
    }

    private Optional<Node> find(String path) {
        Node node = root;
        for (String key : path.split("\\.")) {
            node = node.child(key);
            if (node == null) {
                return Optional.empty();
            }
        }
        return Optional.of(node);
    }

    private static List<String> splitLines(String text) {
        List<String> lines = new ArrayList<>(Arrays.asList(text.replace("\r\n", "\n").split("\n", -1)));
        if (!lines.isEmpty() && lines.getLast().isEmpty()) {
            lines.removeLast();
        }
        return lines;
    }

    private static int indentOf(String line) {
        int indent = 0;
        while (indent < line.length() && line.charAt(indent) == ' ') {
            indent++;
        }
        return indent;
    }

    private static String keyOf(Matcher matcher) {
        if (matcher.group("double") != null) {
            return matcher.group("double").replace("\\\"", "\"");
        }
        if (matcher.group("single") != null) {
            return matcher.group("single").replace("''", "'");
        }
        return matcher.group("plain").strip();
    }

    private static String quoteKey(String key) {
        return key.matches("[A-Za-z0-9_-]+") ? key : '"' + key.replace("\"", "\\\"") + '"';
    }

    private static String format(Object value) {
        if (value instanceof Collection<?> list) {
            return list.stream().map(YamlDocument::format).collect(Collectors.joining(", ", "[", "]"));
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        String text = value.toString();
        return CONSTANT.matcher(text).matches() ? text
                : '"' + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + '"';
    }

    /** One key of the document with everything that belongs to it. */
    private static final class Node {

        private final String key;
        private final int indent;
        /** Comments and blank lines directly above the key. */
        private final List<String> leading = new ArrayList<>();
        /** Raw lines of a list or of a text that spans several lines. */
        private final List<String> body = new ArrayList<>();
        private final List<Node> children = new ArrayList<>();
        private String line;

        private Node(String key, String line, int indent) {
            this.key = key;
            this.line = line;
            this.indent = indent;
        }

        private @Nullable Node child(String name) {
            for (Node child : children) {
                if (child.key.equals(name)) {
                    return child;
                }
            }
            return null;
        }

        private int childIndent() {
            return children.isEmpty() ? Math.max(0, indent + DEFAULT_INDENT) : children.getFirst().indent;
        }

        /** {@code true} when a deeper line cannot be a nested key, because this key already has a value. */
        private boolean ownsLineAt(int lineIndent) {
            if (indent < 0) {
                return false;
            }
            if (!valueText().isEmpty()) {
                return lineIndent > indent;
            }
            return !body.isEmpty() && lineIndent > indentOf(body.getLast());
        }

        private boolean isBlockText() {
            String value = valueText();
            return value.startsWith("|") || value.startsWith(">");
        }

        private boolean isSection() {
            return valueText().isEmpty() && body.isEmpty();
        }

        /** The value behind the colon without a trailing comment. */
        private String valueText() {
            if (indent < 0) {
                return "";
            }
            int start = valueStart();
            return line.substring(start, valueEnd(start)).strip();
        }

        private int valueStart() {
            Matcher matcher = KEY_LINE.matcher(line);
            return matcher.matches() ? matcher.start("rest") : line.length();
        }

        private int valueEnd(int start) {
            char quote = 0;
            for (int i = start; i < line.length(); i++) {
                char c = line.charAt(i);
                if (quote != 0) {
                    if (c == '\\' && quote == '"') {
                        i++;
                    } else if (c == quote) {
                        quote = 0;
                    }
                } else if (c == '"' || c == '\'') {
                    quote = c;
                } else if (c == '#' && i > 0 && Character.isWhitespace(line.charAt(i - 1))) {
                    return i;
                }
            }
            return line.length();
        }

        private void replaceValue(String value) {
            int start = valueStart();
            int end = valueEnd(start);
            String comment = line.substring(end);
            line = line.substring(0, start) + ' ' + value + (comment.isEmpty() ? "" : " " + comment);
            body.clear();
            children.clear();
        }

        private Node copy(int shift) {
            Node copy = new Node(key, shift(line, shift), indent + shift);
            leading.forEach(text -> copy.leading.add(shift(text, shift)));
            body.forEach(text -> copy.body.add(shift(text, shift)));
            children.forEach(child -> copy.children.add(child.copy(shift)));
            return copy;
        }

        private static String shift(String text, int amount) {
            if (amount == 0 || text.isBlank()) {
                return text;
            }
            return amount > 0 ? " ".repeat(amount) + text : text.substring(Math.min(-amount, indentOf(text)));
        }

        private void appendTo(List<String> lines) {
            if (indent >= 0) {
                lines.addAll(leading);
                lines.add(line);
                lines.addAll(body);
            }
            children.forEach(child -> child.appendTo(lines));
        }
    }
}
