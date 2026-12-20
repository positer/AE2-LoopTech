package com.example.ae2lightoptimizer.client.visual;

import static org.junit.jupiter.api.Assertions.*;
import com.example.ae2lightoptimizer.client.visual.VisualAst.Dialect;
import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import com.example.ae2lightoptimizer.factory.FactoryProgram;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class VisualExpressionTest {
    private static VisualExpression.Node stripGroups(VisualExpression.Node n) {
        if (n instanceof VisualExpression.Group g) return stripGroups(g.child);
        if (n instanceof VisualExpression.Or o) return new VisualExpression.Or(stripGroups(o.left), stripGroups(o.right));
        if (n instanceof VisualExpression.And a) return new VisualExpression.And(stripGroups(a.left), stripGroups(a.right));
        if (n instanceof VisualExpression.Not x) return new VisualExpression.Not(stripGroups(x.child));
        if (n instanceof VisualExpression.Compare c) return new VisualExpression.Compare(stripGroups(c.left), c.op, stripGroups(c.right));
        return n.copy();
    }
    private static String semanticExpr(String arg) { return VisualExpression.emitNative(stripGroups(VisualExpression.parseNative(arg))); }
    private static List<FactoryProgram.Instruction> normalized(List<FactoryProgram.Instruction> ins) {
        var out = new ArrayList<FactoryProgram.Instruction>();
        for (var i : ins) {
            if (i.op() == FactoryProgram.Op.TEST) out.add(new FactoryProgram.Instruction(i.op(), semanticExpr(i.argument()), i.target(), i.amount(), i.line(), i.must(), i.interaction()));
            else out.add(i);
        }
        return out;
    }

    private static void assertNative(String cond, boolean recipe, int mats, int outs) {
        String src = "import a, b\nname \"T\"\nif " + cond + " do\n    wait 1 tick\nelse\n    wait 2 tick\n";
        FactoryProgram before;
        try { before = FactoryCompiler.compile(src, recipe, mats, outs); }
        catch (RuntimeException e) { fail("fixture does not compile: " + cond + " -> " + e.getMessage()); return; }
        var ast = VisualExpression.parseNative(cond);
        String emitted = VisualExpression.emitNative(ast);
        String out = "import a, b\nname \"T\"\nif " + emitted + " do\n    wait 1 tick\nelse\n    wait 2 tick\n";
        FactoryProgram after;
        try { after = FactoryCompiler.compile(out, recipe, mats, outs); }
        catch (RuntimeException e) { fail("emitted does not compile: " + cond + " -> " + emitted + " -> " + e.getMessage()); return; }
        assertEquals(normalized(before.instructions()), normalized(after.instructions()), "bytecode differs: " + cond + " -> " + emitted);
        assertEquals(before.tags(), after.tags(), cond);
        assertEquals(before.functions(), after.functions(), cond);
        assertEquals(before.name(), after.name(), cond);
        // Double round-trip must also stay stable.
        var again = VisualExpression.parseNative(emitted);
        assertEquals(emitted, VisualExpression.emitNative(again), "not stable: " + emitted);
    }

    private static void assertNative(String cond) { assertNative(cond, false, 0, 0); }

    @Test void nativeBooleansComparisonsAndHasRoundTripToIdenticalBytecode() {
        for (String cond : List.of(
                "true", "false", "not true", "(true)", "((false))", "not not true",
                "a has minecraft:iron_ingot > 0",
                "a&b has #c:ingots >= 3",
                "has minecraft:iron_ingot < 64",
                "has #c:ingots in a = 2",
                "has minecraft::item/* in a&b >= 1",
                "a has minecraft:iron_ingot > -9223372036854775808",
                "a has minecraft:iron_ingot <= 9223372036854775807",
                "has minecraft:iron_ingot = +5",
                "a has minecraft:iron_ingot < b has minecraft:gold_ingot",
                "has minecraft:iron_ingot >= b has #c:ingots",
                "false < true", "1 = true", "0 = false",
                "a has minecraft:iron_ingot > 0 and b has minecraft:gold_ingot = 0",
                "not a has minecraft:iron_ingot > 0",
                "(a has minecraft:iron_ingot > 0 or b has #c:ingots < 5) and not (has minecraft:stone in a = 1)",
                "a has minecraft:iron_ingot > 0 or b has minecraft:gold_ingot > 0 and has minecraft:stone in a > 0",
                "not (a has minecraft:iron_ingot > 0 or not b has #c:ingots < 2)",
                "((a has minecraft:iron_ingot > 0 and b has #c:ingots >= 1) or has minecraft:stone in a = 0) and true",
                "a has minecraft:iron_ingot & minecraft:gold_ingot > 2",
                "a has (minecraft:iron_ingot & #c:ingots) ! minecraft:stone = 1",
                "has minecraft::item/minecraft:iron_ingot in source > 0",
                "storage has minecraft:iron_ingot = 1"
        )) assertNative(cond);
    }

    @Test void nativeSelectorsAndRecipePronounsRoundTrip() {
        for (String sel : List.of(
                "minecraft:iron_ingot", "minecraft::item/minecraft:iron_ingot", "minecraft::item/*",
                "minecraft:*_ingot", "minecraft:iron_?", "#c:ingots", "minecraft:iron_ingot & minecraft:gold_ingot",
                "#c:ingots ! minecraft:iron_ingot", "#c:ingots ! (minecraft:iron_ingot, minecraft:gold_ingot)",
                "(minecraft:iron_ingot & minecraft:gold_ingot) ! minecraft:iron_ingot", "((#c:ingots)) & minecraft:*",
                "minecraft:iron_ingot & minecraft:gold_ingot & minecraft:copper_ingot",
                "(minecraft:iron_ingot | bad)" // invalid on purpose filtered below
        )) {
            if (sel.contains("|")) { assertThrows(VisualExpression.ExpressionEditException.class, () -> VisualExpression.parseSelector(sel)); continue; }
            var tree = VisualExpression.parseSelector(sel);
            String rendered = VisualExpression.renderSel(tree);
            assertEquals(FactoryCompiler.class, FactoryCompiler.class);
            var canonical = com.example.ae2lightoptimizer.factory.FactorySelector.parse(sel).canonical();
            var reparsed = VisualExpression.parseSelector(rendered);
            assertNotNull(reparsed);
            assertDoesNotThrow(() -> { var a = FactoryCompiler.compile("import a\nif a has " + sel + " > 0 do\n    wait 1 tick\n", false, 0, 0); var b = FactoryCompiler.compile("import a\nif a has " + rendered + " > 0 do\n    wait 1 tick\n", false, 0, 0); assertEquals(normalized(a.instructions()), normalized(b.instructions())); });
        }
        for (String cond : List.of("a has P > 0", "a has O = 0", "a has P1 > 0", "a has O2 = 0", "has P1 & O1 in a > 0", "a has (P1 ! (O1, O2)) = 1", "a has P2 >= a has #c:ingots"))
            assertNative(cond, true, 2, 2);
    }

    @Test void nativeOurConstructionSemanticsAndHoles() {
        var or = (VisualExpression.Or) VisualExpression.parseNative("a has minecraft:iron_ingot > 0 or b has #c:ingots < 5");
        assertEquals("or", or.kind());
        assertEquals("compare", or.left.kind());
        assertEquals("minecraft:iron_ingot", VisualExpression.renderSel(((VisualExpression.Compare) or.left).left instanceof VisualExpression.TagHas th ? th.resource : null));
        String text = VisualExpression.emitNative(or);
        assertTrue(text.contains(" or "), text);
        var hole = new VisualExpression.And(new VisualExpression.Hole("bool"), VisualExpression.parseNative("true"));
        assertThrows(VisualExpression.ExpressionEditException.class, () -> VisualExpression.emitNative(hole));
        assertEquals("left", VisualExpression.firstHole(hole, ""));
        var sel = VisualExpression.parseSelector("#c:ingots ! (minecraft:iron_ingot, minecraft:gold_ingot)");
        assertTrue(sel instanceof VisualExpression.SelDiff);
        var diff = (VisualExpression.SelDiff) sel;
        assertTrue(diff.right instanceof VisualExpression.SelMany);
        assertEquals("selector_exclude_list", diff.right.kind());
        assertTrue(diff.right.copy() instanceof VisualExpression.SelMany);
    }

    private static void assertSfm(String cond, boolean recipe, int mats, int outs) {
        String src = "EVERY 20 TICKS DO\n    IF " + cond + " THEN\n        FORGET A\n    END\nEND\n";
        FactoryProgram before;
        try { before = FactoryCompiler.compile(src, recipe, mats, outs); }
        catch (RuntimeException e) { fail("fixture does not compile: " + cond + " -> " + e.getMessage()); return; }
        var ast = VisualExpression.parseSfm(cond);
        String emitted = VisualExpression.emitSfm(ast);
        String out = "EVERY 20 TICKS DO\n    IF " + emitted + " THEN\n        FORGET A\n    END\nEND\n";
        FactoryProgram after;
        try { after = FactoryCompiler.compile(out, recipe, mats, outs); }
        catch (RuntimeException e) { fail("emitted SFM does not compile: " + cond + " -> " + emitted + " -> " + e.getMessage()); return; }
        assertEquals(normalized(before.instructions()), normalized(after.instructions()), "SFM bytecode differs: " + cond + " -> " + emitted);
        assertEquals(before.tags(), after.tags(), cond);
        var again = VisualExpression.parseSfm(emitted);
        assertEquals(emitted, VisualExpression.emitSfm(again), "SFM not stable: " + emitted);
    }

    @Test void sfmConditionBooleansComparisonsAndResourcesRoundTripToIdenticalBytecode() {
        for (String cond : List.of(
                "true", "false", "not true", "(A HAS gt 0 minecraft:iron_ingot)", "((A HAS gt 0 minecraft:iron_ingot))", "not not false",
                "A HAS gt 0 minecraft:iron_ingot", "A HAS lt 3 minecraft:iron_ingot", "A HAS ge 2 #c:ingots", "A HAS le 4 minecraft:gold_ingot", "A HAS eq 1 minecraft::item/*", "A HAS = 0 minecraft:iron_ingot",
                "A HAS > 0 minecraft:iron_ingot", "A HAS < 1 minecraft:iron_ingot", "A HAS >= 2 minecraft:iron_ingot", "A HAS <= 3 minecraft:iron_ingot",
                "A HAS GT 0 item:minecraft:iron_ingot", "A HAS gt 0 minecraft:iron_ingot & minecraft:gold_ingot", "A HAS gt 0 #c:ingots ! (minecraft:iron_ingot, minecraft:gold_ingot)",
                "A HAS gt 0 *", "A HAS gt 0", "A HAS gt 0 minecraft:*_ingot",
                "not A HAS gt 0 minecraft:iron_ingot", "A HAS gt 0 minecraft:iron_ingot and B HAS le 2 minecraft:gold_ingot",
                "A HAS gt 0 minecraft:iron_ingot or B HAS eq 0 #c:ingots and C HAS lt 1 minecraft:stone",
                "(A HAS gt 0 minecraft:iron_ingot or B HAS le 2 #c:ingots) and not (C HAS eq 0 minecraft:stone)",
                "not (A HAS gt 0 minecraft:iron_ingot or not B HAS le 2 #c:ingots)",
                "overall A HAS gt 0 minecraft:iron_ingot", "overall \"Main Store\" HAS le 9 #c:ingots",
                "\"Main Store\" HAS gt 0 minecraft:iron_ingot and B HAS gt 0 minecraft::item/minecraft:iron_ingot"
        )) assertSfm(cond, false, 0, 0);
        for (String cond : List.of("A HAS gt 0 P1", "A HAS gt 0 O", "A HAS gt 0 P", "A HAS gt 0 O2"))
            assertSfm(cond, true, 2, 2);
    }

    @Test void sfmModelAndTreePathsExposeResourcePins() {
        var root = VisualExpression.parseNative("not (A has minecraft:iron_ingot > 0 or B has #c:ingots & minecraft:gold_ingot < 5)");
        var or = VisualExpression.resolve(root, "root.child.child");
        assertNotNull(or);
        assertTrue(or.expr instanceof VisualExpression.Or);
        var left = VisualExpression.resolve(root, "root.child.child.left");
        assertTrue(left.expr instanceof VisualExpression.Compare);
        var pin = VisualExpression.resolve(root, "root.child.child.right.left.resource.left");
        assertNotNull(pin);
        assertNotNull(pin.sel);
        assertEquals("selector_leaf", pin.sel.kind());
        assertEquals("#c:ingots", ((VisualExpression.SelLeaf) pin.sel).base);
        assertEquals("root.child.child.right.left", pin.exprPath);
        assertEquals(".left", pin.relSelPath);
        String json = VisualExpression.treeJson(Dialect.NATIVE, root);
        assertTrue(json.contains("\"kind\":\"or\""), json);
        assertTrue(json.contains("\"path\":\"root.child.child.right.left.resource.left\""), json);
        assertTrue(json.contains("\"kind\":\"selector_union\""), json);
        var sfm = VisualExpression.parseSfm("A HAS gt 0 item:minecraft:iron_ingot and overall \"Main Store\" HAS le 4 #c:ingots");
        var sfmPin = VisualExpression.resolve(sfm, "root.left.resource");
        assertNotNull(sfmPin.sel);
        assertEquals("minecraft::item/minecraft:iron_ingot", ((VisualExpression.SelLeaf) sfmPin.sel).base);
        var lbl = VisualExpression.resolve(sfm, "root.right.label");
        assertEquals("Main Store", ((VisualExpression.SfmCompare) lbl.expr).label);
        // Replace only one selector leaf in a compound selector.
        var replaceRoot = VisualExpression.parseNative("A has minecraft:iron_ingot & #c:ingots > 1");
        var leafTarget = VisualExpression.resolve(replaceRoot, "root.left.resource.left");
        assertNotNull(leafTarget);
        assertNotNull(leafTarget.sel);
        VisualExpression.replaceSelAt(replaceRoot, leafTarget, VisualExpression.leafSel("minecraft:gold_ingot"));
        assertEquals("A has minecraft:gold_ingot&#c:ingots > 1", VisualExpression.emitNative(replaceRoot));
    }
}
