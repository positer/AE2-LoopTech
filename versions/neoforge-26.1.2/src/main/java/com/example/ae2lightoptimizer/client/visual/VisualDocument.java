package com.example.ae2lightoptimizer.client.visual;

import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import com.example.ae2lightoptimizer.factory.FactorySelector;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import static com.example.ae2lightoptimizer.client.visual.VisualAst.*;

/**
 * Mutable visual document with exact-source history. Field edits patch a recorded span and reparse;
 * only structural edits re-emit canonical source. Undo/redo restores the complete prior source.
 */
public final class VisualDocument {
    public static final class VisualEditException extends RuntimeException {
        public VisualEditException(String message) { super(message); }
    }

    private record State(String source, Dialect dialect, List<Node> root, String parseError, int nextId) {}
    private record Locator(Node node, Node parent, List<Node> siblings, int index) {}

    private String source = "";
    private String originalSource = "";
    private String savedSource = "";
    private Dialect dialect = Dialect.NATIVE;
    private List<Node> root = new ArrayList<>();
    private String parseError;
    private int nextId = 1;
    private final Deque<State> undoStack = new ArrayDeque<>();
    private final Deque<State> redoStack = new ArrayDeque<>();

    private VisualDocument() {}

    public static VisualDocument parse(String source) {
        var doc = new VisualDocument();
        doc.load(source == null ? "" : source);
        return doc;
    }

    private void load(String source) {
        this.source = source; this.originalSource = source; this.savedSource = source;
        undoStack.clear(); redoStack.clear(); nextId = 1;
        var result = VisualParser.parse(source);
        this.dialect = result.dialect(); this.parseError = result.error(); this.root = result.root();
        if (result.ok()) {
            var ids = new ArrayList<String>();
            for (Node ignored : preorder(root)) ids.add("n" + nextId++);
            assignIds(root, ids);
        } else root = new ArrayList<>();
    }

    /* ---------------- Queries ---------------- */

    public String source() { return source; }
    public String originalSource() { return originalSource; }
    public Dialect dialect() { return dialect; }
    public boolean parsed() { return parseError == null; }
    public String parseError() { return parseError; }
    public boolean isDirty() { return !source.equals(savedSource); }
    public boolean canUndo() { return !undoStack.isEmpty(); }
    public boolean canRedo() { return !redoStack.isEmpty(); }
    public int undoDepth() { return undoStack.size(); }
    public int redoDepth() { return redoStack.size(); }
    public List<Node> rootNodes() { return root; }
    public void markSaved() { savedSource = source; }

    public Node findNode(String id) {
        if (id == null) return null;
        for (Node node : preorder(root)) if (id.equals(node.id)) return node;
        return null;
    }

    public List<String> nodeIds() {
        var ids = new ArrayList<String>();
        for (Node node : preorder(root)) ids.add(node.id);
        return ids;
    }

    private List<Node> preorder(List<Node> nodes) {
        var out = new ArrayList<Node>();
        collect(nodes, out);
        return out;
    }

    private void collect(List<Node> list, List<Node> out) {
        if (list == null) return;
        for (Node node : list) {
            out.add(node);
            for (List<Node> child : childLists(node)) collect(child, out);
        }
    }

    private static List<List<Node>> childLists(Node node) {
        var lists = new ArrayList<List<Node>>();
        if (node instanceof NativeFunc n) lists.add(n.body);
        else if (node instanceof NativeIf n) { lists.add(n.body); if (n.elseBody != null) lists.add(n.elseBody); }
        else if (node instanceof NativeWhile n) lists.add(n.body);
        else if (node instanceof NativeChannel n) lists.add(n.body);
        else if (node instanceof SfmTrigger n) lists.add(n.body);
        else if (node instanceof SfmIf n) {
            for (SfmBranch branch : n.branches) lists.add(branch.body);
            if (n.otherwise != null) lists.add(n.otherwise);
        }
        return lists;
    }

    private static List<String> idsOf(List<Node> nodes) {
        var ids = new ArrayList<String>();
        ids(nodes, ids);
        return ids;
    }
    private static void ids(List<Node> nodes, List<String> out) {
        if (nodes == null) return;
        for (Node node : nodes) { out.add(node.id); for (List<Node> child : childLists(node)) ids(child, out); }
    }

    private static boolean assignIds(List<Node> nodes, List<String> ids) {
        var index = new int[] { 0 };
        if (!assign(nodes, ids, index)) return false;
        return index[0] == ids.size();
    }
    private static boolean assign(List<Node> nodes, List<String> ids, int[] index) {
        if (nodes == null) return true;
        for (Node node : nodes) {
            if (index[0] >= ids.size()) return false;
            node.id = ids.get(index[0]++);
            for (List<Node> child : childLists(node)) if (!assign(child, ids, index)) return false;
        }
        return true;
    }

    private static String freshId(int[] counter) { return "n" + counter[0]++; }

    /* ---------------- History ---------------- */

    private void pushUndo() {
        undoStack.push(new State(source, dialect, copyNodes(root), parseError, nextId));
        redoStack.clear();
    }

    private State snapshot() { return new State(source, dialect, copyNodes(root), parseError, nextId); }

    private void restore(State state) {
        source = state.source; dialect = state.dialect; root = state.root; parseError = state.parseError; nextId = state.nextId;
    }

