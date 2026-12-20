package com.example.ae2lightoptimizer.client.visual;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class VisualMechanicsTest {
    private static VisualExpressionLayout.Box first(VisualExpressionLayout.Layout l, VisualExpressionLayout.Shape s) {
        return l.boxes.stream().filter(b -> b.shape() == s).findFirst().orElseThrow(() -> new AssertionError("missing " + s));
    }
    private static List<VisualExpressionLayout.Box> boxesOf(VisualExpressionLayout.Layout l, VisualExpressionLayout.Shape s) {
        var out = new ArrayList<VisualExpressionLayout.Box>();
        for (var b : l.boxes) if (b.shape() == s) out.add(b);
        return out;
    }
    private static void assertInside(VisualExpressionLayout.Box parent, VisualExpressionLayout.Box child) {
        assertTrue(child.x() >= parent.x() && child.y() >= parent.y() && child.x() + child.w() <= parent.x() + parent.w()
                && child.y() + child.h() <= parent.y() + parent.h(), "child " + child.path() + " must be embedded inside " + parent.path());
    }

    @Test void booleanOperatorsHaveRealChildSlotsInsideParentFrames() {
        var and = VisualExpressionLayout.layout(VisualExpression.parseNative("A has minecraft:iron_ingot > 0 and B has #c:ingots = 2"), 172);
        var andParent = first(and, VisualExpressionLayout.Shape.BOOLEAN_AND);
        var andSeams = and.seams.stream().filter(s -> s.parentPath().equals("root")).toList();
        assertEquals(2, andSeams.size(), "AND must expose exactly two child sockets");
        assertEquals(0, andSeams.get(0).slotIndex());
        assertEquals(1, andSeams.get(1).slotIndex());
        long andCompares = and.boxes.stream().filter(b -> b.path().equals("root.left") || b.path().equals("root.right")).count();
        assertEquals(2, andCompares);
        for (var b : and.boxes) if (b.path().startsWith("root.left") || b.path().startsWith("root.right")) assertInside(andParent, b);
        assertTrue(andParent.h() > 40);

        var or = VisualExpressionLayout.layout(VisualExpression.parseNative("true or false"), 172);
        assertEquals(2, or.seams.stream().filter(s -> s.parentPath().equals("root")).count());
        assertEquals(VisualExpressionLayout.Shape.BOOLEAN_OR, first(or, VisualExpressionLayout.Shape.BOOLEAN_OR).shape());
        assertEquals(2, boxesOf(or, VisualExpressionLayout.Shape.LITERAL_BOOL).size());

        var not = VisualExpressionLayout.layout(VisualExpression.parseNative("not true"), 172);
        var notParent = first(not, VisualExpressionLayout.Shape.BOOLEAN_NOT);
        assertEquals(1, not.seams.stream().filter(s -> s.parentPath().equals("root")).count(), "NOT has a single child socket");
        var inner = first(not, VisualExpressionLayout.Shape.LITERAL_BOOL);
        assertInside(notParent, inner);
        assertEquals(VisualExpressionLayout.Shape.BOOLEAN_GROUP, first(VisualExpressionLayout.layout(VisualExpression.parseNative("(true)"), 172), VisualExpressionLayout.Shape.BOOLEAN_GROUP).shape());

        var nested = VisualExpressionLayout.layout(VisualExpression.parseNative("not (true or false) and A has minecraft:iron_ingot > 0"), 172);
        var outerAnd = first(nested, VisualExpressionLayout.Shape.BOOLEAN_AND);
        var innerNot = first(nested, VisualExpressionLayout.Shape.BOOLEAN_NOT);
        assertInside(outerAnd, innerNot);
        var innerOr = first(nested, VisualExpressionLayout.Shape.BOOLEAN_OR);
        assertInside(innerNot, innerOr);
        assertInside(outerAnd, innerOr);
        long deepSeams = nested.seams.stream().filter(s -> s.parentPath().startsWith("root.left")).count();
        assertTrue(deepSeams >= 2, "nested sockets must be laid out recursively");
    }

    @Test void comparatorUsesDiamondOperatorGaugeAndDistinctDeviceResourceShapes() {
        var l = VisualExpressionLayout.layout(VisualExpression.parseNative("A has #c:ingots >= 4"), 172);
        var compare = first(l, VisualExpressionLayout.Shape.COMPARE);
        var diamond = first(l, VisualExpressionLayout.Shape.DIAMOND_OP);
        assertEquals(">=", compare.text());
        assertEquals(">=", diamond.text());
        assertInside(compare, diamond);
        var left = l.boxes.stream().filter(b -> b.path().equals("root.left")).findFirst().orElseThrow();
        var right = l.boxes.stream().filter(b -> b.path().equals("root.right")).findFirst().orElseThrow();
        assertInside(compare, left); assertInside(compare, right);
        assertEquals(VisualExpressionLayout.Shape.TAG_HAS, left.shape());
        assertEquals(VisualExpressionLayout.Shape.NUMBER_GAUGE, right.shape(), "quantity compared against a count uses the round-ended stepped gauge slot");
        assertEquals(1, boxesOf(l, VisualExpressionLayout.Shape.DIAMOND_OP).size());
        assertTrue(l.seams.stream().anyMatch(s -> s.parentPath().equals("root") && s.slotIndex() == 0));
        assertTrue(l.seams.stream().anyMatch(s -> s.parentPath().equals("root") && s.slotIndex() == 1));

        // Device tag tenon and resource leaf groove are distinct shapes; boolean literal uses its own hex slot.
        var hasTag = l.boxes.stream().filter(b -> b.path().equals("root.left.tag")).findFirst().orElseThrow();
        assertEquals(VisualExpressionLayout.Shape.DEVICE_TAG, hasTag.shape());
        assertTrue(hasTag.h() <= 14, "device label is a slim round-ended tenon");
        assertEquals(VisualExpressionLayout.Shape.SELECTOR_LEAF, l.boxes.stream().filter(b -> b.path().equals("root.left.resource")).findFirst().orElseThrow().shape());
        var boolCmp = VisualExpressionLayout.layout(VisualExpression.parseNative("true = false"), 172);
        assertEquals(2, boxesOf(boolCmp, VisualExpressionLayout.Shape.LITERAL_BOOL).size());
        var gaugeCmp = VisualExpressionLayout.layout(VisualExpression.parseNative("a has minecraft:stone < -5"), 172);
        assertEquals(VisualExpressionLayout.Shape.NUMBER_GAUGE, gaugeCmp.boxes.stream().filter(b -> b.path().equals("root.right")).findFirst().orElseThrow().shape());
        // Vertical fallback on narrow width still keeps diamond between both operand sockets.
        var narrow = VisualExpressionLayout.layout(VisualExpression.parseNative("A has minecraft:iron_ingot & #c:ingots > 0"), 120);
        var nd = first(narrow, VisualExpressionLayout.Shape.DIAMOND_OP);
        var nc = first(narrow, VisualExpressionLayout.Shape.COMPARE);
        assertInside(nc, nd);
    }

    @Test void compactComparisonGivesUnusedNumericWidthToTheItem() {
        var expr = VisualExpression.parseNative("Output has minecraft:iron_ingot > 0 and true");
        var l = VisualExpressionLayout.layout(expr, 170);
        var frame = first(l, VisualExpressionLayout.Shape.COMPARE);
        var item = first(l, VisualExpressionLayout.Shape.SELECTOR_LEAF);
        var op = first(l, VisualExpressionLayout.Shape.DIAMOND_OP);
        var n = first(l, VisualExpressionLayout.Shape.NUMBER_GAUGE);
        assertTrue(item.w() >= 70, "leave room for the item renderer and Iron Ingot");
        assertTrue(item.x() + item.w() <= op.x() && op.x() + op.w() <= n.x());
        assertInside(frame, item);
        assertInside(frame, op);
        assertInside(frame, n);
    }

    @Test void resourceSelectorsNestAsRealGrooveFramesAndExclusions() {
        var l = VisualExpressionLayout.layout(VisualExpression.parseNative("A has (#c:ingots & minecraft:stone) ! (minecraft:gold_ingot, minecraft:iron_nugget) > 0"), 172);
        var tagHas = first(l, VisualExpressionLayout.Shape.TAG_HAS);
        var diff = first(l, VisualExpressionLayout.Shape.SELECTOR_DIFF);
        assertEquals("root.left.resource", diff.path());
        assertTrue(diff.slotRoot(), "root of a compound selector is exposed as a protected compound slot");
        assertInside(tagHas, diff);
        var union = first(l, VisualExpressionLayout.Shape.SELECTOR_UNION);
        var many = first(l, VisualExpressionLayout.Shape.SELECTOR_EXCLUDE_LIST);
        assertInside(diff, union); assertInside(diff, many);
        var leaves = boxesOf(l, VisualExpressionLayout.Shape.SELECTOR_LEAF);
        assertEquals(4, leaves.size(), "every leaf inside the compound selector is its own leaf slot");
        for (var leaf : leaves) {
            assertTrue(leaf.slotLeaf());
            assertTrue(leaf.dropTarget());
            String owner = leaf.path().substring(0, leaf.path().lastIndexOf('.'));
            assertNotNull(l.boxes.stream().filter(b -> b.path().startsWith(owner) || b.path().equals(owner)).findFirst().orElse(null) != null ? "ok" : null);
        }
        assertEquals("root.left.resource.left.child.left", leaves.stream().filter(b -> b.text().equals("#c:ingots")).findFirst().orElseThrow().path());
        assertTrue(l.seams.stream().anyMatch(s -> s.parentPath().equals("root.left.resource.right") && s.slotIndex() == 0));
        assertTrue(l.seams.stream().anyMatch(s -> s.parentPath().equals("root.left.resource.right") && s.slotIndex() == 1));
        // Empty holes keep bool vs scalar gauge shapes distinct.
        var holeLayout = VisualExpressionLayout.layout(new VisualExpression.And(new VisualExpression.Hole("bool"), new VisualExpression.Hole("scalar")), 172);
        assertEquals(1, boxesOf(holeLayout, VisualExpressionLayout.Shape.HOLE_BOOL).size());
        assertEquals(1, boxesOf(holeLayout, VisualExpressionLayout.Shape.HOLE_SCALAR).size());
    }

    @Test void sfmCompareEmbedsDeviceLabelGaugeAmountAndResourceSelector() {
        var l = VisualExpressionLayout.layout(VisualExpression.parseSfm("overall \"Main Store\" HAS ge 7 item:minecraft:iron_ingot"), 172);
        var cmp = first(l, VisualExpressionLayout.Shape.SFM_COMPARE);
        assertTrue(cmp.text().contains("overall") && cmp.text().contains("GE"), cmp.text());
        var label = l.boxes.stream().filter(b -> b.path().equals("root.label")).findFirst().orElseThrow();
        var amount = l.boxes.stream().filter(b -> b.path().equals("root.amount")).findFirst().orElseThrow();
        var res = l.boxes.stream().filter(b -> b.path().equals("root.resource")).findFirst().orElseThrow();
        assertEquals(VisualExpressionLayout.Shape.DEVICE_TAG, label.shape());
        assertEquals(VisualExpressionLayout.Shape.NUMBER_GAUGE, amount.shape());
        assertEquals(VisualExpressionLayout.Shape.SELECTOR_LEAF, res.shape());
        assertEquals("minecraft::item/minecraft:iron_ingot", res.text());
        for (var b : List.of(label, amount, res)) assertInside(cmp, b);
        assertEquals(3, l.seams.stream().filter(s -> s.parentPath().equals("root")).count());
    }

    @Test void workspaceTenonMortiseGeometrySeatsAndFootClosesFrame() {
        assertTrue(VisualExpressionLayout.tongueSeatsInNextMortise(20, 30));
        int[] tongue = VisualExpressionLayout.tongueRect(20, 30);
        int[] mortise = VisualExpressionLayout.mortiseRect(20, 30 + VisualExpressionLayout.STATEMENT_PITCH);
        assertEquals(30 + 18, tongue[1]);
        assertEquals(30 + 18, mortise[1]);
        assertTrue(tongue[0] > mortise[0] && tongue[0] + tongue[2] < mortise[0] + mortise[2], "tongue has a 1px inset gap inside the mortise for light/dark bevels");
        assertEquals(4, tongue[3]);
        assertTrue(VisualExpressionLayout.FOOT_PITCH > 6 + 4, "container hook foot closes with a gap before an independent next statement");
    }
}
