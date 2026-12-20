package com.example.ae2lightoptimizer.client.visual;

import com.example.ae2lightoptimizer.factory.FactorySelector;
import com.example.ae2lightoptimizer.factory.FactoryTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import static com.example.ae2lightoptimizer.client.visual.VisualAst.Dialect;
import static com.example.ae2lightoptimizer.client.visual.VisualAst.Span;

/**
 * Structured condition and selector AST for the visual condition builder.
 * Leaf spans are offsets into the exact condition source slice, so a leaf-only edit can patch just those characters.
 */
public final class ConditionExpr {
    private ConditionExpr() {}

    public enum Kind { BOOL, SCALAR, SELECTOR }
    public enum CountKind { HAS_ANY, TAG_HAS, HAS_IN }
    public enum CompareOp {
        LT("<", "LT"), GT(">", "GT"), LE("<=", "LE"), GE(">=", "GE"), EQ("=", "EQ");
        public final String symbol, keyword;
        CompareOp(String symbol, String keyword) { this.symbol = symbol; this.keyword = keyword; }
    }

    public static abstract class Node {
        public String path = "root";
        public abstract Node copy();
        public abstract String type();
        public abstract Kind kind();
        public boolean isSelector() { return kind() == Kind.SELECTOR; }
    }

    public static final class Hole extends Node {
        public final Kind holeKind;
        public Hole(Kind holeKind) { this.holeKind = holeKind; }
        @Override public Node copy() { var c = new Hole(holeKind); c.path = path; return c; }
        @Override public String type() { return "hole"; }
        @Override public Kind kind() { return holeKind; }
    }

    public static final class BoolLiteral extends Node {
        public boolean value;
        public BoolLiteral(boolean value) { this.value = value; }
        @Override public Node copy() { var c = new BoolLiteral(value); c.path = path; return c; }
        @Override public String type() { return "bool"; }
        @Override public Kind kind() { return Kind.SCALAR; }
    }

    public static final class NumberLiteral extends Node {
        public String raw;
        public NumberLiteral(String raw) { this.raw = raw; }
        @Override public Node copy() { var c = new NumberLiteral(raw); c.path = path; return c; }
        @Override public String type() { return "number"; }
        @Override public Kind kind() { return Kind.SCALAR; }
    }

    public static final class BoolOr extends Node {
        public Node left, right;
        public BoolOr(Node left, Node right) { this.left = left; this.right = right; }
        @Override public Node copy() { var c = new BoolOr(left.copy(), right.copy()); c.path = path; return c; }
        @Override public String type() { return "or"; }
        @Override public Kind kind() { return Kind.BOOL; }
    }

    public static final class BoolAnd extends Node {
        public Node left, right;
        public BoolAnd(Node left, Node right) { this.left = left; this.right = right; }
        @Override public Node copy() { var c = new BoolAnd(left.copy(), right.copy()); c.path = path; return c; }
        @Override public String type() { return "and"; }
        @Override public Kind kind() { return Kind.BOOL; }
    }

    public static final class BoolNot extends Node {
        public Node child;
        public BoolNot(Node child) { this.child = child; }
        @Override public Node copy() { var c = new BoolNot(child.copy()); c.path = path; return c; }
        @Override public String type() { return "not"; }
        @Override public Kind kind() { return Kind.BOOL; }
    }

    public static final class BoolGroup extends Node {
        public Node child;
        public BoolGroup(Node child) { this.child = child; }
        @Override public Node copy() { var c = new BoolGroup(child.copy()); c.path = path; return c; }
        @Override public String type() { return "group"; }
        @Override public Kind kind() { return Kind.BOOL; }
    }

    public static final class Compare extends Node {
        public Node left, right;
        public CompareOp op;
        public Compare(Node left, CompareOp op, Node right) { this.left = left; this.op = op; this.right = right; }
        @Override public Node copy() { var c = new Compare(left.copy(), op, right.copy()); c.path = path; return c; }
        @Override public String type() { return "compare"; }
        @Override public Kind kind() { return Kind.BOOL; }
    }

    public static final class Count extends Node {
        public CountKind countKind;
        public String deviceTag = "";
        /** SelectorExpr or Hole(SELECTOR). */
        public Node resource;
        public Count(CountKind countKind, String deviceTag, Node resource) { this.countKind = countKind; this.deviceTag = deviceTag == null ? "" : deviceTag; this.resource = resource; }
        @Override public Node copy() { var c = new Count(countKind, deviceTag, resource.copy()); c.path = path; return c; }
        @Override public String type() { return switch (countKind) { case HAS_ANY -> "has"; case TAG_HAS -> "tag_has"; case HAS_IN -> "has_in"; }; }
        @Override public Kind kind() { return Kind.SCALAR; }
    }

    public static final class SfmCompare extends Node {
        public boolean overall;
        public String label = "storage";
        public boolean labelQuoted;
        public CompareOp op = CompareOp.GE;
        public boolean keywordStyle = true;
        public String quantity = "0";
        /** SelectorExpr or Hole(SELECTOR). */
        public Node resource;
        public SfmCompare() { resource = new SelectorLeaf("minecraft::item"); }
        @Override public Node copy() {
            var c = new SfmCompare(); c.overall = overall; c.label = label; c.labelQuoted = labelQuoted; c.op = op;
            c.keywordStyle = keywordStyle; c.quantity = quantity; c.resource = resource.copy(); c.path = path; return c;
        }
        @Override public String type() { return "sfm_compare"; }
        @Override public Kind kind() { return Kind.BOOL; }
    }

