package com.example.ae2lightoptimizer.client.visual;

import com.example.ae2lightoptimizer.factory.FactorySelector;
import com.example.ae2lightoptimizer.factory.FactoryTags;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import static com.example.ae2lightoptimizer.client.visual.ConditionExpr.*;
import static com.example.ae2lightoptimizer.client.visual.VisualAst.Dialect;

/** Local draft editor for one condition. Document source is never touched until confirm succeeds. */
public final class ConditionEditor {
    private record Snapshot(Node root, String selected, boolean dirty) {}

    private final Dialect dialect;
    private final String nodeId, fieldPath;
    private Node root;
    private String selected = "root";
    private boolean dirty;
    private final Deque<Snapshot> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();

    public ConditionEditor(Dialect dialect, String nodeId, String fieldPath, Node root) {
        this.dialect = dialect; this.nodeId = nodeId; this.fieldPath = fieldPath; this.root = root;
        reindex(this.root); this.selected = "root";
    }

    public Dialect dialect() { return dialect; }
    public String nodeId() { return nodeId; }
    public String fieldPath() { return fieldPath; }
    public Node root() { return root; }
    public String selectedPath() { return selected; }
    public Node selected() { return at(root, selected); }
    public boolean dirty() { return dirty; }
    public boolean canUndo() { return !undo.isEmpty(); }
    public boolean canRedo() { return !redo.isEmpty(); }
    public boolean hasHoles() { return containsHole(root); }
    public String emitted() { return emit(dialect, root); }

    public boolean select(String path) {
        String p = normalizePath(path);
        if (at(root, p) == null) return false;
        selected = p;
        return true;
    }

    private void push() { undo.push(new Snapshot(root.copy(), selected, dirty)); redo.clear(); }

    private boolean commit(Node nextRoot, String nextSelected) {
        push();
        root = nextRoot; selected = normalizePath(nextSelected); dirty = true;
        reindex(root);
        if (at(root, selected) == null) selected = "root";
        return true;
    }

    public boolean undo() {
        if (undo.isEmpty()) return false;
        redo.push(new Snapshot(root.copy(), selected, dirty));
        Snapshot s = undo.pop(); root = s.root.copy(); selected = s.selected; dirty = s.dirty; reindex(root); return true;
    }

    public boolean redo() {
        if (redo.isEmpty()) return false;
        undo.push(new Snapshot(root.copy(), selected, dirty));
        Snapshot s = redo.pop(); root = s.root.copy(); selected = s.selected; dirty = s.dirty; reindex(root); return true;
    }

    /* ---------------- Palette / wrapping / replacing ---------------- */

