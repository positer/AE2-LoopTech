package com.example.ae2lightoptimizer.client.visual;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure recursive mechanical layout for the condition block editor. Each logical operator is a
 * real frame with child slots embedded inside its bounds (AND/OR: two sockets, NOT: one socket,
 * Compare: diamond operator with left/right operand sockets); scalar gauges, device tag tenons and
 * resource selector grooves have distinct shapes. Coordinates are relative to the content origin.
 */
public final class VisualExpressionLayout {
    public enum Shape {
        BOOLEAN_AND, BOOLEAN_OR, BOOLEAN_NOT, BOOLEAN_GROUP,
        COMPARE, DIAMOND_OP,
        LITERAL_BOOL, NUMBER_GAUGE, HOLE_BOOL, HOLE_SCALAR,
        HAS_ALL, HAS_IN, TAG_HAS, SFM_COMPARE,
        DEVICE_TAG,
        SELECTOR_LEAF, SELECTOR_HOLE, SELECTOR_UNION, SELECTOR_DIFF, SELECTOR_GROUP, SELECTOR_EXCLUDE_LIST
    }

    public record Box(int x, int y, int w, int h, String path, String kind, Shape shape, String text,
            String targetPath, boolean slotLeaf, boolean slotRoot, boolean dropTarget, boolean selectable,
            VisualExpression.Node expr, VisualExpression.SelNode sel, int slotIndex, String ownerExprPath, String ownerPin) {}

    public record Seam(int x, int y, int w, int h, String parentPath, int slotIndex, String childPath) {}

    public static final class Layout {
        public final List<Box> boxes;
        public final List<Seam> seams;
        public final int width, height;
        Layout(List<Box> boxes, List<Seam> seams, int width, int height) {
            this.boxes = List.copyOf(boxes); this.seams = List.copyOf(seams); this.width = width; this.height = height;
        }
    }

    private static final class Block {
        int w, h;
        final List<Box> boxes = new ArrayList<>();
        final List<Seam> seams = new ArrayList<>();
    }

    /** Shared workspace tenon geometry (pixels at the 427x240 virtual canvas scale). */
    public static final int NOTCH_OFFSET_X = 14, NOTCH_W = 16, TENON_W = 14, TENON_H = 4, STATEMENT_PITCH = 18, FOOT_PITCH = 14;
    /** Tongue protrudes from the bottom of a statement block into the next block's top mortise. */
    public static int[] tongueRect(int blockX, int blockY) { return new int[]{blockX + NOTCH_OFFSET_X + 1, blockY + 18, TENON_W, TENON_H}; }
    /** Empty mortise cut into the top shoulders of the following statement at pitch 18. */
    public static int[] mortiseRect(int blockX, int blockY) { return new int[]{blockX + NOTCH_OFFSET_X, blockY, NOTCH_W, TENON_H}; }
    public static boolean tongueSeatsInNextMortise(int blockX, int blockY) {
        int[] t = tongueRect(blockX, blockY), m = mortiseRect(blockX, blockY + STATEMENT_PITCH);
        return t[0] >= m[0] && t[0] + t[2] <= m[0] + m[2] && t[1] >= m[1] && t[1] + t[3] <= m[1] + m[3];
    }

    private VisualExpressionLayout() {}

    private static int textW(String text, int min, int max) {
        int w = 14;
        for (int i = 0; i < text.length(); i++) w += text.charAt(i) < 128 ? 6 : 9;
        return Math.max(min, Math.min(max, w));
    }

    private static void shift(Block child, int dx, int dy, Block parent, String parentPath, int slotIndex) {
        for (Box b : child.boxes) parent.boxes.add(new Box(b.x() + dx, b.y() + dy, b.w(), b.h(), b.path(), b.kind(), b.shape(), b.text(),
                b.targetPath(), b.slotLeaf(), b.slotRoot(), b.dropTarget(), b.selectable(), b.expr(), b.sel(), b.slotIndex(), b.ownerExprPath(), b.ownerPin()));
        for (Seam s : child.seams) parent.seams.add(new Seam(s.x() + dx, s.y() + dy, s.w(), s.h(), s.parentPath(), s.slotIndex(), s.childPath()));
        parent.seams.add(new Seam(dx, dy, child.w, child.h, parentPath, slotIndex, child.boxes.isEmpty() ? "" : child.boxes.get(0).path()));
    }