    /* ---------------- Selector nodes ---------------- */

    public static final class SelectorLeaf extends Node {
        /** Original source spelling when parsed; used for display and leaf-slot raw selector. */
        public String rawText;
        /** Canonical single-leaf text used for emission. */
        public String text;
        /** Offsets relative to the exact condition slice; zero-length marks an implicit SFM default item leaf. */
        public Span span;
        public boolean implicitDefault;
        public SelectorLeaf(String text) { this.text = text; this.rawText = text; }
        @Override public Node copy() {
            var c = new SelectorLeaf(text); c.rawText = rawText; c.span = span; c.implicitDefault = implicitDefault; c.path = path; return c;
        }
        @Override public String type() { return "leaf"; }
        @Override public Kind kind() { return Kind.SELECTOR; }
    }

    public static final class SelectorUnion extends Node {
        public Node left, right;
        public SelectorUnion(Node left, Node right) { this.left = left; this.right = right; }
        @Override public Node copy() { var c = new SelectorUnion(left.copy(), right.copy()); c.path = path; return c; }
        @Override public String type() { return "union"; }
        @Override public Kind kind() { return Kind.SELECTOR; }
    }

    public static final class SelectorDifference extends Node {
        public Node left, right;
        public SelectorDifference(Node left, Node right) { this.left = left; this.right = right; }
        @Override public Node copy() { var c = new SelectorDifference(left.copy(), right.copy()); c.path = path; return c; }
        @Override public String type() { return "difference"; }
        @Override public Kind kind() { return Kind.SELECTOR; }
    }

    public static final class SelectorMany extends Node {
        public final List<Node> children = new ArrayList<>();
        public SelectorMany() {}
        public SelectorMany(Node... nodes) { for (Node n : nodes) children.add(n); }
        @Override public Node copy() { var c = new SelectorMany(); for (Node n : children) c.children.add(n.copy()); c.path = path; return c; }
        @Override public String type() { return "exclusions"; }
        @Override public Kind kind() { return Kind.SELECTOR; }
    }

    public static final class SelectorGroup extends Node {
        public Node child;
        public SelectorGroup(Node child) { this.child = child; }
        @Override public Node copy() { var c = new SelectorGroup(child.copy()); c.path = path; return c; }
        @Override public String type() { return "selector_group"; }
        @Override public Kind kind() { return Kind.SELECTOR; }
    }

    public static final class InvalidExpression extends IllegalArgumentException {
        public InvalidExpression(String message) { super(message); }
    }

    /* ---------------- Paths and tree access ---------------- */

    public static void reindex(Node root) { reindex(root, "root"); }
    private static void reindex(Node node, String path) {
        if (node == null) return;
        node.path = path;
        if (node instanceof BoolOr n) { reindex(n.left, path + ".left"); reindex(n.right, path + ".right"); }
        else if (node instanceof BoolAnd n) { reindex(n.left, path + ".left"); reindex(n.right, path + ".right"); }
        else if (node instanceof BoolNot n) reindex(n.child, path + ".child");
        else if (node instanceof BoolGroup n) reindex(n.child, path + ".child");
        else if (node instanceof Compare n) { reindex(n.left, path + ".left"); reindex(n.right, path + ".right"); }
        else if (node instanceof Count n) reindex(n.resource, path + ".resource");
        else if (node instanceof SfmCompare n) reindex(n.resource, path + ".resource");
        else if (node instanceof SelectorUnion n) { reindex(n.left, path + ".left"); reindex(n.right, path + ".right"); }
        else if (node instanceof SelectorDifference n) { reindex(n.left, path + ".left"); reindex(n.right, path + ".right"); }
        else if (node instanceof SelectorGroup n) reindex(n.child, path + ".child");
        else if (node instanceof SelectorMany n) for (int i = 0; i < n.children.size(); i++) reindex(n.children.get(i), path + "." + i);
    }

    public static String normalizePath(String path) {
        if (path == null || path.isBlank() || path.equals("root")) return "root";
        String p = path.strip();
        return p.startsWith("root.") || p.equals("root") ? p : "root." + p;
    }

    public static Node at(Node root, String path) {
        String p = normalizePath(path);
        if (p.equals("root")) return root;
        Node current = root;
        for (String part : p.substring(5).split("\\.")) {
            if (current == null) return null;
            if (current instanceof BoolOr n) current = part.equals("left") ? n.left : part.equals("right") ? n.right : null;
            else if (current instanceof BoolAnd n) current = part.equals("left") ? n.left : part.equals("right") ? n.right : null;
            else if (current instanceof BoolNot n) current = part.equals("child") ? n.child : null;
            else if (current instanceof BoolGroup n) current = part.equals("child") ? n.child : null;
            else if (current instanceof Compare n) current = part.equals("left") ? n.left : part.equals("right") ? n.right : null;
            else if (current instanceof Count n) current = part.equals("resource") ? n.resource : null;
            else if (current instanceof SfmCompare n) current = part.equals("resource") ? n.resource : null;
            else if (current instanceof SelectorUnion n) current = part.equals("left") ? n.left : part.equals("right") ? n.right : null;
            else if (current instanceof SelectorDifference n) current = part.equals("left") ? n.left : part.equals("right") ? n.right : null;
            else if (current instanceof SelectorGroup n) current = part.equals("child") ? n.child : null;
            else if (current instanceof SelectorMany n) {
                try { int i = Integer.parseInt(part); current = i >= 0 && i < n.children.size() ? n.children.get(i) : null; }
                catch (NumberFormatException e) { current = null; }
            } else current = null;
        }
        return current;
    }

