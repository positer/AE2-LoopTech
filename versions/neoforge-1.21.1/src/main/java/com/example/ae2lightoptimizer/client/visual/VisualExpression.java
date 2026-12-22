package com.example.ae2lightoptimizer.client.visual;

import com.example.ae2lightoptimizer.client.visual.VisualAst.Dialect;
import com.example.ae2lightoptimizer.factory.FactoryExpression;
import com.example.ae2lightoptimizer.factory.FactorySelector;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Structured boolean-expression and resource-selector trees for native conditions
 * (FactoryExpression) and SFM conditions (SfmCompiler lowering). Parsing mirrors the real
 * compilers' split order and operator precedence; emission re-adds only the parentheses needed to
 * keep the same tree, operand order and short-circuit evaluation.
 */
public final class VisualExpression {
    private VisualExpression() {}

    public static final class ExpressionEditException extends RuntimeException {
        public ExpressionEditException(String message) { super(message); }
    }

    private static final Pattern NATIVE_COMPARISON = Pattern.compile("^(.+?)\\s*(<=|>=|<|>|=)\\s*(.+)$");
    private static final Pattern NATIVE_NUMBER = Pattern.compile("[+-]?[0-9]+");
    private static final Set<String> SFM_FORBIDDEN_RESOURCE = Set.of("retain", "each", "with", "without", "except", "or");

    /* ---------------- AST ---------------- */

    public static abstract class Node {
        public abstract Node copy();
        public abstract String kind();
    }
    public static abstract class SelNode {
        public abstract SelNode copy();
        public abstract String kind();
    }

    public static final class Or extends Node { public Node left, right; public Or(Node l, Node r) { left = l; right = r; } public Node copy() { return new Or(left == null ? null : left.copy(), right == null ? null : right.copy()); } public String kind() { return "or"; } }
    public static final class And extends Node { public Node left, right; public And(Node l, Node r) { left = l; right = r; } public Node copy() { return new And(left == null ? null : left.copy(), right == null ? null : right.copy()); } public String kind() { return "and"; } }
    public static final class Not extends Node { public Node child; public Not(Node c) { child = c; } public Node copy() { return new Not(child == null ? null : child.copy()); } public String kind() { return "not"; } }
    public static final class Group extends Node { public Node child; public Group(Node c) { child = c; } public Node copy() { return new Group(child == null ? null : child.copy()); } public String kind() { return "group"; } }
    public static final class Bool extends Node { public boolean value; public Bool(boolean v) { value = v; } public Node copy() { return new Bool(value); } public String kind() { return "bool"; } }
    public static final class Number extends Node { public String raw; public Number(String raw) { this.raw = raw == null ? "0" : raw; } public Node copy() { return new Number(raw); } public String kind() { return "number"; } }
    public static final class Compare extends Node { public Node left, right; public String op; public Compare(Node l, String op, Node r) { left = l; this.op = op; right = r; } public Node copy() { return new Compare(left == null ? null : left.copy(), op, right == null ? null : right.copy()); } public String kind() { return "compare"; } }
    public static final class HasAll extends Node { public SelNode resource; public HasAll(SelNode s) { resource = s; } public Node copy() { return new HasAll(resource == null ? null : resource.copy()); } public String kind() { return "has_all"; } }
    public static final class HasIn extends Node { public SelNode resource; public String tag; public HasIn(SelNode s, String tag) { resource = s; this.tag = tag; } public Node copy() { return new HasIn(resource == null ? null : resource.copy(), tag); } public String kind() { return "has_in"; } }
    public static final class TagHas extends Node { public String tag; public SelNode resource; public TagHas(String tag, SelNode s) { this.tag = tag; resource = s; } public Node copy() { return new TagHas(tag, resource == null ? null : resource.copy()); } public String kind() { return "tag_has"; } }
    public static final class SfmCompare extends Node { public boolean overall; public String label; public boolean labelQuoted; public String op; public String amountRaw; public SelNode resource; public SfmCompare(boolean overall, String label, boolean quoted, String op, String amount, SelNode s) { this.overall = overall; this.label = label; this.labelQuoted = quoted; this.op = op; this.amountRaw = amount; this.resource = s; } public Node copy() { return new SfmCompare(overall, label, labelQuoted, op, amountRaw, resource == null ? null : resource.copy()); } public String kind() { return "sfm_compare"; } }
    public static final class Hole extends Node { public String expected; public Hole(String expected) { this.expected = expected == null ? "bool" : expected; } public Node copy() { return new Hole(expected); } public String kind() { return "hole"; } }

    public static final class SelLeaf extends SelNode { public String base; public SelLeaf(String base) { this.base = base; } public SelNode copy() { return new SelLeaf(base); } public String kind() { return "selector_leaf"; } }
    public static final class SelUnion extends SelNode { public SelNode left, right; public SelUnion(SelNode l, SelNode r) { left = l; right = r; } public SelNode copy() { return new SelUnion(left == null ? null : left.copy(), right == null ? null : right.copy()); } public String kind() { return "selector_union"; } }
    public static final class SelDiff extends SelNode { public SelNode left, right; public SelDiff(SelNode l, SelNode r) { left = l; right = r; } public SelNode copy() { return new SelDiff(left == null ? null : left.copy(), right == null ? null : right.copy()); } public String kind() { return "selector_diff"; } }
    public static final class SelMany extends SelNode { public final List<SelNode> children = new ArrayList<>(); public SelNode copy() { var c = new SelMany(); for (SelNode n : children) c.children.add(n == null ? null : n.copy()); return c; } public String kind() { return "selector_exclude_list"; } }
    public static final class SelGroup extends SelNode { public SelNode child; public SelGroup(SelNode c) { child = c; } public SelNode copy() { return new SelGroup(child == null ? null : child.copy()); } public String kind() { return "selector_group"; } }
    public static final class SelHole extends SelNode { public SelNode copy() { return new SelHole(); } public String kind() { return "selector_hole"; } }

    /* ---------------- Native parser (mirrors FactoryExpression) ---------------- */

