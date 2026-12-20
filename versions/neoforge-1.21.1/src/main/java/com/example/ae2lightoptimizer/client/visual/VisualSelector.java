package com.example.ae2lightoptimizer.client.visual;

import com.example.ae2lightoptimizer.factory.FactorySelector;
import java.util.ArrayList;
import java.util.List;

/**
 * Classifies a resource selector without touching Minecraft registries. The shape walk mirrors the
 * shared FactorySelector grammar; parsing through FactorySelector remains the validity authority.
 */
public final class VisualSelector {
    public static final int ALL_INPUTS = Integer.MAX_VALUE;
    public static final int ALL_OUTPUTS = Integer.MIN_VALUE;
    private static final String BASE_CHARS = "abcdefghijklmnopqrstuvwxyzPO0123456789_.*:/-?#";

    public record Leaf(String base, String type, String resource, int parameter, boolean tag, boolean set) {}

    public static final class Info {
        public final boolean valid;
        public final boolean empty;
        public final boolean compound;
        public final boolean usesParameters;
        public final boolean usesRecipeSets;
        public final boolean nonItem;
        public final boolean singleLeaf;
        public final String literalItem;
        public final String canonical;
        public final String error;
        public final List<Leaf> leaves;

        Info(boolean valid, boolean empty, boolean compound, boolean usesParameters, boolean usesRecipeSets,
                boolean nonItem, boolean singleLeaf, String literalItem, String canonical, String error, List<Leaf> leaves) {
            this.valid = valid; this.empty = empty; this.compound = compound; this.usesParameters = usesParameters;
            this.usesRecipeSets = usesRecipeSets; this.nonItem = nonItem; this.singleLeaf = singleLeaf;
            this.literalItem = literalItem; this.canonical = canonical; this.error = error; this.leaves = List.copyOf(leaves);
        }

        /** Empty selectors accept a drop; so do single-leaf item-compatible selectors. */
        public boolean acceptsItemDrop() {
            return empty || valid && singleLeaf && !compound && !usesParameters && !nonItem;
        }
    }

    private VisualSelector() {}

    public static Info analyze(String text) {
        String trimmed = text == null ? "" : text.trim();
        if (trimmed.isEmpty()) return new Info(true, true, false, false, false, false, false, null, "", null, List.of());
        String canonical;
        try { canonical = FactorySelector.parse(trimmed).canonical(); }
        catch (RuntimeException e) { return new Info(false, false, false, false, false, false, false, null, "", e.getMessage(), List.of()); }
        try {
            var parser = new ShapeParser(trimmed);
            Object root = parser.select(0);
            parser.spaces();
            if (parser.cursor != trimmed.length()) throw new IllegalArgumentException("Unexpected selector suffix");
            boolean compound = !(root instanceof Leaf) || parser.grouped;
            var leaves = new ArrayList<Leaf>();
            collect(root, leaves);
            boolean parameters = false, sets = false, nonItem = false;
            for (Leaf leaf : leaves) {
                if (leaf.parameter() != 0 || leaf.set()) { parameters = true; sets |= leaf.set(); }
                if (!leaf.tag() && leaf.parameter() == 0 && !leaf.set()
                        && !leaf.type().isEmpty() && !leaf.type().equals("minecraft::item")) nonItem = true;
            }
            boolean single = root instanceof Leaf;
            String literal = null;
            if (single) {
                Leaf leaf = leaves.get(0);
                if (!leaf.tag() && leaf.parameter() == 0 && !leaf.set()
                        && (leaf.type().isEmpty() || leaf.type().equals("minecraft::item"))
                        && leaf.resource().indexOf('*') < 0 && leaf.resource().indexOf('?') < 0
                        && leaf.resource().indexOf(':') > 0) literal = leaf.resource();
            }
            return new Info(true, false, compound, parameters, sets, nonItem, single, literal, canonical, null, leaves);
        } catch (RuntimeException e) {
            return new Info(false, false, false, false, false, false, false, null, canonical, e.getMessage(), List.of());
        }
    }

    private static void collect(Object node, List<Leaf> leaves) {
        if (node instanceof Leaf leaf) { leaves.add(leaf); return; }
        if (node instanceof Pair pair) { collect(pair.left(), leaves); collect(pair.right(), leaves); return; }
        if (node instanceof NodeList list) for (Object child : list.children) collect(child, leaves);
    }