    public static Node parentOf(Node root, String path) {
        String p = normalizePath(path);
        if (p.equals("root")) return null;
        int dot = p.lastIndexOf('.');
        return at(root, p.substring(0, dot));
    }

    /** Replaces the node at path with replacement (deep ownership stays with the caller). */
    public static boolean setAt(Node root, String path, Node replacement) {
        String p = normalizePath(path);
        if (p.equals("root")) return false;
        int dot = p.lastIndexOf('.');
        Node parent = at(root, p.substring(0, dot));
        String key = p.substring(dot + 1);
        if (parent instanceof BoolOr n) { if (key.equals("left")) n.left = replacement; else if (key.equals("right")) n.right = replacement; else return false; }
        else if (parent instanceof BoolAnd n) { if (key.equals("left")) n.left = replacement; else if (key.equals("right")) n.right = replacement; else return false; }
        else if (parent instanceof BoolNot n) { if (key.equals("child")) n.child = replacement; else return false; }
        else if (parent instanceof BoolGroup n) { if (key.equals("child")) n.child = replacement; else return false; }
        else if (parent instanceof Compare n) { if (key.equals("left")) n.left = replacement; else if (key.equals("right")) n.right = replacement; else return false; }
        else if (parent instanceof Count n) { if (key.equals("resource")) n.resource = replacement; else return false; }
        else if (parent instanceof SfmCompare n) { if (key.equals("resource")) n.resource = replacement; else return false; }
        else if (parent instanceof SelectorUnion n) { if (key.equals("left")) n.left = replacement; else if (key.equals("right")) n.right = replacement; else return false; }
        else if (parent instanceof SelectorDifference n) { if (key.equals("left")) n.left = replacement; else if (key.equals("right")) n.right = replacement; else return false; }
        else if (parent instanceof SelectorGroup n) { if (key.equals("child")) n.child = replacement; else return false; }
        else if (parent instanceof SelectorMany n) {
            try { int i = Integer.parseInt(key); if (i >= 0 && i < n.children.size()) n.children.set(i, replacement); else return false; }
            catch (NumberFormatException e) { return false; }
        } else return false;
        reindex(root);
        return true;
    }

    public static boolean isSelectorNode(Node node) { return node != null && node.kind() == Kind.SELECTOR; }
    public static boolean isScalar(Node node) { return node instanceof BoolLiteral || node instanceof NumberLiteral || node instanceof Count; }
    public static boolean isBoolean(Node node) {
        if (node instanceof Hole h) return h.holeKind == Kind.BOOL;
        return node != null && node.kind() != Kind.SELECTOR && !(node instanceof SelectorLeaf);
    }
    public static boolean containsHole(Node node) {
        if (node == null) return false;
        if (node instanceof Hole) return true;
        if (node instanceof BoolOr n) return containsHole(n.left) || containsHole(n.right);
        if (node instanceof BoolAnd n) return containsHole(n.left) || containsHole(n.right);
        if (node instanceof BoolNot n) return containsHole(n.child);
        if (node instanceof BoolGroup n) return containsHole(n.child);
        if (node instanceof Compare n) return containsHole(n.left) || containsHole(n.right);
        if (node instanceof Count n) return containsHole(n.resource);
        if (node instanceof SfmCompare n) return containsHole(n.resource);
        if (node instanceof SelectorUnion n) return containsHole(n.left) || containsHole(n.right);
        if (node instanceof SelectorDifference n) return containsHole(n.left) || containsHole(n.right);
        if (node instanceof SelectorGroup n) return containsHole(n.child);
        if (node instanceof SelectorMany n) { for (Node c : n.children) if (containsHole(c)) return true; }
        return false;
    }

    /* ---------------- Parsing ---------------- */

    public static Node parse(Dialect dialect, String text) {
        if (text == null) throw new InvalidExpression("Missing condition");
        if (dialect == Dialect.SFM) return SfmConditionParser.parse(text);
        return NativeConditionParser.parse(text);
    }

    /** Parses one leaf's edited text. In SFM, shorthand is normalized exactly like SfmCompiler.resource. */
    public static SelectorLeaf parseLeaf(Dialect dialect, String raw) {
        String input = raw == null ? "" : raw.strip();
        if (input.isEmpty()) throw new InvalidExpression("Expected resource or resource type");
        if (dialect == Dialect.SFM) {
            Mapped mapped = sfmSelectorMapping(input);
            Node n = new SelectorParser(mapped, input, true, 0, input.length()).parseWhole();
            if (!(n instanceof SelectorLeaf leaf)) throw new InvalidExpression("Leaf field must be one selector operand");
            return leaf;
        }
        Node n = new SelectorParser(Mapped.direct(input, 0), input, false, 0, input.length()).parseWhole();
        if (!(n instanceof SelectorLeaf leaf)) throw new InvalidExpression("Leaf field must be one selector operand");
        return leaf;
    }

    private static final class Mapped {
        String text;
        int[] start, end; // per normalized character -> original offsets in condition slice
        static Mapped direct(String text, int base) {
            var m = new Mapped(); m.text = text; m.start = new int[text.length()]; m.end = new int[text.length()];
            for (int i = 0; i < text.length(); i++) { m.start[i] = base + i; m.end[i] = base + i + 1; }
            return m;
        }
        static Mapped range(String source, int start, int end) { return direct(source.substring(start, end), start); }
    }

