package com.example.ae2lightoptimizer.client.visual;

import java.util.ArrayList;
import java.util.List;
import static com.example.ae2lightoptimizer.client.visual.VisualAst.*;

/** Canonical pretty-printer used only after structural edits. Field edits patch spans instead. */
public final class VisualEmitter {
    private VisualEmitter() {}

    public static String emit(Dialect dialect, List<Node> root) {
        var lines = new ArrayList<String>();
        if (dialect == Dialect.SFM) emitSfm(root, lines); else emitNative(root, lines);
        return String.join("\n", lines);
    }

    /** Emits one block at top level. Used to create only the inserted/revised block text for surgical edits. */
    public static String emitNode(Dialect dialect, Node node) {
        var lines = new ArrayList<String>();
        if (dialect == Dialect.SFM) {
            if (node instanceof SfmName || node instanceof SfmTrigger) emitSfm(List.of(node), lines);
            else emitSfmItems(List.of(node), lines, 0);
        } else emitNativeNode(node, lines, 0);
        return String.join("\n", lines);
    }

    private static void add(List<String> lines, int level, String text) {
        lines.add("    ".repeat(Math.max(0, level)) + text);
    }

    private static String trim(String value) { return value == null ? "" : value.strip(); }

    private static String quoted(String value) {
        return "\"" + (value == null ? "" : value).replace("\"", "\\\"") + "\"";
    }

    private static String sfmLabelOut(String value) {
        String text = value == null ? "" : value;
        if (text.endsWith("\\")) return text;
        return quoted(text);
    }

    /* ---------------- Native ---------------- */

    private static void emitNative(List<Node> root, List<String> lines) { emitNativeItems(root, lines, 0); }

    private static void emitNativeItems(List<Node> items, List<String> lines, int level) {
        if (items == null) return;
        for (Node node : items) emitNativeNode(node, lines, level);
    }

    private static void emitNativeNode(Node node, List<String> lines, int level) {
        if (node instanceof NativeImport n) add(lines, level, "import " + String.join(", ", n.tags.stream().map(VisualEmitter::trim).toList()));
        else if (node instanceof NativeName n) add(lines, level, "name \"" + (n.value == null ? "" : n.value) + "\"");
        else if (node instanceof NativeFunc n) {
            add(lines, level, "func " + (trim(n.name).isEmpty() ? "@" : trim(n.name)));
            emitNativeItems(n.body, lines, level + 1);
            add(lines, level, "end");
        } else if (node instanceof NativeIf n) emitNativeIf(n, lines, level, "");
        else if (node instanceof NativeWhile n) {
            add(lines, level, "while " + trim(n.condition) + " do");
            emitNativeItems(n.body, lines, level + 1);
        } else if (node instanceof NativeChannel n) {
            add(lines, level, "channel");
            emitNativeItems(n.body, lines, level + 1);
        } else if (node instanceof NativeTransfer n) {
            StringBuilder text = new StringBuilder(n.get ? "get" : "put");
            if (n.must) text.append(" must");
            String amount = trim(n.amount);
            if (!amount.isEmpty()) text.append(' ').append(amount);
            String selector = n.selectorCanonical == null || n.selectorCanonical.isBlank() ? trim(n.selectorRaw) : n.selectorCanonical;
            text.append(' ').append(selector).append(n.get ? " from " : " into ").append(trim(n.dest));
            String face = trim(n.face);
            if (!face.isEmpty()) text.append(" on ").append(face);
            add(lines, level, text.toString());
        } else if (node instanceof NativeTimed n) {
            add(lines, level, n.redstone ? "redstone " + trim(n.tag) + " " + trim(n.value) + " " + trim(n.unit)
                    : "wait " + trim(n.value) + " " + trim(n.unit));
        } else if (node instanceof NativeInteract n) {
            StringBuilder text = new StringBuilder((n.hit ? "hit " : "touch ") + trim(n.target));
            String face = trim(n.face);
            if (!face.isEmpty() && !face.equals("up")) text.append(" on ").append(face);
            if (n.usingItem != null) text.append(" using ").append(trim(n.usingItem)).append(" in ").append(trim(n.usingContainer));
            if (n.holdingCanonical != null && !n.holdingCanonical.isBlank()) text.append(" holding ").append(n.holdingCanonical);
            add(lines, level, text.toString());
        } else if (node instanceof NativeCall n) add(lines, level, trim(n.name).isEmpty() ? "@" : trim(n.name));
        else if (node instanceof NativeSimple n) add(lines, level, n.kind);
        else add(lines, level, "@");
    }

