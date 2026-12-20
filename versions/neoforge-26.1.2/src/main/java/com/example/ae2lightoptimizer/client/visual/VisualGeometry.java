package com.example.ae2lightoptimizer.client.visual;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure mechanical geometry for the visual editor: mortise/tongue seams, continuous C-frames,
 * branch rails, structural socket kinds and recursive bounds. Screen drawing and hit tests use these
 * rectangles so shape, clipping and drop targets agree.
 */
public final class VisualGeometry {
    private VisualGeometry() {}

    /** Vertical overlap band reserved at the top of every statement for the previous block's tongue. */
    public static final int SEAM = 3;
    public static final int TONGUE_W = 10;
    public static final int TONGUE_X_OFFSET = 12;
    public static final int BEAM_W = 10;
    public static final int HOOK_W = 6;
    public static final int HOOK_H = 7;
    public static final int FOOT_H = 10;
    public static final int HEADER_H = 14;
    public static final int CONDITION_HEADER_H = 18;

    public record Rect(int x, int y, int w, int h) {
        public Rect {
            if (w < 0 || h < 0) throw new IllegalArgumentException("Negative rect");
        }
        public int right() { return x + w; }
        public int bottom() { return y + h; }
        public boolean contains(double px, double py) { return px >= x && px < x + w && py >= y && py < y + h; }
        public boolean intersects(Rect other) { return x < other.right() && other.x < right() && y < other.bottom() && other.y < bottom(); }
        public Rect union(Rect other) {
            int nx = Math.min(x, other.x), ny = Math.min(y, other.y);
            return new Rect(nx, ny, Math.max(right(), other.right()) - nx, Math.max(bottom(), other.bottom()) - ny);
        }
        public Rect clip(Rect other) {
            int nx = Math.max(x, other.x), ny = Math.max(y, other.y);
            int r = Math.min(right(), other.right()), b = Math.min(bottom(), other.bottom());
            return r <= nx || b <= ny ? null : new Rect(nx, ny, r - nx, b - ny);
        }
    }

    /** One statement's top mortise cavity and its outgoing bottom tongue. */
    public record Seam(Rect mortise, Rect tongue) {}

    public static Rect notchBand(Rect block) { return new Rect(block.x() + TONGUE_X_OFFSET, block.y(), TONGUE_W, SEAM); }

    /** Tongue of previous statement fills the next statement's top mortise exactly. */
    public static Seam seam(Rect previous, Rect next) {
        Rect mortise = notchBand(next);
        Rect tongue = new Rect(mortise.x(), mortise.y(), mortise.w(), SEAM);
        return new Seam(mortise, tongue);
    }

    /** Adjacent statements in one list must touch: next starts at previous bottom. */
    public static boolean interlocked(Rect previous, Rect next) {
        return next.y() == previous.bottom() && previous.x() == next.x()
                && notchBand(previous).x() == notchBand(next).x();
    }

    /**
     * Continuous C-frame: shoulder across the top, left beam continuous from shoulder to foot,
     * bottom hook foot with an upward inner lip, and an interior socket region.
     */
    public record CFrame(Rect shoulder, Rect leftBeam, Rect bottomFoot, Rect hookLip, Rect socket, int contentTop) {}

    public static CFrame cFrame(int x, int y, int w, int h, int headerH) {
        int top = y + SEAM;
        int footY = Math.max(top + headerH, y + h - FOOT_H);
        var shoulder = new Rect(x, top, w, headerH);
        var beam = new Rect(x, top, BEAM_W, Math.max(0, footY + FOOT_H - top));
        var foot = new Rect(x, footY, w, FOOT_H);
        var lip = new Rect(x + w - HOOK_W, footY - HOOK_H, HOOK_W, HOOK_H + FOOT_H);
        var socket = new Rect(x + BEAM_W, top + headerH, Math.max(0, w - BEAM_W), Math.max(0, footY - (top + headerH)));
        return new CFrame(shoulder, beam, foot, lip, socket, top + headerH);
    }

    /** Horizontal branch rail across a container/card (if/else-if/else shoulders and dividers). */
    public static Rect branchRail(int x, int width, int y, int height) { return new Rect(x, y, width, Math.max(2, height)); }

    public enum SocketShape { HEX_LOGIC, ROUND_GAUGE, LABEL_TENON, RESOURCE_STEPPED_DIAMOND, NONE }