    private static boolean isBaseChar(char c) {
        return "abcdefghijklmnopqrstuvwxyzPO0123456789_.*:/-?#".indexOf(c) >= 0;
    }

    /** Mirror of FactorySelector's recursive-descent selector grammar with source-span mapping. */
    private static final class SelectorParser {
        final Mapped mapped; final String text; final boolean sfm; final int limit; final String rawSource; final int rawBase;
        int cursor;
        SelectorParser(Mapped mapped, String rawSource, boolean sfm, int rawBase, int rawLimit) {
            this.mapped = mapped; this.text = mapped.text; this.sfm = sfm; this.rawSource = rawSource; this.rawBase = rawBase;
            this.limit = mapped.text.length();
        }
        void spaces() { while (cursor < limit && Character.isWhitespace(text.charAt(cursor))) cursor++; }
        InvalidExpression error(String message) { return new InvalidExpression(message + " at selector column " + (cursor + 1)); }
        Node parseWhole() {
            Node node = select(0); spaces(); if (cursor != limit) throw error("Unexpected selector suffix"); return node;
        }
        Node select(int depth) {
            if (depth > 32) throw error("Selector groups nest more than 32 levels");
            Node node = operand(depth);
            while (true) {
                int mark = cursor; spaces();
                if (cursor >= limit) { cursor = mark; return node; }
                char operator = text.charAt(cursor);
                if (operator != '&' && operator != '!') { cursor = mark; return node; }
                cursor++; spaces();
                Node right = operator == '&' ? operand(depth) : subtraction(depth);
                node = operator == '&' ? new SelectorUnion(node, right) : new SelectorDifference(node, right);
            }
        }
        Node subtraction(int depth) {
            if (cursor < limit && text.charAt(cursor) == '(') {
                cursor++;
                var list = new ArrayList<Node>(); list.add(select(depth + 1)); spaces();
                while (cursor < limit && text.charAt(cursor) == ',') { cursor++; list.add(select(depth + 1)); spaces(); }
                if (cursor >= limit || text.charAt(cursor) != ')') throw error("Missing closing exclusion parenthesis");
                cursor++;
                // Preserve the exclusion-list block even for one entry so !(a) keeps its original shape.
                var many = new SelectorMany(); many.children.addAll(list); return many;
            }
            return operand(depth);
        }
        Node operand(int depth) {
            spaces();
            if (cursor < limit && text.charAt(cursor) == '(') {
                cursor++;
                Node inner = select(depth + 1); spaces();
                if (cursor >= limit || text.charAt(cursor) != ')') throw error("Missing closing parenthesis");
                cursor++;
                // Keep explicit grouping as a selector block so the builder can unwrap it and emission retains it.
                return new SelectorGroup(inner);
            }
            int start = cursor;
            while (cursor < limit && isBaseChar(text.charAt(cursor))) cursor++;
            if (cursor == start) throw error("Expected resource or resource type");
            String base = text.substring(start, cursor);
            if ((base.contains("P") || base.contains("O")) && !base.equals("P") && !base.equals("O") && !base.matches("[PO][1-9][0-9]*"))
                throw error("Expected the recipe sets P and O or one material P1, P2, ... / output O1, O2, ...");
            if (base.contains(":::")) throw error("Invalid resource type separator");
            String canonical;
            try { canonical = FactorySelector.parse(base).canonical(); }
            catch (IllegalArgumentException e) { throw error(e.getMessage()); }
            var leaf = new SelectorLeaf(canonical);
            int mappedStart = Integer.MAX_VALUE, mappedEnd = -1;
            for (int i = start; i < cursor; i++) { mappedStart = Math.min(mappedStart, mapped.start[i]); mappedEnd = Math.max(mappedEnd, mapped.end[i]); }
            leaf.span = new Span(mappedStart, mappedEnd);
            leaf.rawText = rawSource.substring(rawBase + mappedStart, rawBase + mappedEnd);
            leaf.implicitDefault = leaf.span.start() == leaf.span.end();
            return leaf;
        }
    }

    private static int skipWs(String s, int i, int end) { while (i < end && Character.isWhitespace(s.charAt(i))) i++; return i; }
    private static int skipWsBack(String s, int start, int end) { while (end > start && Character.isWhitespace(s.charAt(end - 1))) end--; return end; }

    private static void validateDeviceTag(String tag) {
        if (tag == null || tag.isBlank()) throw new InvalidExpression("Missing machine tag");
        for (String part : tag.split("&", -1)) {
            String name = part.strip();
            if (name.isEmpty()) throw new InvalidExpression("Invalid machine tag expression: " + tag);
            if (!name.equals("source") && !name.equals("storage") && !name.matches("[\\p{L}_][\\p{L}\\p{N}_]*"))
                throw new InvalidExpression("Invalid or reserved name: " + name);
        }
    }