    public static Layout layout(VisualExpression.Node root, int maxWidth) {
        int maxW = Math.max(80, maxWidth);
        Block b = layoutNode(root, "root", maxW, "", "");
        int pad = 2;
        var boxes = new ArrayList<Box>();
        for (Box x : b.boxes) boxes.add(new Box(x.x() + pad, x.y() + pad, x.w(), x.h(), x.path(), x.kind(), x.shape(), x.text(),
                x.targetPath(), x.slotLeaf(), x.slotRoot(), x.dropTarget(), x.selectable(), x.expr(), x.sel(), x.slotIndex(), x.ownerExprPath(), x.ownerPin()));
        var seams = new ArrayList<Seam>();
        for (Seam s : b.seams) seams.add(new Seam(s.x() + pad, s.y() + pad, s.w(), s.h(), s.parentPath(), s.slotIndex(), s.childPath()));
        return new Layout(boxes, seams, Math.max(1, b.w + pad * 2), Math.max(1, b.h + pad * 2));
    }

    private static Block layoutNode(VisualExpression.Node node, String path, int maxW, String ownerExprPath, String ownerPin) {
        if (node == null) return hole("bool", path, maxW, ownerExprPath, ownerPin);
        if (node instanceof VisualExpression.Hole hole) return hole(hole.expected, path, maxW, ownerExprPath, ownerPin);
        if (node instanceof VisualExpression.Bool bool) {
            var b = new Block(); int w = textW(bool.value ? "true" : "false", 30, maxW);
            b.w = w; b.h = 15;
            b.boxes.add(new Box(0, 0, w, 15, path, bool.kind(), Shape.LITERAL_BOOL, bool.value ? "true" : "false", path, false, false, true, true, bool, null, 0, ownerExprPath, ownerPin));
            return b;
        }
        if (node instanceof VisualExpression.Number number) {
            var b = new Block(); int w = textW(number.raw, 26, maxW);
            b.w = w; b.h = 15;
            b.boxes.add(new Box(0, 0, w, 15, path, number.kind(), Shape.NUMBER_GAUGE, number.raw, path, false, false, true, true, number, null, 0, ownerExprPath, ownerPin));
            return b;
        }
        if (node instanceof VisualExpression.Or or) return layoutBinary(or, path, maxW, Shape.BOOLEAN_OR, "OR", or.left, or.right, ownerExprPath, ownerPin);
        if (node instanceof VisualExpression.And and) return layoutBinary(and, path, maxW, Shape.BOOLEAN_AND, "AND", and.left, and.right, ownerExprPath, ownerPin);
        if (node instanceof VisualExpression.Not not) return layoutUnary(not, path, maxW, Shape.BOOLEAN_NOT, "NOT", not.child, ownerExprPath, ownerPin);
        if (node instanceof VisualExpression.Group group) return layoutUnary(group, path, maxW, Shape.BOOLEAN_GROUP, "( )", group.child, ownerExprPath, ownerPin);
        if (node instanceof VisualExpression.Compare compare) return layoutCompare(compare, path, maxW, ownerExprPath, ownerPin);
        if (node instanceof VisualExpression.HasAll has) {
            Block sel = layoutSelector(has.resource, path + ".resource", maxW - 16, path, "resource");
            var b = new Block(); int header = 13;
            b.w = Math.max(64, sel.w + 16);
            b.h = header + 3 + sel.h + 5;
            b.boxes.add(new Box(0, 0, b.w, b.h, path, has.kind(), Shape.HAS_ALL, "has", path, false, false, true, true, has, null, 0, ownerExprPath, ownerPin));
            shift(sel, 8, header + 3, b, path, 0);
            return b;
        }
        if (node instanceof VisualExpression.TagHas has) {
            Block sel = layoutSelector(has.resource, path + ".resource", maxW - 16, path, "resource");
            var tag = tagBlock(has.tag, path + ".tag", maxW - 16, has, path, "tag");
            var b = new Block(); int header = 13;
            int tagY = header + 3, selY = tagY + tag.h + 3;
            b.w = Math.max(72, Math.max(tag.w, sel.w) + 16);
            b.h = selY + sel.h + 5;
            b.boxes.add(new Box(0, 0, b.w, b.h, path, has.kind(), Shape.TAG_HAS, "tag has", path, false, false, true, true, has, null, 0, ownerExprPath, ownerPin));
            shift(tag, 8, tagY, b, path, 0);
            shift(sel, 8, selY, b, path, 1);
            return b;
        }
        if (node instanceof VisualExpression.HasIn has) {
            Block sel = layoutSelector(has.resource, path + ".resource", maxW - 16, path, "resource");
            var tag = tagBlock(has.tag, path + ".tag", maxW - 16, has, path, "tag");
            var b = new Block(); int header = 13;
            int selY = header + 3, tagY = selY + sel.h + 3;
            b.w = Math.max(76, Math.max(tag.w, sel.w) + 16);
            b.h = tagY + tag.h + 5;
            b.boxes.add(new Box(0, 0, b.w, b.h, path, has.kind(), Shape.HAS_IN, "has in", path, false, false, true, true, has, null, 0, ownerExprPath, ownerPin));
            shift(sel, 8, selY, b, path, 0);
            shift(tag, 8, tagY, b, path, 1);
            return b;
        }
        if (node instanceof VisualExpression.SfmCompare compare) {
            Block sel = layoutSelector(compare.resource, path + ".resource", maxW - 16, path, "resource");
            var label = tagBlock(compare.label, path + ".label", maxW - 16, compare, path, "label");
            int amountW = textW(compare.amountRaw == null ? "0" : compare.amountRaw, 34, Math.max(34, maxW - 16));
            var amount = new Block(); amount.w = amountW; amount.h = 15;
            amount.boxes.add(new Box(0, 0, amountW, 15, path + ".amount", "number", Shape.NUMBER_GAUGE, compare.amountRaw == null ? "0" : compare.amountRaw, path + ".amount", false, false, false, true, compare, null, 1, path, "amount"));
            var b = new Block(); int header = 13;
            int labelY = header + 3, amountY = labelY + label.h + 3, selY = amountY + amount.h + 3;
            b.w = Math.max(84, Math.max(label.w, Math.max(amount.w, sel.w)) + 16);
            b.h = selY + sel.h + 5;
            String opWord = switch (compare.op == null ? "" : compare.op) { case ">", "gt", "GT" -> "GT"; case "<", "lt", "LT" -> "LT"; case ">=", "ge", "GE" -> "GE"; case "<=", "le", "LE" -> "LE"; default -> "EQ"; };
            String title = (compare.overall ? "overall " : "") + "HAS " + opWord;
            b.boxes.add(new Box(0, 0, b.w, b.h, path, compare.kind(), Shape.SFM_COMPARE, title, path, false, false, true, true, compare, null, 0, ownerExprPath, ownerPin));
            shift(label, 8, labelY, b, path, 0);
            shift(amount, 8, amountY, b, path, 1);
            shift(sel, 8, selY, b, path, 2);
            return b;
        }
        // Defensive fallback
        var b = new Block(); b.w = 60; b.h = 15;
        b.boxes.add(new Box(0, 0, 60, 15, path, node.kind(), Shape.HOLE_BOOL, node.kind(), path, false, false, true, true, node, null, 0, ownerExprPath, ownerPin));
        return b;
    }