    private static void emitNativeIf(NativeIf n, List<String> lines, int level, String prefix) {
        add(lines, level, prefix + "if " + trim(n.condition) + " do");
        emitNativeItems(n.body, lines, level + 1);
        if (n.elseBody != null) {
            if (n.elseBody.size() == 1 && n.elseBody.get(0) instanceof NativeIf nested) emitNativeIf(nested, lines, level, "else ");
            else {
                add(lines, level, "else");
                emitNativeItems(n.elseBody, lines, level + 1);
            }
        }
    }

    /* ---------------- SFM ---------------- */

    private static void emitSfm(List<Node> root, List<String> lines) {
        for (Node node : root) {
            if (node instanceof SfmName n) add(lines, 0, "NAME " + quoted(n.name));
            else if (node instanceof SfmTrigger trigger) {
                String header;
                if (trigger.pulse) header = "EVERY REDSTONE PULSE DO";
                else {
                    StringBuilder b = new StringBuilder("EVERY ").append(trim(trigger.intervalRaw).isEmpty() ? "1" : trim(trigger.intervalRaw));
                    if (trigger.global) b.append(" GLOBAL");
                    if (trigger.offsetRaw != null && !trim(trigger.offsetRaw).isEmpty()) b.append(" PLUS ").append(trim(trigger.offsetRaw));
                    b.append(' ').append("seconds".equalsIgnoreCase(trigger.unit) ? "SECONDS" : "TICKS").append(" DO");
                    header = b.toString();
                }
                add(lines, 0, header);
                emitSfmItems(trigger.body, lines, 1);
                add(lines, 0, "END");
            }
        }
    }

    private static void emitSfmItems(List<Node> items, List<String> lines, int level) {
        if (items == null) return;
        for (Node node : items) {
            if (node instanceof SfmRoute route) {
                var clauses = new ArrayList<String>();
                for (SfmClause clause : route.clauses) {
                    var parts = new ArrayList<String>();
                    if (clause.must) parts.add("MUST");
                    if (clause.amountRaw != null && !trim(clause.amountRaw).isEmpty()) parts.add(trim(clause.amountRaw));
                    parts.add(clause.baseCanonical == null || clause.baseCanonical.isBlank() ? "minecraft::item" : clause.baseCanonical);
                    clauses.add(String.join(" ", parts));
                }
                String resources = String.join(", ", clauses);
                if (route.exclusionsRaw != null && !route.exclusionsRaw.isBlank()) resources += (resources.isEmpty() ? "" : " ") + "EXCEPT " + route.exclusionsRaw;
                var destinations = route.destinations.stream().map(l -> sfmLabelOut(l.text)).toList();
                var parts = new ArrayList<String>();
                parts.add(route.input ? "INPUT" : "OUTPUT");
                if (!resources.isEmpty()) parts.add(resources);
                parts.add(route.input ? "FROM" : "TO");
                parts.add(String.join(", ", destinations));
                if (route.side != null && !route.side.isBlank()) parts.add(route.side.toUpperCase(java.util.Locale.ROOT) + " SIDE");
                add(lines, level, String.join(" ", parts));
            } else if (node instanceof SfmForget forget) {
                String labels = String.join(", ", forget.labels.stream().map(l -> sfmLabelOut(l.text)).toList());
                add(lines, level, labels.isEmpty() ? "FORGET" : "FORGET " + labels);
            } else if (node instanceof SfmIf conditional) {
                for (int i = 0; i < conditional.branches.size(); i++) {
                    SfmBranch branch = conditional.branches.get(i);
                    add(lines, level, (i == 0 ? "IF " : "ELSE IF ") + trim(branch.condition) + " THEN");
                    emitSfmItems(branch.body, lines, level + 1);
                }
                if (conditional.otherwise != null) {
                    add(lines, level, "ELSE");
                    emitSfmItems(conditional.otherwise, lines, level + 1);
                }
                add(lines, level, "END");
            }
        }
    }
}