    private static final class NativeConditionParser {
        static Node parse(String s) { return expr(s, 0, s.length(), 0); }
        static Node expr(String s, int rawStart, int rawEnd, int depth) {
            if (depth > 64) throw new InvalidExpression("Boolean expression nests more than 64 levels");
            int lo = skipWs(s, rawStart, rawEnd), hi = skipWsBack(s, lo, rawEnd);
            if (lo >= hi) throw new InvalidExpression("Missing condition");
            for (String operator : new String[] { " or ", " and " }) {
                int split = logical(s, lo, hi, operator);
                if (split >= 0) {
                    Node left = expr(s, lo, split, depth + 1), right = expr(s, split + operator.length(), hi, depth + 1);
                    return operator.equals(" or ") ? new BoolOr(left, right) : new BoolAnd(left, right);
                }
            }
            if (s.startsWith("not ", lo)) return new BoolNot(expr(s, lo + 4, hi, depth + 1));
            if (s.charAt(lo) == '(' && enclosed(s, lo, hi)) return new BoolGroup(expr(s, lo + 1, hi - 1, depth + 1));
            String text = s.substring(lo, hi);
            var cmp = Pattern.compile("^(.+?)\\s*(<=|>=|<|>|=)\\s*(.+)$").matcher(text);
            if (cmp.matches()) {
                Node left = scalar(s, lo + cmp.start(1), lo + cmp.end(1));
                Node right = scalar(s, lo + cmp.start(3), lo + cmp.end(3));
                CompareOp op = switch (cmp.group(2)) { case "<" -> CompareOp.LT; case ">" -> CompareOp.GT; case "<=" -> CompareOp.LE; case ">=" -> CompareOp.GE; default -> CompareOp.EQ; };
                return new Compare(left, op, right);
            }
            return scalar(s, lo, hi);
        }
        static int logical(String s, int lo, int hi, String operator) {
            int depth = 0;
            for (int i = lo; i < hi; i++) {
                char c = s.charAt(i);
                if (c == '(') depth++;
                if (c == ')') depth--;
                if (depth == 0 && s.startsWith(operator, i) && i + operator.length() <= hi) return i;
            }
            return -1;
        }
        static boolean enclosed(String s, int lo, int hi) {
            int depth = 0;
            for (int i = lo; i < hi; i++) {
                char c = s.charAt(i);
                if (c == '(') depth++;
                if (c == ')' && --depth == 0) return i == hi - 1;
            }
            return false;
        }
        static Node scalar(String s, int rawStart, int rawEnd) {
            int lo = skipWs(s, rawStart, rawEnd), hi = skipWsBack(s, lo, rawEnd);
            if (lo >= hi) throw new InvalidExpression("Missing scalar");
            String text = s.substring(lo, hi);
            if (text.equals("true")) return new BoolLiteral(true);
            if (text.equals("false")) return new BoolLiteral(false);
            if (text.startsWith("has ")) {
                int restStart = skipWs(s, lo + 4, hi);
                String rest = s.substring(restStart, hi);
                if (rest.isEmpty()) throw new InvalidExpression("Invalid expression: " + text);
                int split = rest.lastIndexOf(" in ");
                if (split >= 0) {
                    String resourceText = rest.substring(0, split).strip();
                    String tag = rest.substring(split + 4).strip();
                    if (resourceText.isEmpty() || tag.isEmpty()) throw new InvalidExpression("Invalid expression: " + text);
                    validateDeviceTag(tag);
                    int resStart = restStart + (rest.length() - rest.stripLeading().length());
                    Mapped mapped = Mapped.range(s, resStart, resStart + resourceText.length());
                    Node resource = new SelectorParser(mapped, s, false, 0, mapped.text.length()).parseWhole();
                    return new Count(CountKind.HAS_IN, tag, resource);
                }
                Mapped mapped = Mapped.range(s, restStart, hi);
                Node resource = new SelectorParser(mapped, s, false, 0, mapped.text.length()).parseWhole();
                return new Count(CountKind.HAS_ANY, "", resource);
            }
            int count = text.lastIndexOf(" has ");
            if (count >= 0) {
                String tag = text.substring(0, count).strip();
                String rest = text.substring(count + 5);
                String resourceText = rest.strip();
                if (tag.isEmpty() || resourceText.isEmpty()) throw new InvalidExpression("Invalid expression: " + text);
                validateDeviceTag(tag);
                int restLead = rest.length() - rest.stripLeading().length();
                int resStart = lo + count + 5 + restLead;
                Mapped mapped = Mapped.range(s, resStart, resStart + resourceText.length());
                Node resource = new SelectorParser(mapped, s, false, 0, mapped.text.length()).parseWhole();
                return new Count(CountKind.TAG_HAS, tag, resource);
            }
            try { Long.parseLong(text); } catch (NumberFormatException e) { throw new InvalidExpression("Invalid expression: " + text); }
            return new NumberLiteral(text);
        }
    }

    private static Mapped sfmSelectorMapping(String input) {
        String id = input.strip();
        String normalized;
        if (id.equals("*")) normalized = "minecraft::item";
        else if (id.startsWith("item:")) normalized = "minecraft::item/" + id.substring(5);
        else if (id.startsWith("fluid:")) normalized = "minecraft::fluid/" + id.substring(6);
        else if (id.equals("fe::") || id.equals("forge_energy::")) normalized = "neoforge::fe";
        else if (id.endsWith("::")) throw new InvalidExpression("Unsupported SFM resource type: " + id);
        else if (!id.contains(":") && !id.startsWith("P") && !id.startsWith("O")) normalized = "minecraft:" + id;
        else normalized = id;
        var m = new Mapped(); m.text = normalized; m.start = new int[normalized.length()]; m.end = new int[normalized.length()];
        for (int i = 0; i < normalized.length(); i++) { m.start[i] = 0; m.end[i] = id.length(); }
        return m;
    }