    private static Block hole(String expected, String path, int maxW, String ownerExprPath, String ownerPin) {
        var b = new Block();
        boolean scalar = "scalar".equals(expected);
        b.w = Math.min(maxW, scalar ? 38 : 44); b.h = 15;
        b.boxes.add(new Box(0, 0, b.w, 15, path, "hole", scalar ? Shape.HOLE_SCALAR : Shape.HOLE_BOOL, expected, path, false, false, true, true, new VisualExpression.Hole(expected), null, 0, ownerExprPath, ownerPin));
        return b;
    }

    private static Block tagBlock(String tag, String path, int maxW, VisualExpression.Node owner, String ownerExprPath, String pin) {
        var b = new Block();
        String text = tag == null ? "" : tag;
        b.w = Math.min(maxW, textW(text, 44, Math.max(44, maxW)) + 10); b.h = 14;
        b.boxes.add(new Box(0, 0, b.w, 14, path, "device_tag", Shape.DEVICE_TAG, text, path, false, false, false, true, owner, null, 0, ownerExprPath, pin));
        return b;
    }

    private static Block layoutBinary(VisualExpression.Node node, String path, int maxW, Shape shape, String text, VisualExpression.Node left, VisualExpression.Node right, String ownerExprPath, String ownerPin) {
        int childMax = Math.max(40, maxW - 18);
        Block l = layoutNode(left, path + ".left", childMax, path, "left");
        Block r = layoutNode(right, path + ".right", childMax, path, "right");
        var b = new Block();
        int header = 13, padX = 8, gap = 3;
        int leftY = header + 3, rightY = leftY + l.h + gap;
        b.w = Math.max(58, Math.max(l.w, r.w) + padX * 2);
        b.h = rightY + r.h + 5;
        b.boxes.add(new Box(0, 0, b.w, b.h, path, node.kind(), shape, text, path, false, false, true, true, node, null, 0, ownerExprPath, ownerPin));
        shift(l, padX, leftY, b, path, 0);
        shift(r, padX, rightY, b, path, 1);
        return b;
    }