    public boolean applyPalette(String rawType) {
        if (rawType == null) return false;
        String type = rawType.strip().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        Node cur = selected();
        if (cur == null) return false;
        Node next = deepRoot();
        Node target = at(next, selected);
        String newSelected = selected;

        if (target instanceof Hole hole) {
            Kind kind = hole.holeKind;
            if (kind == Kind.BOOL) {
                switch (type) {
                    case "or", "and" -> {
                        Node left = new Hole(Kind.BOOL), right = new Hole(Kind.BOOL);
                        next = put(next, selected, type.equals("or") ? new BoolOr(left, right) : new BoolAnd(left, right));
                        newSelected = selected + ".left";
                    }
                    case "not" -> { next = put(next, selected, new BoolNot(new Hole(Kind.BOOL))); newSelected = selected + ".child"; }
                    case "group", "paren", "parentheses", "wrap" -> { next = put(next, selected, new BoolGroup(new Hole(Kind.BOOL))); newSelected = selected + ".child"; }
                    case "compare" -> { next = put(next, selected, new Compare(new Hole(Kind.SCALAR), CompareOp.EQ, new Hole(Kind.SCALAR))); newSelected = selected + ".left"; }
                    default -> {
                        Node atom = atom(type, Kind.BOOL);
                        if (atom == null) return false;
                        next = put(next, selected, atom);
                        newSelected = selected + suffixForNewAtom(atom);
                    }
                }
            } else if (kind == Kind.SCALAR) {
                switch (type) {
                    case "compare" -> { next = put(next, selected, new Compare(new Hole(Kind.SCALAR), CompareOp.EQ, new Hole(Kind.SCALAR))); newSelected = selected + ".left"; }
                    default -> {
                        Node atom = atom(type, Kind.SCALAR);
                        if (atom == null) return false;
                        next = put(next, selected, atom);
                        newSelected = selected + suffixForNewAtom(atom);
                    }
                }
            } else {
                switch (type) {
                    case "leaf", "resource", "selector_leaf" -> { next = put(next, selected, new SelectorLeaf("minecraft::item")); newSelected = selected; }
                    case "group", "paren", "parentheses", "wrap" -> { next = put(next, selected, new SelectorGroup(new Hole(Kind.SELECTOR))); newSelected = selected + ".child"; }
                    case "union", "and_selector", "and_union" -> { next = put(next, selected, new SelectorUnion(new Hole(Kind.SELECTOR), new Hole(Kind.SELECTOR))); newSelected = selected + ".left"; }
                    case "difference", "diff", "subtract" -> { next = put(next, selected, new SelectorDifference(new Hole(Kind.SELECTOR), new Hole(Kind.SELECTOR))); newSelected = selected + ".left"; }
                    case "exclusions", "exclude", "exclusion_list" -> {
                        var many = new SelectorMany(); many.children.add(new Hole(Kind.SELECTOR));
                        next = put(next, selected, new SelectorDifference(new Hole(Kind.SELECTOR), many)); newSelected = selected + ".left";
                    }
                    default -> { return false; }
                }
            }
            return commit(next, newSelected);
        }

        if (cur.isSelector() && !(cur instanceof Hole)) {
            switch (type) {
                case "leaf", "resource", "selector_leaf" -> { next = put(next, selected, new SelectorLeaf("minecraft::item")); return commit(next, selected); }
                case "group", "paren", "parentheses", "wrap" -> {
                    if (cur instanceof SelectorMany) return false;
                    next = put(next, selected, new SelectorGroup(target.copy())); return commit(next, selected);
                }
                case "union", "and_selector", "and_union" -> {
                    if (cur instanceof SelectorMany) return false;
                    next = put(next, selected, new SelectorUnion(target.copy(), new Hole(Kind.SELECTOR))); return commit(next, selected + ".right");
                }
                case "difference", "diff", "subtract" -> {
                    if (cur instanceof SelectorMany) return false;
                    next = put(next, selected, new SelectorDifference(target.copy(), new Hole(Kind.SELECTOR))); return commit(next, selected + ".right");
                }
                case "exclusions", "exclude", "exclusion_list" -> {
                    if (cur instanceof SelectorMany) return false;
                    var many = new SelectorMany(); many.children.add(new Hole(Kind.SELECTOR));
                    next = put(next, selected, new SelectorDifference(target.copy(), many)); return commit(next, selected + ".right.0");
                }
                default -> { return false; }
            }
        }

        // Boolean/scalar selected node: operators wrap it, atoms replace it explicitly.
        switch (type) {
            case "or", "and" -> {
                Node left = target.copy(), hole = new Hole(Kind.BOOL);
                next = put(next, selected, type.equals("or") ? new BoolOr(left, hole) : new BoolAnd(left, hole));
                return commit(next, selected + ".right");
            }
            case "not" -> { next = put(next, selected, new BoolNot(target.copy())); return commit(next, selected); }
            case "group", "paren", "parentheses", "wrap" -> { next = put(next, selected, new BoolGroup(target.copy())); return commit(next, selected); }
            case "compare" -> {
                if (!isScalar(cur)) return false;
                next = put(next, selected, new Compare(target.copy(), CompareOp.EQ, new Hole(Kind.SCALAR))); return commit(next, selected + ".right");
            }
            default -> {
                Node atom = atom(type, Kind.BOOL);
                if (atom == null) return false;
                next = put(next, selected, atom);
                return commit(next, selected + suffixForNewAtom(atom));
            }
        }
    }