    private static final class SfmConditionParser {
        static Node parse(String source) { var tokens = lex(source); if (tokens.isEmpty()) throw new InvalidExpression("Missing condition"); return expr(tokens, source, 0, tokens.size(), 0); }
        static Node expr(List<SfmToken> tokens, String source, int from, int to, int depth) {
            if (depth > 64) throw new InvalidExpression("SFM condition nests more than 64 levels");
            if (from >= to) throw new InvalidExpression("Missing condition");
            for (String operator : new String[] { "or", "and" }) {
                int nest = 0;
                for (int i = from; i < to; i++) {
                    SfmToken t = tokens.get(i);
                    if (t.is("(")) nest++;
                    if (t.is(")")) nest--;
                    if (nest == 0 && t.is(operator)) {
                        Node left = expr(tokens, source, from, i, depth + 1), right = expr(tokens, source, i + 1, to, depth + 1);
                        return operator.equals("or") ? new BoolOr(left, right) : new BoolAnd(left, right);
                    }
                }
            }
            SfmToken first = tokens.get(from);
            if (first.is("not")) return new BoolNot(expr(tokens, source, from + 1, to, depth + 1));
            if (first.is("(") && tokens.get(to - 1).is(")")) return new BoolGroup(expr(tokens, source, from + 1, to - 1, depth + 1));
            if (to - from == 1 && (first.is("true") || first.is("false"))) return new BoolLiteral(first.text.equalsIgnoreCase("true"));
            int begin = first.is("overall") ? 1 : 0;
            if (to - from < begin + 4 || !tokens.get(from + begin + 1).is("has"))
                throw new InvalidExpression("Unsupported SFM condition; expected label HAS comparison quantity resource");
            SfmToken labelToken = tokens.get(from + begin);
            String label = labelToken.text;
            if (!label.equals("source") && !label.equals("storage") && !FactoryTags.validName(label))
                throw new InvalidExpression("Invalid or reserved SFM label: " + label);
            SfmToken opToken = tokens.get(from + begin + 2);
            String opText = opToken.text.toLowerCase(Locale.ROOT);
            CompareOp op; boolean keyword;
            switch (opText) {
                case "gt", ">" -> { op = CompareOp.GT; keyword = opText.equals("gt"); }
                case "lt", "<" -> { op = CompareOp.LT; keyword = opText.equals("lt"); }
                case "ge", ">=" -> { op = CompareOp.GE; keyword = opText.equals("ge"); }
                case "le", "<=" -> { op = CompareOp.LE; keyword = opText.equals("le"); }
                case "eq", "=" -> { op = CompareOp.EQ; keyword = opText.equals("eq"); }
                default -> throw new InvalidExpression("Unsupported SFM comparison");
            }
            SfmToken quantity = tokens.get(from + begin + 3);
            long value;
            try { value = Long.parseLong(quantity.text); } catch (NumberFormatException e) { throw new InvalidExpression("Expected nonnegative 64-bit quantity"); }
            if (value < 0) throw new InvalidExpression("Expected nonnegative 64-bit quantity");
            var node = new SfmCompare();
            node.overall = begin == 1; node.label = label; node.labelQuoted = labelToken.quoted; node.op = op; node.keywordStyle = keyword;
            node.quantity = quantity.text;
            int resFrom = from + begin + 4;
            if (resFrom >= to) {
                var leaf = new SelectorLeaf("minecraft::item"); leaf.rawText = ""; leaf.implicitDefault = true;
                leaf.span = new Span(quantity.end, quantity.end);
                node.resource = leaf;
            } else {
                node.resource = sfmSelector(tokens.subList(resFrom, to), source);
            }
            return node;
        }

        static Node sfmSelector(List<SfmToken> resourceTokens, String source) {
            var texts = new ArrayList<String>();
            for (SfmToken t : resourceTokens) texts.add(t.raw);
            String joined = String.join(" ", texts);
            // Normalize as one SFM resource clause; keep original token whitespace out of the selector grammar.
            var builder = new StringBuilder();
            var charStart = new ArrayList<Integer>(); var charEnd = new ArrayList<Integer>();
            for (SfmToken t : resourceTokens) for (int i = 0; i < t.text.length(); i++) {
                builder.append(t.text.charAt(i));
                // Unquoted tokens map character-for-character so leaf spans are exact inside a multi-leaf token such as A&B!C.
                charStart.add(t.quoted ? t.start : t.start + i);
                charEnd.add(t.quoted ? t.end : t.start + i + 1);
            }
            String id = builder.toString();
            String normalized; int[] starts, ends;
            int n = id.length();
            var shift = new int[n]; // normalized prefix insertion count before original char
            for (int i = 0; i < n; i++) shift[i] = 0;
            if (id.equals("*")) {
                normalized = "minecraft::item"; starts = new int[normalized.length()]; ends = new int[normalized.length()];
                for (int i = 0; i < normalized.length(); i++) { starts[i] = charStart.get(0); ends[i] = charEnd.get(n - 1); }
            } else if (id.startsWith("item:") || id.startsWith("fluid:")) {
                String prefix = id.startsWith("item:") ? "minecraft::item/" : "minecraft::fluid/";
                int skip = id.startsWith("item:") ? 5 : 6;
                normalized = prefix + id.substring(skip);
                starts = new int[normalized.length()]; ends = new int[normalized.length()];
                for (int i = 0; i < prefix.length(); i++) { starts[i] = charStart.get(0); ends[i] = charEnd.get(skip - 1); }
                for (int i = skip; i < n; i++) { starts[prefix.length() + i - skip] = charStart.get(i); ends[prefix.length() + i - skip] = charEnd.get(i); }
            } else if (id.equals("fe::") || id.equals("forge_energy::")) {
                normalized = "neoforge::fe"; starts = new int[normalized.length()]; ends = new int[normalized.length()];
                for (int i = 0; i < normalized.length(); i++) { starts[i] = charStart.get(0); ends[i] = charEnd.get(n - 1); }
            } else if (id.endsWith("::")) {
                throw new InvalidExpression("Unsupported SFM resource type: " + id);
            } else if (!id.contains(":") && !id.startsWith("P") && !id.startsWith("O")) {
                String prefix = "minecraft:";
                normalized = prefix + id; starts = new int[normalized.length()]; ends = new int[normalized.length()];
                for (int i = 0; i < prefix.length(); i++) { starts[i] = charStart.get(0); ends[i] = charEnd.get(0); }
                for (int i = 0; i < n; i++) { starts[prefix.length() + i] = charStart.get(i); ends[prefix.length() + i] = charEnd.get(i); }
            } else {
                normalized = id; starts = new int[n]; ends = new int[n];
                for (int i = 0; i < n; i++) { starts[i] = charStart.get(i); ends[i] = charEnd.get(i); }
            }
            var mapped = new Mapped(); mapped.text = normalized; mapped.start = starts; mapped.end = ends;
            return new SelectorParser(mapped, source, true, 0, source.length()).parseWhole();
        }