    /** Slot shape by AST node kind. Boolean logic uses hex/diamond; numeric/count values use round-ended gauge. */
    public static SocketShape slotShape(ConditionExpr.Node node) {
        if (node == null) return SocketShape.NONE;
        if (node instanceof ConditionExpr.Hole hole) {
            return switch (hole.holeKind) {
                case BOOL -> SocketShape.HEX_LOGIC;
                case SCALAR -> SocketShape.ROUND_GAUGE;
                case SELECTOR -> SocketShape.RESOURCE_STEPPED_DIAMOND;
            };
        }
        if (node instanceof ConditionExpr.NumberLiteral || node instanceof ConditionExpr.Count) return SocketShape.ROUND_GAUGE;
        if (node instanceof ConditionExpr.BoolLiteral) return SocketShape.HEX_LOGIC;
        if (node.kind() == ConditionExpr.Kind.SELECTOR) return SocketShape.RESOURCE_STEPPED_DIAMOND;
        return SocketShape.HEX_LOGIC;
    }

    /** Slot shape for an editable field inside a structured expression block. */
    public static SocketShape fieldShape(ConditionExpr.Node owner, String field) {
        if (owner == null || field == null) return SocketShape.NONE;
        if (field.equals("tag") || field.equals("label")) return SocketShape.LABEL_TENON;
        if (field.equals("quantity") || field.equals("value") || field.equals("number") || field.equals("amount")) return SocketShape.ROUND_GAUGE;
        if (field.equals("text")) return SocketShape.RESOURCE_STEPPED_DIAMOND;
        return SocketShape.NONE;
    }

    public static boolean binary(ConditionExpr.Node node) { return node instanceof ConditionExpr.BoolOr || node instanceof ConditionExpr.BoolAnd || node instanceof ConditionExpr.Compare || node instanceof ConditionExpr.SelectorUnion || node instanceof ConditionExpr.SelectorDifference; }
    public static boolean unary(ConditionExpr.Node node) { return node instanceof ConditionExpr.BoolNot || node instanceof ConditionExpr.BoolGroup || node instanceof ConditionExpr.SelectorGroup; }

    /** Direct child paths of an expression node in visual/top-to-bottom order. */
    public static List<String> childPaths(ConditionExpr.Node node) {
        var out = new ArrayList<String>();
        if (node instanceof ConditionExpr.BoolOr n) { out.add(n.left.path); out.add(n.right.path); }
        else if (node instanceof ConditionExpr.BoolAnd n) { out.add(n.left.path); out.add(n.right.path); }
        else if (node instanceof ConditionExpr.BoolNot n) out.add(n.child.path);
        else if (node instanceof ConditionExpr.BoolGroup n) out.add(n.child.path);
        else if (node instanceof ConditionExpr.Compare n) { out.add(n.left.path); out.add(n.right.path); }
        else if (node instanceof ConditionExpr.Count n) out.add(n.resource.path);
        else if (node instanceof ConditionExpr.SfmCompare n) out.add(n.resource.path);
        else if (node instanceof ConditionExpr.SelectorUnion n) { out.add(n.left.path); out.add(n.right.path); }
        else if (node instanceof ConditionExpr.SelectorDifference n) { out.add(n.left.path); out.add(n.right.path); }
        else if (node instanceof ConditionExpr.SelectorGroup n) out.add(n.child.path);
        else if (node instanceof ConditionExpr.SelectorMany n) for (var c : n.children) out.add(c.path);
        return out;
    }

    public record Span(String path, Rect bounds) {}

    /** Unions each node's own rows with all descendant rows so parent frames really wrap child blocks. */
    public static List<Span> recursiveBounds(List<Span> ownRows) {
        var order = new ArrayList<String>();
        var result = new ArrayList<Span>();
        for (int i = 0; i < ownRows.size(); i++) {
            var row = ownRows.get(i);
            if (!order.contains(row.path())) order.add(row.path());
        }
        for (String path : order) {
            Rect bounds = null;
            String prefix = path + ".";
            for (var row : ownRows) if (row.path().equals(path) || row.path().startsWith(prefix)) bounds = bounds == null ? row.bounds() : bounds.union(row.bounds());
            if (bounds != null) result.add(new Span(path, bounds));
        }
        return result;
    }

    /** Largest rectangle inside the viewport; null when fully scrolled out. Shape clipping uses this intersection. */
    public static Rect clipViewport(Rect shape, Rect viewport) { return shape.clip(viewport); }

    /** Sequential seam targets inside a list of sibling block rectangles. */
    public static List<Seam> sequenceSeams(List<Rect> siblings) {
        var out = new ArrayList<Seam>();
        for (int i = 0; i + 1 < siblings.size(); i++) {
            Rect a = siblings.get(i), b = siblings.get(i + 1);
            if (interlocked(a, b)) out.add(seam(a, b));
        }
        return out;
    }
}
