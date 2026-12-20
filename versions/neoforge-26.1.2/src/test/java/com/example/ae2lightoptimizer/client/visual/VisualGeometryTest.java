package com.example.ae2lightoptimizer.client.visual;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VisualGeometryTest {
    private static VisualGeometry.Rect rect(int x, int y, int w, int h) { return new VisualGeometry.Rect(x, y, w, h); }

    @Test void sequentialStatementsInterlockTongueIntoNextMortise() {
        var first = rect(115, 51, 202, 45);
        var second = rect(115, first.bottom(), 202, 48);
        assertTrue(VisualGeometry.interlocked(first, second));
        assertFalse(VisualGeometry.interlocked(first, rect(115, first.bottom() + 1, 202, 48)));
        assertEquals(0, second.y() - first.bottom(), "adjacent statements must touch with zero generic gap; SEAM is inside the next block");
        var seam = VisualGeometry.seam(first, second);
        assertEquals(rect(first.x() + VisualGeometry.TONGUE_X_OFFSET, second.y(), VisualGeometry.TONGUE_W, VisualGeometry.SEAM), seam.mortise());
        assertEquals(seam.mortise(), seam.tongue(), "tongue of previous fills next mortise exactly");
        assertTrue(seam.mortise().y() >= second.y() && seam.mortise().bottom() <= second.y() + VisualGeometry.SEAM);
        assertTrue(VisualGeometry.notchBand(first).x() == VisualGeometry.notchBand(second).x());
        var seams = VisualGeometry.sequenceSeams(List.of(first, second, rect(115, second.bottom(), 202, 20)));
        assertEquals(2, seams.size());
    }

    @Test void cFrameHasContinuousBeamShoulderSocketAndUpwardHookFoot() {
        var frame = VisualGeometry.cFrame(10, 6, 202, 153, 24);
        var shoulder = frame.shoulder();
        var beam = frame.leftBeam();
        var foot = frame.bottomFoot();
        var hook = frame.hookLip();
        var socket = frame.socket();
        assertEquals(rect(10, 6 + VisualGeometry.SEAM, 202, 24), shoulder);
        assertEquals(10, beam.x());
        assertEquals(VisualGeometry.BEAM_W, beam.w());
        assertEquals(shoulder.y(), beam.y(), "left beam starts at shoulder top");
        assertEquals(foot.bottom(), beam.bottom(), "left beam runs continuously into bottom foot");
        assertEquals(6 + 153 - VisualGeometry.FOOT_H, foot.y());
        assertEquals(10 + 202 - VisualGeometry.HOOK_W, hook.x(), "hook lip sits on the inner right edge");
        assertTrue(hook.y() < foot.y(), "hook curls upward inside the socket");
        assertEquals(foot.bottom(), hook.bottom(), "hook foot closes flush with frame bottom");
        assertTrue(shoulder.bottom() <= socket.y());
        assertEquals(10 + VisualGeometry.BEAM_W, socket.x(), "socket starts inside the left beam");
        assertTrue(socket.right() <= 10 + 202);
        assertTrue(socket.bottom() <= foot.y());
        assertEquals(shoulder.bottom(), frame.contentTop());
    }

    @Test void expressionSocketShapesDistinguishLogicGaugeLabelAndResource() {
        assertEquals(VisualGeometry.SocketShape.HEX_LOGIC, VisualGeometry.slotShape(ConditionExpr.parse(VisualAst.Dialect.NATIVE, "true or false")));
        assertEquals(VisualGeometry.SocketShape.ROUND_GAUGE, VisualGeometry.slotShape(ConditionExpr.parse(VisualAst.Dialect.NATIVE, "42")));
        assertEquals(VisualGeometry.SocketShape.ROUND_GAUGE, VisualGeometry.slotShape(ConditionExpr.parse(VisualAst.Dialect.NATIVE, "has minecraft:stone")));
        assertEquals(VisualGeometry.SocketShape.RESOURCE_STEPPED_DIAMOND, VisualGeometry.slotShape(((ConditionExpr.Count) ConditionExpr.parse(VisualAst.Dialect.NATIVE, "has #minecraft:planks")).resource));
        assertEquals(VisualGeometry.SocketShape.RESOURCE_STEPPED_DIAMOND, VisualGeometry.slotShape(new ConditionExpr.Hole(ConditionExpr.Kind.SELECTOR)));
        assertEquals(VisualGeometry.SocketShape.HEX_LOGIC, VisualGeometry.slotShape(new ConditionExpr.Hole(ConditionExpr.Kind.BOOL)));
        assertEquals(VisualGeometry.SocketShape.ROUND_GAUGE, VisualGeometry.slotShape(new ConditionExpr.Hole(ConditionExpr.Kind.SCALAR)));
        var compare = ConditionExpr.parse(VisualAst.Dialect.NATIVE, "A has #c:ingots >= 4");
        assertEquals(VisualGeometry.SocketShape.LABEL_TENON, VisualGeometry.fieldShape(((ConditionExpr.Compare) compare).left, "tag"));
        assertEquals(VisualGeometry.SocketShape.ROUND_GAUGE, VisualGeometry.fieldShape(((ConditionExpr.Compare) compare).left, "amount"));
        var sfm = ConditionExpr.parse(VisualAst.Dialect.SFM, "\"Main\" HAS GT 2 minecraft:iron_ingot");
        assertEquals(VisualGeometry.SocketShape.LABEL_TENON, VisualGeometry.fieldShape(sfm, "label"));
        assertEquals(VisualGeometry.SocketShape.ROUND_GAUGE, VisualGeometry.fieldShape(sfm, "quantity"));
        assertEquals(VisualGeometry.SocketShape.RESOURCE_STEPPED_DIAMOND, VisualGeometry.fieldShape(sfm, "text"));
        var mixed = List.of(VisualGeometry.SocketShape.HEX_LOGIC, VisualGeometry.SocketShape.ROUND_GAUGE, VisualGeometry.SocketShape.LABEL_TENON, VisualGeometry.SocketShape.RESOURCE_STEPPED_DIAMOND);
        assertEquals(4, mixed.stream().distinct().count());
    }

    @Test void recursiveBoundsWrapEmbeddedChildrenAndClipOnlyAtViewport() {
        var rows = List.of(
                new VisualGeometry.Span("root", rect(20, 10, 200, 20)),
                new VisualGeometry.Span("root.real", rect(20, 30, 200, 20)),
                new VisualGeometry.Span("root.left", rect(30, 33, 180, 16)), // real path not used; keep parent header only + children below
                new VisualGeometry.Span("root.left.left", rect(40, 50, 160, 16)),
                new VisualGeometry.Span("root.left.right", rect(40, 68, 160, 16)),
                new VisualGeometry.Span("root.right", rect(30, 88, 180, 30)));
        var bounds = VisualGeometry.recursiveBounds(rows);
        var root = bounds.stream().filter(s -> s.path().equals("root")).findFirst().orElseThrow().bounds();
        var left = bounds.stream().filter(s -> s.path().equals("root.left")).findFirst().orElseThrow().bounds();
        assertEquals(rect(20, 10, 200, 108), root, "parent bounds must enclose all descendant rows");
        assertTrue(left.y() >= root.y() && left.bottom() <= root.bottom());
        assertEquals(rect(40, 50, 160, 16), bounds.stream().filter(s -> s.path().equals("root.left.left")).findFirst().orElseThrow().bounds());
        var view = rect(112, 27, 210, 194);
        var visible = VisualGeometry.clipViewport(left, view);
        assertNotNull(visible);
        assertTrue(visible.x() >= view.x() && visible.right() <= view.right() && visible.bottom() <= view.bottom());
        assertNull(VisualGeometry.clipViewport(rect(20, -250, 180, 40), view), "fully scrolled-out shapes have no visible area");
        assertNull(VisualGeometry.clipViewport(rect(20, 300, 180, 40), view));
    }

    @Test void paletteDragLegalityMatchesApplyRulesAndRejectsMismatchedSlots() {
        var ed = new ConditionEditor(VisualAst.Dialect.NATIVE, "n1", "condition", ConditionExpr.parse(VisualAst.Dialect.NATIVE, "A has minecraft:stone > 0 or false"));
        assertTrue(ed.canApplyPaletteTo("root.right", "not"));
        assertTrue(ed.canApplyPaletteTo("root.right", "has"));
        assertFalse(ed.canApplyPaletteTo("root.right", "leaf"), "resource leaf cannot fill a boolean slot");
        assertFalse(ed.canApplyPaletteTo("root.right", "union"));
        assertTrue(ed.canApplyPaletteTo("root.left.left.resource", "union"));
        assertTrue(ed.canApplyPaletteTo("root.left.left", "compare"), "scalar count can be wrapped in a comparator");
        assertFalse(ed.canApplyPaletteTo("root.left", "compare"), "a boolean comparator is already boolean, not a scalar");
        assertFalse(ed.canApplyPaletteTo("root.left.left.resource", "compare"), "logical compare cannot target a selector slot");
        assertFalse(ed.canApplyPaletteTo("root.left.left.resource", "not"));
        String before = ed.emitted();
        assertFalse(ed.applyPalette("leaf")); // currently selected root is boolean; illegal leaf click must not mutate
        assertEquals(before, ed.emitted());
        // Wrap the right atom to expose a boolean Hole, then check legal vs illegal fills.
        assertTrue(ed.select("root.right"));
        assertTrue(ed.applyPalette("or"));
        String hole = ed.selectedPath();
        assertTrue(ed.selected() instanceof ConditionExpr.Hole);
        assertTrue(ed.canApplyPaletteTo(hole, "not"));
        assertTrue(ed.canApplyPaletteTo(hole, "has"));
        assertTrue(ed.canApplyPaletteTo(hole, "sfm_compare") == false, "SFM compare is not a native block");
        assertFalse(ed.canApplyPaletteTo(hole, "leaf"));
        assertFalse(ed.canApplyPaletteTo(hole, "difference"));
    }
}