        static List<SfmToken> lex(String source) {
            var result = new ArrayList<SfmToken>();
            int line = 1;
            for (int p = 0; p < source.length();) {
                char ch = source.charAt(p);
                if (Character.isWhitespace(ch)) { if (ch == '\n') line++; p++; continue; }
                if (ch == '-' && p + 1 < source.length() && source.charAt(p + 1) == '-') { while (p < source.length() && source.charAt(p) != '\n') p++; continue; }
                int startLine = line, start = p;
                if (ch == '"') {
                    var value = new StringBuilder(); p++; boolean closed = false;
                    while (p < source.length()) {
                        char current = source.charAt(p++);
                        if (current == '"') { closed = true; break; }
                        if (current == '\\' && p < source.length() && source.charAt(p) == '"') current = source.charAt(p++);
                        if (current == '\n') line++;
                        value.append(current);
                    }
                    if (!closed) throw new InvalidExpression("Unclosed SFM string");
                    var t = new SfmToken(value.toString(), true, start, p); t.line = startLine; result.add(t);
                } else if (",()!+<>=#".indexOf(ch) >= 0) {
                    String token = String.valueOf(ch); p++;
                    if ((ch == '<' || ch == '>') && p < source.length() && source.charAt(p) == '=') { token += '='; p++; }
                    var t = new SfmToken(token, false, start, p); t.line = startLine; result.add(t);
                } else {
                    int begin = p;
                    while (p < source.length() && !Character.isWhitespace(source.charAt(p)) && ",()!+<>=#\"".indexOf(source.charAt(p)) < 0
                            && !(source.charAt(p) == '-' && p + 1 < source.length() && source.charAt(p + 1) == '-')) p++;
                    if (p == begin) throw new InvalidExpression("Unexpected SFM character");
                    var t = new SfmToken(source.substring(begin, p), false, begin, p); t.line = startLine; result.add(t);
                }
            }
            return result;
        }
    }

    private static final class SfmToken {
        final String text, raw; final boolean quoted; final int start, end; int line;
        SfmToken(String text, boolean quoted, int start, int end) { this.text = text; this.quoted = quoted; this.start = start; this.end = end; this.raw = text; }
        boolean is(String keyword) { return !quoted && text.equalsIgnoreCase(keyword); }
    }

    /* ---------------- Rendering ---------------- */

    public static String emit(Dialect dialect, Node root) {
        if (root == null || containsHole(root)) throw new InvalidExpression("Expression has an empty block slot");
        return render(root, dialect, 0, false);
    }

    public static String emitOrNull(Dialect dialect, Node root) {
        try { return emit(dialect, root); } catch (RuntimeException e) { return null; }
    }