    public boolean undo() {
        if (undoStack.isEmpty()) return false;
        redoStack.push(snapshot());
        restore(undoStack.pop());
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) return false;
        undoStack.push(snapshot());
        restore(redoStack.pop());
        return true;
    }

    /* ---------------- Field reads ---------------- */

    public String fieldText(Node node, String path) {
        if (node instanceof NativeImport n && path.equals("tags")) return String.join(", ", n.tags);
        if (node instanceof NativeName n && path.equals("value")) return n.value == null ? "" : n.value;
        if (node instanceof NativeFunc n && path.equals("name")) return n.name == null ? "" : n.name;
        if (node instanceof NativeIf n && path.equals("condition")) return n.condition == null ? "" : n.condition;
        if (node instanceof NativeWhile n && path.equals("condition")) return n.condition == null ? "" : n.condition;
        if (node instanceof NativeTransfer n) return switch (path) {
            case "amount" -> n.amount == null ? "" : n.amount;
            case "selector" -> n.selectorRaw == null ? "" : n.selectorRaw;
            case "dest" -> n.dest == null ? "" : n.dest;
            case "face" -> n.face == null ? "" : n.face;
            case "must" -> Boolean.toString(n.must);
            default -> throw new VisualEditException("Unknown field: " + path);
        };
        if (node instanceof NativeTimed n) return switch (path) {
            case "tag" -> n.tag == null ? "" : n.tag;
            case "value" -> n.value == null ? "" : n.value;
            case "unit" -> n.unit == null ? "" : n.unit;
            default -> throw new VisualEditException("Unknown field: " + path);
        };
        if (node instanceof NativeInteract n) return switch (path) {
            case "target" -> n.target == null ? "" : n.target;
            case "face" -> n.face == null ? "" : n.face;
            case "usingItem" -> n.usingItem == null ? "" : n.usingItem;
            case "usingContainer" -> n.usingContainer == null ? "" : n.usingContainer;
            case "holding" -> n.holdingRaw == null ? "" : n.holdingRaw;
            default -> throw new VisualEditException("Unknown field: " + path);
        };
        if (node instanceof NativeCall n && path.equals("name")) return n.name == null ? "" : n.name;
        if (node instanceof SfmName n && path.equals("name")) return n.name == null ? "" : n.name;
        if (node instanceof SfmTrigger n) return switch (path) {
            case "interval" -> n.intervalRaw == null ? "1" : n.intervalRaw;
            case "unit" -> n.unit;
            case "global" -> Boolean.toString(n.global);
            case "offset" -> n.offsetRaw == null ? "" : n.offsetRaw;
            case "pulse" -> Boolean.toString(n.pulse);
            default -> throw new VisualEditException("Unknown field: " + path);
        };
        if (node instanceof SfmRoute route) {
            if (path.startsWith("resources[") && path.endsWith("].selector")) {
                SfmClause clause = route.clauses.get(clauseIndex(path, "resources[", "].selector"));
                return clause.rawSelector == null ? "" : clause.rawSelector;
            }
            if (path.equals("destinations")) {
                var values = new ArrayList<String>();
                for (SfmLabel label : route.destinations) values.add(label.text);
                return String.join(", ", values);
            }
            if (path.equals("side")) return route.side == null ? "" : route.side;
            if (path.equals("exclusions")) return route.exclusionsRaw == null ? "" : route.exclusionsRaw;
            throw new VisualEditException("Unknown field: " + path);
        }
        if (node instanceof SfmForget forget && path.equals("labels")) {
            var values = new ArrayList<String>();
            for (SfmLabel label : forget.labels) values.add(label.text);
            return String.join(", ", values);
        }
        if (node instanceof SfmIf conditional && path.startsWith("cond[") && path.endsWith("]")) {
            int index = branchIndex(path, "cond[");
            if (index < 0 || index >= conditional.branches.size()) throw new VisualEditException("Unknown field: " + path);
            return conditional.branches.get(index).condition;
        }
        throw new VisualEditException("Unknown field: " + path);
    }

    private static int clauseIndex(String path, String prefix, String suffix) {
        try { return Integer.parseInt(path.substring(prefix.length(), path.length() - suffix.length())); }
        catch (RuntimeException e) { throw new VisualEditException("Unknown field: " + path); }
    }
    private static int branchIndex(String path, String prefix) {
        try { return Integer.parseInt(path.substring(prefix.length(), path.length() - 1)); }
        catch (RuntimeException e) { throw new VisualEditException("Unknown field: " + path); }
    }

    /* ---------------- Field edits ---------------- */

    public boolean setField(String nodeId, String path, String value) {
        if (parseError != null) throw new VisualEditException("Source cannot be parsed: " + parseError);
        if (value == null) value = "";
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) throw new VisualEditException("A field cannot contain a line break");
        Node node = findNode(nodeId);
        if (node == null) throw new VisualEditException("Unknown block: " + nodeId);
        if (node instanceof NativeImport n && path.equals("tags")) {
            String text = value.strip();
            if (text.isEmpty()) throw new VisualEditException("Missing tag");
            return applySpanEdit(n.listSpan, text);
        }
        if (node instanceof NativeName n && path.equals("value")) {
            String text = value.strip();
            if (text.isEmpty() || text.length() > 128 || text.indexOf('"') >= 0 || text.chars().anyMatch(Character::isISOControl))
                throw new VisualEditException("Factory name must contain 1 to 128 printable characters");
            return applySpanEdit(n.valueSpan, text);
        }
        if (node instanceof NativeFunc n && path.equals("name")) {
            String text = checkedIdentifier(value.strip());
            return applySpanEdit(n.nameSpan, text);
        }
        if (node instanceof NativeCall n && path.equals("name")) {
            String text = checkedIdentifier(value.strip());
            return applySpanEdit(n.nameSpan, text);
        }
        if ((node instanceof NativeIf n && path.equals("condition"))) return setCondition(n.conditionSpan, value);
        if (node instanceof NativeWhile n && path.equals("condition")) return setCondition(n.conditionSpan, value);
        if (node instanceof NativeTransfer n) return setTransferField(n, path, value);
        if (node instanceof NativeTimed n) return setTimedField(n, path, value);
        if (node instanceof NativeInteract n) return setInteractField(n, path, value);
        if (node instanceof SfmName n && path.equals("name")) {
            String text = value.strip();
            if (text.isEmpty() || text.length() > 128 || text.chars().anyMatch(Character::isISOControl))
                throw new VisualEditException("Factory name must contain 1 to 128 printable characters");
            String raw = text.replace("\"", "\\\"");
            return applySpanEdit(n.valueSpan, raw);
        }
        if (node instanceof SfmTrigger t) return setTriggerField(t, path, value);
        if (node instanceof SfmRoute r) return setRouteField(r, path, value);
        if (node instanceof SfmForget forget && path.equals("labels")) {
            String text = value.strip();
            var labels = new ArrayList<SfmLabel>();
            if (!text.isEmpty()) for (String part : text.split(",", -1)) {
                String label = part.strip();
                if (label.isEmpty() || label.chars().anyMatch(Character::isWhitespace)) throw new VisualEditException("Invalid SFM label");
                var l = new SfmLabel(); l.text = label; labels.add(l);
            }
            return mutateNode(nodeId, loc -> {
                SfmForget target = (SfmForget) loc.node;
                if (target.labels.size() == labels.size()) {
                    boolean same = true;
                    for (int i = 0; i < labels.size(); i++) if (!target.labels.get(i).text.equals(labels.get(i).text)) same = false;
                    if (same) return false;
                }
                target.labels.clear(); target.labels.addAll(labels); target.labelsSpan = null; return true;
            });
        }
        if (node instanceof SfmIf conditional && path.startsWith("cond[") && path.endsWith("]")) {
            int index = branchIndex(path, "cond[");
            if (index < 0 || index >= conditional.branches.size()) throw new VisualEditException("Unknown field: " + path);
            SfmBranch branch = conditional.branches.get(index);
            String text = value.strip();
            if (text.isEmpty()) throw new VisualEditException("Missing condition");
            if (branch.conditionSpan == null) {
                return mutateNode(nodeId, loc -> {
                    SfmIf target = (SfmIf) loc.node;
                    if (index >= target.branches.size()) return false;
                    if (text.equals(target.branches.get(index).condition)) return false;
                    target.branches.get(index).condition = text; return true;
                });
            }
            return applySpanEdit(branch.conditionSpan, text);
        }
        throw new VisualEditException("Unknown field: " + path);
    }

    private static String checkedIdentifier(String text) {
        try { VisualParser.checkIdentifier(text, 1); return text; }
        catch (VisualParser.ParseException e) { throw new VisualEditException(e.getMessage()); }
    }

    private boolean setCondition(Span span, String value) {
        String text = value.strip();
        if (text.isEmpty()) throw new VisualEditException("Missing condition");
        return applySpanEdit(span, text);
    }

    private boolean setTransferField(NativeTransfer n, String path, String value) {
        String text = value.strip();
        return switch (path) {
            case "must" -> {
                boolean flag = bool(value, "must");
                if (flag == n.must) yield false;
                String amount = n.amount != null ? n.amount : (flag ? "1" : null);
                yield mutateNode(n.id, loc -> {
                    NativeTransfer t = (NativeTransfer) loc.node;
                    t.must = flag; if (flag && t.amount == null) t.amount = amount; return true;
                });
            }
            case "amount" -> {
                if (text.isEmpty()) {
                    if (n.must) throw new VisualEditException("must requires a positive quantity");
                    if (n.amount == null) yield false;
                    yield mutateNode(n.id, loc -> { ((NativeTransfer) loc.node).amount = null; return true; });
                }
                String normalized = positiveInteger(text);
                if (n.amountSpan != null) yield applySpanEdit(n.amountSpan, normalized);
                yield mutateNode(n.id, loc -> { ((NativeTransfer) loc.node).amount = normalized; return true; });
            }
            case "selector" -> {
                if (text.isEmpty()) throw new VisualEditException("Missing resource selector");
                validateSelector(text);
                yield applySpanEdit(n.selectorSpan, text);
            }
            case "dest" -> {
                if (text.isEmpty() || text.contains(" on ")) throw new VisualEditException("Invalid device tag");
                try { VisualParser.checkTagExpression(text, 1); }
                catch (VisualParser.ParseException e) { throw new VisualEditException(e.getMessage()); }
                if (text.equals(n.dest)) yield false;
                yield applySpanEdit(n.destSpan, text);
            }
            case "face" -> {
                String face = text.toLowerCase(Locale.ROOT);
                if (!face.isEmpty() && !FACES.contains(face)) throw new VisualEditException("Unknown face: " + face);
                String next = face.isEmpty() ? null : face;
                if (java.util.Objects.equals(next, n.face)) yield false;
                if (next != null && n.faceSpan != null) yield applySpanEdit(n.faceSpan, next);
                yield mutateNode(n.id, loc -> { ((NativeTransfer) loc.node).face = next; return true; });
            }
            default -> throw new VisualEditException("Unknown field: " + path);
        };
    }

    private boolean setTimedField(NativeTimed n, String path, String value) {
        String text = value.strip();
        return switch (path) {
            case "value" -> {
                String normalized = positiveInteger(text);
                yield applySpanEdit(n.valueSpan, normalized);
            }
            case "unit" -> {
                String unit = text.toLowerCase(Locale.ROOT);
                if (!Set.of("tick", "s", "min").contains(unit)) throw new VisualEditException("Unknown time unit");
                if (!unit.equals(n.unit) && text.equals(n.unit)) yield false;
                yield applySpanEdit(n.unitSpan, unit);
            }
            case "tag" -> {
                if (!n.redstone) throw new VisualEditException("wait has no device tag");
                if (text.isEmpty() || text.chars().anyMatch(Character::isWhitespace)) throw new VisualEditException("Invalid tag");
                yield applySpanEdit(n.tagSpan, text);
            }
            default -> throw new VisualEditException("Unknown field: " + path);
        };
    }

    private boolean setInteractField(NativeInteract n, String path, String value) {
        String text = value.strip();
        return switch (path) {
            case "target" -> {
                if (text.isEmpty() || text.chars().anyMatch(Character::isWhitespace)) throw new VisualEditException("Invalid device tag");
                yield applySpanEdit(n.targetSpan, text);
            }
            case "face" -> {
                String face = text.toLowerCase(Locale.ROOT);
                if (!FACES.contains(face)) throw new VisualEditException("Unknown face: " + face);
                if (face.equals(n.face) && (face.equals("up") || n.faceSpan != null)) {
                    if (face.equals(n.face) && n.faceSpan != null) yield applySpanEdit(n.faceSpan, face);
                    yield false;
                }
                if (n.faceSpan != null) yield applySpanEdit(n.faceSpan, face);
                yield mutateNode(n.id, loc -> { ((NativeInteract) loc.node).face = face; return true; });
            }
            case "usingItem" -> {
                if (n.usingItem == null) throw new VisualEditException("using is not present");
                if (!java.util.regex.Pattern.matches("(?:minecraft::item/)?[a-z0-9_.-]+:[a-z0-9_/.-]+|[PO](?:[1-9][0-9]*)?", text))
                    throw new VisualEditException("using requires an item ID or a recipe reference");
                yield applySpanEdit(n.usingItemSpan, text);
            }
            case "usingContainer" -> {
                if (n.usingContainer == null) throw new VisualEditException("using is not present");
                String name = checkedIdentifier(text);
                yield applySpanEdit(n.usingContainerSpan, name);
            }
            case "holding" -> {
                if (n.holdingRaw == null) throw new VisualEditException("holding is not present");
                if (text.isEmpty()) throw new VisualEditException("Invalid held key");
                var keys = new ArrayList<String>();
                for (String part : text.split("&", -1)) {
                    String key = part.strip().toLowerCase(Locale.ROOT);
                    if (!java.util.regex.Pattern.matches("[a-z0-9][a-z0-9_.-]*", key)) throw new VisualEditException("Invalid held key: " + part);
                    if (!keys.contains(key)) keys.add(key);
                }
                yield applySpanEdit(n.holdingSpan, String.join("&", keys));
            }
            default -> throw new VisualEditException("Unknown field: " + path);
        };
    }

    private boolean setTriggerField(SfmTrigger t, String path, String value) {
        String text = value.strip();
        return switch (path) {
            case "interval" -> {
                if (t.pulse) throw new VisualEditException("Redstone pulse triggers have no interval");
                String normalized = positiveInteger(text);
                if (t.intervalSpan != null) yield applySpanEdit(t.intervalSpan, normalized);
                yield mutateNode(t.id, loc -> { ((SfmTrigger) loc.node).intervalRaw = normalized; return true; });
            }
            case "offset" -> {
                if (t.pulse) throw new VisualEditException("Redstone pulse triggers have no offset");
                if (text.isEmpty()) {
                    if (t.offsetRaw == null) yield false;
                    yield mutateNode(t.id, loc -> { SfmTrigger target = (SfmTrigger) loc.node; target.offsetRaw = null; target.offsetSpan = null; return true; });
                }
                String normalized;
                try { normalized = Long.toString(VisualParser.parseNonnegative(text, 1)); }
                catch (VisualParser.ParseException e) { throw new VisualEditException(e.getMessage()); }
                if (t.offsetSpan != null) yield applySpanEdit(t.offsetSpan, normalized);
                if (normalized.equals(t.offsetRaw)) yield false;
                yield mutateNode(t.id, loc -> { ((SfmTrigger) loc.node).offsetRaw = normalized; return true; });
            }
            case "unit" -> {
                if (t.pulse) throw new VisualEditException("Redstone pulse triggers have no time unit");
                String unit = text.toLowerCase(Locale.ROOT);
                String normalized = switch (unit) { case "ticks", "tick" -> "ticks"; case "seconds", "second" -> "seconds"; default -> throw new VisualEditException("Expected TICKS or SECONDS"); };
                if (normalized.equals(t.unit)) yield false;
                String replacement = normalized.equals("seconds") ? "SECONDS" : "TICKS";
                if (t.unitSpan != null) yield applySpanEdit(t.unitSpan, replacement);
                yield mutateNode(t.id, loc -> { ((SfmTrigger) loc.node).unit = normalized; return true; });
            }
            case "global" -> {
                if (t.pulse) throw new VisualEditException("Redstone pulse triggers have no GLOBAL flag");
                boolean flag = bool(value, "global");
                if (flag == t.global) yield false;
                yield mutateNode(t.id, loc -> { ((SfmTrigger) loc.node).global = flag; return true; });
            }
            case "pulse" -> {
                boolean flag = bool(value, "pulse");
                if (flag == t.pulse) yield false;
                yield mutateNode(t.id, loc -> { ((SfmTrigger) loc.node).pulse = flag; return true; });
            }
            default -> throw new VisualEditException("Unknown field: " + path);
        };
    }

    private boolean setRouteField(SfmRoute r, String path, String value) {
        String text = value.strip();
        if (path.startsWith("resources[") && path.endsWith("].selector")) {
            int index = clauseIndex(path, "resources[", "].selector");
            if (index < 0 || index >= r.clauses.size()) throw new VisualEditException("Unknown field: " + path);
            SfmClause clause = r.clauses.get(index);
            if (text.isEmpty()) throw new VisualEditException("Missing resource selector");
            validateSelector(text);
            if (clause.selectorSpan != null) return applySpanEdit(clause.selectorSpan, text);
            if (text.equals(clause.rawSelector)) return false;
            return mutateNode(r.id, loc -> {
                SfmRoute route = (SfmRoute) loc.node;
                SfmClause target = route.clauses.get(index);
                try { target.baseCanonical = FactorySelector.parse(text).canonical(); target.rawSelector = text; }
                catch (IllegalArgumentException e) { throw new VisualEditException(e.getMessage()); }
                return true;
            });
        }
        if (path.startsWith("resources[") && path.endsWith("].amount")) {
            int index = clauseIndex(path, "resources[", "].amount");
            if (index < 0 || index >= r.clauses.size()) throw new VisualEditException("Unknown field: " + path);
            SfmClause clause = r.clauses.get(index);
            if (text.isEmpty()) {
                if (clause.must) throw new VisualEditException("must requires a positive quantity");
                if (clause.amountRaw == null) return false;
                return mutateNode(r.id, loc -> { ((SfmRoute) loc.node).clauses.get(index).amountRaw = null; return true; });
            }
            String normalized = positiveInteger(text);
            if (clause.amountSpan != null) return applySpanEdit(clause.amountSpan, normalized);
            if (normalized.equals(clause.amountRaw)) return false;
            return mutateNode(r.id, loc -> { ((SfmRoute) loc.node).clauses.get(index).amountRaw = normalized; return true; });
        }
        if (path.startsWith("resources[") && path.endsWith("].must")) {
            int index = clauseIndex(path, "resources[", "].must");
            if (index < 0 || index >= r.clauses.size()) throw new VisualEditException("Unknown field: " + path);
            SfmClause clause = r.clauses.get(index);
            boolean flag = bool(value, "must");
            if (flag == clause.must) return false;
            return mutateNode(r.id, loc -> {
                SfmClause target = ((SfmRoute) loc.node).clauses.get(index);
                target.must = flag; if (flag && target.amountRaw == null) target.amountRaw = "1"; return true;
            });
        }
        return switch (path) {
            case "destinations" -> {
                var labels = new ArrayList<SfmLabel>();
                if (!text.isEmpty()) for (String part : text.split(",", -1)) {
                    String label = part.strip();
                    if (label.isEmpty() || label.chars().anyMatch(Character::isWhitespace)) throw new VisualEditException("Invalid SFM destination label");
                    var l = new SfmLabel(); l.text = label; labels.add(l);
                }
                if (labels.isEmpty()) throw new VisualEditException("Missing SFM destination label");
                yield mutateNode(r.id, loc -> {
                    SfmRoute route = (SfmRoute) loc.node;
                    var current = new ArrayList<String>(); for (SfmLabel l : route.destinations) current.add(l.text);
                    var next = new ArrayList<String>(); for (SfmLabel l : labels) next.add(l.text);
                    if (current.equals(next)) return false;
                    route.destinations.clear(); route.destinations.addAll(labels); route.destinationsSpan = null; return true;
                });
            }
            case "side" -> {
                String side = text.toLowerCase(Locale.ROOT);
                if (side.equals("null")) side = "";
                if (!side.isEmpty() && !Set.of("top", "bottom", "north", "south", "east", "west").contains(side))
                    throw new VisualEditException("Unsupported SFM side qualifier");
                if (side.equals(r.side == null ? "" : r.side)) yield false;
                String next = side;
                yield mutateNode(r.id, loc -> { ((SfmRoute) loc.node).side = next; return true; });
            }
            case "exclusions" -> {
                if (text.equals(r.exclusionsRaw == null ? "" : r.exclusionsRaw.strip())) yield false;
                // Validate by trying the combined selector for every clause before emitting.
                for (SfmClause clause : r.clauses) {
                    if (!text.isEmpty()) {
                        try { FactorySelector.parse(clause.baseCanonical + "!(" + text + ")"); }
                        catch (IllegalArgumentException e) { throw new VisualEditException(e.getMessage()); }
                    }
                }
                yield mutateNode(r.id, loc -> {
                    SfmRoute route = (SfmRoute) loc.node;
                    route.exclusionsRaw = text; route.exclusionsCanonical = text; route.exclusionsSpan = null; return true;
                });
            }
            default -> throw new VisualEditException("Unknown field: " + path);
        };
    }

    private static boolean bool(String value, String name) {
        String text = value.strip().toLowerCase(Locale.ROOT);
        if (text.equals("true")) return true;
        if (text.equals("false")) return false;
        throw new VisualEditException("Expected true or false for " + name);
    }

    private static final Set<String> FACES = Set.of("up", "down", "north", "south", "east", "west");

    private static void validateSelector(String text) {
        try { FactorySelector.parse(text); }
        catch (IllegalArgumentException e) { throw new VisualEditException(e.getMessage()); }
    }

    private static String positiveInteger(String text) {
        try { return Long.toString(VisualParser.positiveLong(text, 1)); }
        catch (VisualParser.ParseException e) { throw new VisualEditException(e.getMessage()); }
    }

    /** Replace exactly one span and rebuild spans around it, preserving every other source character. */
    private boolean applySpanEdit(Span span, String replacement) {
        if (span == null) throw new VisualEditException("Field has no exact source span");
        if (replacement == null) replacement = "";
        if (span.end() > source.length() || span.start() > span.end()) throw new VisualEditException("Invalid source span");
        if (source.substring(span.start(), span.end()).equals(replacement)) return false;
        String next = source.substring(0, span.start()) + replacement + source.substring(span.end());
        if (next.length() > FactoryCompiler.MAX_SOURCE_LENGTH) throw new VisualEditException("Code exceeds 65536 characters");
        var result = VisualParser.parse(next);
        if (!result.ok()) throw new VisualEditException(result.error());
        if (result.dialect() != dialect) throw new VisualEditException("Edit would change the language");
        if (!assignIds(result.root(), idsOf(root))) throw new VisualEditException("Edit would change the block structure; use a block operation");
        pushUndo();
        source = next; root = result.root(); parseError = null;
        return true;
    }

    /* ---------------- Structural edits ---------------- */

    /** Source split into raw lines with their original terminators; untouched trivia stays byte-for-byte. */
    private static final class SourceLines {
        final String source;
        final String[] raw, text;
        final int[] starts, ends;
        final String eol;
        final boolean trailingNewline;

        private SourceLines(String source) {
            this.source = source;
            var rawList = new ArrayList<String>(); var textList = new ArrayList<String>();
            var startList = new ArrayList<Integer>(); var endList = new ArrayList<Integer>();
            int pos = 0;
            while (pos < source.length()) {
                int nl = source.indexOf('\n', pos);
                int end = nl < 0 ? source.length() : nl + 1;
                int contentEnd = end;
                if (nl >= 0) contentEnd = (end >= pos + 2 && source.charAt(end - 2) == '\r') ? end - 2 : end - 1;
                rawList.add(source.substring(pos, end)); textList.add(source.substring(pos, contentEnd));
                startList.add(pos); endList.add(end); pos = end;
            }
            raw = rawList.toArray(new String[0]); text = textList.toArray(new String[0]);
            starts = startList.stream().mapToInt(Integer::intValue).toArray();
            ends = endList.stream().mapToInt(Integer::intValue).toArray();
            eol = source.contains("\r\n") ? "\r\n" : "\n";
            trailingNewline = raw.length > 0 && raw[raw.length - 1].endsWith("\n");
        }

        static SourceLines of(String source) { return new SourceLines(source); }
        int count() { return raw.length; }
        List<String> rawLines() { var list = new ArrayList<String>(); for (String line : raw) list.add(line); return list; }

        int lineOfOffset(int offset) {
            if (raw.length == 0) return 1;
            int lo = 0, hi = raw.length - 1;
            while (lo < hi) {
                int mid = (lo + hi + 1) >>> 1;
                if (starts[mid] <= offset) lo = mid; else hi = mid - 1;
            }
            return lo + 1;
        }

        /** Reassembles edited raw lines, preserving CRLF/LF of untouched lines and the original end-of-file newline state. */
        String assemble(List<String> lines) {
            if (lines.isEmpty()) return "";
            var out = new StringBuilder();
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                boolean terminated = line.endsWith("\n") || line.endsWith("\r");
                if (i < lines.size() - 1) {
                    if (!terminated) line = line + eol;
                } else if (trailingNewline) {
                    if (!terminated) line = line + eol;
                } else {
                    while (line.endsWith("\n") || line.endsWith("\r")) line = line.substring(0, line.length() - 1);
                }
                out.append(line);
            }
            return out.toString();
        }
    }

    private static int leadingSpaces(SourceLines source, int line) {
        if (line < 1 || line > source.count()) return 0;
        String text = source.text[line - 1];
        int count = 0;
        while (count < text.length() && text.charAt(count) == ' ') count++;
        return count;
    }

    private int blockEndLine(Node node) {
        if (node instanceof SfmNode sfm && sfm.endLine > 0) return sfm.endLine;
        if (node instanceof NativeFunc n) return Math.max(Math.max(n.line, n.endLine), lastLine(n.body));
        if (node instanceof NativeIf n) {
            int end = Math.max(n.line, lastLine(n.body));
            if (n.elseLine > 0) end = Math.max(end, n.elseLine);
            if (n.elseBody != null) end = Math.max(end, lastLine(n.elseBody));
            return end;
        }
        if (node instanceof NativeWhile n) return Math.max(n.line, lastLine(n.body));
        if (node instanceof NativeChannel n) return Math.max(n.line, lastLine(n.body));
        if (node instanceof SfmTrigger n) return Math.max(Math.max(n.line, n.endLine), lastLine(n.body));
        if (node instanceof SfmIf n) {
            int end = Math.max(n.line, n.endLine > 0 ? n.endLine : n.line);
            for (SfmBranch branch : n.branches) end = Math.max(end, lastLine(branch.body));
            if (n.otherwise != null) end = Math.max(end, lastLine(n.otherwise));
            return end;
        }
        return node.line;
    }

    private int lastLine(List<Node> nodes) {
        int end = 0;
        if (nodes != null) for (Node node : nodes) end = Math.max(end, blockEndLine(node));
        return end;
    }

    private List<String> emitLines(Node node, int indent) {
        String emitted = VisualEmitter.emitNode(dialect, node);
        String prefix = " ".repeat(Math.max(0, indent));
        var result = new ArrayList<String>();
        for (String line : emitted.split("\n", -1)) result.add(prefix + line);
        return result;
    }

    private boolean commitSurgical(String nextSource, List<Node> work, int[] counter) {
        if (nextSource.length() > FactoryCompiler.MAX_SOURCE_LENGTH) throw new VisualEditException("Code exceeds 65536 characters");
        var result = VisualParser.parse(nextSource);
        if (!result.ok()) throw new VisualEditException(result.error() == null ? "Cannot emit source" : result.error());
        if (result.dialect() != dialect) throw new VisualEditException("Structure is not valid for this language");
        if (!assignIds(result.root(), idsOf(work))) throw new VisualEditException("Cannot rebuild emitted structure");
        pushUndo();
        source = nextSource; root = result.root(); parseError = null; nextId = counter[0];
        return true;
    }

    /** Field-like structural toggles only rewrite the affected block header line. */
    private boolean mutateNode(String nodeId, java.util.function.Predicate<Locator> change) {
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        Locator loc = locate(work, nodeId);
        if (loc == null || !change.test(loc)) return false;
        SourceLines sl = SourceLines.of(source);
        int line = loc.node.line;
        if (line < 1 || line > sl.count()) throw new VisualEditException("Structure is not valid for this language");
        String first = VisualEmitter.emitNode(dialect, loc.node).split("\n", -1)[0];
        List<String> lines = sl.rawLines();
        lines.set(line - 1, " ".repeat(leadingSpaces(sl, line)) + first);
        return commitSurgical(sl.assemble(lines), work, counter);
    }

    private static Locator locate(List<Node> work, String id) { return locateIn(work, null, id); }
    private static Locator locateIn(List<Node> list, Node parent, String id) {
        if (list == null) return null;
        for (int i = 0; i < list.size(); i++) {
            Node node = list.get(i);
            if (id.equals(node.id)) return new Locator(node, parent, list, i);
            for (List<Node> child : childLists(node)) {
                Locator found = locateIn(child, node, id);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static List<Node> bodyOf(Node node) {
        if (node instanceof NativeFunc n) return n.body;
        if (node instanceof NativeIf n) return n.body;
        if (node instanceof NativeWhile n) return n.body;
        if (node instanceof NativeChannel n) return n.body;
        if (node instanceof SfmTrigger n) return n.body;
        if (node instanceof SfmIf n) {
            if (n.branches.isEmpty()) { var b = new SfmBranch(); b.condition = "true"; n.branches.add(b); }
            return n.branches.get(0).body;
        }
        return null;
    }

    private static boolean isContainer(Node node) {
        return node instanceof NativeFunc || node instanceof NativeIf || node instanceof NativeWhile || node instanceof NativeChannel
                || node instanceof SfmTrigger || node instanceof SfmIf;
    }

    private static boolean allowedAtRoot(Dialect dialect, String type) {
        if (dialect == Dialect.SFM) return Set.of("every", "every_pulse", "name").contains(type);
        return NATIVE_TYPES.contains(type);
    }

    private static boolean allowedInside(Dialect dialect, Node container, String type) {
        if (dialect == Dialect.SFM) return (container instanceof SfmTrigger || container instanceof SfmIf) && Set.of("input", "output", "forget", "if", "ifelse").contains(type);
        if (!(container instanceof NativeFunc || container instanceof NativeIf || container instanceof NativeWhile || container instanceof NativeChannel)) return false;
        return Set.of("get", "put", "wait", "redstone", "touch", "hit", "if", "ifelse", "while", "call", "break", "done").contains(type);
    }

    private static final Set<String> NATIVE_TYPES = Set.of("import", "name", "get", "put", "wait", "redstone", "touch", "hit", "if", "ifelse", "while", "func", "channel", "call", "break", "done");
    private static final Set<String> SFM_TYPES = Set.of("name", "every", "every_pulse", "input", "output", "forget", "if", "ifelse");

    /** Click/drop insertion. Only the inserted block's lines are added; every other source line stays untouched. */
    public String addBlock(String type, String selectedId, boolean preferInside) {
        if (parseError != null) return null;
        if (type == null || !NATIVE_TYPES.contains(type) && !SFM_TYPES.contains(type))
            throw new VisualEditException("Unknown block type: " + type);
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        Locator loc = selectedId == null ? null : locate(work, selectedId);
        SourceLines sl = SourceLines.of(source);
        Node node;
        int afterLine = -1, beforeLine = -1, indent = 0;
        if (dialect == Dialect.SFM && type.equals("name")) {
            for (Node existing : work) if (existing instanceof SfmName) return null;
            node = template(dialect, type, freshId(counter)); work.add(0, node);
            beforeLine = 1; indent = 0;
        } else if (loc != null && preferInside && isContainer(loc.node) && allowedInside(dialect, loc.node, type)) {
            node = template(dialect, type, freshId(counter));
            List<Node> body = bodyOf(loc.node);
            boolean empty = body.isEmpty();
            int containerIndent = leadingSpaces(sl, loc.node.line);
            if (empty) {
                if (loc.node instanceof SfmIf sif && !sif.branches.isEmpty()) {
                    var first = sif.branches.get(0);
                    int headerEnd = first.conditionSpan != null ? sl.lineOfOffset(Math.max(first.conditionSpan.start(), first.conditionSpan.end() - 1)) : loc.node.line;
                    afterLine = Math.max(loc.node.line, headerEnd);
                } else afterLine = loc.node.line;
                indent = containerIndent + 4;
            } else {
                afterLine = blockEndLine(body.get(body.size() - 1));
                indent = leadingSpaces(sl, body.get(0).line);
            }
            body.add(node);
        } else if (loc != null) {
            List<Node> list = loc.siblings;
            if (loc.parent == null) {
                if (!allowedAtRoot(dialect, type)) return null;
                node = template(dialect, type, freshId(counter));
                int at = Math.min(list.size(), loc.index + 1);
                if (dialect == Dialect.SFM && !(loc.node instanceof SfmTrigger)) at = list.size();
                list.add(at, node);
                if (at > 0) {
                    Node previous = list.get(at - 1);
                    afterLine = blockEndLine(previous); indent = leadingSpaces(sl, previous.line);
                } else { beforeLine = list.size() > 1 ? list.get(1).line : 1; indent = 0; }
            } else {
                if (!allowedInside(dialect, loc.parent, type)) return null;
                node = template(dialect, type, freshId(counter));
                list.add(loc.index + 1, node);
                afterLine = blockEndLine(loc.node); indent = leadingSpaces(sl, loc.node.line);
            }
        } else {
            if (!allowedAtRoot(dialect, type)) return null;
            node = template(dialect, type, freshId(counter));
            if (work.isEmpty()) {
                work.add(node);
                if (sl.count() == 0) { beforeLine = 1; indent = 0; } else { afterLine = sl.count(); indent = 0; }
            } else {
                Node lastRoot = work.get(work.size() - 1); work.add(node);
                afterLine = blockEndLine(lastRoot); indent = leadingSpaces(sl, lastRoot.line);
            }
        }
        List<String> lines = sl.rawLines();
        List<String> inserted = emitLines(node, indent);
        int index = beforeLine > 0 ? Math.min(lines.size(), beforeLine - 1)
                : (afterLine <= 0 ? lines.size() : Math.min(lines.size(), afterLine));
        lines.addAll(index, inserted);
        commitSurgical(sl.assemble(lines), work, counter);
        return node.id;
    }

    public boolean deleteNode(String nodeId) {
        if (parseError != null) return false;
        Locator loc = locate(root, nodeId); if (loc == null) return false;
        if (dialect == Dialect.SFM && loc.node instanceof SfmTrigger && !canDelete(nodeId)) return false;
        SourceLines sl = SourceLines.of(source);
        int start = loc.node.line, end = blockEndLine(loc.node);
        if (start < 1 || end > sl.count() || end < start) return false;
        List<Node> work = copyNodes(root);
        Locator target = locate(work, nodeId); if (target == null) return false; target.siblings.remove(target.index);
        List<String> lines = sl.rawLines();
        lines.subList(start - 1, end).clear();
        return commitSurgical(sl.assemble(lines), work, new int[] { nextId });
    }

    public boolean canMove(String nodeId, int delta) {
        if (parseError != null || delta == 0) return false;
        Locator loc = locate(root, nodeId); if (loc == null) return false;
        if (dialect == Dialect.SFM && loc.node instanceof SfmName) return false;
        int target = loc.index + (delta > 0 ? 1 : -1);
        if (target < 0 || target >= loc.siblings.size()) return false;
        return !(dialect == Dialect.SFM && loc.parent == null && loc.siblings.get(target) instanceof SfmName);
    }

    public boolean canDelete(String nodeId) {
        if (parseError != null) return false;
        Locator loc = locate(root, nodeId); if (loc == null) return false;
        if (dialect == Dialect.SFM && loc.node instanceof SfmTrigger) {
            long triggers = 0; for (Node n : preorder(root)) if (n instanceof SfmTrigger) triggers++;
            return triggers > 1;
        }
        return true;
    }

    public boolean canDuplicate(String nodeId) {
        if (parseError != null) return false;
        Locator loc = locate(root, nodeId); if (loc == null) return false;
        if (loc.node instanceof SfmName) return false;
        return !(loc.parent == null && dialect == Dialect.SFM && !(loc.node instanceof SfmTrigger));
    }

    /** Same legality rules as addBlock, exposed for live drag snap highlighting. */
    public boolean canInsertInside(String containerId, String type) {
        Node container = findNode(containerId);
        return parseError == null && type != null && container != null && isContainer(container) && allowedInside(dialect, container, type);
    }

    public boolean canInsertAfter(String targetId, String type) {
        if (parseError != null || type == null) return false;
        Locator loc = locate(root, targetId); if (loc == null) return false;
        if (loc.parent == null) {
            if (!allowedAtRoot(dialect, type)) return false;
            return !(dialect == Dialect.SFM && type.equals("name"));
        }
        return allowedInside(dialect, loc.parent, type);
    }

    public boolean canAppendRoot(String type) {
        return parseError == null && type != null && allowedAtRoot(dialect, type);
    }

    /** A drop on the face exchanges two blocks. A seam inserts before or after the entire subtree. */
    public enum Drop {
        BEFORE, SWAP, AFTER;

        public static Drop at(double y, int top, int height) {
            int edge = Math.clamp(height / 4, 2, 5);
            return y < top + edge ? BEFORE : y >= top + height - edge ? AFTER : SWAP;
        }
    }

    private boolean accepts(Locator slot, Node node) {
        return slot.parent == null ? allowedAtRoot(dialect, node.type()) : allowedInside(dialect, slot.parent, node.type());
    }

    /** Check the exact pair that will be spliced. An ancestor can never be dropped into itself. */
    public boolean canReorder(String id, String target, Drop drop) {
        if (!parsed() || id == null || target == null || id.equals(target) || drop == null) return false;
        Locator a = locate(root, id), b = locate(root, target);
        if (a == null || b == null || a.node instanceof SfmName || b.node instanceof SfmName) return false;
        if (!accepts(b, a.node) || drop == Drop.SWAP && !accepts(a, b.node)) return false;
        if (a.node.line <= blockEndLine(b.node) && b.node.line <= blockEndLine(a.node)) return false;
        if (a.siblings == b.siblings && (drop == Drop.BEFORE && a.index + 1 == b.index
                || drop == Drop.AFTER && a.index == b.index + 1)) return false;
        return true;
    }

    /** Transfer the original source slices, including inline comments, in a single undo transaction. */
    public boolean reorder(String id, String target, Drop drop) {
        if (!canReorder(id, target, drop)) return false;
        List<Node> work = copyNodes(root);
        Locator a = locate(work, id), b = locate(work, target);
        int first = a.node.line - 1, end = blockEndLine(a.node);
        int other = b.node.line - 1, otherEnd = blockEndLine(b.node);
        var lines = new ArrayList<>(java.util.Arrays.asList(source.split("\\r?\\n", -1)));
        List<String> moved = shiftedBlock(lines, first, end, other);
        if (drop == Drop.SWAP) {
            List<String> replaced = shiftedBlock(lines, other, otherEnd, first);
            // Replace the lower range first, since the blocks may have different heights.
            if (first < other) {
                lines.subList(other, otherEnd).clear();
                lines.addAll(other, moved);
                lines.subList(first, end).clear();
                lines.addAll(first, replaced);
            } else {
                lines.subList(first, end).clear();
                lines.addAll(first, replaced);
                lines.subList(other, otherEnd).clear();
                lines.addAll(other, moved);
            }
            a.siblings.set(a.index, b.node);
            b.siblings.set(b.index, a.node);
        } else {
            int at = drop == Drop.BEFORE ? other : otherEnd;
            lines.subList(first, end).clear();
            lines.addAll(at >= end ? at - moved.size() : at, moved);
            int index = drop == Drop.BEFORE ? b.index : b.index + 1;
            a.siblings.remove(a.index);
            if (a.siblings == b.siblings && a.index < index) index--;
            b.siblings.add(index, a.node);
        }

        // Preserve the original line separators, including a missing final newline.
        var text = new StringBuilder(source.length());
        int pos = 0;
        for (String line : lines) {
            text.append(line);
            int nl = source.indexOf('\n', pos);
            if (nl < 0) break;
            if (nl > pos && source.charAt(nl - 1) == '\r') text.append('\r');
            text.append('\n');
            pos = nl + 1;
        }
        if (text.length() > FactoryCompiler.MAX_SOURCE_LENGTH || source.contentEquals(text)) return false;
        String next = text.toString();
        var parsed = VisualParser.parse(next);
        // A packed SFM line or an implicit else-if can share tokens with a neighbour.
        // Reject the entire edit unless the parsed program matches the intended tree.
        if (!parsed.ok() || parsed.dialect() != dialect
                || !VisualEmitter.emit(dialect, work).equals(VisualEmitter.emit(dialect, parsed.root()))
                || !assignIds(parsed.root(), idsOf(work))) return false;
        pushUndo();
        source = next;
        root = parsed.root();
        return true;
    }

    private static List<String> shiftedBlock(List<String> lines, int first, int end, int target) {
        var block = new ArrayList<>(lines.subList(first, end));
        String from = lines.get(first), to = lines.get(target);
        int oldIndent = from.length() - from.stripLeading().length();
        int newIndent = to.length() - to.stripLeading().length();
        if (oldIndent != newIndent) {
            String prefix = from.substring(0, oldIndent), replacement = to.substring(0, newIndent);
            block.replaceAll(line -> !line.isBlank() && line.startsWith(prefix)
                    ? replacement + line.substring(oldIndent) : line);
        }
        return block;
    }

    public boolean moveNode(String nodeId, int delta) {
        if (parseError != null || delta == 0) return false;
        Locator loc = locate(root, nodeId); if (loc == null) return false;
        if (dialect == Dialect.SFM && loc.node instanceof SfmName) return false;
        int target = loc.index + (delta > 0 ? 1 : -1);
        if (target < 0 || target >= loc.siblings.size()) return false;
        if (dialect == Dialect.SFM && loc.parent == null && loc.siblings.get(target) instanceof SfmName) return false;
        SourceLines sl = SourceLines.of(source);
        int curStart = loc.node.line - 1, curEnd = blockEndLine(loc.node);
        Node neighbor = loc.siblings.get(target);
        int nStart = neighbor.line - 1, nEnd = blockEndLine(neighbor);
        if (curStart < 0 || curEnd > sl.count() || nStart < 0 || nEnd > sl.count()) return false;
        List<Node> work = copyNodes(root);
        Locator wl = locate(work, nodeId);
        Node moved = wl.siblings.remove(wl.index); wl.siblings.add(target, moved);
        List<String> lines = sl.rawLines();
        var next = new ArrayList<String>();
        if (target < loc.index) {
            next.addAll(lines.subList(0, nStart));
            next.addAll(lines.subList(curStart, curEnd));
            next.addAll(lines.subList(nEnd, curStart));
            next.addAll(lines.subList(nStart, nEnd));
            next.addAll(lines.subList(curEnd, lines.size()));
        } else {
            next.addAll(lines.subList(0, curStart));
            next.addAll(lines.subList(nStart, nEnd));
            next.addAll(lines.subList(curEnd, nStart));
            next.addAll(lines.subList(curStart, curEnd));
            next.addAll(lines.subList(nEnd, lines.size()));
        }
        return commitSurgical(sl.assemble(next), work, new int[] { nextId });
    }

    public String duplicateNode(String nodeId) {
        if (parseError != null) return null;
        Locator loc = locate(root, nodeId); if (loc == null || !canDuplicate(nodeId)) return null;
        SourceLines sl = SourceLines.of(source);
        int start = loc.node.line - 1, end = blockEndLine(loc.node);
        if (start < 0 || end > sl.count() || end <= start) return null;
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        Locator wl = locate(work, nodeId);
        Node copy = wl.node.copy(); reassignFresh(copy, counter);
        wl.siblings.add(wl.index + 1, copy);
        List<String> lines = sl.rawLines();
        lines.addAll(end, new ArrayList<>(lines.subList(start, end)));
        return commitSurgical(sl.assemble(lines), work, counter) ? copy.id : null;
    }

    private static void reassignFresh(Node node, int[] counter) {
        node.id = freshId(counter);
        for (List<Node> child : childLists(node)) if (child != null) for (Node n : child) reassignFresh(n, counter);
    }

    /** Add a plain ELSE branch to an IF block (native else body or SFM otherwise body). */
    public boolean addElseBranch(String ifId) {
        if (parseError != null) return false;
        List<Node> work = copyNodes(root);
        Locator loc = locate(work, ifId); if (loc == null) return false;
        SourceLines sl = SourceLines.of(source);
        List<String> lines = sl.rawLines();
        if (loc.node instanceof NativeIf n) {
            if (n.elseBody != null) return false;
            List<Node> body = n.body;
            n.elseBody = new ArrayList<>();
            int afterLine = body.isEmpty() ? n.line : blockEndLine(body.get(body.size() - 1));
            int index = Math.min(lines.size(), afterLine);
            lines.add(index, " ".repeat(leadingSpaces(sl, n.line)) + "else");
        } else if (loc.node instanceof SfmIf n) {
            if (n.otherwise != null) return false;
            n.otherwise = new ArrayList<>();
            int endLine = n.endLine;
            if (endLine < 1 || endLine > sl.count()) throw new VisualEditException("Structure is not valid for this language");
            lines.add(endLine - 1, " ".repeat(leadingSpaces(sl, n.line)) + "ELSE");
        } else return false;
        return commitSurgical(sl.assemble(lines), work, new int[] { nextId });
    }

    /** Add an ELSE IF branch before an existing SFM ELSE (or at the end of the branch list). */
    public boolean addElseIfBranch(String ifId) {
        if (parseError != null || dialect != Dialect.SFM) return false;
        List<Node> work = copyNodes(root);
        Locator loc = locate(work, ifId); if (loc == null || !(loc.node instanceof SfmIf n)) return false;
        var branch = new SfmBranch(); branch.condition = "true"; branch.body = new ArrayList<>();
        n.branches.add(branch);
        SourceLines sl = SourceLines.of(source);
        int beforeLine = n.otherwise != null && n.otherwiseLine > 0 ? n.otherwiseLine : n.endLine;
        if (beforeLine < 1 || beforeLine > sl.count()) throw new VisualEditException("Structure is not valid for this language");
        List<String> lines = sl.rawLines();
        lines.add(beforeLine - 1, " ".repeat(leadingSpaces(sl, n.line)) + "ELSE IF true THEN");
        return commitSurgical(sl.assemble(lines), work, new int[] { nextId });
    }


    /* ---------------- Condition expression bridge ---------------- */

    /** Exact condition span in the document source; native path is "condition", SFM is "cond[i]". */
    public Span conditionSpan(String nodeId, String path) {
        Node node = findNode(nodeId);
        if (node instanceof NativeIf n && "condition".equals(path)) return n.conditionSpan;
        if (node instanceof NativeWhile n && "condition".equals(path)) return n.conditionSpan;
        if (node instanceof SfmIf conditional && path != null && path.startsWith("cond[") && path.endsWith("]")) {
            int index = branchIndex(path, "cond[");
            if (index >= 0 && index < conditional.branches.size()) return conditional.branches.get(index).conditionSpan;
        }
        return null;
    }

    /** Exact original condition characters (including interior spacing before any canonicalization). */
    public String conditionSourceSlice(String nodeId, String path) {
        Span span = conditionSpan(nodeId, path);
        if (span == null || span.end() > source.length()) return null;
        return source.substring(span.start(), span.end());
    }

    public ConditionExpr.Node conditionExpression(String nodeId, String path) {
        String slice = conditionSourceSlice(nodeId, path);
        if (slice == null) throw new ConditionExpr.InvalidExpression("Unknown condition field: " + nodeId + ":" + path);
        return ConditionExpr.parse(dialect, slice);
    }

    /** Replace the complete condition region only when the user confirms an edit. */
    public boolean replaceConditionSlice(String nodeId, String path, String newCondition) {
        Span span = conditionSpan(nodeId, path);
        if (span == null) throw new VisualEditException("Unknown condition field: " + nodeId + ":" + path);
        return applySpanEdit(span, newCondition);
    }

    /**
     * Patch one selector leaf inside a condition, changing only that leaf's characters.
     * Composite selectors, recipe parameters and non-item leaves are rejected without touching source or undo.
     */
    public boolean replaceConditionLeaf(String nodeId, String path, String exprPath, String newLeafText) {
        Span span = conditionSpan(nodeId, path);
        if (span == null) throw new VisualEditException("Unknown condition field: " + nodeId + ":" + path);
        String slice = source.substring(span.start(), span.end());
        ConditionExpr.Node root = ConditionExpr.parse(dialect, slice);
        ConditionExpr.Node target = ConditionExpr.at(root, exprPath);
        if (!(target instanceof ConditionExpr.SelectorLeaf leaf)) throw new VisualEditException("Drop rejected: protected selector field");
        if (!ConditionExpr.acceptsItemDrop(leaf.text, leaf.rawText)) throw new VisualEditException("Drop rejected: protected selector field");
        if (leaf.span == null) throw new VisualEditException("Condition leaf has no source span");
        String replacement = newLeafText.strip();
        ConditionExpr.SelectorLeaf parsed = ConditionExpr.parseLeaf(dialect, replacement);
        String nextSlice;
        if (leaf.implicitDefault || leaf.span.start() == leaf.span.end()) {
            int at = Math.max(0, Math.min(slice.length(), leaf.span.start()));
            nextSlice = slice.substring(0, at) + " " + parsed.text + slice.substring(at);
        } else {
            int start = Math.max(0, Math.min(slice.length(), leaf.span.start()));
            int end = Math.max(start, Math.min(slice.length(), leaf.span.end()));
            nextSlice = slice.substring(0, start) + parsed.text + slice.substring(end);
        }
        if (nextSlice.equals(slice)) return false;
        return applySpanEdit(span, nextSlice);
    }

    /* ---------------- Selector helpers ---------------- */

    public String effectiveSelector(SfmRoute route, SfmClause clause) {
        if (route.exclusionsCanonical == null || route.exclusionsCanonical.isBlank()) return clause.baseCanonical;
        try { return FactorySelector.parse(clause.baseCanonical + "!(" + route.exclusionsCanonical + ")").canonical(); }
        catch (IllegalArgumentException e) { return clause.baseCanonical; }
    }

    /* ---------------- Block templates ---------------- */

    public static Node template(Dialect dialect, String type, String id) {
        if (dialect == Dialect.SFM) return sfmTemplate(type, id);
        return switch (type) {
            case "import" -> { var n = new NativeImport(id, 1); n.tags.add("a"); yield n; }
            case "name" -> { var n = new NativeName(id, 1); n.value = "Factory"; yield n; }
            case "get" -> transfer(id, true);
            case "put" -> transfer(id, false);
            case "wait" -> timed(id, false);
            case "redstone" -> timed(id, true);
            case "touch" -> interact(id, false);
            case "hit" -> interact(id, true);
            case "if" -> { var n = new NativeIf(id, 1); n.condition = "true"; yield n; }
            case "ifelse" -> { var n = new NativeIf(id, 1); n.condition = "true"; n.elseBody = new ArrayList<>(); yield n; }
            case "while" -> { var n = new NativeWhile(id, 1); n.condition = "true"; yield n; }
            case "func" -> { var n = new NativeFunc(id, 1); n.name = "helper"; yield n; }
            case "channel" -> new NativeChannel(id, 1);
            case "call" -> { var n = new NativeCall(id, 1); n.name = "helper"; yield n; }
            case "break" -> new NativeSimple(id, 1, "break");
            case "done" -> new NativeSimple(id, 1, "done");
            default -> throw new VisualEditException("Unknown block type: " + type);
        };
    }

    private static NativeTransfer transfer(String id, boolean get) {
        var n = new NativeTransfer(id, 1); n.get = get; n.selectorRaw = "minecraft::item"; n.selectorCanonical = "minecraft::item"; n.dest = "storage"; return n;
    }
    private static NativeTimed timed(String id, boolean redstone) {
        var n = new NativeTimed(id, 1); n.redstone = redstone; n.tag = redstone ? "storage" : ""; n.value = "1"; n.unit = "tick"; return n;
    }
    private static NativeInteract interact(String id, boolean hit) {
        var n = new NativeInteract(id, 1); n.hit = hit; n.target = "machine"; n.face = "up"; return n;
    }

    private static SfmNode sfmTemplate(String type, String id) {
        return switch (type) {
            case "name" -> { var n = new SfmName(id, 1); n.name = "Factory"; yield n; }
            case "every" -> { var n = new SfmTrigger(id, 1); n.intervalRaw = "20"; n.unit = "ticks"; yield n; }
            case "every_pulse" -> { var n = new SfmTrigger(id, 1); n.pulse = true; yield n; }
            case "input", "output" -> {
                var n = new SfmRoute(id, 1); n.input = type.equals("input");
                var clause = new SfmClause(); n.clauses.add(clause);
                var label = new SfmLabel(); label.text = "storage"; n.destinations.add(label); yield n;
            }
            case "forget" -> new SfmForget(id, 1);
            case "if" -> {
                var n = new SfmIf(id, 1); var branch = new SfmBranch(); branch.condition = "true"; n.branches.add(branch); yield n;
            }
            case "ifelse" -> {
                var n = new SfmIf(id, 1); var branch = new SfmBranch(); branch.condition = "true"; n.branches.add(branch); n.otherwise = new ArrayList<>(); yield n;
            }
            default -> throw new VisualEditException("Unknown block type: " + type);
        };
    }
}