    private static Block layoutUnary(VisualExpression.Node node, String path, int maxW, Shape shape, String text, VisualExpression.Node child, String ownerExprPath, String ownerPin) {
        Block c = layoutNode(child, path + ".child", Math.max(40, maxW - 18), path, "child");
        var b = new Block();
        int header = 13, padX = 8;
        b.w = Math.max(46, c.w + padX * 2);
        b.h = header + 3 + c.h + 5;
        b.boxes.add(new Box(0, 0, b.w, b.h, path, node.kind(), shape, text, path, false, false, true, true, node, null, 0, ownerExprPath, ownerPin));
        shift(c, padX, header + 3, b, path, 0);
        return b;
    }

    private static Block layoutCompare(VisualExpression.Compare compare, String path, int maxW, String ownerExprPath, String ownerPin) {
        int gap = 3, diamondW = 24, diamondH = 14, padX = 4;
        // Let a short constant give its unused width to the adjacent item socket.
        // Measure the scalar first and visit each subtree only once, even for deep expressions.
        int free = maxW - diamondW - 2 * (gap + padX);
        int half = Math.max(28, free / 2);
        Block l, r;
        if (compare.right instanceof VisualExpression.Number) {
            r = layoutNode(compare.right, path + ".right", half, path, "right");
            int leftRoom = free - r.w;
            l = layoutNode(compare.left, path + ".left", leftRoom >= 64 ? leftRoom : maxW - 16, path, "left");
        } else {
            l = layoutNode(compare.left, path + ".left", half, path, "left");
            int rightRoom = free - l.w;
            r = layoutNode(compare.right, path + ".right", rightRoom >= 64 ? rightRoom : maxW - 16, path, "right");
        }
        var b = new Block();
        String op = compare.op == null ? "=" : compare.op;
        boolean horizontal = l.w + gap + diamondW + gap + r.w + padX * 2 <= maxW;
        if (horizontal) {
            int innerH = Math.max(16, Math.max(l.h, r.h));
            b.w = Math.max(70, l.w + gap + diamondW + gap + r.w + padX * 2);
            b.h = innerH + 10;
            b.boxes.add(new Box(0, 0, b.w, b.h, path, compare.kind(), Shape.COMPARE, op, path, false, false, true, true, compare, null, 0, ownerExprPath, ownerPin));
            int ly = 5 + (innerH - l.h) / 2, ry = 5 + (innerH - r.h) / 2;
            int lx = padX, dx = lx + l.w + gap, rx = dx + diamondW + gap;
            shift(l, lx, ly, b, path, 0);
            shift(r, rx, ry, b, path, 1);
            b.boxes.add(new Box(dx, 5 + (innerH - diamondH) / 2, diamondW, diamondH, path + ".op", "diamond", Shape.DIAMOND_OP, op, path, false, false, false, true, compare, null, 0, ownerExprPath, ownerPin));
        } else {
            int top = 12;
            int lx = Math.max(padX, (Math.max(l.w, r.w) + padX * 2 - l.w) / 2);
            int lY = top;
            int dY = lY + l.h + 2;
            int rx = Math.max(padX, (Math.max(l.w, r.w) + padX * 2 - r.w) / 2);
            int rY = dY + diamondH + 2;
            b.w = Math.max(78, Math.max(l.w, r.w) + padX * 2 + 8);
            b.h = rY + r.h + 5;
            b.boxes.add(new Box(0, 0, b.w, b.h, path, compare.kind(), Shape.COMPARE, op, path, false, false, true, true, compare, null, 0, ownerExprPath, ownerPin));
            shift(l, lx, lY, b, path, 0);
            shift(r, rx, rY, b, path, 1);
            b.boxes.add(new Box(Math.max(padX, (b.w - diamondW) / 2), dY, diamondW, diamondH, path + ".op", "diamond", Shape.DIAMOND_OP, op, path, false, false, false, true, compare, null, 0, ownerExprPath, ownerPin));
        }
        return b;
    }

    /* ---------------- Selector layout ---------------- */