    public static Node parseNative(String text) {
        if (text == null || text.isBlank()) throw new ExpressionEditException("Missing condition");
        try {
            return parseNativeNode(text, 0);
        } catch (ExpressionEditException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ExpressionEditException(e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    private static Node parseNativeNode(String expression, int depth) {
        if (depth > 64) throw new ExpressionEditException("Boolean expression nests more than 64 levels");
        String text = expression.strip();
        if (text.isEmpty()) throw new ExpressionEditException("Missing condition");
        int split = logical(text, " or ");
        if (split >= 0) return new Or(parseNativeNode(text.substring(0, split), depth + 1), parseNativeNode(text.substring(split + 4), depth + 1));
        split = logical(text, " and ");
        if (split >= 0) return new And(parseNativeNode(text.substring(0, split), depth + 1), parseNativeNode(text.substring(split + 5), depth + 1));
        if (text.startsWith("not ")) return new Not(parseNativeNode(text.substring(4), depth + 1));
        if (text.startsWith("(") && enclosed(text)) return new Group(parseNativeNode(text.substring(1, text.length() - 1), depth + 1));
        var comparison = NATIVE_COMPARISON.matcher(text);
        if (comparison.matches()) {
            String leftText = comparison.group(1).strip();
            String rightText = comparison.group(3).strip();
            if (leftText.isEmpty() || rightText.isEmpty()) throw new ExpressionEditException("Invalid expression: " + text);
            return new Compare(parseNativeScalar(leftText), comparison.group(2), parseNativeScalar(rightText));
        }
        return parseNativeScalar(text);
    }

    private static Node parseNativeScalar(String expression) {
        String text = expression.strip();
        if (text.equals("true")) return new Bool(true);
        if (text.equals("false")) return new Bool(false);
        if (text.startsWith("has ")) {
            String rest = text.substring(4).strip();
            int split = rest.lastIndexOf(" in ");
            if (split >= 0) {
                String resource = rest.substring(0, split).strip();
                String tag = rest.substring(split + 4).strip();
                if (resource.isEmpty() || tag.isEmpty()) throw new ExpressionEditException("Invalid expression: " + text);
                return new HasIn(parseSelector(resource), tag);
            }
            if (rest.isEmpty()) throw new ExpressionEditException("Invalid expression: " + text);
            return new HasAll(parseSelector(rest));
        }
        int count = text.lastIndexOf(" has ");
        if (count >= 0) {
            String tag = text.substring(0, count).strip();
            String resource = text.substring(count + 5).strip();
            if (tag.isEmpty() || resource.isEmpty()) throw new ExpressionEditException("Invalid expression: " + text);
            return new TagHas(tag, parseSelector(resource));
        }
        if (!NATIVE_NUMBER.matcher(text).matches()) throw new ExpressionEditException("Invalid expression: " + text);
        try { Long.parseLong(text); } catch (NumberFormatException e) { throw new ExpressionEditException("Invalid expression: " + text); }
        return new Number(text);
    }

    private static int logical(String text, String operator) {
        int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '(') depth++;
            if (text.charAt(i) == ')') depth--;
            if (depth == 0 && text.startsWith(operator, i)) return i;
        }
        return -1;
    }

    private static boolean enclosed(String text) {
        int depth = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '(') depth++;
            if (text.charAt(i) == ')' && --depth == 0) return i == text.length() - 1;
        }
        return false;
    }

    /* ---------------- Selector parser (mirrors FactorySelector grammar) ---------------- */

    public static SelNode parseSelector(String text) {
        if (text == null) throw new ExpressionEditException("Missing resource selector");
        String trimmed = text.strip();
        if (trimmed.isEmpty()) throw new ExpressionEditException("Missing resource selector");
        try { FactorySelector.parse(trimmed); }
        catch (IllegalArgumentException e) { throw new ExpressionEditException(e.getMessage()); }
        try {
            var parser = new SelParser(trimmed);
            SelNode node = parser.select(0);
            parser.spaces();
            if (parser.cursor != trimmed.length()) throw new ExpressionEditException("Unexpected selector suffix");
            return node;
        } catch (ExpressionEditException e) { throw e; }
        catch (RuntimeException e) { throw new ExpressionEditException(e.getMessage() == null ? e.toString() : e.getMessage()); }
    }

    private static final class SelParser {
        final String text; int cursor;
        SelParser(String text) { this.text = text; }
        void spaces() { while (cursor < text.length() && Character.isWhitespace(text.charAt(cursor))) cursor++; }
        ExpressionEditException error(String message) { return new ExpressionEditException(message + " at selector column " + (cursor + 1)); }

        SelNode select(int depth) {
            if (depth > 32) throw error("Selector groups nest more than 32 levels");
            SelNode node = operand(depth);
            while (true) {
                int mark = cursor;
                spaces();
                if (cursor >= text.length()) { cursor = mark; return node; }
                char operator = text.charAt(cursor);
                if (operator != '&' && operator != '!') { cursor = mark; return node; }
                cursor++;
                spaces();
                SelNode right = operator == '&' ? operand(depth) : subtraction(depth);
                node = operator == '&' ? new SelUnion(node, right) : new SelDiff(node, right);
            }
        }

        SelNode subtraction(int depth) {
            if (cursor < text.length() && text.charAt(cursor) == '(') {
                cursor++;
                var list = new ArrayList<SelNode>();
                list.add(select(depth + 1));
                spaces();
                while (cursor < text.length() && text.charAt(cursor) == ',') {
                    cursor++;
                    list.add(select(depth + 1));
                    spaces();
                }
                if (cursor >= text.length() || text.charAt(cursor) != ')') throw error("Missing closing exclusion parenthesis");
                cursor++;
                if (list.size() == 1) return list.get(0);
                var many = new SelMany();
                many.children.addAll(list);
                return many;
            }
            return operand(depth);
        }

        SelNode operand(int depth) {
            spaces();
            if (cursor < text.length() && text.charAt(cursor) == '(') {
                cursor++;
                SelNode inner = select(depth + 1);
                spaces();
                if (cursor >= text.length() || text.charAt(cursor) != ')') throw error("Missing closing parenthesis");
                cursor++;
                return new SelGroup(inner);
            }
            int start = cursor;
            while (cursor < text.length() && "abcdefghijklmnopqrstuvwxyzPO0123456789_.*:/-?#".indexOf(text.charAt(cursor)) >= 0) cursor++;
            if (cursor == start) throw error("Expected resource or resource type");
            String base = text.substring(start, cursor);
            if ((base.contains("P") || base.contains("O")) && !base.equals("P") && !base.equals("O") && !base.matches("[PO][1-9][0-9]*"))
                throw error("Expected the recipe sets P and O or one material P1, P2, ... / output O1, O2, ...");
            if (base.contains(":::")) throw error("Invalid resource type separator");
            return new SelLeaf(base);
        }
    }

    public static String renderSel(SelNode node) {
        if (node == null) throw new ExpressionEditException("Missing resource selector");
        if (node instanceof SelLeaf leaf) {
            if (leaf.base == null || leaf.base.isBlank()) throw new ExpressionEditException("Missing resource selector");
            return leaf.base;
        }
        if (node instanceof SelHole) throw new ExpressionEditException("Selector block is incomplete");
        if (node instanceof SelGroup group) return "(" + renderSel(group.child) + ")";
        if (node instanceof SelMany many) {
            if (many.children.isEmpty()) throw new ExpressionEditException("Exclusion list is empty");
            var parts = new ArrayList<String>();
            for (SelNode child : many.children) parts.add(renderSel(child));
            return "(" + String.join(",", parts) + ")";
        }
        if (node instanceof SelUnion union) return renderSel(union.left) + "&" + renderSelRight(union.right);
        if (node instanceof SelDiff diff) return renderSel(diff.left) + "!" + renderSelRight(diff.right);
        throw new ExpressionEditException("Unknown selector block");
    }

    private static String renderSelRight(SelNode node) {
        if (node instanceof SelLeaf leaf) return leaf.base;
        if (node instanceof SelMany) return renderSel(node);
        if (node instanceof SelGroup) return renderSel(node);
        return "(" + renderSel(node) + ")";
    }

    /* ---------------- SFM parser (mirrors SfmCompiler.conditionBody/resource) ---------------- */

    private record SfmTok(String text, boolean quoted, String raw) {
        boolean is(String word) { return !quoted && text.equalsIgnoreCase(word); }
    }

    private static List<SfmTok> lexSfm(String source) {
        var tokens = new ArrayList<SfmTok>();
        int cursor = 0;
        while (cursor < source.length()) {
            char ch = source.charAt(cursor);
            if (Character.isWhitespace(ch)) { cursor++; continue; }
            if (ch == '-' && cursor + 1 < source.length() && source.charAt(cursor + 1) == '-') {
                while (cursor < source.length() && source.charAt(cursor) != '\n') cursor++;
                continue;
            }
            int start = cursor;
            if (ch == '"') {
                var value = new StringBuilder(); cursor++;
                boolean closed = false;
                while (cursor < source.length()) {
                    char current = source.charAt(cursor++);
                    if (current == '"') { closed = true; break; }
                    if (current == '\\' && cursor < source.length() && source.charAt(cursor) == '"') current = source.charAt(cursor++);
                    value.append(current);
                }
                if (!closed) throw new ExpressionEditException("Unclosed SFM string");
                tokens.add(new SfmTok(value.toString(), true, source.substring(start, cursor)));
            } else if (",()!+<>=#".indexOf(ch) >= 0) {
                String token = String.valueOf(ch); cursor++;
                if ((ch == '<' || ch == '>') && cursor < source.length() && source.charAt(cursor) == '=') { token += '='; cursor++; }
                tokens.add(new SfmTok(token, false, token));
            } else {
                while (cursor < source.length() && !Character.isWhitespace(source.charAt(cursor))
                        && ",()!+<>=#\"".indexOf(source.charAt(cursor)) < 0
                        && !(source.charAt(cursor) == '-' && cursor + 1 < source.length() && source.charAt(cursor + 1) == '-')) cursor++;
                if (cursor == start) throw new ExpressionEditException("Unexpected SFM character");
                String token = source.substring(start, cursor);
                tokens.add(new SfmTok(token, false, token));
            }
        }
        return tokens;
    }

    public static Node parseSfm(String text) {
        if (text == null || text.isBlank()) throw new ExpressionEditException("Missing condition");
        return parseSfmTokens(lexSfm(text), 0);
    }

    private static Node parseSfmTokens(List<SfmTok> tokens, int depth) {
        if (depth > 64) throw new ExpressionEditException("SFM condition nests more than 64 levels");
        if (tokens.isEmpty()) throw new ExpressionEditException("Missing SFM condition");
        for (String operator : List.of("or", "and")) {
            int level = 0;
            for (int i = 0; i < tokens.size(); i++) {
                SfmTok token = tokens.get(i);
                if (token.is("(")) level++;
                if (token.is(")")) level--;
                if (level == 0 && token.is(operator)) {
                    Node left = parseSfmTokens(tokens.subList(0, i), depth + 1);
                    Node right = parseSfmTokens(tokens.subList(i + 1, tokens.size()), depth + 1);
                    return operator.equals("or") ? new Or(left, right) : new And(left, right);
                }
            }
        }
        if (tokens.get(0).is("not")) return new Not(parseSfmTokens(tokens.subList(1, tokens.size()), depth + 1));
        if (tokens.get(0).is("(") && tokens.get(tokens.size() - 1).is(")"))
            return new Group(parseSfmTokens(tokens.subList(1, tokens.size() - 1), depth + 1));
        if (tokens.size() == 1 && (tokens.get(0).is("true") || tokens.get(0).is("false")))
            return new Bool(tokens.get(0).is("true"));
        boolean overall = tokens.get(0).is("overall");
        int begin = overall ? 1 : 0;
        if (tokens.size() < begin + 4 || !tokens.get(begin + 1).is("has"))
            throw new ExpressionEditException("Unsupported SFM condition; expected label HAS comparison quantity resource");
        SfmTok labelToken = tokens.get(begin);
        String label = labelToken.text;
        if (label.isBlank()) throw new ExpressionEditException("Invalid or reserved SFM label: " + label);
        String rawOp = tokens.get(begin + 2).text.toLowerCase(Locale.ROOT);
        String op = switch (rawOp) {
            case "gt", ">" -> ">";
            case "lt", "<" -> "<";
            case "ge", ">=" -> ">=";
            case "le", "<=" -> "<=";
            case "eq", "=" -> "=";
            default -> throw new ExpressionEditException("Unsupported SFM comparison");
        };
        long amount;
        try { amount = Long.parseLong(tokens.get(begin + 3).text); } catch (NumberFormatException e) { throw new ExpressionEditException("Expected nonnegative 64-bit quantity"); }
        if (amount < 0) throw new ExpressionEditException("Expected nonnegative 64-bit quantity");
        String canonical = lowerSfmResource(tokens.subList(begin + 4, tokens.size()));
        SelNode selector;
        try { selector = parseSelector(canonical); }
        catch (ExpressionEditException e) { throw new ExpressionEditException(e.getMessage()); }
        return new SfmCompare(overall, label, labelToken.quoted, op, Long.toString(amount), selector);
    }

    private static String lowerSfmResource(List<SfmTok> tokens) {
        if (tokens.isEmpty()) return "minecraft::item";
        var value = new StringBuilder();
        for (SfmTok token : tokens) {
            if (!token.quoted && SFM_FORBIDDEN_RESOURCE.contains(token.text.toLowerCase(Locale.ROOT)))
                throw new ExpressionEditException("Unsupported SFM resource clause: " + token.text());
            value.append(token.text());
        }
        String id = value.toString();
        if (id.equals("*")) id = "minecraft::item";
        else if (id.startsWith("item:")) id = "minecraft::item/" + id.substring(5);
        else if (id.startsWith("fluid:")) id = "minecraft::fluid/" + id.substring(6);
        else if (id.equals("fe::") || id.equals("forge_energy::")) id = "neoforge::fe";
        else if (id.endsWith("::")) throw new ExpressionEditException("Unsupported SFM resource type: " + id);
        else if (!id.contains(":") && !id.startsWith("P") && !id.startsWith("O")) id = "minecraft:" + id;
        try { return FactorySelector.parse(id).canonical(); }
        catch (IllegalArgumentException e) { throw new ExpressionEditException(e.getMessage()); }
    }

    /* ---------------- Emission ---------------- */

    public static String emitNative(Node root) {
        if (root == null) throw new ExpressionEditException("Missing condition");
        return emitNativeNode(root, 0);
    }

    private static String emitNativeNode(Node node, int parent) {
        if (node == null) throw new ExpressionEditException("Missing condition block");
        if (node instanceof Hole) throw new ExpressionEditException("Condition has an empty block");
        if (node instanceof Or or) return wrapFor(or.left, 1, true, 1) + " or " + wrapFor(or.right, 1, false, 1);
        if (node instanceof And and) return wrapFor(and.left, 2, true, 2) + " and " + wrapFor(and.right, 2, false, 2);
        if (node instanceof Not not) return "not " + wrapNotChild(not.child);
        if (node instanceof Group group) return "(" + emitNativeNode(group.child, 0) + ")";
        if (node instanceof Compare compare) {
            if (compare.op == null || !Set.of("<", ">", "<=", ">=", "=").contains(compare.op)) throw new ExpressionEditException("Invalid comparison operator");
            return emitNativeScalar(compare.left) + " " + compare.op + " " + emitNativeScalar(compare.right);
        }
        return emitNativeScalar(node);
    }

    private static int nativePrecedence(Node node) {
        if (node instanceof Or) return 1;
        if (node instanceof And) return 2;
        if (node instanceof Not) return 3;
        return 4;
    }

    private static String wrapFor(Node child, int childPrecedenceIgnored, boolean left, int required) {
        if (child == null || child instanceof Hole) throw new ExpressionEditException("Condition has an empty block");
        boolean needs = child instanceof Or || child instanceof And;
        String text = emitNativeNode(child, 0);
        return needs ? "(" + text + ")" : text;
    }

    private static String wrapNotChild(Node child) {
        if (child == null || child instanceof Hole) throw new ExpressionEditException("Condition has an empty block");
        boolean needs = child instanceof Or || child instanceof And;
        String text = emitNativeNode(child, 0);
        return needs ? "(" + text + ")" : text;
    }

    private static String emitNativeScalar(Node node) {
        if (node == null || node instanceof Hole) throw new ExpressionEditException("Condition has an empty block");
        if (node instanceof Bool bool) return bool.value ? "true" : "false";
        if (node instanceof Number number) {
            String raw = number.raw == null ? "" : number.raw.strip();
            if (!NATIVE_NUMBER.matcher(raw).matches()) throw new ExpressionEditException("Invalid expression: " + raw);
            try { Long.parseLong(raw); } catch (NumberFormatException e) { throw new ExpressionEditException("Invalid expression: " + raw); }
            return raw;
        }
        if (node instanceof HasAll has) return "has " + renderSel(has.resource);
        if (node instanceof HasIn has) {
            if (has.tag == null || has.tag.isBlank()) throw new ExpressionEditException("Missing device tag");
            return "has " + renderSel(has.resource) + " in " + has.tag.strip();
        }
        if (node instanceof TagHas has) {
            if (has.tag == null || has.tag.isBlank()) throw new ExpressionEditException("Missing device tag");
            return has.tag.strip() + " has " + renderSel(has.resource);
        }
        if (node instanceof Or || node instanceof And || node instanceof Not || node instanceof Group || node instanceof Compare)
            return "(" + emitNativeNode(node, 0) + ")";
        throw new ExpressionEditException("Unsupported scalar block: " + node.kind());
    }

    private static boolean scalarKind(Node node) {
        return node instanceof Bool || node instanceof Number || node instanceof HasAll || node instanceof HasIn || node instanceof TagHas;
    }

    public static String emitSfm(Node root) {
        if (root == null) throw new ExpressionEditException("Missing condition");
        return emitSfmNode(root);
    }

    private static String emitSfmNode(Node node) {
        if (node == null) throw new ExpressionEditException("Missing condition block");
        if (node instanceof Hole) throw new ExpressionEditException("Condition has an empty block");
        if (node instanceof Or or) return wrapSfmBinary(or.left) + " or " + wrapSfmBinary(or.right);
        if (node instanceof And and) return wrapSfmBinary(and.left) + " and " + wrapSfmBinary(and.right);
        if (node instanceof Not not) {
            if (not.child == null || not.child instanceof Hole) throw new ExpressionEditException("Condition has an empty block");
            boolean needs = not.child instanceof Or || not.child instanceof And;
            String inner = emitSfmNode(not.child);
            return "not " + (needs ? "(" + inner + ")" : inner);
        }
        if (node instanceof Group group) return "(" + emitSfmNode(group.child) + ")";
        if (node instanceof Bool bool) return bool.value ? "true" : "false";
        if (node instanceof SfmCompare compare) {
            if (compare.label == null || compare.label.isBlank()) throw new ExpressionEditException("Invalid or reserved SFM label: " + compare.label);
            String op = switch (compare.op == null ? "" : compare.op) {
                case ">", "gt", "GT" -> ">";
                case "<", "lt", "LT" -> "<";
                case ">=", "ge", "GE" -> ">=";
                case "<=", "le", "LE" -> "<=";
                case "=", "eq", "EQ" -> "=";
                default -> throw new ExpressionEditException("Unsupported SFM comparison");
            };
            String amount = compare.amountRaw == null ? "0" : compare.amountRaw.strip();
            long parsed;
            try { parsed = Long.parseLong(amount); } catch (NumberFormatException e) { throw new ExpressionEditException("Expected nonnegative 64-bit quantity"); }
            if (parsed < 0) throw new ExpressionEditException("Expected nonnegative 64-bit quantity");
            String opWord = switch (op) { case ">" -> "GT"; case "<" -> "LT"; case ">=" -> "GE"; case "<=" -> "LE"; default -> "EQ"; };
            return (compare.overall ? "overall " : "") + sfmLabelOut(compare.label, compare.labelQuoted) + " HAS " + opWord + " " + parsed + " " + renderSel(compare.resource);
        }
        throw new ExpressionEditException("Unsupported SFM condition block: " + node.kind());
    }

    private static String wrapSfmBinary(Node child) {
        if (child == null || child instanceof Hole) throw new ExpressionEditException("Condition has an empty block");
        boolean needs = child instanceof Or || child instanceof And;
        String text = emitSfmNode(child);
        return needs ? "(" + text + ")" : text;
    }

    private static String sfmLabelOut(String label, boolean forceQuote) {
        boolean safe = !forceQuote && !label.isBlank() && label.matches("[A-Za-z0-9_]+")
                && !label.equalsIgnoreCase("overall") && !label.equalsIgnoreCase("has") && !label.equalsIgnoreCase("and")
                && !label.equalsIgnoreCase("or") && !label.equalsIgnoreCase("not") && !label.equalsIgnoreCase("true") && !label.equalsIgnoreCase("false");
        if (safe) return label;
        return "\"" + label.replace("\"", "\\\"") + "\"";
    }

    public static String emit(Dialect dialect, Node root) {
        String text = dialect == Dialect.SFM ? emitSfm(root) : emitNative(root);
        if (text.contains("\n") || text.contains("\r")) throw new ExpressionEditException("A condition cannot contain a line break");
        return text;
    }

    /* ---------------- Paths, JSON and tree edits ---------------- */

    public static final class Target {
        public Node expr;          // owning expression node
        public SelNode sel;        // non-null when a selector node is selected
        public SelNode resourceRoot; // selector tree root of the owning resource position
        public String exprPath;    // e.g. root, root.left
        public String relSelPath;  // "", ".left", ".right.items[0]" relative to the resource selector root
        public String pinField;    // "resource" for HasAll/HasIn/TagHas/SfmCompare, or "tag"/"label"
    }

    public static Target resolve(Node root, String path) {
        if (root == null || path == null) return null;
        String p = path.strip();
        if (p.isEmpty() || p.equals("root")) p = "root";
        if (!p.startsWith("root")) p = "root." + p;
        String[] tokens = p.split("\\.");
        Node expr = root;
        SelNode sel = null;
        var target = new Target();
        String exprPath = "root";
        target.exprPath = exprPath;
        if (tokens.length == 1) { target.expr = expr; return target; }
        int i = 1;
        while (i < tokens.length) {
            String token = tokens[i];
            if (sel == null) {
                if (token.equals("resource")) {
                    SelNode resource = resourceOf(expr);
                    if (resource == null) return null;
                    target.pinField = "resource";
                    target.expr = expr;
                    target.resourceRoot = resource;
                    sel = resource;
                    target.relSelPath = "";
                    i++;
                    continue;
                }
                if ((token.equals("tag") || token.equals("label"))) {
                    if ((expr instanceof TagHas || expr instanceof HasIn) && token.equals("tag")) { target.expr = expr; target.pinField = "tag"; return i == tokens.length - 1 ? target : null; }
                    if (expr instanceof SfmCompare && token.equals("label")) { target.expr = expr; target.pinField = "label"; return i == tokens.length - 1 ? target : null; }
                    return null;
                }
                Node next = null;
                if ((expr instanceof Or || expr instanceof And) && (token.equals("left") || token.equals("right"))) {
                    next = token.equals("left") ? ((expr instanceof Or o) ? o.left : ((And) expr).left) : ((expr instanceof Or o) ? o.right : ((And) expr).right);
                    exprPath = exprPath + "." + token;
                } else if ((expr instanceof Not || expr instanceof Group) && token.equals("child")) {
                    next = expr instanceof Not n ? n.child : ((Group) expr).child;
                    exprPath = exprPath + ".child";
                } else if (expr instanceof Compare c && (token.equals("left") || token.equals("right"))) {
                    next = token.equals("left") ? c.left : c.right;
                    exprPath = exprPath + "." + token;
                }
                if (next == null) return null;
                expr = next;
                target.expr = expr; target.exprPath = exprPath;
                i++;
                continue;
            }
            SelNode nextSel = null;
            if ((sel instanceof SelUnion || sel instanceof SelDiff) && (token.equals("left") || token.equals("right"))) {
                if (sel instanceof SelUnion u) nextSel = token.equals("left") ? u.left : u.right;
                else { var d = (SelDiff) sel; nextSel = token.equals("left") ? d.left : d.right; }
            } else if (sel instanceof SelGroup g && token.equals("child")) nextSel = g.child;
            else if (sel instanceof SelMany m && token.startsWith("items[")) {
                try {
                    int idx = Integer.parseInt(token.substring(6, token.length() - 1));
                    if (idx >= 0 && idx < m.children.size()) nextSel = m.children.get(idx);
                } catch (RuntimeException ignored) { }
            }
            if (nextSel == null) return null;
            sel = nextSel;
            target.relSelPath = target.relSelPath + "." + token;
            i++;
        }
        target.expr = expr; target.sel = sel;
        return target;
    }

    public static SelNode resourceOf(Node expr) {
        if (expr instanceof HasAll h) return h.resource;
        if (expr instanceof HasIn h) return h.resource;
        if (expr instanceof TagHas h) return h.resource;
        if (expr instanceof SfmCompare c) return c.resource;
        return null;
    }

    public static void setResourceOf(Node expr, SelNode sel) {
        if (expr instanceof HasAll h) h.resource = sel;
        else if (expr instanceof HasIn h) h.resource = sel;
        else if (expr instanceof TagHas h) h.resource = sel;
        else if (expr instanceof SfmCompare c) c.resource = sel;
        else throw new ExpressionEditException("Block has no resource selector");
    }

    /** Only independent operands of compatible kinds may be exchanged. Never splice a field name. */
    public static boolean canSwap(Node root, String first, String second) {
        if (first == null || second == null || first.equals(second)
                || first.startsWith(second + ".") || second.startsWith(first + ".")) return false;
        Target a = resolve(root, first), b = resolve(root, second);
        if (a == null || b == null) return false;
        if (a.sel != null || b.sel != null) return a.sel != null && b.sel != null;
        if (a.pinField != null || b.pinField != null) return false;
        return acceptsOperand(root, first, b.expr) && acceptsOperand(root, second, a.expr);
    }

    private static boolean acceptsOperand(Node root, String path, Node candidate) {
        Target parent = resolveParent(root, path);
        if (parent == null || parent.expr == null) return false;
        boolean scalar = parent.expr instanceof Compare;
        if (candidate instanceof Hole h) return scalar == "scalar".equals(h.expected);
        return !scalar || candidate instanceof Number || candidate instanceof Bool
                || candidate instanceof HasAll || candidate instanceof HasIn || candidate instanceof TagHas;
    }

    /** Build a new tree so cancellation and undo cannot change the draft by aliasing its children. */
    public static Node swap(Node root, String first, String second) {
        if (!canSwap(root, first, second)) return null;
        Node next = root.copy();
        Target a = resolve(next, first), b = resolve(next, second);
        if (a.sel != null) {
            replaceSelAt(next, a, b.sel);
            replaceSelAt(next, resolve(next, second), a.sel);
        } else {
            replaceExpr(next, first, b.expr);
            replaceExpr(next, second, a.expr);
        }
        return next;
    }

    /** Replaces the expression node at the given path (root path returns the new root). */
    public static Node replaceExpr(Node root, String path, Node replacement) {
        String p = normalizePath(path);
        if (p.equals("root")) return replacement;
        Target parent = resolveParent(root, p);
        if (parent == null) throw new ExpressionEditException("Unknown expression path: " + path);
        String field = p.substring(p.lastIndexOf('.') + 1);
        Node expr = parent.expr;
        if (expr instanceof Or or) { if (field.equals("left")) or.left = replacement; else or.right = replacement; }
        else if (expr instanceof And and) { if (field.equals("left")) and.left = replacement; else and.right = replacement; }
        else if (expr instanceof Not not) not.child = replacement;
        else if (expr instanceof Group group) group.child = replacement;
        else if (expr instanceof Compare compare) { if (field.equals("left")) compare.left = replacement; else compare.right = replacement; }
        else throw new ExpressionEditException("Unknown expression path: " + path);
        return root;
    }

    private static Target resolveParent(Node root, String path) {
        int dot = path.lastIndexOf('.');
        if (dot < 0) return null;
        return resolve(root, path.substring(0, dot));
    }

    public static String normalizePath(String path) {
        if (path == null) return "root";
        String p = path.strip();
        if (p.isEmpty() || p.equals("root")) return "root";
        return p.startsWith("root") ? p : "root." + p;
    }

    /** Replaces the selector node at full path root...resource+rel with replacement; returns the new root. */
    public static Node replaceSelAt(Node root, Target target, SelNode replacement) {
        if (target == null || target.expr == null || target.resourceRoot == null) throw new ExpressionEditException("No resource selector selected");
        SelNode newSel = replaceSel(target.resourceRoot, target.relSelPath == null ? "" : target.relSelPath, replacement);
        setResourceOf(target.expr, newSel);
        return root;
    }

    public static SelNode replaceSel(SelNode sel, String relPath, SelNode replacement) {
        String rel = relPath == null ? "" : relPath.strip();
        if (rel.startsWith(".")) rel = rel.substring(1);
        if (rel.isEmpty()) return replacement;
        String first = rel;
        String rest = "";
        int dot = rel.indexOf('.');
        if (dot >= 0) { first = rel.substring(0, dot); rest = rel.substring(dot + 1); }
        if (sel instanceof SelUnion u) { if (first.equals("left")) u.left = replaceSel(u.left, rest, replacement); else if (first.equals("right")) u.right = replaceSel(u.right, rest, replacement); else throw new ExpressionEditException("Unknown selector path"); }
        else if (sel instanceof SelDiff d) { if (first.equals("left")) d.left = replaceSel(d.left, rest, replacement); else if (first.equals("right")) d.right = replaceSel(d.right, rest, replacement); else throw new ExpressionEditException("Unknown selector path"); }
        else if (sel instanceof SelGroup g) { if (first.equals("child")) g.child = replaceSel(g.child, rest, replacement); else throw new ExpressionEditException("Unknown selector path"); }
        else if (sel instanceof SelMany m) {
            if (!first.startsWith("items[")) throw new ExpressionEditException("Unknown selector path");
            try {
                int idx = Integer.parseInt(first.substring(6, first.length() - 1));
                m.children.set(idx, replaceSel(m.children.get(idx), rest, replacement));
            } catch (RuntimeException e) { throw new ExpressionEditException("Unknown selector path"); }
        } else throw new ExpressionEditException("Unknown selector path");
        return sel;
    }

    /* ---------------- Palette construction helpers ---------------- */

    /** Creates a block from its visual id. value supplies leaf text, number raw, or leaf base. */
    public static Node newNode(Api api, String blockType, String value) {
        String type = blockType == null ? "" : blockType.strip().toLowerCase(Locale.ROOT);
        String v = value == null ? "" : value.strip();
        return switch (type) {
            case "or" -> new Or(new Hole("bool"), new Hole("bool"));
            case "and" -> new And(new Hole("bool"), new Hole("bool"));
            case "not" -> new Not(new Hole("bool"));
            case "group", "paren", "wrap_paren" -> new Group(new Hole("bool"));
            case "compare" -> new Compare(new Hole("scalar"), "=", new Number(v.isEmpty() ? "0" : v));
            case "true" -> new Bool(true);
            case "false" -> new Bool(false);
            case "number" -> new Number(v.isEmpty() ? "0" : v);
            case "has_all", "has" -> new HasAll(v.isEmpty() || v.equalsIgnoreCase("hole") ? new SelLeaf("minecraft::item") : leafSel(v));
            case "has_in", "has_resource_in_tag" -> new HasIn(v.isEmpty() || v.equalsIgnoreCase("hole") ? new SelLeaf("minecraft::item") : leafSel(v), "storage");
            case "tag_has", "tag_has_resource" -> new TagHas("storage", v.isEmpty() || v.equalsIgnoreCase("hole") ? new SelLeaf("minecraft::item") : leafSel(v));
            case "sfm_compare", "compare_sfm", "label_has" -> new SfmCompare(false, v.isEmpty() || v.equalsIgnoreCase("hole") ? "A" : v, false, ">", "0", new SelLeaf("minecraft::item"));
            default -> throw new ExpressionEditException("Unknown condition block: " + blockType);
        };
    }

    public static SelNode newSelNode(String blockType, String value) {
        String type = blockType == null ? "" : blockType.strip().toLowerCase(Locale.ROOT);
        String v = value == null ? "" : value.strip();
        return switch (type) {
            case "selector_item", "selector_leaf", "selector_literal" -> leafSel(v.isEmpty() ? "minecraft:iron_ingot" : v);
            case "selector_wildcard" -> leafSel(v.isEmpty() ? "*" : v);
            case "selector_tag" -> leafSel("#" + (v.isEmpty() ? "c:ingots" : (v.startsWith("#") ? v.substring(1) : v)));
            case "selector_typed" -> {
                String typed = v.isEmpty() ? "minecraft::item/*" : v;
                if (!typed.contains("::")) typed = "minecraft::item/" + typed;
                else if (!typed.contains("/")) typed = typed + "/*";
                yield leafSel(typed);
            }
            case "selector_recipe_p" -> leafSel("P");
            case "selector_recipe_o" -> leafSel("O");
            case "selector_recipe_pn" -> leafSel(v.isEmpty() ? "P1" : v);
            case "selector_recipe_on" -> leafSel(v.isEmpty() ? "O1" : v);
            case "selector_recipe" -> leafSel(v.isEmpty() ? "P1" : v);
            case "selector_union", "union" -> new SelUnion(new SelHole(), new SelHole());
            case "selector_diff", "diff" -> new SelDiff(new SelHole(), new SelHole());
            case "selector_exclude_list", "exclude_list" -> { var many = new SelMany(); many.children.add(new SelHole()); yield new SelDiff(new SelHole(), many); }
            case "selector_group", "selector_paren" -> new SelGroup(new SelHole());
            case "selector_hole" -> new SelHole();
            default -> throw new ExpressionEditException("Unknown selector block: " + blockType);
        };
    }

    public static SelNode leafSel(String text) {
        SelNode parsed = parseSelector(text);
        if (!(parsed instanceof SelLeaf)) throw new ExpressionEditException("Expected a single resource leaf: " + text);
        return parsed;
    }

    /** First hole in a subtree as a path relative to the subtree root ("" means the root itself). */
    public static String firstHole(Node node, String prefix) {
        if (node == null) return null;
        if (node instanceof Hole) return prefix;
        if (node instanceof Or or) { String h = firstHole(or.left, prefix.isEmpty() ? "left" : prefix + ".left"); if (h != null) return h; return firstHole(or.right, prefix.isEmpty() ? "right" : prefix + ".right"); }
        if (node instanceof And and) { String h = firstHole(and.left, prefix.isEmpty() ? "left" : prefix + ".left"); if (h != null) return h; return firstHole(and.right, prefix.isEmpty() ? "right" : prefix + ".right"); }
        if (node instanceof Not not) return firstHole(not.child, prefix.isEmpty() ? "child" : prefix + ".child");
        if (node instanceof Group group) return firstHole(group.child, prefix.isEmpty() ? "child" : prefix + ".child");
        if (node instanceof Compare compare) { String h = firstHole(compare.left, prefix.isEmpty() ? "left" : prefix + ".left"); if (h != null) return h; return firstHole(compare.right, prefix.isEmpty() ? "right" : prefix + ".right"); }
        if (node instanceof HasAll h) return firstSelHole(h.resource, prefix.isEmpty() ? "resource" : prefix + ".resource");
        if (node instanceof HasIn h) return firstSelHole(h.resource, prefix.isEmpty() ? "resource" : prefix + ".resource");
        if (node instanceof TagHas h) return firstSelHole(h.resource, prefix.isEmpty() ? "resource" : prefix + ".resource");
        if (node instanceof SfmCompare c) return firstSelHole(c.resource, prefix.isEmpty() ? "resource" : prefix + ".resource");
        return null;
    }

    public static String firstSelHole(SelNode node, String prefix) {
        if (node == null) return null;
        if (node instanceof SelHole) return prefix;
        if (node instanceof SelUnion u) { String h = firstSelHole(u.left, prefix + ".left"); if (h != null) return h; return firstSelHole(u.right, prefix + ".right"); }
        if (node instanceof SelDiff d) { String h = firstSelHole(d.left, prefix + ".left"); if (h != null) return h; return firstSelHole(d.right, prefix + ".right"); }
        if (node instanceof SelGroup g) return firstSelHole(g.child, prefix + ".child");
        if (node instanceof SelMany m) { for (int i = 0; i < m.children.size(); i++) { String h = firstSelHole(m.children.get(i), prefix + ".items[" + i + "]"); if (h != null) return h; } }
        return null;
    }

    /** Value passed by the UI palette layer. */
    public interface Api { }

    /* ---------------- JSON tree (read-only automation view) ---------------- */

    public static String treeJson(Dialect dialect, Node root) {
        if (root == null) return "null";
        var sb = new StringBuilder();
        writeNode(sb, dialect, root, "root");
        return sb.toString();
    }

    private static void writeNode(StringBuilder sb, Dialect dialect, Node node, String path) {
        if (node == null) { sb.append("null"); return; }
        sb.append("{\"path\":").append(q(path)).append(",\"kind\":").append(q(node.kind()));
        if (node instanceof Or or) { sb.append(",\"left\":"); writeNode(sb, dialect, or.left, path + ".left"); sb.append(",\"right\":"); writeNode(sb, dialect, or.right, path + ".right"); }
        else if (node instanceof And and) { sb.append(",\"left\":"); writeNode(sb, dialect, and.left, path + ".left"); sb.append(",\"right\":"); writeNode(sb, dialect, and.right, path + ".right"); }
        else if (node instanceof Not not) { sb.append(",\"child\":"); writeNode(sb, dialect, not.child, path + ".child"); }
        else if (node instanceof Group group) { sb.append(",\"child\":"); writeNode(sb, dialect, group.child, path + ".child"); }
        else if (node instanceof Bool bool) sb.append(",\"value\":").append(bool.value);
        else if (node instanceof Number number) sb.append(",\"raw\":").append(q(number.raw));
        else if (node instanceof Compare compare) { sb.append(",\"op\":").append(q(compare.op)).append(",\"left\":"); writeNode(sb, dialect, compare.left, path + ".left"); sb.append(",\"right\":"); writeNode(sb, dialect, compare.right, path + ".right"); }
        else if (node instanceof HasAll h) { sb.append(",\"resource\":"); writeSel(sb, h.resource, path + ".resource"); }
        else if (node instanceof HasIn h) { sb.append(",\"tag\":").append(q(h.tag)).append(",\"resource\":"); writeSel(sb, h.resource, path + ".resource"); }
        else if (node instanceof TagHas h) { sb.append(",\"tag\":").append(q(h.tag)).append(",\"resource\":"); writeSel(sb, h.resource, path + ".resource"); }
        else if (node instanceof SfmCompare c) { sb.append(",\"overall\":").append(c.overall).append(",\"label\":").append(q(c.label)).append(",\"op\":").append(q(c.op)).append(",\"amount\":").append(q(c.amountRaw)).append(",\"resource\":"); writeSel(sb, c.resource, path + ".resource"); }
        else if (node instanceof Hole h) sb.append(",\"expected\":").append(q(h.expected));
        try { String preview = emit(dialect, node); sb.append(",\"preview\":").append(q(preview)); } catch (RuntimeException ignored) { }
        sb.append('}');
    }

    private static void writeSel(StringBuilder sb, SelNode node, String path) {
        if (node == null) { sb.append("null"); return; }
        sb.append("{\"path\":").append(q(path)).append(",\"kind\":").append(q(node.kind()));
        if (node instanceof SelLeaf leaf) { sb.append(",\"base\":").append(q(leaf.base)); }
        else if (node instanceof SelUnion u) { sb.append(",\"left\":"); writeSel(sb, u.left, path + ".left"); sb.append(",\"right\":"); writeSel(sb, u.right, path + ".right"); }
        else if (node instanceof SelDiff d) { sb.append(",\"left\":"); writeSel(sb, d.left, path + ".left"); sb.append(",\"right\":"); writeSel(sb, d.right, path + ".right"); }
        else if (node instanceof SelGroup g) { sb.append(",\"child\":"); writeSel(sb, g.child, path + ".child"); }
        else if (node instanceof SelMany m) { sb.append(",\"items\":["); for (int i = 0; i < m.children.size(); i++) { if (i > 0) sb.append(','); writeSel(sb, m.children.get(i), path + ".items[" + i + "]"); } sb.append(']'); }
        try { String preview = renderSel(node); sb.append(",\"preview\":").append(q(preview)); } catch (RuntimeException ignored) { }
        sb.append('}');
    }

    private static String q(String value) {
        if (value == null) return "null";
        var sb = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> { if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c); }
            }
        }
        return sb.append('"').toString();
    }
}
