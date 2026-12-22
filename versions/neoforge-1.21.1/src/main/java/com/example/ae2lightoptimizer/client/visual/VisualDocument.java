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
                if (!(loc.node instanceof SfmForget target)) return false;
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
                return structural((work, counter) -> {
                    Locator loc = locate(work, nodeId); if (loc == null) return false;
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
                if (t.unitSpan != null) yield applySpanEdit(t.unitSpan, normalized);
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

    private interface Mutation { boolean apply(List<Node> work, int[] counter); }

    private boolean structural(Mutation mutation) {
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        if (!mutation.apply(work, counter)) return false;
        String emitted = VisualEmitter.emit(dialect, work);
        if (emitted.length() > FactoryCompiler.MAX_SOURCE_LENGTH) throw new VisualEditException("Code exceeds 65536 characters");
        var result = VisualParser.parse(emitted);
        if (!result.ok()) throw new VisualEditException(result.error() == null ? "Cannot emit source" : result.error());
        if (result.dialect() != dialect) throw new VisualEditException("Structure is not valid for this language");
        if (!assignIds(result.root(), idsOf(work))) throw new VisualEditException("Cannot rebuild emitted structure");
        pushUndo();
        source = emitted; root = result.root(); parseError = null; nextId = counter[0];
        return true;
    }

    /**
     * Field mutations that change syntax (must/face presence, side, trigger flags, excluded lists)
     * re-emit only the affected node's header line. Every other line, comment and blank line in the
     * document stays byte-for-byte untouched.
     */
    private boolean mutateNode(String nodeId, java.util.function.Predicate<Locator> change) {
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        Locator loc = locate(work, nodeId);
        if (loc == null || !change.test(loc)) return false;
        String header = emitHeader(dialect, loc.node);
        if (header == null || header.indexOf('\n') >= 0) {
            // Unsupported multi-line header fall back to a full re-emit for this node only.
            String emitted = VisualEmitter.emit(dialect, List.of(loc.node));
            if (emitted.length() > FactoryCompiler.MAX_SOURCE_LENGTH) throw new VisualEditException("Code exceeds 65536 characters");
            return false;
        }
        int line = loc.node.line;
        int startLine = Math.max(1, Math.min(line, lineCount()));
        int start = lineStartOffset(source, startLine);
        int end = lineEndNoNewline(source, startLine);
        if (start > source.length() || end < start) return false;
        int depth = Math.max(0, depthOf(root, nodeId, 0));
        String next = source.substring(0, start) + indent(depth) + header + source.substring(end);
        commitSplice(next, work, counter[0]);
        return true;
    }

    private static int lineCountOf(String s) {
        int count = 1;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '\n') count++;
        return count;
    }
    private int lineCount() { return lineCountOf(source); }
    private static String newlineOf(String s) { return s.contains("\r\n") ? "\r\n" : "\n"; }
    private static String indent(int depth) { return "    ".repeat(Math.max(0, depth)); }
    private static String stripEol(String text) {
        if (text.endsWith("\r\n")) return text.substring(0, text.length() - 2);
        if (text.endsWith("\n")) return text.substring(0, text.length() - 1);
        return text;
    }
    private static int lineStartOffset(String s, int line) {
        if (line <= 1) return 0;
        int current = 1, i = 0;
        while (current < line) {
            int nl = s.indexOf('\n', i);
            if (nl < 0) return s.length();
            i = nl + 1; current++;
        }
        return i;
    }
    /** Exclusive offset just after the line, including its newline when present. */
    private static int lineEndOffset(String s, int line) {
        int start = lineStartOffset(s, line);
        int nl = s.indexOf('\n', start);
        return nl < 0 ? s.length() : nl + 1;
    }
    /** Exclusive offset of the line content, excluding CR/LF and newline. */
    private static int lineEndNoNewline(String s, int line) {
        int start = lineStartOffset(s, line);
        int nl = s.indexOf('\n', start);
        int end = nl < 0 ? s.length() : nl;
        if (end > start && s.charAt(end - 1) == '\r') end--;
        return end;
    }
    private String lineText(int line) {
        if (line < 1 || line > lineCount()) return "";
        return source.substring(lineStartOffset(source, line), lineEndNoNewline(source, line));
    }
    private int findKeywordLine(int fromLine, String keyword) {
        for (int line = Math.max(1, fromLine); line <= lineCount(); line++) {
            if (lineText(line).strip().equalsIgnoreCase(keyword)) return line;
        }
        return -1;
    }
    private static int lineIndent(String text) {
        int n = 0; while (n < text.length() && text.charAt(n) == ' ') n++; return n;
    }
    private int blockEndLine(Node n) {
        if (n instanceof SfmNode sfm && sfm.endLine > 0) return sfm.endLine;
        if (n instanceof NativeFunc fn) return fn.endLine > fn.line ? fn.endLine : (fn.body.isEmpty() ? fn.line : blockEndLine(fn.body.get(fn.body.size() - 1)));
        if (n instanceof NativeIf nif) {
            if (nif.elseBody != null && !nif.elseBody.isEmpty()) {
                Node lastElse = nif.elseBody.get(nif.elseBody.size() - 1);
                return blockEndLine(lastElse);
            }
            return Math.max(nif.elseLine, nif.body.isEmpty() ? nif.line : blockEndLine(nif.body.get(nif.body.size() - 1)));
        }
        if (n instanceof NativeWhile w) return w.body.isEmpty() ? w.line : blockEndLine(w.body.get(w.body.size() - 1));
        if (n instanceof NativeChannel c) return c.body.isEmpty() ? c.line : blockEndLine(c.body.get(c.body.size() - 1));
        if (n instanceof SfmTrigger t) {
            int after = t.line;
            if (!t.body.isEmpty()) after = Math.max(after, blockEndLine(t.body.get(t.body.size() - 1)));
            int end = findKeywordLine(after + 1, "end");
            return end > 0 ? end : after;
        }
        if (n instanceof SfmIf s) {
            if (s.endLine > 0) return s.endLine;
            int after = s.line;
            for (SfmBranch b : s.branches) if (!b.body.isEmpty()) after = Math.max(after, blockEndLine(b.body.get(b.body.size() - 1)));
            if (s.otherwise != null && !s.otherwise.isEmpty()) after = Math.max(after, blockEndLine(s.otherwise.get(s.otherwise.size() - 1)));
            int end = findKeywordLine(after + 1, "end");
            return end > 0 ? end : after;
        }
        return n.line;
    }
    private static int depthOf(List<Node> nodes, String id, int depth) {
        if (nodes == null) return -1;
        for (Node n : nodes) {
            if (id.equals(n.id)) return depth;
            for (List<Node> child : childLists(n)) {
                int found = depthOf(child, id, depth + 1);
                if (found >= 0) return found;
            }
        }
        return -1;
    }
    private static String indentLines(String text, int depth, String nl) {
        String[] lines = text.split("\n", -1);
        var out = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) out.append(nl);
            out.append(indent(depth)).append(lines[i]);
        }
        return out.toString();
    }
    private String textAfterLine(int anchorLine, String blockText, String nl) {
        int end = lineEndOffset(source, anchorLine);
        boolean anchorHasNewline = end > 0 && source.charAt(end - 1) == '\n';
        if (anchorHasNewline) return source.substring(0, end) + blockText + nl + source.substring(end);
        return source + nl + blockText;
    }
    private String textBeforeLine(int line, String blockText, String nl) {
        int pos = lineStartOffset(source, Math.max(1, line));
        return source.substring(0, pos) + blockText + nl + source.substring(pos);
    }
    private void commitSplice(String nextSource, List<Node> work, int newNextId) {
        if (nextSource.length() > FactoryCompiler.MAX_SOURCE_LENGTH) throw new VisualEditException("Code exceeds 65536 characters");
        var result = VisualParser.parse(nextSource);
        if (!result.ok()) throw new VisualEditException(result.error() == null ? "Cannot emit source" : result.error());
        if (result.dialect() != dialect) throw new VisualEditException("Structure is not valid for this language");
        if (!assignIds(result.root(), idsOf(work))) throw new VisualEditException("Cannot rebuild emitted structure");
        pushUndo();
        source = nextSource; root = result.root(); parseError = null; nextId = newNextId;
    }

    private static String sfmLabelOut(String value) {
        String text = value == null ? "" : value;
        if (text.endsWith("\\")) return text;
        return "\"" + text.replace("\"", "\\\"") + "\"";
    }
    private static String trimText(String value) { return value == null ? "" : value.strip(); }

    /** Emits one standalone node, including SFM statement nodes that normally live inside triggers. */
    private static String emitBlock(Dialect dialect, Node node) {
        if (dialect == Dialect.SFM) {
            if (node instanceof SfmRoute || node instanceof SfmForget) {
                String header = emitHeader(dialect, node);
                if (header != null) return header;
            }
            if (node instanceof SfmIf sif) {
                var lines = new ArrayList<String>();
                for (int i = 0; i < sif.branches.size(); i++) {
                    SfmBranch branch = sif.branches.get(i);
                    lines.add((i == 0 ? "IF " : "ELSE IF ") + trimText(branch.condition) + " THEN");
                }
                if (sif.otherwise != null) lines.add("ELSE");
                lines.add("END");
                return String.join("\n", lines);
            }
        }
        return VisualEmitter.emit(dialect, List.of(node));
    }

    /** Header-only emission matching VisualEmitter, used to patch a single edited header line. */
    private static String emitHeader(Dialect dialect, Node node) {
        if (dialect == Dialect.SFM) {
            if (node instanceof SfmTrigger t) {
                if (t.pulse) return "EVERY REDSTONE PULSE DO";
                var b = new StringBuilder("EVERY ").append(trimText(t.intervalRaw).isEmpty() ? "1" : trimText(t.intervalRaw));
                if (t.global) b.append(" GLOBAL");
                if (t.offsetRaw != null && !trimText(t.offsetRaw).isEmpty()) b.append(" PLUS ").append(trimText(t.offsetRaw));
                b.append(' ').append("seconds".equalsIgnoreCase(t.unit) ? "SECONDS" : "TICKS").append(" DO");
                return b.toString();
            }
            if (node instanceof SfmForget f) {
                var labels = new ArrayList<String>();
                for (SfmLabel l : f.labels) labels.add(sfmLabelOut(l.text));
                String joined = String.join(", ", labels);
                return joined.isEmpty() ? "FORGET" : "FORGET " + joined;
            }
            if (node instanceof SfmRoute route) {
                var clauses = new ArrayList<String>();
                for (SfmClause clause : route.clauses) {
                    var parts = new ArrayList<String>();
                    if (clause.must) parts.add("MUST");
                    if (clause.amountRaw != null && !trimText(clause.amountRaw).isEmpty()) parts.add(trimText(clause.amountRaw));
                    parts.add(clause.baseCanonical == null || clause.baseCanonical.isBlank() ? "minecraft::item" : clause.baseCanonical);
                    clauses.add(String.join(" ", parts));
                }
                String resources = String.join(", ", clauses);
                if (route.exclusionsRaw != null && !route.exclusionsRaw.isBlank()) resources += (resources.isEmpty() ? "" : " ") + "EXCEPT " + route.exclusionsRaw;
                var parts = new ArrayList<String>();
                parts.add(route.input ? "INPUT" : "OUTPUT");
                if (!resources.isEmpty()) parts.add(resources);
                parts.add(route.input ? "FROM" : "TO");
                var destinations = new ArrayList<String>();
                for (SfmLabel l : route.destinations) destinations.add(sfmLabelOut(l.text));
                parts.add(String.join(", ", destinations));
                if (route.side != null && !route.side.isBlank()) parts.add(route.side.toUpperCase(Locale.ROOT) + " SIDE");
                return String.join(" ", parts);
            }
            return null;
        }
        if (node instanceof NativeTransfer n) {
            var text = new StringBuilder(n.get ? "get" : "put");
            if (n.must) text.append(" must");
            String amount = trimText(n.amount);
            if (!amount.isEmpty()) text.append(' ').append(amount);
            String selector = n.selectorCanonical == null || n.selectorCanonical.isBlank() ? trimText(n.selectorRaw) : n.selectorCanonical;
            text.append(' ').append(selector).append(n.get ? " from " : " into ").append(trimText(n.dest));
            String face = trimText(n.face);
            if (!face.isEmpty()) text.append(" on ").append(face);
            return text.toString();
        }
        if (node instanceof NativeInteract n) {
            var text = new StringBuilder((n.hit ? "hit " : "touch ") + trimText(n.target));
            String face = trimText(n.face);
            if (!face.isEmpty() && !face.equals("up")) text.append(" on ").append(face);
            if (n.usingItem != null) text.append(" using ").append(trimText(n.usingItem)).append(" in ").append(trimText(n.usingContainer));
            if (n.holdingCanonical != null && !n.holdingCanonical.isBlank()) text.append(" holding ").append(n.holdingCanonical);
            return text.toString();
        }
        if (node instanceof NativeTimed n) {
            return n.redstone ? "redstone " + trimText(n.tag) + " " + trimText(n.value) + " " + trimText(n.unit)
                    : "wait " + trimText(n.value) + " " + trimText(n.unit);
        }
        return null;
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

    /** Palette ids and convenient cross-generation aliases map to the canonical model block types. */
    private static String normalizeBlockType(Dialect dialect, String rawType) {
        if (rawType == null) return null;
        String type = rawType.strip().toLowerCase(Locale.ROOT);
        if (dialect == Dialect.SFM) {
            return switch (type) {
                case "get", "from", "input", "route_input" -> "input";
                case "put", "to", "output", "route_output" -> "output";
                case "every", "trigger", "timer" -> "every";
                case "pulse", "every_pulse" -> "every_pulse";
                default -> type;
            };
        }
        return switch (type) {
            case "input", "from" -> "get";
            case "output", "to" -> "put";
            default -> type;
        };
    }

    /**
     * Click/drop insertion. Returns the new node id, or null when the placement is not legal.
     * The new block is spliced into the source at the target line; every existing byte survives.
     */
    public String addBlock(String rawType, String selectedId, boolean preferInside) {
        if (parseError != null) throw new VisualEditException("Source cannot be parsed: " + parseError);
        String type = normalizeBlockType(dialect, rawType);
        if (type == null || (!NATIVE_TYPES.contains(type) && !SFM_TYPES.contains(type)))
            throw new VisualEditException("Unknown block type: " + rawType);
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        Locator loc = selectedId == null ? null : locate(work, selectedId);
        String nl = newlineOf(source);
        if (dialect == Dialect.SFM && type.equals("name")) {
            for (Node node : work) if (node instanceof SfmName) return null;
            Node node = template(dialect, type, freshId(counter));
            work.add(0, node);
            String text = indentLines(VisualEmitter.emit(dialect, List.of(node)), 0, nl);
            int insertLine = root.isEmpty() ? 1 : root.get(0).line;
            String next = source.isEmpty() ? text : textBeforeLine(insertLine, text, nl);
            commitSplice(next, work, counter[0]);
            return node.id;
        }
        if (loc != null && preferInside && isContainer(loc.node) && allowedInside(dialect, loc.node, type)) {
            Node parentNode = loc.node;
            int parentDepth = Math.max(0, depthOf(root, parentNode.id, 0));
            List<Node> existing = bodyOf(parentNode);
            int anchorLine = existing != null && !existing.isEmpty()
                    ? blockEndLine(existing.get(existing.size() - 1))
                    : (parentNode instanceof SfmIf sif ? sif.line : parentNode.line);
            Node added = template(dialect, type, freshId(counter));
            bodyOf(parentNode).add(added);
            String block = indentLines(emitBlock(dialect, added), parentDepth + 1, nl);
            String next = textAfterLine(anchorLine, block, nl);
            commitSplice(next, work, counter[0]);
            return added.id;
        }
        if (loc != null) {
            List<Node> list = loc.siblings;
            if (loc.parent == null) {
                if (!allowedAtRoot(dialect, type)) return null;
                if (dialect == Dialect.SFM && type.equals("name")) return null;
                Node added = template(dialect, type, freshId(counter));
                int at = Math.min(list.size(), loc.index + 1);
                if (dialect == Dialect.SFM && !(loc.node instanceof SfmTrigger)) at = list.size();
                list.add(at, added);
                String block = indentLines(emitBlock(dialect, added), 0, nl);
                String next;
                if (at == 0) next = textBeforeLine(root.get(0).line, block, nl);
                else {
                    Node previous = list.get(at - 1);
                    next = textAfterLine(blockEndLine(previous), block, nl);
                }
                commitSplice(next, work, counter[0]);
                return added.id;
            }
            if (!allowedInside(dialect, loc.parent, type)) return null;
            int parentDepth = Math.max(0, depthOf(root, loc.parent.id, 0));
            Node added = template(dialect, type, freshId(counter));
            list.add(loc.index + 1, added);
            String block = indentLines(emitBlock(dialect, added), parentDepth + 1, nl);
            Node previous = list.get(loc.index);
            String next = textAfterLine(blockEndLine(previous), block, nl);
            commitSplice(next, work, counter[0]);
            return added.id;
        }
        if (!allowedAtRoot(dialect, type)) return null;
        Node added = template(dialect, type, freshId(counter));
        work.add(added);
        String block = indentLines(emitBlock(dialect, added), 0, nl);
        String next;
        if (source.isEmpty() || root.isEmpty()) next = block;
        else next = textAfterLine(blockEndLine(root.get(root.size() - 1)), block, nl);
        commitSplice(next, work, counter[0]);
        return added.id;
    }

    /** Removes only the target block's own lines; surrounding comments, blanks and other blocks stay. */
    public boolean deleteNode(String nodeId) {
        if (parseError != null) return false;
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        Locator loc = locate(work, nodeId);
        if (loc == null) return false;
        if (dialect == Dialect.SFM && loc.node instanceof SfmTrigger) {
            long triggers = preorder(work).stream().filter(n -> n instanceof SfmTrigger).count();
            if (triggers <= 1) return false;
        }
        int startLine = loc.node.line, endLine = blockEndLine(loc.node);
        loc.siblings.remove(loc.index);
        int s = lineStartOffset(source, startLine), e = lineEndOffset(source, endLine);
        if (e == source.length() && !source.endsWith("\n") && s > 0) {
            s--;
            if (s > 0 && source.charAt(s - 1) == '\r') s--;
        }
        String next = source.substring(0, s) + source.substring(e);
        commitSplice(next, work, counter[0]);
        return true;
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

    /** Swaps two adjacent sibling blocks while preserving the text of both and every line between them. */
    public boolean moveNode(String nodeId, int delta) {
        if (parseError != null || delta == 0) return false;
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        Locator loc = locate(work, nodeId);
        if (loc == null) return false;
        if (dialect == Dialect.SFM && loc.node instanceof SfmName) return false;
        int target = loc.index + (delta > 0 ? 1 : -1);
        if (target < 0 || target >= loc.siblings.size()) return false;
        if (dialect == Dialect.SFM && loc.parent == null && loc.siblings.get(target) instanceof SfmName) return false;
        Node first = delta > 0 ? loc.node : loc.siblings.get(target);
        Node second = delta > 0 ? loc.siblings.get(target) : loc.node;
        loc.siblings.remove(loc.index);
        loc.siblings.add(target, loc.node);
        int aStart = lineStartOffset(source, first.line), aEnd = lineEndOffset(source, blockEndLine(first));
        int bStart = lineStartOffset(source, second.line), bEnd = lineEndOffset(source, blockEndLine(second));
        String aRaw = source.substring(aStart, aEnd), bRaw = source.substring(bStart, bEnd);
        String between = source.substring(aEnd, bStart);
        boolean bNl = bRaw.endsWith("\n");
        String nl = newlineOf(source);
        String next = source.substring(0, aStart) + stripEol(bRaw) + nl + between + stripEol(aRaw)
                + (bNl ? nl : "") + source.substring(bEnd);
        commitSplice(next, work, counter[0]);
        return true;
    }

    /** Copies the exact raw block lines (including inner comments/blank lines) right after the source block. */
    public String duplicateNode(String nodeId) {
        if (parseError != null) return null;
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        Locator loc = locate(work, nodeId);
        if (loc == null) return null;
        if (loc.node instanceof SfmName) return null;
        if (loc.parent == null && dialect == Dialect.SFM && !(loc.node instanceof SfmTrigger)) return null;
        Node copy = loc.node.copy();
        reassignFresh(copy, counter);
        String created = copy.id;
        loc.siblings.add(loc.index + 1, copy);
        int endLine = blockEndLine(loc.node);
        int start = lineStartOffset(source, loc.node.line), end = lineEndOffset(source, endLine);
        String raw = stripEol(source.substring(start, end));
        int insertAt = lineEndOffset(source, endLine);
        boolean hadNl = insertAt > 0 && source.charAt(insertAt - 1) == '\n';
        String nl = newlineOf(source);
        String next = hadNl ? source.substring(0, insertAt) + raw + nl + source.substring(insertAt)
                : source + nl + raw;
        commitSplice(next, work, counter[0]);
        return created;
    }

    private static void reassignFresh(Node node, int[] counter) {
        node.id = freshId(counter);
        for (List<Node> child : childLists(node)) if (child != null) for (Node n : child) reassignFresh(n, counter);
    }

    /** Add a plain ELSE branch to an IF block, inserting only the new else lines. */
    public boolean addElseBranch(String ifId) {
        if (parseError != null) return false;
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        Locator loc = locate(work, ifId);
        if (loc == null) return false;
        String nl = newlineOf(source);
        if (loc.node instanceof NativeIf n) {
            if (n.elseBody != null) return false;
            int anchorLine = blockEndLine(loc.node);
            int depth = Math.max(0, depthOf(root, ifId, 0));
            n.elseBody = new ArrayList<>();
            n.elseBody.add(new NativeSimple(freshId(counter), 1, "done"));
            String block = "else" + nl + indent(depth + 1) + "done";
            String next = textAfterLine(anchorLine, block, nl);
            commitSplice(next, work, counter[0]);
            return true;
        }
        if (loc.node instanceof SfmIf n) {
            if (n.otherwise != null) return false;
            int endLine = blockEndLine(loc.node);
            int depth = Math.max(0, depthOf(root, ifId, 0));
            n.otherwise = new ArrayList<>();
            String next = textBeforeLine(endLine, indent(depth) + "ELSE", nl);
            commitSplice(next, work, counter[0]);
            return true;
        }
        return false;
    }

    /** Add an ELSE IF branch before an existing SFM ELSE (or at the end of the branch list). */
    public boolean addElseIfBranch(String ifId) {
        if (parseError != null || dialect != Dialect.SFM) return false;
        List<Node> work = copyNodes(root);
        int[] counter = { nextId };
        Locator loc = locate(work, ifId);
        if (loc == null || !(loc.node instanceof SfmIf n)) return false;
        int endLine = blockEndLine(loc.node);
        int depth = Math.max(0, depthOf(root, ifId, 0));
        int insertLine = endLine;
        if (n.otherwise != null) {
            String indentText = indent(depth);
            for (int line = n.line + 1; line < endLine; line++) {
                String text = lineText(line);
                if (text.equals(indentText + "ELSE") || (lineIndent(text) == depth * 4 && text.strip().equalsIgnoreCase("ELSE"))) { insertLine = line; break; }
            }
        }
        var branch = new SfmBranch();
        branch.condition = "true";
        branch.body = new ArrayList<>();
        n.branches.add(branch);
        String nl = newlineOf(source);
        String next = textBeforeLine(insertLine, indent(depth) + "ELSE IF true THEN", nl);
        commitSplice(next, work, counter[0]);
        return true;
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
            case "if" -> { var n = new NativeIf(id, 1); n.condition = "true"; n.body.add(new NativeSimple(id + "d", 1, "done")); yield n; }
            case "ifelse" -> { var n = new NativeIf(id, 1); n.condition = "true"; n.body.add(new NativeSimple(id + "d", 1, "done")); n.elseBody = new ArrayList<>(); n.elseBody.add(new NativeSimple(id + "e", 1, "done")); yield n; }
            case "while" -> { var n = new NativeWhile(id, 1); n.condition = "false"; var wait = new NativeTimed(id + "w", 1); wait.value = "1"; wait.unit = "tick"; n.body.add(wait); yield n; }
            case "func" -> { var n = new NativeFunc(id, 1); n.name = "helper"; n.body.add(new NativeSimple(id + "d", 1, "done")); yield n; }
            case "channel" -> { var n = new NativeChannel(id, 1); n.body.add(new NativeSimple(id + "d", 1, "done")); yield n; }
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
        var n = new NativeTimed(id, 1); n.redstone = redstone; n.tag = redstone ? "a" : ""; n.value = "1"; n.unit = "tick"; return n;
    }
    private static NativeInteract interact(String id, boolean hit) {
        var n = new NativeInteract(id, 1); n.hit = hit; n.target = "machine"; n.face = "up"; n.holdingCanonical = null; return n;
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