    private String suffixForNewAtom(Node atom) {
        // Atoms with a nested selector keep the newly inserted atom selected; its resource child is directly clickable.
        return "";
    }

    private Node atom(String type, Kind context) {
        switch (type) {
            case "true", "bool_true" -> { return new BoolLiteral(true); }
            case "false", "bool_false" -> { return new BoolLiteral(false); }
            case "number", "num", "integer" -> new NumberLiteral("0");
            case "has", "has_any", "has_resource", "count" -> { if (dialect == Dialect.SFM) return null; return new Count(CountKind.HAS_ANY, "", new SelectorLeaf("minecraft::item")); }
            case "tag_has", "taghas", "device_has", "device" -> { if (dialect == Dialect.SFM) return null; var c = new Count(CountKind.TAG_HAS, "storage", new SelectorLeaf("minecraft::item")); return c; }
            case "has_in", "hasin", "has_resource_in_tag" -> { if (dialect == Dialect.SFM) return null; return new Count(CountKind.HAS_IN, "storage", new SelectorLeaf("minecraft::item")); }
            case "sfm_compare", "sfmcompare", "compare_has" -> { if (dialect != Dialect.SFM || context == Kind.SELECTOR) return null; return new SfmCompare(); }
            case "compare" -> { return context == Kind.SCALAR ? null : new Compare(new Hole(Kind.SCALAR), CompareOp.EQ, new Hole(Kind.SCALAR)); }
            default -> { return null; }
        }
        return null;
    }

    /** Pure legality check for click/drag palette targets; mirrors applyPalette and never mutates the draft. */
    public boolean canApplyPaletteTo(String path, String rawType) {
        if (rawType == null) return false;
        Node target = at(root, normalizePath(path));
        if (target == null) return false;
        String type = rawType.strip().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        boolean selectorType = Set.of("leaf", "resource", "selector_leaf", "group", "paren", "parentheses", "wrap", "union", "and_selector", "and_union", "difference", "diff", "subtract", "exclusions", "exclude", "exclusion_list").contains(type);
        if (target instanceof Hole hole) {
            if (hole.holeKind == Kind.SELECTOR) return selectorType;
            if (type.equals("compare")) return dialect == Dialect.NATIVE || hole.holeKind == Kind.SCALAR;
            if (Set.of("true", "bool_true", "false", "bool_false").contains(type)) return true;
            if (selectorType) return false;
            if (hole.holeKind == Kind.BOOL) {
                if (Set.of("or", "and", "not").contains(type)) return true;
                if (type.equals("number")) return true;
                if (type.equals("sfm_compare") || type.equals("sfmcompare") || type.equals("compare_has")) return dialect == Dialect.SFM;
                if (atom(type, Kind.BOOL) != null) return true;
                return false;
            }
            // Scalar hole: numeric/count atoms and native compare only.
            if (type.equals("number")) return true;
            if (dialect == Dialect.NATIVE && atom(type, Kind.SCALAR) != null) return true;
            return false;
        }
        if (target.isSelector()) {
            if (!selectorType) return false;
            if (type.equals("leaf") || type.equals("resource") || type.equals("selector_leaf")) return true;
            if (target instanceof SelectorMany && !type.equals("exclusions") && !type.equals("exclude") && !type.equals("exclusion_list")) return false;
            return true;
        }
        if (selectorType) return false;
        if (type.equals("not")) return isBoolean(target) || isScalar(target);
        if (type.equals("group") || type.equals("paren") || type.equals("parentheses") || type.equals("wrap") || type.equals("or") || type.equals("and")) return true;
        if (type.equals("compare")) return isScalar(target);
        return atom(type, Kind.BOOL) != null;
    }

