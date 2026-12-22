package com.example.ae2lightoptimizer.client.visual;

import java.util.ArrayList;
import java.util.List;

/** Version-local visual syntax tree. Spans are UTF-16 offsets into the exact edited source. */
public final class VisualAst {
    private VisualAst() {}

    public record Span(int start, int end) {
        public Span {
            if (start < 0 || end < start) throw new IllegalArgumentException("Invalid span");
        }
        public boolean has() { return end > start; }
        public int length() { return end - start; }
    }

    public enum Dialect { NATIVE, SFM }

    public static abstract class Node {
        public String id;
        public final int line;
        protected Node(String id, int line) { this.id = id; this.line = line; }
        public abstract Node copy();
        public abstract String type();
    }

    public abstract static class NativeNode extends Node {
        protected NativeNode(String id, int line) { super(id, line); }
    }

    public abstract static class SfmNode extends Node {
        // SFM statements may span several physical lines.
        public int endLine;
        protected SfmNode(String id, int line) { super(id, line); }
    }

    public static List<Node> copyNodes(List<Node> nodes) {
        var result = new ArrayList<Node>();
        if (nodes != null) for (var node : nodes) result.add(node.copy());
        return result;
    }

    /* ---------------- Native indentation language ---------------- */

    public static final class NativeImport extends NativeNode {
        public final List<String> tags = new ArrayList<>();
        public final List<Span> tagSpans = new ArrayList<>();
        public Span listSpan;
        public NativeImport(String id, int line) { super(id, line); }
        @Override public NativeImport copy() {
            var c = new NativeImport(id, line);
            c.tags.addAll(tags); c.tagSpans.addAll(tagSpans); c.listSpan = listSpan; return c;
        }
        @Override public String type() { return "import"; }
    }

    public static final class NativeName extends NativeNode {
        public String value;
        public Span valueSpan;
        public NativeName(String id, int line) { super(id, line); }
        @Override public NativeName copy() { var c = new NativeName(id, line); c.value = value; c.valueSpan = valueSpan; return c; }
        @Override public String type() { return "name"; }
    }

    public static final class NativeFunc extends NativeNode {
        public String name;
        public Span nameSpan;
        public List<Node> body = new ArrayList<>();
        public int endLine;
        public NativeFunc(String id, int line) { super(id, line); }
        @Override public NativeFunc copy() { var c = new NativeFunc(id, line); c.name = name; c.nameSpan = nameSpan; c.body = copyNodes(body); c.endLine = endLine; return c; }
        @Override public String type() { return "func"; }
    }

    public static final class NativeIf extends NativeNode {
        public String condition;
        public Span conditionSpan;
        public List<Node> body = new ArrayList<>();
        public List<Node> elseBody;
        public int elseLine;
        public NativeIf(String id, int line) { super(id, line); }
        @Override public NativeIf copy() {
            var c = new NativeIf(id, line); c.condition = condition; c.conditionSpan = conditionSpan;
            c.body = copyNodes(body); c.elseBody = elseBody == null ? null : copyNodes(elseBody); c.elseLine = elseLine; return c;
        }
        @Override public String type() { return "if"; }
    }

    public static final class NativeWhile extends NativeNode {
        public String condition;
        public Span conditionSpan;
        public List<Node> body = new ArrayList<>();
        public NativeWhile(String id, int line) { super(id, line); }
        @Override public NativeWhile copy() { var c = new NativeWhile(id, line); c.condition = condition; c.conditionSpan = conditionSpan; c.body = copyNodes(body); return c; }
        @Override public String type() { return "while"; }
    }

    public static final class NativeChannel extends NativeNode {
        public List<Node> body = new ArrayList<>();
        public NativeChannel(String id, int line) { super(id, line); }
        @Override public NativeChannel copy() { var c = new NativeChannel(id, line); c.body = copyNodes(body); return c; }
        @Override public String type() { return "channel"; }
    }

    public static final class NativeTransfer extends NativeNode {
        public boolean get;
        public boolean must;
        public String amount;
        public Span amountSpan;
        public String selectorRaw;
        public String selectorCanonical;
        public Span selectorSpan;
        public String dest;
        public Span destSpan;
        public String face;
        public Span faceSpan;
        public NativeTransfer(String id, int line) { super(id, line); }
        @Override public NativeTransfer copy() {
            var c = new NativeTransfer(id, line);
            c.get = get; c.must = must; c.amount = amount; c.amountSpan = amountSpan;
            c.selectorRaw = selectorRaw; c.selectorCanonical = selectorCanonical; c.selectorSpan = selectorSpan;
            c.dest = dest; c.destSpan = destSpan; c.face = face; c.faceSpan = faceSpan; return c;
        }
        @Override public String type() { return get ? "get" : "put"; }
    }

    public static final class NativeTimed extends NativeNode {
        public boolean redstone;
        public String tag;
        public Span tagSpan;
        public String value;
        public Span valueSpan;
        public String unit;
        public Span unitSpan;
        public NativeTimed(String id, int line) { super(id, line); }
        @Override public NativeTimed copy() {
            var c = new NativeTimed(id, line); c.redstone = redstone; c.tag = tag; c.tagSpan = tagSpan;
            c.value = value; c.valueSpan = valueSpan; c.unit = unit; c.unitSpan = unitSpan; return c;
        }
        @Override public String type() { return redstone ? "redstone" : "wait"; }
    }