    private static Block layoutSel(VisualExpression.SelNode sel, String path, int maxW, String ownerExprPath, String ownerPin, boolean root) {
        if (sel == null || sel instanceof VisualExpression.SelHole) {
            var b = new Block();
            b.w = Math.min(maxW, 48); b.h = 15;
            b.boxes.add(new Box(0, 0, b.w, 15, path, "selector_hole", Shape.SELECTOR_HOLE, "?", path, false, false, true, false, null, new VisualExpression.SelHole(), 0, ownerExprPath, ownerPin));
            return b;
        }
        if (sel instanceof VisualExpression.SelLeaf leaf) {
            var b = new Block();
            String text = leaf.base == null ? "" : leaf.base;
            b.w = Math.min(maxW, textW(text, 44, Math.max(44, maxW - 4)) + 6);
            b.h = 16;
            b.boxes.add(new Box(0, 0, b.w, 16, path, leaf.kind(), Shape.SELECTOR_LEAF, text, path, true, root, true, true, null, leaf, 0, ownerExprPath, ownerPin));
            return b;
        }
        if (sel instanceof VisualExpression.SelGroup group) {
            Block c = layoutSel(group.child, path + ".child", Math.max(40, maxW - 14), ownerExprPath, ownerPin, false);
            var b = new Block(); int header = 11;
            b.w = Math.max(44, c.w + 14); b.h = header + 2 + c.h + 4;
            b.boxes.add(new Box(0, 0, b.w, b.h, path, group.kind(), Shape.SELECTOR_GROUP, "( )", path, false, root, true, true, null, group, 0, ownerExprPath, ownerPin));
            shift(c, 7, header + 2, b, path, 0);
            return b;
        }
        if (sel instanceof VisualExpression.SelUnion union) {
            return layoutSelBinary(union, path, maxW, Shape.SELECTOR_UNION, "&", union.left, union.right, ownerExprPath, ownerPin, root);
        }
        if (sel instanceof VisualExpression.SelDiff diff) {
            return layoutSelBinary(diff, path, maxW, Shape.SELECTOR_DIFF, "!", diff.left, diff.right, ownerExprPath, ownerPin, root);
        }
        if (sel instanceof VisualExpression.SelMany many) {
            var b = new Block(); int header = 11, padX = 6, gap = 2;
            var children = new ArrayList<Block>();
            for (int i = 0; i < many.children.size(); i++) children.add(layoutSel(many.children.get(i), path + ".items[" + i + "]", Math.max(36, maxW - 18), ownerExprPath, ownerPin, false));
            int w = 54, y = header + 2;
            for (Block c : children) { w = Math.max(w, c.w + padX * 2); y += c.h + gap; }
            b.w = w; b.h = y + 4;
            b.boxes.add(new Box(0, 0, b.w, b.h, path, many.kind(), Shape.SELECTOR_EXCLUDE_LIST, "!(...)", path, false, root, true, true, null, many, 0, ownerExprPath, ownerPin));
            int cy = header + 2;
            for (int i = 0; i < children.size(); i++) { shift(children.get(i), padX, cy, b, path, i); cy += children.get(i).h + gap; }
            if (children.isEmpty()) {
                var hb = layoutSel(new VisualExpression.SelHole(), path, Math.max(36, maxW - 18), ownerExprPath, ownerPin, false);
                shift(hb, padX, header + 2, b, path, 0);
            }
            return b;
        }
        var b = new Block(); b.w = 50; b.h = 16;
        b.boxes.add(new Box(0, 0, 50, 16, path, "selector_hole", Shape.SELECTOR_HOLE, "?", path, false, false, true, false, null, sel, 0, ownerExprPath, ownerPin));
        return b;
    }

    private static Block layoutSelBinary(VisualExpression.SelNode node, String path, int maxW, Shape shape, String title, VisualExpression.SelNode left, VisualExpression.SelNode right, String ownerExprPath, String ownerPin, boolean root) {
        int padX = 6, gap = 2, header = 11;
        Block l = layoutSel(left, path + ".left", Math.max(36, maxW - 18), ownerExprPath, ownerPin, false);
        Block r = layoutSel(right, path + ".right", Math.max(36, maxW - 18), ownerExprPath, ownerPin, false);
        var b = new Block();
        int ly = header + 2, ry = ly + l.h + gap;
        b.w = Math.max(54, Math.max(l.w, r.w) + padX * 2);
        b.h = ry + r.h + 4;
        b.boxes.add(new Box(0, 0, b.w, b.h, path, node.kind(), shape, title, path, false, root, true, true, null, node, 0, ownerExprPath, ownerPin));
        shift(l, padX, ly, b, path, 0);
        shift(r, padX, ry, b, path, 1);
        return b;
    }

    /** Entry point for the resource-selector child of Has/SfmCompare nodes. */
    static Block layoutSelector(VisualExpression.SelNode sel, String path, int maxW, String ownerExprPath, String ownerPin) {
        return layoutSel(sel, path, maxW, ownerExprPath, ownerPin, true);
    }
}
