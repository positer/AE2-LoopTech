package com.example.ae2lightoptimizer.client.visual;

import com.example.ae2lightoptimizer.client.visual.VisualAst.*;
import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import com.example.ae2lightoptimizer.factory.FactoryExpression;
import com.example.ae2lightoptimizer.factory.FactoryProgram;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConditionExprTest {
    private record Cond(String nodeId, String path) {}

    private static List<Cond> conditions(VisualDocument doc) {
        var list = new ArrayList<Cond>();
        for (Node node : all(doc.rootNodes())) {
            if (node instanceof NativeIf || node instanceof NativeWhile) list.add(new Cond(node.id, "condition"));
            else if (node instanceof SfmIf sif) for (int i = 0; i < sif.branches.size(); i++) list.add(new Cond(node.id, "cond[" + i + "]"));
        }
        return list;
    }

    private static List<Node> all(List<Node> nodes) {
        var result = new ArrayList<Node>();
        collect(nodes, result); return result;
    }
    private static void collect(List<Node> nodes, List<Node> out) {
        for (Node node : nodes) {
            out.add(node);
            if (node instanceof NativeFunc n) collect(n.body, out);
            else if (node instanceof NativeIf n) { collect(n.body, out); if (n.elseBody != null) collect(n.elseBody, out); }
            else if (node instanceof NativeWhile n) collect(n.body, out);
            else if (node instanceof NativeChannel n) collect(n.body, out);
            else if (node instanceof SfmTrigger n) collect(n.body, out);
            else if (node instanceof SfmIf n) { for (var b : n.branches) collect(b.body, out); if (n.otherwise != null) collect(n.otherwise, out); }
        }
    }

    private static Map<String, String> logicCases() throws Exception {
        var stream = ConditionExprTest.class.getResourceAsStream("/logic-cases.json");
        assertNotNull(stream, "logic-cases.json test fixture");
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var object = JsonParser.parseReader(reader).getAsJsonObject();
            var map = new java.util.LinkedHashMap<String, String>();
            for (var key : object.keySet()) map.put(key, object.get(key).getAsString());
            assertEquals(32, map.size());
            return map;
        }
    }

    @Test void all32RealLogicFixturesRoundTripToIdenticalBytecode() throws Exception {
        int checked = 0;
        for (var entry : logicCases().entrySet()) {
            String name = entry.getKey(), source = entry.getValue();
            VisualDocument doc = VisualDocument.parse(source);
            assertTrue(doc.parsed(), name + " parse: " + doc.parseError());
            FactoryProgram original;
            try { original = FactoryCompiler.compile(source, true, 8, 8); }
            catch (RuntimeException e) { fail(name + " fixture must compile: " + e.getMessage()); return; }
            var conds = conditions(doc);
            assertFalse(conds.isEmpty(), name);
            for (var cond : conds) {
                String slice = doc.conditionSourceSlice(cond.nodeId, cond.path);
                assertNotNull(slice, name);
                ConditionExpr.Node tree = ConditionExpr.parse(doc.dialect(), slice);
                ConditionExpr.reindex(tree);
                String emitted = ConditionExpr.emit(doc.dialect(), tree);
                // Native canonical conditions are emitted unchanged; SFM keywords are normalized by SfmCompiler itself.
                if (doc.dialect() == VisualAst.Dialect.NATIVE) assertEquals(slice, emitted, name + " native emitted text");
                VisualDocument edited = VisualDocument.parse(source);
                boolean changed = edited.replaceConditionSlice(cond.nodeId, cond.path, emitted);
                assertTrue(edited.parsed(), name + " reparse: " + edited.parseError());
                FactoryProgram compiled = FactoryCompiler.compile(edited.source(), true, 8, 8);
                assertEquals(original.instructions(), compiled.instructions(), name + " bytecode/instruction sequence");
                assertEquals(original.functions(), compiled.functions(), name + " functions");
                assertEquals(original.name(), compiled.name(), name + " name");
                assertEquals(original.tags(), compiled.tags(), name + " tags");
                if (changed) assertTrue(edited.undo());
                assertEquals(source, edited.source(), name + " undo exact");
                checked++;
            }
        }
        assertEquals(44, checked, "all 32 logic cases (44 conditions including else-if/while) were covered");
    }

    @Test void everyNativeOperatorAndScalarFormRoundTripsAndCompiles() {
        String[] expressions = {
            "-9223372036854775808 < 9223372036854775807",
            "9223372036854775807 > 2147483647",
            "-5 <= -2", "-5 >= -2", "-5 = -5", "5 < 6", "5 > 4", "5 <= 5", "5 >= 5", "5 = 5",
            "true", "false", "not true", "not not false", "true = 1", "false = 0", "1 > false", "true >= 0",
            "has minecraft:stone", "has #c:ingots in A", "has #c:ingots in A&B", "has P1&O1 in A > 0",
            "A has #c:ingots >= 4", "A has minecraft:iron_ingot", "A&B has #c:ingots&minecraft:stone!(minecraft:gold_ingot,minecraft:iron_nugget) > 0",
            "A has minecraft::item/minecraft:iron_ingot = 1", "A has minecraft::item/* >= 1", "has #minecraft:planks in A < 2",
            "A has P = 1", "A has O1 = 0", "A has P1 = B has O1", "A has * = B has *",
            "A has * > 0 and B has #c:ingots <= 2 or not (A&B has minecraft:stone = 0)",
            "not (A has * > 0 or false) and not not true", "(A has * >= 1 or B has * < 2) and C has minecraft:stone = 3",
            "has P in B = 1 or has P1&O2 in A > 0"
        };
        for (String expr : expressions) {
            ConditionExpr.Node tree = ConditionExpr.parse(VisualAst.Dialect.NATIVE, expr);
            ConditionExpr.reindex(tree);
            String emitted = ConditionExpr.emit(VisualAst.Dialect.NATIVE, tree);
            String source = "import A,B,C\nif " + expr + " do\n    wait 1 tick\n";
            String rebuilt = "import A,B,C\nif " + emitted + " do\n    wait 1 tick\n";
            FactoryProgram first = FactoryCompiler.compile(source, true, 4, 4);
            FactoryProgram second = FactoryCompiler.compile(rebuilt, true, 4, 4);
            assertEquals(first.instructions(), second.instructions(), "bytecode for " + expr + " -> " + emitted);
            // Parsing the emitted condition again must produce a stable canonical rendering.
            assertEquals(emitted, ConditionExpr.emit(VisualAst.Dialect.NATIVE, ConditionExpr.parse(VisualAst.Dialect.NATIVE, emitted)), "stable emit for " + expr);
            assertEquals(expr, emitted, "canonical fixture text should round trip exactly: " + expr);
        }
        String[] invalid = { "9223372036854775808 > 0", "-9223372036854775809 < 0", "A has P0 = 1", "A has P01 = 1", "A has 1 = ", "not ", "(true", "A has minecraft:::", "A has #bad > 0" };
        for (String bad : invalid) assertThrows(RuntimeException.class, () -> {
            ConditionExpr.Node t = ConditionExpr.parse(VisualAst.Dialect.NATIVE, bad);
            ConditionExpr.emit(VisualAst.Dialect.NATIVE, t);
        }, "should reject: " + bad);
    }

    @Test void sfmComparisonKeywordsSymbolsOverallQuotedLabelAndSelectorsRoundTrip() {
        String[] conditions = {
            "OVERALL \"A\" HAS GT 2 minecraft:iron_ingot AND NOT (\"B\" HAS GT 1 minecraft:gold_ingot OR FALSE)",
            "A HAS GT 2 minecraft:iron_ingot", "A HAS LT 2 minecraft:iron_ingot", "A HAS GE 2 minecraft:iron_ingot", "A HAS LE 2 minecraft:iron_ingot", "A HAS EQ 2 minecraft:iron_ingot",
            "A HAS > 2 minecraft:iron_ingot", "A HAS < 2 minecraft:iron_ingot", "A HAS >= 2 minecraft:iron_ingot", "A HAS <= 2 minecraft:iron_ingot", "A HAS = 2 minecraft:iron_ingot",
            "overall A HAS GT 0 *", "overall \"Input A\" HAS lt 1 #c:ingots", "A HAS EQ 0", "A&B HAS GT 3 P1&O1", "A HAS GE 0 minecraft::item/*",
            "not (A HAS GT 0 minecraft:iron_ingot and B HAS LT 4 #c:ingots) or true"
        };
        for (String cond : conditions) {
            String prefix = "EVERY 2 TICKS DO\n    INPUT 1 minecraft:iron_ingot FROM A, B\n    IF ";
            String suffix = " THEN\n        FORGET\n    END\nEND\n";
            String source = prefix + cond + suffix;
            FactoryProgram original = FactoryCompiler.compile(source, true, 4, 4);
            ConditionExpr.Node tree = ConditionExpr.parse(VisualAst.Dialect.SFM, cond);
            ConditionExpr.reindex(tree);
            String emitted = ConditionExpr.emit(VisualAst.Dialect.SFM, tree);
            String rebuilt = prefix + emitted + suffix;
            FactoryProgram second = FactoryCompiler.compile(rebuilt, true, 4, 4);
            assertEquals(original.instructions(), second.instructions(), "SFM bytecode: " + cond + " -> " + emitted);
            assertEquals(emitted, ConditionExpr.emit(VisualAst.Dialect.SFM, ConditionExpr.parse(VisualAst.Dialect.SFM, emitted)), "stable SFM emit: " + cond);
        }
    }

    @Test void sixtyFourCountCombinationsPreserveResultAndShortCircuitQueryOrder() {
        String[] expressions = {
            "A has #c:ingots >= 4 and not (B has minecraft:gold_ingot > 1 or false)",
            "true or A has #c:ingots > 0",
            "false and B has minecraft:stone",
            "true or false and false",
            "(true or false) and false",
            "A&B has (#c:ingots&minecraft:stone)!(minecraft:gold_ingot) > 1 or has #c:ingots in A = 2",
            "has P1&O1 in A > 0 or has P in B = 1",
            "not (not (A has minecraft:stone > 0) and B has #c:ingots <= 2) or A has * = 0",
            "A has minecraft::item/* >= 3 and (B has minecraft:gold_ingot = 2 or has #c:ingots in B < 5)"
        };
        int checks = 0;
        for (String expr : expressions) {
            ConditionExpr.Node tree = ConditionExpr.parse(VisualAst.Dialect.NATIVE, expr);
            String emitted = ConditionExpr.emit(VisualAst.Dialect.NATIVE, tree);
            for (int mask = 0; mask < 64; mask++) {
                int bits = mask;
                java.util.function.BiFunction<String, String, Long> counts = (tag, resource) -> {
                    int h = Math.abs((tag + "|" + resource).hashCode() + bits * 31);
                    long[] values = { 0, 1, 2, 3, 4, 5, 9 };
                    return values[h % values.length];
                };
                var firstQueries = new ArrayList<String>(); var secondQueries = new ArrayList<String>();
                long left = FactoryExpression.evaluate(expr, (tag, resource) -> { firstQueries.add(tag + "|" + resource); return counts.apply(tag, resource); });
                long right = FactoryExpression.evaluate(emitted, (tag, resource) -> { secondQueries.add(tag + "|" + resource); return counts.apply(tag, resource); });
                assertEquals(left, right, "value for " + expr + " mask " + mask);
                assertEquals(firstQueries, secondQueries, "short-circuit query order for " + expr + " mask " + mask);
                checks++;
            }
        }
        assertEquals(9 * 64, checks);
        var orQueries = new ArrayList<String>();
        assertEquals(1, FactoryExpression.evaluate("true or A has #c:ingots > 0", (tag, resource) -> { orQueries.add(tag + "|" + resource); return 9; }));
        assertTrue(orQueries.isEmpty(), "true or ... must short circuit without count queries");
        var andQueries = new ArrayList<String>();
        assertEquals(0, FactoryExpression.evaluate("false and A has #c:ingots > 0", (tag, resource) -> { andQueries.add(tag + "|" + resource); return 9; }));
        assertTrue(andQueries.isEmpty(), "false and ... must short circuit without count queries");
    }

    @Test void conditionLeafDropPatchesOnlyThatLeafAndPreservesEverythingElse() {
        String source = "import A,B\nif A&B has (#c:ingots&minecraft:stone)!(minecraft:gold_ingot,minecraft:iron_nugget) > 0 do # condition\r\n    wait 1 tick\r\n";
        var doc = VisualDocument.parse(source);
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        var cond = conditions(doc).get(0);
        ConditionExpr.Node tree = doc.conditionExpression(cond.nodeId, cond.path);
        ConditionExpr.reindex(tree);
        // Locate the stone leaf path inside left union inside the explicit group.
        assertTrue(tree instanceof ConditionExpr.Compare);
        ConditionExpr.Node left = ((ConditionExpr.Count) ((ConditionExpr.Compare) tree).left).resource;
        assertTrue(left instanceof ConditionExpr.SelectorDifference);
        ConditionExpr.Node difference = left;
        assertTrue(((ConditionExpr.SelectorDifference) left).left instanceof ConditionExpr.SelectorGroup);
        assertTrue(((ConditionExpr.SelectorDifference) left).right instanceof ConditionExpr.SelectorMany);
        ConditionExpr.Node union = ((ConditionExpr.SelectorGroup) ((ConditionExpr.SelectorDifference) left).left).child;
        assertTrue(union instanceof ConditionExpr.SelectorUnion);
        String stonePath = union.path + ".right";
        ConditionExpr.Node stone = ConditionExpr.at(tree, stonePath);
        assertTrue(stone instanceof ConditionExpr.SelectorLeaf);
        assertEquals("minecraft:stone", ((ConditionExpr.SelectorLeaf) stone).text);
        int undoBefore = doc.undoDepth();
        assertTrue(doc.replaceConditionLeaf(cond.nodeId, cond.path, stonePath, "minecraft:diamond"));
        int undoAfter = doc.undoDepth();
        assertEquals(undoBefore + 1, undoAfter);
        String expected = source.replace("(#c:ingots&minecraft:stone)", "(#c:ingots&minecraft:diamond)");
        assertEquals(expected, doc.source(), "only the leaf characters may change");
        assertTrue(doc.parsed());
        FactoryCompiler.compile(doc.source(), true, 4, 4);
        assertTrue(doc.undo());
        assertEquals(source, doc.source(), "undo restores exact original");
        assertEquals(undoBefore, doc.undoDepth());

        // Composite nodes and recipe-parameter leaves are protected; rejection leaves source and undo untouched.
        String before = doc.source();
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.replaceConditionLeaf(cond.nodeId, cond.path, difference.path, "minecraft:diamond"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.replaceConditionLeaf(cond.nodeId, cond.path, union.path, "minecraft:diamond"));
        assertEquals(before, doc.source());
        assertEquals(undoBefore, doc.undoDepth());

        String pdoc = "import A,B\nif A has P1&O1 > 0 or has P in A = 1 do # keep\n    wait 1 tick\n";
        var pd = VisualDocument.parse(pdoc);
        ConditionExpr.Node ptree = pd.conditionExpression(conditions(pd).get(0).nodeId, "condition");
        ConditionExpr.reindex(ptree);
        ConditionExpr.Node p1 = ConditionExpr.at(ptree, "root.left.resource"); // explicit group? root.left is Compare left Count
        // Locate all P/O leaves and assert every one is protected.
        for (ConditionExpr.Node n : selectorNodes(ptree)) if (n instanceof ConditionExpr.SelectorLeaf leaf && (leaf.text.matches("P|O|P[0-9]+|O[0-9]+"))) {
            assertFalse(ConditionExpr.acceptsItemDrop(leaf.text, leaf.rawText), leaf.text);
            assertThrows(VisualDocument.VisualEditException.class, () -> pd.replaceConditionLeaf(conditions(pd).get(0).nodeId, "condition", leaf.path, "minecraft:diamond"));
            assertEquals(pdoc, pd.source());
            assertEquals(0, pd.undoDepth());
        }
        assertEquals("condition", cond.path);
    }

    @Test void sfmConditionLeafDropPatchesOnlyLeafAndImplicitDefaultInsertsItem() {
        String sfm = "-- header\nEVERY 2 TICKS DO\n    IF overall \"A\" HAS GT 2 (minecraft:iron_ingot&gold_ingot) OR true THEN -- note\n        FORGET\n    END\nEND\n";
        var doc = VisualDocument.parse(sfm);
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        var cond = conditions(doc).get(0);
        ConditionExpr.Node tree = doc.conditionExpression(cond.nodeId, cond.path);
        ConditionExpr.reindex(tree);
        ConditionExpr.Node cmp = ((ConditionExpr.BoolOr) tree).left;
        assertTrue(cmp instanceof ConditionExpr.SfmCompare);
        ConditionExpr.Node sel = ((ConditionExpr.SfmCompare) cmp).resource;
        assertTrue(sel instanceof ConditionExpr.SelectorGroup);
        ConditionExpr.Node union = ((ConditionExpr.SelectorGroup) sel).child;
        String goldPath = union.path + ".right";
        ConditionExpr.Node gold = ConditionExpr.at(tree, goldPath);
        assertEquals("gold_ingot", ((ConditionExpr.SelectorLeaf) gold).text, "SFM only prefixes shorthand when the whole clause has no colon");
        assertTrue(doc.replaceConditionLeaf(cond.nodeId, cond.path, goldPath, "minecraft:diamond"));
        assertEquals(sfm.replace("(minecraft:iron_ingot&gold_ingot)", "(minecraft:iron_ingot&minecraft:diamond)"), doc.source());
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        FactoryCompiler.compile(doc.source(), true, 4, 4);
        assertTrue(doc.undo());
        assertEquals(sfm, doc.source());

        String implicit = "EVERY 2 TICKS DO\n    IF \"A\" HAS GT 2 THEN -- keep\n        FORGET\n    END\nEND\n";
        var idoc = VisualDocument.parse(implicit);
        ConditionExpr.Node itree = idoc.conditionExpression(conditions(idoc).get(0).nodeId, "cond[0]");
        ConditionExpr.Node leafNode = ConditionExpr.at(itree, "root.resource");
        assertTrue(leafNode instanceof ConditionExpr.SelectorLeaf leaf && leaf.implicitDefault);
        assertTrue(idoc.replaceConditionLeaf(conditions(idoc).get(0).nodeId, "cond[0]", "root.resource", "minecraft:gold_ingot"));
        assertTrue(idoc.source().contains("IF \"A\" HAS GT 2 minecraft:gold_ingot THEN -- keep\n"));
        assertTrue(idoc.parsed(), String.valueOf(idoc.parseError()));
        FactoryCompiler.compile(idoc.source(), true, 4, 4);
        assertTrue(idoc.undo());
        assertEquals(implicit, idoc.source());
    }

    private static List<ConditionExpr.Node> selectorNodes(ConditionExpr.Node node) {
        var out = new ArrayList<ConditionExpr.Node>();
        collectSelectors(node, out); return out;
    }
    private static void collectSelectors(ConditionExpr.Node node, List<ConditionExpr.Node> out) {
        if (node == null) return;
        if (node.kind() == ConditionExpr.Kind.SELECTOR) out.add(node);
        if (node instanceof ConditionExpr.BoolOr n) { collectSelectors(n.left, out); collectSelectors(n.right, out); }
        else if (node instanceof ConditionExpr.BoolAnd n) { collectSelectors(n.left, out); collectSelectors(n.right, out); }
        else if (node instanceof ConditionExpr.BoolNot n) collectSelectors(n.child, out);
        else if (node instanceof ConditionExpr.BoolGroup n) collectSelectors(n.child, out);
        else if (node instanceof ConditionExpr.Compare n) { collectSelectors(n.left, out); collectSelectors(n.right, out); }
        else if (node instanceof ConditionExpr.Count n) collectSelectors(n.resource, out);
        else if (node instanceof ConditionExpr.SfmCompare n) collectSelectors(n.resource, out);
        else if (node instanceof ConditionExpr.SelectorUnion n) { collectSelectors(n.left, out); collectSelectors(n.right, out); }
        else if (node instanceof ConditionExpr.SelectorDifference n) { collectSelectors(n.left, out); collectSelectors(n.right, out); }
        else if (node instanceof ConditionExpr.SelectorGroup n) collectSelectors(n.child, out);
        else if (node instanceof ConditionExpr.SelectorMany n) for (var c : n.children) collectSelectors(c, out);
    }

    @Test void conditionEditorBuildsNestedLogicWithBlocksUndoAndReadOnlyState() {
        String original = "A has minecraft:iron_ingot > 0";
        var doc = VisualDocument.parse("import A,B\nif " + original + " do\n    wait 1 tick\n");
        String docBefore = doc.source();
        ConditionExpr.Node tree = doc.conditionExpression(conditions(doc).get(0).nodeId, "condition");
        var editor = new ConditionEditor(VisualAst.Dialect.NATIVE, conditions(doc).get(0).nodeId, "condition", tree);
        assertEquals("root", editor.selectedPath());
        assertTrue(editor.applyPalette("or")); // Compare wrapped as left, new boolean hole selected
        assertEquals("root.right", editor.selectedPath());
        assertTrue(editor.selected() instanceof ConditionExpr.Hole);
        assertTrue(editor.applyPalette("tag_has"));
        assertEquals("root.right", editor.selectedPath());
        assertTrue(editor.setField("root.right", "tag", "B"));
        assertTrue(editor.wrapSelected("and"));
        assertTrue(editor.selected() instanceof ConditionExpr.Hole);
        assertTrue(editor.applyPalette("not"));
        assertTrue(editor.applyPalette("has"));
        assertTrue(editor.setField("root.right.right.child.resource", "text", "#c:ingots"));
        assertEquals("root.right.right.child", editor.selectedPath());
        // The draft is still only in the editor; document source and undo stack are untouched until confirm.
        assertEquals(docBefore, doc.source());
        assertEquals(0, doc.undoDepth());
        String emitted = editor.emitted();
        assertEquals("A has minecraft:iron_ingot > 0 or B has minecraft::item and not has #c:ingots", emitted);
        assertFalse(editor.hasHoles());
        String state = editor.stateJson();
        var json = JsonParser.parseString(state).getAsJsonObject();
        assertEquals("or", json.getAsJsonObject("tree").get("type").getAsString());
        assertEquals("root.right.right.child", json.get("selectedPath").getAsString());
        assertTrue(json.get("canUndo").getAsBoolean());
        // Local undo/redo restores the exact intermediate tree.
        assertTrue(editor.undo());
        assertEquals("root.right.right.child", editor.selectedPath());
        assertTrue(editor.redo());
        assertEquals(emitted, editor.emitted());

        // Confirm replaces only the condition span through the real document; undo restores exact source.
        var cond = conditions(doc).get(0);
        assertTrue(doc.replaceConditionSlice(cond.nodeId, cond.path, emitted));
        assertEquals("import A,B\nif " + emitted + " do\n    wait 1 tick\n", doc.source());
        FactoryCompiler.compile(doc.source(), true, 4, 4);
        assertTrue(doc.undo());
        assertEquals(docBefore, doc.source());
    }

    @Test void paletteDragDropSelectsTargetSlotThenUsesTheSamePaletteMutationPath() {
        // Mirrors FactoryVisualScreen.releaseExprPaletteDrag: select the drop target row, then applyPalette(type).
        var ed = new ConditionEditor(VisualAst.Dialect.NATIVE, "n1", "condition", ConditionExpr.parse(VisualAst.Dialect.NATIVE, "A has minecraft:stone > 0 or false"));
        assertTrue(ed.select("root.right"));
        assertTrue(ed.applyPalette("not")); // drag NOT onto existing false atom wraps it
        assertEquals("A has minecraft:stone > 0 or not false", ed.emitted());
        assertTrue(ed.undo());
        assertTrue(ed.select("root.right"));
        assertTrue(ed.applyPalette("or")); // drag OR onto existing atom creates a binary wrapper with a new hole
        assertEquals("root.right.right", ed.selectedPath());
        assertEquals(ConditionExpr.Kind.BOOL, ed.selected().kind());
        assertTrue(ed.hasHoles());
        assertNull(ConditionExpr.emitOrNull(VisualAst.Dialect.NATIVE, ed.root()));
        // Filling the selected hole with a compatible block and rejecting an incompatible one.
        assertTrue(ed.applyPalette("not"));
        assertEquals(ConditionExpr.Kind.BOOL, ed.selected().kind());
        assertTrue(ed.selected() instanceof ConditionExpr.Hole);
        assertFalse(ed.applyPalette("leaf")); // selector block cannot fill a boolean hole
        assertTrue(ed.applyPalette("has"));
        assertTrue(ed.setField("root.right.right.child.resource", "text", "#c:ingots"));
        assertEquals("A has minecraft:stone > 0 or (false or not has #c:ingots)", ed.emitted());
        String compiledSource = "import A\nif " + ed.emitted() + " do\n    wait 1 tick\n";
        assertFalse(FactoryCompiler.compile(compiledSource, true, 4, 4).instructions().isEmpty());

        // Drag selector operators/leaves onto selector slots: union wraps, leaf replaces a hole.
        var e2 = new ConditionEditor(VisualAst.Dialect.NATIVE, "n1", "condition", ConditionExpr.parse(VisualAst.Dialect.NATIVE, "A has minecraft:stone > 0"));
        assertTrue(e2.select("root.left.resource"));
        assertTrue(e2.applyPalette("union"));
        assertEquals(ConditionExpr.Kind.SELECTOR, e2.selected().kind());
        assertTrue(e2.applyPalette("leaf"));
        assertTrue(e2.setField("root.left.resource.right", "text", "minecraft:diamond"));
        assertEquals("minecraft:stone&minecraft:diamond", ConditionExpr.renderSelector(((ConditionExpr.Count) ((ConditionExpr.Compare) e2.root()).left).resource, false));
        assertTrue(e2.select("root.left.resource"));
        assertTrue(e2.applyPalette("exclusions"));
        assertEquals("root.left.resource.right.0", e2.selectedPath());
        assertTrue(e2.applyPalette("leaf"));
        assertTrue(e2.setField("root.left.resource.right.0", "text", "minecraft:coal"));
        assertEquals("minecraft:stone&minecraft:diamond!(minecraft:coal)", ConditionExpr.renderSelector(((ConditionExpr.Count) ((ConditionExpr.Compare) e2.root()).left).resource, false));
    }

    @Test void conditionEditorSfmFieldsWrapUnwrapDeleteExclusionAndCancelSemantics() {
        var editor = new ConditionEditor(VisualAst.Dialect.SFM, "n1", "cond[0]", ConditionExpr.parse(VisualAst.Dialect.SFM, "true"));
        assertTrue(editor.applyPalette("sfm_compare"));
        assertEquals("root", editor.selectedPath());
        assertTrue(editor.selected() instanceof ConditionExpr.SfmCompare);
        assertTrue(editor.setField("root", "label", "\"Input\""));
        assertTrue(editor.setField("root", "op", "GT"));
        assertTrue(editor.setField("root", "quantity", "2"));
        assertTrue(editor.setField("root.resource", "text", "item:minecraft:iron_ingot"));
        assertTrue(editor.toggleOverall());
        assertEquals("overall \"Input\" HAS GT 2 minecraft::item/minecraft:iron_ingot", editor.emitted());
        assertTrue(editor.wrapSelected("and"));
        assertEquals("root.right", editor.selectedPath());
        assertTrue(editor.applyPalette("sfm_compare"));
        assertTrue(editor.setField("root.right", "label", "B"));
        assertTrue(editor.setField("root.right", "op", "<="));
        assertTrue(editor.setField("root.right", "quantity", "1"));
        assertTrue(editor.setField("root.right.resource", "text", "fluid:water"));
        assertEquals("overall \"Input\" HAS GT 2 minecraft::item/minecraft:iron_ingot and B HAS <= 1 minecraft::fluid/water", editor.emitted());
        String sfm = "EVERY 2 TICKS DO\n    IF " + editor.emitted() + " THEN\n        FORGET\n    END\nEND\n";
        FactoryProgram compiled = FactoryCompiler.compile(sfm, true, 4, 4);
        assertFalse(compiled.instructions().isEmpty());

        // Boolean grouping wrap/unwrap, deletion to a fillable hole, exclusion list growth and reorder.
        var e2 = new ConditionEditor(VisualAst.Dialect.NATIVE, "n1", "condition", ConditionExpr.parse(VisualAst.Dialect.NATIVE, "A has minecraft:stone > 0 or true"));
        assertTrue(e2.select("root.left"));
        assertTrue(e2.wrapSelected("group"));
        assertEquals("(A has minecraft:stone > 0) or true", e2.emitted());
        assertTrue(e2.canUnwrap());
        assertTrue(e2.unwrapSelected());
        assertEquals("A has minecraft:stone > 0 or true", e2.emitted());
        assertTrue(e2.select("root.right"));
        assertTrue(e2.deleteSelected());
        assertTrue(e2.selected() instanceof ConditionExpr.Hole);
        assertTrue(e2.applyPalette("false"));
        assertEquals("A has minecraft:stone > 0 or false", e2.emitted());

        var e3 = new ConditionEditor(VisualAst.Dialect.NATIVE, "n1", "condition", ConditionExpr.parse(VisualAst.Dialect.NATIVE, "A has #c:ingots > 0"));
        String resPath = "root.left.resource";
        assertTrue(e3.select(resPath));
        assertTrue(e3.applyPalette("exclusions"));
        assertEquals(resPath + ".right.0", e3.selectedPath());
        assertTrue(e3.applyPalette("leaf"));
        assertTrue(e3.setField(resPath + ".right.0", "text", "minecraft:coal"));
        assertTrue(e3.select(resPath + ".right"));
        assertTrue(e3.addExclusion());
        assertEquals(resPath + ".right.1", e3.selectedPath());
        assertTrue(e3.applyPalette("leaf"));
        assertTrue(e3.setField(resPath + ".right.1", "text", "minecraft:charcoal"));
        ConditionExpr.Node res = ((ConditionExpr.Count) ((ConditionExpr.Compare) e3.root()).left).resource;
        assertEquals("#c:ingots!(minecraft:coal,minecraft:charcoal)", ConditionExpr.renderSelector(res, false)); // inserted in order
        e3.select(((ConditionExpr.SelectorMany) ((ConditionExpr.SelectorDifference) res).right).children.get(1).path);
        assertTrue(e3.moveSelected(-1));
        res = ((ConditionExpr.Count) ((ConditionExpr.Compare) e3.root()).left).resource;
        assertEquals("#c:ingots!(minecraft:charcoal,minecraft:coal)", ConditionExpr.renderSelector(res, false));
        // Root deletion and wrapping an exclusion-list Many as an operand are refused.
        assertTrue(e3.select("root"));
        assertFalse(e3.deleteSelected());
        assertTrue(e3.select(res.path + ".right"));
        assertFalse(e3.applyPalette("union"));
    }
}