    public boolean replaceSelected(String type) { return applyPalette(type); }
    public boolean insert(String type) { return applyPalette(type); }
    public boolean wrapSelected(String rawType) {
        Node cur = selected(); if (cur == null || cur instanceof Hole) return false;
        String type = rawType == null ? "" : rawType.strip().toLowerCase(Locale.ROOT);
        if (cur.isSelector()) {
            switch (type) {
                case "group", "paren", "parentheses", "wrap" -> { if (cur instanceof SelectorMany) return false; Node next = deepRoot(); next = put(next, selected, new SelectorGroup(cur.copy())); return commit(next, selected); }
                case "union", "and_selector", "and_union" -> { if (cur instanceof SelectorMany) return false; Node next = deepRoot(); next = put(next, selected, new SelectorUnion(cur.copy(), new Hole(Kind.SELECTOR))); return commit(next, selected + ".right"); }
                case "difference", "diff", "subtract" -> { if (cur instanceof SelectorMany) return false; Node next = deepRoot(); next = put(next, selected, new SelectorDifference(cur.copy(), new Hole(Kind.SELECTOR))); return commit(next, selected + ".right"); }
                case "exclusions", "exclude", "exclusion_list" -> {
                    if (cur instanceof SelectorMany) return false; Node next = deepRoot(); var many = new SelectorMany(); many.children.add(new Hole(Kind.SELECTOR));
                    next = put(next, selected, new SelectorDifference(cur.copy(), many)); return commit(next, selected + ".right.0");
                }
                default -> { return false; }
            }
        }
        switch (type) {
            case "not" -> { Node next = deepRoot(); next = put(next, selected, new BoolNot(cur.copy())); return commit(next, selected); }
            case "group", "paren", "parentheses", "wrap" -> { Node next = deepRoot(); next = put(next, selected, new BoolGroup(cur.copy())); return commit(next, selected); }
            case "and", "or" -> { Node next = deepRoot(); Node left = cur.copy(), hole = new Hole(Kind.BOOL); next = put(next, selected, type.equals("and") ? new BoolAnd(left, hole) : new BoolOr(left, hole)); return commit(next, selected + ".right"); }
            case "compare" -> { if (!isScalar(cur)) return false; Node next = deepRoot(); next = put(next, selected, new Compare(cur.copy(), CompareOp.EQ, new Hole(Kind.SCALAR))); return commit(next, selected + ".right"); }
            default -> { return false; }
        }
    }

    public boolean canUnwrap() {
        Node cur = selected(); if (cur == null) return false;
        if (cur instanceof BoolGroup || cur instanceof SelectorGroup) return true;
        return cur instanceof SelectorMany m && m.children.size() == 1;
    }

    public boolean unwrapSelected() {
        Node cur = selected(); if (cur == null) return false;
        Node child = null;
        if (cur instanceof BoolGroup g) child = g.child.copy();
        else if (cur instanceof SelectorGroup g) child = g.child.copy();
        else if (cur instanceof SelectorMany m && m.children.size() == 1) child = m.children.get(0).copy();
        if (child == null) return false;
        if (selected.equals("root")) {
            push(); root = child; selected = "root"; dirty = true; reindex(root); return true;
        }
        Node next = deepRoot(); next = put(next, selected, child); return commit(next, selected);
    }

    public boolean deleteSelected() {
        Node cur = selected(); if (cur == null || selected.equals("root")) return false;
        String p = selected;
        int dot = p.lastIndexOf('.'); String parentPath = p.substring(0, dot), key = p.substring(dot + 1);
        Node parent = at(root, parentPath);
        Node next = deepRoot();
        if (parent instanceof SelectorMany many) {
            int index;
            try { index = Integer.parseInt(key); } catch (NumberFormatException e) { return false; }
            if (index < 0 || index >= many.children.size()) return false;
            SelectorMany target = (SelectorMany) at(next, parentPath);
            if (target.children.size() > 1) {
                target.children.remove(index);
                return commit(next, parentPath + "." + Math.min(index, target.children.size() - 1));
            }
            next = put(next, parentPath + "." + index, new Hole(Kind.SELECTOR));
            return commit(next, parentPath + "." + index);
        }
        Kind replacementKind;
        if (parent instanceof BoolAnd || parent instanceof BoolOr) replacementKind = Kind.BOOL;
        else if (parent instanceof BoolNot || parent instanceof BoolGroup) replacementKind = Kind.BOOL;
        else if (parent instanceof Compare) replacementKind = Kind.SCALAR;
        else if (parent instanceof Count || parent instanceof SfmCompare) replacementKind = Kind.SELECTOR;
        else if (parent instanceof SelectorUnion || parent instanceof SelectorDifference) replacementKind = Kind.SELECTOR;
        else if (parent instanceof SelectorGroup) replacementKind = Kind.SELECTOR;
        else return false;
        next = put(next, p, new Hole(replacementKind));
        return commit(next, p);
    }