    private record NodeList(List<Object> children) {}
    private record Pair(Object left, Object right) {}

    private static Leaf member(String base) {
        if (base.startsWith("#")) {
            int colon = base.indexOf(':', 1);
            if (colon < 2 || colon == base.length() - 1) throw new IllegalArgumentException("Item tag selector must be written as #namespace:path: " + base);
            return new Leaf(base, "", base.substring(1), 0, true, false);
        }
        int parameter = 0;
        boolean set = false;
        if (base.equals("P") || base.equals("O")) {
            parameter = base.equals("P") ? ALL_INPUTS : ALL_OUTPUTS;
            set = true;
        } else if (base.startsWith("P") || base.startsWith("O")) {
            int parsed;
            try { parsed = Integer.parseInt(base.substring(1)); } catch (NumberFormatException e) { throw new IllegalArgumentException("Invalid recipe parameter: " + base); }
            if (parsed < 1 || base.charAt(1) == '0') throw new IllegalArgumentException("Recipe parameters start at P1 or O1");
            parameter = base.charAt(0) == 'O' ? -parsed : parsed;
        }
        if (set) return new Leaf(base, "", base, parameter, false, true);
        int separator = base.indexOf("::");
        if (separator < 0) return new Leaf(base, "", base, parameter, false, false);
        int slash = base.indexOf('/', separator + 2);
        String type = slash < 0 ? base : base.substring(0, slash);
        String id = slash < 0 ? "*" : base.substring(slash + 1);
        return new Leaf(base, type, id, parameter, false, false);
    }

    private static final class ShapeParser {
        final String text; int cursor; boolean grouped;
        ShapeParser(String text) { this.text = text; }
        void spaces() { while (cursor < text.length() && Character.isWhitespace(text.charAt(cursor))) cursor++; }

        Object select(int depth) {
            if (depth > 32) throw new IllegalArgumentException("Selector groups nest more than 32 levels");
            Object node = operand(depth);
            while (true) {
                int mark = cursor;
                spaces();
                if (cursor >= text.length()) { cursor = mark; return node; }
                char operator = text.charAt(cursor);
                if (operator != '&' && operator != '!') { cursor = mark; return node; }
                cursor++;
                spaces();
                Object right = operator == '&' ? operand(depth) : subtraction(depth);
                node = new Pair(node, right);
            }
        }

        Object subtraction(int depth) {
            if (cursor < text.length() && text.charAt(cursor) == '(') {
                grouped = true;
                cursor++;
                var list = new ArrayList<Object>();
                list.add(select(depth + 1));
                spaces();
                while (cursor < text.length() && text.charAt(cursor) == ',') {
                    cursor++;
                    list.add(select(depth + 1));
                    spaces();
                }
                if (cursor >= text.length() || text.charAt(cursor) != ')') throw new IllegalArgumentException("Missing closing exclusion parenthesis");
                cursor++;
                return list.size() == 1 ? list.get(0) : new NodeList(list);
            }
            return operand(depth);
        }

        Object operand(int depth) {
            spaces();
            if (cursor < text.length() && text.charAt(cursor) == '(') {
                grouped = true;
                cursor++;
                Object inner = select(depth + 1);
                spaces();
                if (cursor >= text.length() || text.charAt(cursor) != ')') throw new IllegalArgumentException("Missing closing parenthesis");
                cursor++;
                return inner;
            }
            int start = cursor;
            while (cursor < text.length() && BASE_CHARS.indexOf(text.charAt(cursor)) >= 0) cursor++;
            if (cursor == start) throw new IllegalArgumentException("Expected resource or resource type");
            String base = text.substring(start, cursor);
            if ((base.contains("P") || base.contains("O")) && !base.equals("P") && !base.equals("O") && !base.matches("[PO][1-9][0-9]*"))
                throw new IllegalArgumentException("Expected the recipe sets P and O or one material P1, P2, ... / output O1, O2, ...");
            if (base.contains(":::")) throw new IllegalArgumentException("Invalid resource type separator");
            return member(base);
        }
    }
}