    public static final class NativeInteract extends NativeNode {
        public boolean hit;
        public String target;
        public Span targetSpan;
        public String face;
        public Span faceSpan;
        public String usingItem;
        public Span usingItemSpan;
        public String usingContainer;
        public Span usingContainerSpan;
        public String holdingRaw;
        public Span holdingSpan;
        public String holdingCanonical;
        public NativeInteract(String id, int line) { super(id, line); }
        @Override public NativeInteract copy() {
            var c = new NativeInteract(id, line); c.hit = hit; c.target = target; c.targetSpan = targetSpan;
            c.face = face; c.faceSpan = faceSpan; c.usingItem = usingItem; c.usingItemSpan = usingItemSpan;
            c.usingContainer = usingContainer; c.usingContainerSpan = usingContainerSpan;
            c.holdingRaw = holdingRaw; c.holdingSpan = holdingSpan; c.holdingCanonical = holdingCanonical; return c;
        }
        @Override public String type() { return hit ? "hit" : "touch"; }
    }

    public static final class NativeCall extends NativeNode {
        public String name;
        public Span nameSpan;
        public NativeCall(String id, int line) { super(id, line); }
        @Override public NativeCall copy() { var c = new NativeCall(id, line); c.name = name; c.nameSpan = nameSpan; return c; }
        @Override public String type() { return "call"; }
    }

    public static final class NativeSimple extends NativeNode {
        public final String kind;
        public NativeSimple(String id, int line, String kind) { super(id, line); this.kind = kind; }
        @Override public NativeSimple copy() { return new NativeSimple(id, line, kind); }
        @Override public String type() { return kind; }
    }

    /* ---------------- SFM format ---------------- */

    public static final class SfmName extends SfmNode {
        public String name;
        public Span valueSpan;
        public SfmName(String id, int line) { super(id, line); }
        @Override public SfmName copy() { var c = new SfmName(id, line); c.name = name; c.valueSpan = valueSpan; return c; }
        @Override public String type() { return "name"; }
    }

    public static final class SfmTrigger extends SfmNode {
        public boolean pulse;
        public boolean global;
        public String intervalRaw = "1";
        public Span intervalSpan;
        public String unit = "ticks";
        public Span unitSpan;
        public String offsetRaw;
        public Span offsetSpan;
        public List<Node> body = new ArrayList<>();
        public SfmTrigger(String id, int line) { super(id, line); }
        @Override public SfmTrigger copy() {
            var c = new SfmTrigger(id, line); c.pulse = pulse; c.global = global; c.intervalRaw = intervalRaw;
            c.intervalSpan = intervalSpan; c.unit = unit; c.unitSpan = unitSpan; c.offsetRaw = offsetRaw;
            c.offsetSpan = offsetSpan; c.body = copyNodes(body); c.endLine = endLine; return c;
        }
        @Override public String type() { return pulse ? "every_pulse" : "every"; }
    }

    public static final class SfmClause {
        public boolean must;
        public String amountRaw;
        public Span amountSpan;
        /** Exact raw selector tokens, or null when the selector is omitted (defaults to minecraft::item). */
        public String rawSelector;
        public Span selectorSpan;
        public String baseCanonical = "minecraft::item";
        public SfmClause copy() {
            var c = new SfmClause(); c.must = must; c.amountRaw = amountRaw; c.amountSpan = amountSpan;
            c.rawSelector = rawSelector; c.selectorSpan = selectorSpan; c.baseCanonical = baseCanonical; return c;
        }
    }

    public static final class SfmLabel {
        public String text = "";
        public Span span;
        public SfmLabel copy() { var c = new SfmLabel(); c.text = text; c.span = span; return c; }
    }

    public static final class SfmRoute extends SfmNode {
        public boolean input;
        public final List<SfmClause> clauses = new ArrayList<>();
        public String exclusionsRaw = "";
        public String exclusionsCanonical = "";
        public Span exclusionsSpan;
        public final List<SfmLabel> destinations = new ArrayList<>();
        public Span destinationsSpan;
        public String side = "";
        public SfmRoute(String id, int line) { super(id, line); }
        public SfmRoute copy() {
            var c = new SfmRoute(id, line); c.input = input; for (var clause : clauses) c.clauses.add(clause.copy());
            c.exclusionsRaw = exclusionsRaw; c.exclusionsCanonical = exclusionsCanonical; c.exclusionsSpan = exclusionsSpan;
            for (var label : destinations) c.destinations.add(label.copy()); c.destinationsSpan = destinationsSpan; c.side = side; c.endLine = endLine; return c;
        }
        @Override public String type() { return input ? "input" : "output"; }
    }

    public static final class SfmForget extends SfmNode {
        public final List<SfmLabel> labels = new ArrayList<>();
        public Span labelsSpan;
        public SfmForget(String id, int line) { super(id, line); }
        public SfmForget copy() { var c = new SfmForget(id, line); for (var l : labels) c.labels.add(l.copy()); c.labelsSpan = labelsSpan; c.endLine = endLine; return c; }
        @Override public String type() { return "forget"; }
    }

    public static final class SfmBranch {
        public String condition = "";
        public Span conditionSpan;
        public List<Node> body = new ArrayList<>();
        public SfmBranch copy() { var c = new SfmBranch(); c.condition = condition; c.conditionSpan = conditionSpan; c.body = copyNodes(body); return c; }
    }

    public static final class SfmIf extends SfmNode {
        public final List<SfmBranch> branches = new ArrayList<>();
        public List<Node> otherwise;
        public int otherwiseLine;
        public SfmIf(String id, int line) { super(id, line); }
        public SfmIf copy() {
            var c = new SfmIf(id, line); for (var b : branches) c.branches.add(b.copy());
            c.otherwise = otherwise == null ? null : copyNodes(otherwise); c.endLine = endLine; c.otherwiseLine = otherwiseLine; return c;
        }
        @Override public String type() { return otherwise == null ? "if" : "ifelse"; }
    }
}