    public boolean addExclusion() {
        Node cur = selected(); if (cur == null) return false;
        Node next = deepRoot();
        if (cur instanceof SelectorMany many) {
            SelectorMany target = (SelectorMany) at(next, selected);
            target.children.add(new Hole(Kind.SELECTOR));
            return commit(next, selected + "." + (target.children.size() - 1));
        }
        Node parent = parentOf(root, selected);
        if (parent instanceof SelectorMany many) {
            String parentPath = parent.path;
            SelectorMany target = (SelectorMany) at(next, parentPath);
            target.children.add(new Hole(Kind.SELECTOR));
            return commit(next, parentPath + "." + (target.children.size() - 1));
        }
        if (cur.isSelector() && !(cur instanceof SelectorMany)) {
            var many = new SelectorMany(); many.children.add(new Hole(Kind.SELECTOR));
            next = put(next, selected, new SelectorDifference(cur.copy(), many));
            return commit(next, selected + ".right.0");
        }
        return false;
    }

    /** A tree swap is a draft edit. Prevent cycles and type errors before offering a drop. */
    public boolean canSwap(String first, String second) {
        if (first == null || second == null || first.equals(second)
                || first.startsWith(second + ".") || second.startsWith(first + ".")) return false;
        Node a = at(root, first), b = at(root, second);
        if (a == null || b == null) return false;
        if (a.isSelector() || b.isSelector()) return a.isSelector() && b.isSelector();
        return acceptsOperand(first, b) && acceptsOperand(second, a);
    }

    private boolean acceptsOperand(String path, Node candidate) {
        Node parent = parentOf(root, path);
        if (parent == null) return false;
        return parent instanceof Compare ? isScalar(candidate) || candidate instanceof Hole h && h.holeKind == Kind.SCALAR
                : isBoolean(candidate);
    }

    public boolean swap(String first, String second) {
        if (!canSwap(first, second)) return false;
        Node next = deepRoot();
        Node a = at(next, first), b = at(next, second);
        if (!setAt(next, first, b.copy()) || !setAt(next, second, a)) return false;
        return commit(next, second);
    }

    public boolean moveSelected(int delta) {
        if (delta == 0) return false;
        Node parent = parentOf(root, selected); if (!(parent instanceof SelectorMany many)) return false;
        int index; try { index = Integer.parseInt(selected.substring(selected.lastIndexOf('.') + 1)); } catch (RuntimeException e) { return false; }
        int target = index + delta;
        if (target < 0 || target >= many.children.size()) return false;
        Node next = deepRoot();
        SelectorMany copy = (SelectorMany) at(next, parent.path);
        Node moved = copy.children.remove(index); copy.children.add(target, moved);
        return commit(next, parent.path + "." + target);
    }

    /* ---------------- Field edits / toggles ---------------- */