    private static String render(Node node, Dialect dialect, int parentPrec, boolean rightSide) {
        String text; int prec;
        if (node instanceof Hole) throw new InvalidExpression("Expression has an empty block slot");
        else if (node instanceof BoolLiteral b) { text = b.value ? "true" : "false"; prec = 5; }
        else if (node instanceof NumberLiteral n) { text = n.raw; prec = 5; }
        else if (node instanceof BoolOr n) {
            prec = 1; String left = renderChild(n.left, dialect, prec, false), right = renderChild(n.right, dialect, prec, true);
            text = left + " or " + right;
        } else if (node instanceof BoolAnd n) {
            prec = 2; String left = renderChild(n.left, dialect, prec, false), right = renderChild(n.right, dialect, prec, true);
            text = left + " and " + right;
        } else if (node instanceof BoolNot n) {
            prec = 3; Node child = n.child; String inner = render(child, dialect, 0, false);
            int childPrec = precedence(child);
            text = childPrec < prec ? "not (" + inner + ")" : "not " + inner;
        } else if (node instanceof BoolGroup n) { text = "(" + render(n.child, dialect, 0, false) + ")"; prec = 5; }
        else if (node instanceof Compare n) {
            // Scalar operands are never parenthesized: FactoryExpression's "tag has resource" grammar rejects "(tag has ...)".
            prec = 4; text = render(n.left, dialect, 0, false) + " " + n.op.symbol + " " + render(n.right, dialect, 0, false);
        } else if (node instanceof SfmCompare n) {
            if (dialect != Dialect.SFM) throw new InvalidExpression("SFM comparison requires SFM mode");
            prec = 4;
            String label = n.labelQuoted || needsQuotedLabel(n.label) ? quotedSfm(n.label) : n.label;
            String res = renderSelector(n.resource, false);
            text = (n.overall ? "overall " : "") + label + " HAS " + (n.keywordStyle ? n.op.keyword : n.op.symbol) + " " + n.quantity + " " + res;
        } else if (node instanceof Count n) {
            prec = 4; String res = renderSelector(n.resource, false);
            text = switch (n.countKind) {
                case HAS_ANY -> "has " + res;
                case TAG_HAS -> n.deviceTag.strip() + " has " + res;
                case HAS_IN -> "has " + res + " in " + n.deviceTag.strip();
            };
        } else if (node instanceof SelectorLeaf || node instanceof SelectorUnion || node instanceof SelectorDifference || node instanceof SelectorMany || node instanceof SelectorGroup) {
            text = renderSelector(node, false); prec = 4;
        } else throw new InvalidExpression("Unsupported expression node");
        if (prec < parentPrec) return "(" + text + ")";
        // FactoryExpression splits or/and at the first top-level occurrence (right associative). Parenthesize right children
        // only when needed to preserve grouping that cannot be represented by precedence alone.
        return text;
    }

    private static int precedence(Node node) {
        if (node instanceof BoolOr) return 1;
        if (node instanceof BoolAnd) return 2;
        if (node instanceof BoolNot) return 3;
        return 5;
    }

    private static String renderChild(Node child, Dialect dialect, int parentPrec, boolean right) {
        String text = render(child, dialect, 0, right);
        int cp = precedence(child);
        if (cp < parentPrec) return "(" + text + ")";
        // Parenthesize right nested same-precedence grouping when it differs from the split-at-first parse tree;
        // left children need parentheses too because the evaluator splits at the first top-level operator.
        if (right && cp == parentPrec) return "(" + text + ")";
        if (!right && cp == parentPrec) return "(" + text + ")";
        return text;
    }

    private static boolean needsQuotedLabel(String label) {
        if (label == null || label.isEmpty()) return true;
        for (int i = 0; i < label.length(); i++) {
            char c = label.charAt(i);
            if (Character.isWhitespace(c) || c == '"' || c == '-' || c == '(' || c == ')' || c == ',' || c == '#' || c == '<' || c == '>' || c == '=') return true;
        }
        return false;
    }

    private static String quotedSfm(String value) {
        return "\"" + (value == null ? "" : value).replace("\"", "\\\"") + "\"";
    }

    public static String renderSelector(Node node, boolean rightSide) {
        String bare;
        if (node instanceof Hole) throw new InvalidExpression("Selector slot is empty");
        if (node instanceof SelectorLeaf leaf) bare = leaf.text;
        else if (node instanceof SelectorUnion u) bare = renderSelector(u.left, false) + "&" + renderSelector(u.right, true);
        else if (node instanceof SelectorDifference d) bare = renderSelector(d.left, false) + "!" + renderSelector(d.right, true);
        else if (node instanceof SelectorGroup g) bare = "(" + renderSelector(g.child, false) + ")";
        else if (node instanceof SelectorMany m) {
            var parts = new ArrayList<String>();
            for (Node child : m.children) parts.add(renderSelector(child, false));
            bare = "(" + String.join(",", parts) + ")";
        } else if (node instanceof Hole) bare = "?";
        else throw new InvalidExpression("Expected resource selector");
        if (rightSide && !(node instanceof SelectorLeaf || node instanceof SelectorMany || node instanceof SelectorGroup)) return "(" + bare + ")";
        return bare;
    }

    /** Pure copy of the JEI drop legality rule: parseable, non-recipe, item-compatible, one leaf only. */
    public static boolean acceptsItemDrop(String canonical, String raw) {
        String key = canonical == null ? "" : canonical.strip();
        if (key.isEmpty()) return true;
        FactorySelector selector;
        try { selector = FactorySelector.parse(key); }
        catch (IllegalArgumentException e) { return false; }
        if (selector.usesRecipeSets() || !selector.parameters().isEmpty()) return false;
        if (!hasItemTypedOperand(key)) return false;
        if (hasCompositeOperator(key)) return false;
        return raw == null || !hasCompositeOperator(raw.strip());
    }
    private static boolean hasCompositeOperator(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '&' || c == '!' || c == '(' || c == ')' || c == ',') return true;
        }
        return false;
    }
    private static boolean hasItemTypedOperand(String canonical) {
        for (String token : canonical.split("[&!(),\\s]+")) {
            if (token.isEmpty()) continue;
            if (token.startsWith("#")) return true;
            int separator = token.indexOf("::");
            if (separator < 0) return true;
            int slash = token.indexOf('/', separator + 2);
            String type = slash < 0 ? token : token.substring(0, slash);
            if (type.equals("minecraft::item")) return true;
        }
        return false;
    }

    /** Real FactorySelector canonical form for the selector subtree, used by registry families and picker. */
    public static String canonicalSelector(Node node) {
        String text = renderSelector(node, false);
        try { return FactorySelector.parse(text).canonical(); }
        catch (IllegalArgumentException e) { throw new InvalidExpression(e.getMessage()); }
    }
}