    public boolean setField(String path, String field, String value) {
        String p = normalizePath(path); Node current = at(root, p); if (current == null || current instanceof Hole) return false;
        String f = field == null ? "" : field.strip().toLowerCase(Locale.ROOT);
        String text = value == null ? "" : value.strip();
        Node next = deepRoot(); Node target = at(next, p);
        boolean changed = false;
        if (target instanceof SelectorLeaf leaf) {
            if (!f.isEmpty() && !f.equals("text") && !f.equals("value") && !f.equals("selector")) return false;
            if (text.isEmpty()) throw new InvalidExpression("Expected resource or resource type");
            SelectorLeaf parsed = parseLeaf(dialect, text);
            parsed.path = leaf.path; parsed.span = null;
            next = put(next, p, parsed); changed = true;
        } else if (target instanceof NumberLiteral number) {
            if (!f.equals("value") && !f.equals("number") && !f.equals("text") && !f.isEmpty()) return false;
            try { Long.parseLong(text); } catch (NumberFormatException e) { throw new InvalidExpression("Invalid expression: " + text); }
            number.raw = text; changed = true;
        } else if (target instanceof Count count) {
            if (!f.equals("tag") && !f.equals("devicetag") && !f.equals("device_tag") && !f.equals("value") && !f.isEmpty()) return false;
            if (count.countKind == CountKind.HAS_ANY) return false;
            validateTag(text);
            if (text.equals(count.deviceTag)) return false;
            count.deviceTag = text; changed = true;
        } else if (target instanceof SfmCompare cmp) {
            switch (f.isEmpty() ? "quantity" : f) {
                case "label", "tag", "devicetag", "device_tag" -> {
                    String raw = value == null ? "" : value.strip();
                    boolean quoted = raw.length() >= 2 && raw.startsWith("\"") && raw.endsWith("\"");
                    String label = quoted ? raw.substring(1, raw.length() - 1).replace("\\\"", "\"") : raw;
                    if (label.isEmpty()) throw new InvalidExpression("Missing SFM label");
                    if (!label.equals("source") && !label.equals("storage") && !FactoryTags.validName(label)) throw new InvalidExpression("Invalid or reserved SFM label: " + label);
                    if (label.equals(cmp.label) && quoted == cmp.labelQuoted) return false;
                    cmp.label = label; cmp.labelQuoted = quoted || !label.matches("[^\\s\"()#,<>=]+"); changed = true;
                }
                case "quantity", "qty", "value", "number" -> {
                    long parsed; try { parsed = Long.parseLong(text); } catch (NumberFormatException e) { throw new InvalidExpression("Expected nonnegative 64-bit quantity"); }
                    if (parsed < 0) throw new InvalidExpression("Expected nonnegative 64-bit quantity");
                    if (text.equals(cmp.quantity)) return false;
                    cmp.quantity = text; changed = true;
                }
                case "op", "comparison" -> {
                    var parsed = parseOp(text, true);
                    if (parsed.op == cmp.op && parsed.keyword == cmp.keywordStyle) return false;
                    cmp.op = parsed.op; cmp.keywordStyle = parsed.keyword; changed = true;
                }
                case "overall" -> {
                    boolean flag = parseBool(text);
                    if (flag == cmp.overall) return false;
                    cmp.overall = flag; changed = true;
                }
                default -> { return false; }
            }
        } else if (target instanceof Compare cmp) {
            switch (f.isEmpty() ? "op" : f) {
                case "op", "comparison" -> {
                    var parsed = parseOp(text, false);
                    if (parsed.op == cmp.op) return false;
                    cmp.op = parsed.op; changed = true;
                }
                default -> { return false; }
            }
        } else if (target instanceof BoolLiteral bool) {
            if (!f.equals("value") && !f.isEmpty()) return false;
            boolean flag = parseBool(text);
            if (flag == bool.value) return false;
            bool.value = flag; changed = true;
        } else return false;
        if (!changed) return false;
        push(); root = next; dirty = true; reindex(root); return true;
    }

    public boolean setSelectedText(String value) {
        Node cur = selected(); if (cur == null) return false;
        String field = switch (cur) {
            case SelectorLeaf ignored -> "text";
            case NumberLiteral ignored -> "value";
            case Count c -> c.countKind == CountKind.HAS_ANY ? "" : "tag";
            case SfmCompare ignored -> "quantity";
            case BoolLiteral ignored -> "value";
            default -> "";
        };
        if (field.isEmpty()) return false;
        return setField(selected, field, value);
    }

    public boolean cycleOperator() {
        Node cur = selected(); if (cur == null) return false;
        Node next = deepRoot(); Node target = at(next, selected);
        if (target instanceof Compare cmp) {
            var values = CompareOp.values(); cmp.op = values[(cmp.op.ordinal() + 1) % values.length];
        } else if (target instanceof SfmCompare cmp) {
            // Cycle through keyword forms first, then symbol forms, covering both legal SFM spellings.
            Object[][] forms = { {CompareOp.GT, true}, {CompareOp.LT, true}, {CompareOp.GE, true}, {CompareOp.LE, true}, {CompareOp.EQ, true},
                    {CompareOp.GT, false}, {CompareOp.LT, false}, {CompareOp.GE, false}, {CompareOp.LE, false}, {CompareOp.EQ, false} };
            int current = -1;
            for (int i = 0; i < forms.length; i++) if ((CompareOp) forms[i][0] == cmp.op && (Boolean) forms[i][1] == cmp.keywordStyle) current = i;
            int nextIndex = (current + 1) % forms.length;
            cmp.op = (CompareOp) forms[nextIndex][0]; cmp.keywordStyle = (Boolean) forms[nextIndex][1];
        } else return false;
        push(); root = next; dirty = true; reindex(root); return true;
    }

    public boolean toggleOverall() {
        Node cur = selected(); if (!(cur instanceof SfmCompare)) return false;
        Node next = deepRoot(); ((SfmCompare) at(next, selected)).overall = !((SfmCompare) cur).overall;
        push(); root = next; dirty = true; reindex(root); return true;
    }

    public boolean toggleBool() {
        Node cur = selected(); if (!(cur instanceof BoolLiteral)) return false;
        Node next = deepRoot(); ((BoolLiteral) at(next, selected)).value = !((BoolLiteral) cur).value;
        push(); root = next; dirty = true; reindex(root); return true;
    }

    private record ParsedOp(CompareOp op, boolean keyword) {}
    private static ParsedOp parseOp(String text, boolean sfm) {
        String t = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        switch (t) {
            case "<", "lt" -> { return new ParsedOp(CompareOp.LT, t.equals("lt")); }
            case ">", "gt" -> { return new ParsedOp(CompareOp.GT, t.equals("gt")); }
            case "<=", "le" -> { return new ParsedOp(CompareOp.LE, t.equals("le")); }
            case ">=", "ge" -> { return new ParsedOp(CompareOp.GE, t.equals("ge")); }
            case "=", "==", "eq" -> { return new ParsedOp(CompareOp.EQ, t.equals("eq")); }
            default -> throw new InvalidExpression("Invalid comparison");
        }
    }
    private static boolean parseBool(String text) {
        String t = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        if (t.equals("true")) return true;
        if (t.equals("false")) return false;
        throw new InvalidExpression("Expected true or false");
    }
    private static void validateTag(String tag) {
        if (tag == null || tag.isBlank()) throw new InvalidExpression("Missing machine tag");
        for (String part : tag.split("&", -1)) {
            String name = part.strip();
            if (name.isEmpty() || (!name.equals("source") && !name.equals("storage") && !name.matches("[\\p{L}_][\\p{L}\\p{N}_]*")))
                throw new InvalidExpression("Invalid machine tag: " + tag);
        }
    }

    private Node deepRoot() { Node copy = root.copy(); reindex(copy); return copy; }

    private Node put(Node tree, String path, Node replacement) {
        if (normalizePath(path).equals("root")) return replacement;
        if (!setAt(tree, path, replacement)) throw new InvalidExpression("Unknown expression path: " + path);
        return tree;
    }

    public static boolean leafAcceptsDrop(SelectorLeaf leaf) {
        return ConditionExpr.acceptsItemDrop(leaf.text, leaf.rawText);
    }

    /* ---------------- Read-only JSON state ---------------- */

    public String stateJson() {
        String emitted = emitOrNull(dialect, root);
        var b = new StringBuilder();
        b.append("{\"open\":true,\"dialect\":").append(json(dialect == Dialect.SFM ? "sfm" : "native"));
        b.append(",\"nodeId\":").append(json(nodeId)).append(",\"path\":").append(json(fieldPath));
        b.append(",\"selectedPath\":").append(json(selected)).append(",\"dirty\":").append(dirty);
        b.append(",\"canUndo\":").append(canUndo()).append(",\"canRedo\":").append(canRedo());
        b.append(",\"hasHoles\":").append(hasHoles()).append(",\"emitted\":").append(emitted == null ? "null" : json(emitted));
        b.append(",\"tree\":").append(jsonNode(root)).append("}");
        return b.toString();
    }

    private String jsonNode(Node node) {
        var b = new StringBuilder();
        b.append("{\"type\":").append(json(node.type())).append(",\"path\":").append(json(node.path)).append(",\"kind\":").append(json(node.kind().name().toLowerCase(Locale.ROOT)));
        if (node instanceof Hole h) b.append(",\"holeKind\":").append(json(h.holeKind.name().toLowerCase(Locale.ROOT)));
        else if (node instanceof BoolLiteral n) b.append(",\"value\":").append(n.value);
        else if (node instanceof NumberLiteral n) b.append(",\"value\":").append(json(n.raw));
        else if (node instanceof BoolOr n) b.append(",\"left\":").append(jsonNode(n.left)).append(",\"right\":").append(jsonNode(n.right));
        else if (node instanceof BoolAnd n) b.append(",\"left\":").append(jsonNode(n.left)).append(",\"right\":").append(jsonNode(n.right));
        else if (node instanceof BoolNot n) b.append(",\"child\":").append(jsonNode(n.child));
        else if (node instanceof BoolGroup n) b.append(",\"child\":").append(jsonNode(n.child));
        else if (node instanceof Compare n) b.append(",\"op\":").append(json(n.op.symbol)).append(",\"left\":").append(jsonNode(n.left)).append(",\"right\":").append(jsonNode(n.right));
        else if (node instanceof Count n) b.append(",\"countKind\":").append(json(n.type())).append(",\"deviceTag\":").append(json(n.deviceTag)).append(",\"resource\":").append(jsonNode(n.resource));
        else if (node instanceof SfmCompare n) {
            b.append(",\"overall\":").append(n.overall).append(",\"label\":").append(json(n.label)).append(",\"labelQuoted\":").append(n.labelQuoted);
            b.append(",\"op\":").append(json(n.keywordStyle ? n.op.keyword : n.op.symbol)).append(",\"opSymbol\":").append(json(n.op.symbol));
            b.append(",\"keywordStyle\":").append(n.keywordStyle).append(",\"quantity\":").append(json(n.quantity)).append(",\"resource\":").append(jsonNode(n.resource));
        } else if (node instanceof SelectorLeaf n) {
            String canonical; try { canonical = FactorySelector.parse(n.text).canonical(); } catch (RuntimeException e) { canonical = n.text; }
            b.append(",\"text\":").append(json(n.text)).append(",\"rawText\":").append(json(n.rawText)).append(",\"canonical\":").append(json(canonical));
            b.append(",\"acceptsItemDrop\":").append(leafAcceptsDrop(n)).append(",\"implicitDefault\":").append(n.implicitDefault);
            if (n.span != null) b.append(",\"spanStart\":").append(n.span.start()).append(",\"spanEnd\":").append(n.span.end());
        } else if (node instanceof SelectorUnion n) b.append(",\"left\":").append(jsonNode(n.left)).append(",\"right\":").append(jsonNode(n.right));
        else if (node instanceof SelectorDifference n) b.append(",\"left\":").append(jsonNode(n.left)).append(",\"right\":").append(jsonNode(n.right));
        else if (node instanceof SelectorGroup n) b.append(",\"child\":").append(jsonNode(n.child));
        else if (node instanceof SelectorMany n) {
            b.append(",\"children\":[");
            for (int i = 0; i < n.children.size(); i++) { if (i > 0) b.append(','); b.append(jsonNode(n.children.get(i))); }
            b.append(']');
        }
        b.append('}');
        return b.toString();
    }

    private static String json(String value) {
        if (value == null) return "null";
        var b = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> { if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c); }
            }
        }
        return b.append('"').toString();
    }
}
