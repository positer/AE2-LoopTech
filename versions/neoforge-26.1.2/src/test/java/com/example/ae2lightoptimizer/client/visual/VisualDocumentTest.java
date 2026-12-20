package com.example.ae2lightoptimizer.client.visual;

import com.example.ae2lightoptimizer.client.visual.VisualAst.*;
import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VisualDocumentTest {
    private static final String NATIVE = "# header comment\r\n"
            + "import a,b // inline note\r\n"
            + "name \"Smelter\"\r\n"
            + "\r\n"
            + "func helper\r\n"
            + "    get 4 minecraft:iron_ingot from a on north # keep\r\n"
            + "    put must 2 #c:ingots into b\r\n"
            + "end\r\n"
            + "if storage has minecraft:coal > 0 do\r\n"
            + "    wait 2 s\r\n"
            + "    redstone storage 5 tick\r\n"
            + "    touch a on east using minecraft::item/minecraft:iron_ingot in b holding shift&ctrl\r\n"
            + "else\r\n"
            + "    hit b\r\n"
            + "    channel\r\n"
            + "        helper\r\n"
            + "        break\r\n"
            + "    done\r\n"
            + "while false do\r\n"
            + "    helper\r\n"
            + "\r\n";

    private static final String SFM = "-- header comment\r\n"
            + "NAME \"Sorting Line\"\r\n"
            + "EVERY 20 GLOBAL PLUS 5 TICKS DO\r\n"
            + "    INPUT 4 minecraft:iron_ingot EXCEPT minecraft:dirt FROM storage TOP SIDE\r\n"
            + "    INPUT MUST 2 #c:ingots, minecraft::item/* FROM \"out\" BOTTOM SIDE\r\n"
            + "    OUTPUT minecraft::fluid/water TO storage\r\n"
            + "    FORGET \"a\", b\r\n"
            + "    IF overall storage HAS GT 0 minecraft:iron_ingot THEN\r\n"
            + "        FORGET\r\n"
            + "    ELSE IF true THEN\r\n"
            + "        OUTPUT * TO storage\r\n"
            + "    ELSE\r\n"
            + "        INPUT FROM storage\r\n"
            + "    END\r\n"
            + "END\r\n"
            + "EVERY REDSTONE PULSE DO\r\n"
            + "END\r\n";

    private static <T extends Node> T find(VisualDocument doc, Class<T> type, int ordinal) {
        int count = 0;
        for (Node node : all(doc.rootNodes())) if (type.isInstance(node)) { if (count++ == ordinal) return type.cast(node); }
        throw new AssertionError("missing " + type.getSimpleName() + "#" + ordinal);
    }

    private static List<Node> all(List<Node> nodes) {
        var result = new java.util.ArrayList<Node>();
        collect(nodes, result);
        return result;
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

    @Test void openingAndReturningWithoutEditsPreservesEveryCharacter() {
        for (String source : List.of("", "   \r\n# only a comment\r\n\r\n", NATIVE, SFM)) {
            var doc = VisualDocument.parse(source);
            assertEquals(source, doc.source(), "source changed on parse");
            assertEquals(source, doc.originalSource());
            assertTrue(doc.parsed(), "expected parse success: " + doc.parseError());
            assertFalse(doc.canUndo());
            assertFalse(doc.undo());
            assertFalse(doc.isDirty());
        }
        var nativeDoc = VisualDocument.parse(NATIVE);
        assertEquals(Dialect.NATIVE, nativeDoc.dialect());
        var sfmDoc = VisualDocument.parse(SFM);
        assertEquals(Dialect.SFM, sfmDoc.dialect());
        assertTrue(sfmDoc.source().endsWith("END\r\n"), "CRLF and final newline must survive");
    }

    @Test void nativeFieldEditsPatchOnlyTheirSpanAndUndoExactSource() {
        var doc = VisualDocument.parse(NATIVE);
        var get = find(doc, NativeTransfer.class, 0);
        var put = find(doc, NativeTransfer.class, 1);
        assertTrue(get.get);
        assertEquals("minecraft:iron_ingot", get.selectorRaw);

        assertTrue(doc.setField(get.id, "selector", "minecraft:gold_ingot"));
        String expected = NATIVE.replace("    get 4 minecraft:iron_ingot from a on north # keep\r\n", "    get 4 minecraft:gold_ingot from a on north # keep\r\n");
        assertEquals(expected, doc.source(), "only the selector span may change");
        assertEquals(NATIVE.length() + "gold_ingot".length() - "iron_ingot".length(), doc.source().length());
        assertTrue(doc.canUndo());
        assertTrue(doc.undo());
        assertEquals(NATIVE, doc.source(), "undo restores exact original including comments and CRLF");
        assertTrue(doc.canRedo());
        assertTrue(doc.redo());
        assertEquals(expected, doc.source());

        // amount, quantity stepper semantics, dest, face, must
        assertTrue(doc.setField(get.id, "amount", "12"));
        assertTrue(doc.source().contains("get 12 minecraft:gold_ingot from a on north # keep\r\n"));
        assertTrue(doc.setField(get.id, "dest", "storage"));
        assertTrue(doc.source().contains("from storage on north # keep\r\n"));
        assertTrue(doc.setField(get.id, "face", "west"));
        assertTrue(doc.source().contains("from storage on west # keep\r\n"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(get.id, "face", "sideways"));
        assertTrue(doc.setField(put.id, "must", "false"));
        // Toggling must is structural and canonical for the block, but comments on untouched lines remain in the snapshot history.
        assertTrue(doc.undo());
        assertTrue(doc.source().contains("put must 2 #c:ingots into b\r\n"));
        assertTrue(doc.setField(put.id, "selector", "minecraft::item/minecraft:diamond"));
        assertTrue(doc.source().contains("put must 2 minecraft::item/minecraft:diamond into b\r\n"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(put.id, "selector", "minecraft::item &"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(get.id, "amount", "0"));
        while (doc.canUndo()) doc.undo();
        assertEquals(NATIVE, doc.source());
    }

    @Test void nativeOtherFieldsKeepSyntaxAndSource() {
        var doc = VisualDocument.parse(NATIVE);
        var timed = find(doc, NativeTimed.class, 0);
        var redstone = find(doc, NativeTimed.class, 1);
        assertTrue(doc.setField(timed.id, "value", "9"));
        assertTrue(doc.source().contains("    wait 9 s\r\n"));
        assertTrue(doc.setField(timed.id, "unit", "min"));
        assertTrue(doc.source().contains("    wait 9 min\r\n"));
        assertTrue(doc.setField(redstone.id, "tag", "b&a"));
        assertTrue(doc.source().contains("    redstone b&a 5 tick\r\n"));
        var interact = find(doc, NativeInteract.class, 0);
        assertTrue(doc.setField(interact.id, "face", "down"));
        assertTrue(doc.source().contains("touch a on down using minecraft::item/minecraft:iron_ingot in b holding shift&ctrl\r\n"));
        assertTrue(doc.setField(interact.id, "holding", "Shift & ALT"));
        assertTrue(doc.source().contains("holding shift&alt\r\n"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(interact.id, "usingItem", "not a valid id"));
        var condition = find(doc, NativeIf.class, 0);
        assertTrue(doc.setField(condition.id, "condition", "storage has minecraft:coal > 10"));
        assertTrue(doc.source().contains("if storage has minecraft:coal > 10 do\r\n"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(condition.id, "condition", " "));
        var imp = find(doc, NativeImport.class, 0);
        assertTrue(doc.setField(imp.id, "tags", "a, b, c"));
        assertTrue(doc.source().startsWith("# header comment\r\nimport a, b, c // inline note\r\n"));
        var name = find(doc, NativeName.class, 0);
        assertTrue(doc.setField(name.id, "value", "Smelter 2"));
        assertTrue(doc.source().contains("name \"Smelter 2\"\r\n"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(name.id, "value", "bad\"name"));
        while (doc.canUndo()) doc.undo();
        assertEquals(NATIVE, doc.source());
    }

    @Test void nativeStructuralEditsReemitCanonicalAndUndoExactSource() {
        var doc = VisualDocument.parse(NATIVE);
        var originalIds = doc.nodeIds();
        var iff = find(doc, NativeIf.class, 0);
        assertNotNull(iff);
        assertNotNull(doc.addBlock("get", iff.id, true));
        assertTrue(doc.parsed(), "emitted native source must parse: " + doc.parseError());
        assertTrue(doc.source().contains("    get minecraft::item from storage\r\n"), "inserted block uses the file's CRLF and untouched lines stay intact");
        // Undo restores exact original bytes including comments and CRLF.
        assertTrue(doc.undo());
        assertEquals(NATIVE, doc.source());
        assertEquals(originalIds, doc.nodeIds(), "undo restores stable block ids");

        // Else branch can be added to an IF without ELSE (the outer IF already has an else; its nested branch example).
        String plain = "if true do\n    wait 1 tick\n";
        var simple = VisualDocument.parse(plain);
        var simpleIf = find(simple, NativeIf.class, 0);
        assertTrue(simple.addElseBranch(simpleIf.id));
        assertEquals("if true do\n    wait 1 tick\nelse\n", simple.source());
        assertTrue(simple.parsed(), "empty else branch remains structurally editable");
        assertTrue(simple.undo());
        assertEquals(plain, simple.source());
        assertTrue(simple.redo());
        assertEquals("if true do\n    wait 1 tick\nelse\n", simple.source());

        // Delete / duplicate / move with undo.
        var func = find(doc, NativeFunc.class, 0);
        String dup = doc.duplicateNode(func.id);
        assertNotNull(dup);
        assertNotEquals(func.id, dup);
        assertTrue(doc.source().split("func helper", -1).length == 3);
        assertTrue(doc.undo());
        assertEquals(NATIVE, doc.source());
        String deleteId = find(doc, NativeWhile.class, 0).id;
        assertTrue(doc.deleteNode(deleteId));
        assertFalse(doc.source().contains("while false do"));
        assertTrue(doc.undo());
        assertEquals(NATIVE, doc.source());
        // Move top-level func below name: first sibling import cannot swap? move func up swaps with name.
        String before = doc.source();
        assertTrue(doc.moveNode(func.id, -1));
        assertNotEquals(before, doc.source());
        assertTrue(doc.source().indexOf("func helper") < doc.source().indexOf("name \"Smelter\""));
        assertTrue(doc.undo());
        assertEquals(NATIVE, doc.source());
        var reparsed = VisualParser.parse(doc.source());
        assertTrue(reparsed.ok());
    }

    @Test void nativeCanonicalOutputCompiles() {
        // Native while has no explicit end terminator.
        String source = "import a\nname \"Works\"\nget 4 minecraft:iron_ingot from a on north\nput must 2 #c:ingots into a\nif true do\n    wait 2 s\nelse\n    done\nwhile false do\n    wait 1 tick\n    break\n";
        var doc = VisualDocument.parse(source);
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        FactoryCompiler.compile(doc.source(), false);
        var iff = find(doc, NativeIf.class, 0);
        assertNotNull(doc.duplicateNode(iff.id));
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        FactoryCompiler.compile(doc.source(), false);
        // Original source never changed by compile/parse.
        assertTrue(doc.undo());
        assertEquals(source, doc.source());
    }

    @Test void sfmParsesAllBlocksAndFieldEditsPatchOnlySpans() {
        var doc = VisualDocument.parse(SFM);
        assertEquals(Dialect.SFM, doc.dialect());
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        var name = find(doc, SfmName.class, 0);
        var triggers = all(doc.rootNodes()).stream().filter(SfmTrigger.class::isInstance).map(SfmTrigger.class::cast).toList();
        assertEquals(2, triggers.size());
        var first = triggers.get(0); var second = triggers.get(1);
        assertFalse(first.pulse); assertTrue(first.global); assertEquals("20", first.intervalRaw); assertEquals("5", first.offsetRaw); assertEquals("ticks", first.unit);
        assertTrue(second.pulse);
        var routes = all(doc.rootNodes()).stream().filter(SfmRoute.class::isInstance).map(SfmRoute.class::cast).toList();
        assertEquals(5, routes.size());
        assertEquals(1, routes.get(0).clauses.size());
        assertEquals(2, routes.get(1).clauses.size());
        assertEquals("minecraft::item/*", routes.get(1).clauses.get(1).baseCanonical);
        assertEquals("minecraft:dirt", routes.get(0).exclusionsCanonical);
        assertEquals("top", routes.get(0).side);
        assertEquals("storage", routes.get(0).destinations.get(0).text);
        assertTrue(routes.get(4).clauses.get(0).rawSelector == null, "implicit default selector has no span");
        assertEquals("minecraft::item", routes.get(4).clauses.get(0).baseCanonical);
        var iff = find(doc, SfmIf.class, 0);
        assertEquals(2, iff.branches.size());
        assertNotNull(iff.otherwise);

        assertTrue(doc.setField(name.id, "name", "Line \"B\""));
        assertTrue(doc.source().startsWith("-- header comment\r\nNAME \"Line \\\"B\\\"\"\r\n"));

        assertTrue(doc.setField(first.id, "interval", "40"));
        assertTrue(doc.source().contains("EVERY 40 GLOBAL PLUS 5 TICKS DO\r\n"));
        assertTrue(doc.setField(first.id, "offset", "9"));
        assertTrue(doc.source().contains("EVERY 40 GLOBAL PLUS 9 TICKS DO\r\n"));
        assertTrue(doc.setField(first.id, "unit", "seconds"));
        assertTrue(doc.source().contains("EVERY 40 GLOBAL PLUS 9 SECONDS DO\r\n"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(first.id, "interval", "0"));
        assertTrue(doc.source().contains("EVERY 40 GLOBAL PLUS 9 SECONDS DO\r\n"), "a rejected edit must leave source unchanged");
        assertTrue(doc.undo());
        assertTrue(doc.source().contains("EVERY 40 GLOBAL PLUS 9 TICKS DO\r\n"), "undo reverts only the unit edit");
        assertTrue(doc.redo());
        assertTrue(doc.source().contains("EVERY 40 GLOBAL PLUS 9 SECONDS DO\r\n"));
        assertTrue(doc.undo()); // unit
        assertTrue(doc.undo()); // offset
        assertTrue(doc.undo()); // interval
        assertTrue(doc.undo()); // name
        assertEquals(SFM, doc.source());

        // Route selector replacement leaves EXCEPT and the rest of the line untouched.
        var route0 = routes.get(0);
        String key0 = route0.id + ":resources[0].selector";
        assertTrue(doc.setField(route0.id, "resources[0].selector", "minecraft:gold_ingot"));
        assertTrue(doc.source().contains("    INPUT 4 minecraft:gold_ingot EXCEPT minecraft:dirt FROM storage TOP SIDE\r\n"));
        assertTrue(doc.setField(route0.id, "resources[0].amount", "7"));
        assertTrue(doc.source().contains("    INPUT 7 minecraft:gold_ingot EXCEPT minecraft:dirt FROM storage TOP SIDE\r\n"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(route0.id, "resources[0].selector", "not a selector &"));
        assertTrue(doc.setField(iff.id, "cond[1]", "not false"));
        assertTrue(doc.source().contains("    ELSE IF not false THEN\r\n"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(iff.id, "cond[0]", " "));
        // must toggle re-emits canonical SFM, undo restores exact original.
        var route1 = routes.get(1);
        assertTrue(doc.setField(route1.id, "resources[0].must", "false"));
        assertTrue(doc.parsed(), "re-emitted SFM must parse: " + doc.parseError());
        assertFalse(doc.source().contains("MUST 2"));
        assertTrue(doc.source().contains("INPUT 2 #c:ingots, minecraft::item/* FROM"));
        while (doc.canUndo()) doc.undo();
        assertEquals(SFM, doc.source());
    }

    @Test void sfmCanonicalEmitCompilesAndKeepsSemantics() {
        var doc = VisualDocument.parse(SFM);
        var first = find(doc, SfmTrigger.class, 0);
        // Structural add a new route inside the first trigger, then verify compile accepts the canonical form.
        assertNotNull(doc.addBlock("output", first.id, true));
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        assertTrue(doc.source().contains("    OUTPUT minecraft::item TO \"storage\"\r\n"), "the new block is inserted with the file's CRLF");
        assertTrue(doc.source().contains("    INPUT 4 minecraft:iron_ingot EXCEPT minecraft:dirt FROM storage TOP SIDE\r\n"), "untouched route lines keep their original text");
        FactoryCompiler.compile(doc.source(), false);
        assertTrue(doc.undo());
        assertEquals(SFM, doc.source());

        // Add ELSE / ELSE IF to a simple IF.
        String simple = "EVERY 5 PLUS 2 TICKS DO\n    IF true THEN\n        FORGET\n    END\nEND\n";
        var sfm = VisualDocument.parse(simple);
        assertTrue(sfm.parsed(), String.valueOf(sfm.parseError()));
        assertNotNull(FactoryCompiler.compile(sfm.source(), false));
        var sif = find(sfm, SfmIf.class, 0);
        assertTrue(sfm.addElseBranch(sif.id));
        assertTrue(sfm.addElseIfBranch(sif.id));
        assertTrue(sfm.parsed(), String.valueOf(sfm.parseError()));
        assertTrue(sfm.source().contains("ELSE IF true THEN"));
        assertTrue(sfm.source().contains("ELSE\n"));
        assertNotNull(FactoryCompiler.compile(sfm.source(), false));
        assertTrue(sfm.undo()); assertTrue(sfm.undo());
        assertEquals(simple, sfm.source());
    }

    @Test void sfmStructuralRouteFieldsKeepSemanticsAndCompile() {
        var doc = VisualDocument.parse(SFM);
        var routes = all(doc.rootNodes()).stream().filter(SfmRoute.class::isInstance).map(SfmRoute.class::cast).toList();
        var route = routes.get(0);
        assertTrue(doc.setField(route.id, "destinations", "storage, out2"));
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        assertTrue(doc.source().contains("FROM \"storage\", \"out2\" TOP SIDE"), doc.source());
        assertNotNull(FactoryCompiler.compile(doc.source(), false));
        assertTrue(doc.setField(route.id, "side", "west"));
        assertTrue(doc.source().contains("FROM \"storage\", \"out2\" WEST SIDE"));
        assertTrue(doc.setField(route.id, "side", ""));
        assertFalse(doc.source().contains("FROM \"storage\", \"out2\" WEST SIDE"));
        assertTrue(doc.source().contains("FROM \"storage\", \"out2\"\r\n"), doc.source());
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        assertTrue(doc.setField(route.id, "exclusions", "minecraft:dirt, minecraft:gravel"));
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        assertTrue(doc.source().contains("EXCEPT minecraft:dirt, minecraft:gravel FROM"), doc.source());
        assertNotNull(FactoryCompiler.compile(doc.source(), false));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(route.id, "side", "diagonal"));
        assertThrows(VisualDocument.VisualEditException.class, () -> doc.setField(route.id, "destinations", " "));
        var forget = find(doc, SfmForget.class, 0);
        assertTrue(doc.setField(forget.id, "labels", "x, y"));
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        assertTrue(doc.source().contains("FORGET \"x\", \"y\"\r\n"), doc.source());
        assertNotNull(FactoryCompiler.compile(doc.source(), false));
        while (doc.canUndo()) doc.undo();
        assertEquals(SFM, doc.source());
        // Implicit default selector has no span; assigning a concrete item structuralizes that clause only.
        var implicit = routes.get(4);
        assertTrue(doc.setField(implicit.id, "resources[0].selector", "minecraft:iron_ingot"));
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        assertTrue(doc.source().contains("INPUT minecraft:iron_ingot FROM \"storage\""));
        assertNotNull(FactoryCompiler.compile(doc.source(), false));
        assertTrue(doc.undo());
        assertEquals(SFM, doc.source());
    }

    @Test void pulseGlobalAndUnitTogglesReemitValidSfm() {
        String source = "EVERY 20 GLOBAL PLUS 5 TICKS DO\nEND\n";
        var doc = VisualDocument.parse(source);
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        var trigger = find(doc, SfmTrigger.class, 0);
        assertTrue(doc.setField(trigger.id, "global", "false"));
        assertEquals("EVERY 20 PLUS 5 TICKS DO\nEND\n", doc.source());
        assertNotNull(FactoryCompiler.compile(doc.source(), false));
        assertTrue(doc.setField(trigger.id, "offset", ""));
        assertEquals("EVERY 20 TICKS DO\nEND\n", doc.source());
        assertTrue(doc.setField(trigger.id, "unit", "seconds"));
        assertEquals("EVERY 20 SECONDS DO\nEND\n", doc.source());
        assertNotNull(FactoryCompiler.compile(doc.source(), false));
        assertTrue(doc.setField(trigger.id, "pulse", "true"));
        assertEquals("EVERY REDSTONE PULSE DO\nEND\n", doc.source());
        assertNotNull(FactoryCompiler.compile(doc.source(), false));
        while (doc.canUndo()) doc.undo();
        assertEquals(source, doc.source());
        // Adding a missing offset/interval to an implicit form structuralizes only the trigger header.
        var defaulted = VisualDocument.parse("EVERY TICKS DO\nEND\n");
        var t2 = find(defaulted, SfmTrigger.class, 0);
        assertTrue(defaulted.setField(t2.id, "offset", "3"));
        assertTrue(defaulted.parsed(), String.valueOf(defaulted.parseError()));
        assertTrue(defaulted.source().contains("EVERY 1 PLUS 3 TICKS DO"), defaulted.source());
        assertNotNull(FactoryCompiler.compile(defaulted.source(), false));
        assertTrue(defaulted.undo());
        assertEquals("EVERY TICKS DO\nEND\n", defaulted.source());
    }

    @Test void nativeElseIfEmitsCompactlyAndRoundTrips() {
        String source = "if true do\n    wait 1 tick\nelse if false do\n    done\nelse\n    break\n";
        var doc = VisualDocument.parse(source);
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        var outer = find(doc, NativeIf.class, 0);
        assertNotNull(outer.elseBody);
        assertEquals(1, outer.elseBody.size());
        assertTrue(outer.elseBody.get(0) instanceof NativeIf);
        assertNotNull(FactoryCompiler.compile(source, false));
        String dup = doc.duplicateNode(outer.id);
        assertNotNull(dup);
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        assertTrue(doc.source().contains("else if false do"), doc.source());
        assertNotNull(FactoryCompiler.compile(doc.source(), false));
        assertTrue(doc.undo());
        assertEquals(source, doc.source());
    }

    @Test void structuralOperationsPreserveUnrelatedCommentsBlankLinesAndTrailingNewline() {
        String raw = "# start\nimport Input,Output\n\nget 64 #c:ingots from Input # source\nput 64 #c:ingots into Output # destination\ndone\n";
        for (String op : new String[] { "add", "move", "duplicate", "delete" }) {
            var doc = VisualDocument.parse(raw);
            assertTrue(doc.parsed(), op + ": " + doc.parseError());
            String id = doc.nodeIds().get(1);
            switch (op) {
                case "add" -> assertNotNull(doc.addBlock("wait", id, false));
                case "move" -> assertTrue(doc.moveNode(id, 1));
                case "duplicate" -> assertNotNull(doc.duplicateNode(id));
                case "delete" -> assertTrue(doc.deleteNode(id));
                default -> throw new AssertionError(op);
            }
            assertTrue(doc.isDirty(), op);
            assertTrue(doc.source().startsWith("# start\nimport Input,Output\n\n"), op + " lost leading trivia: " + doc.source());
            assertTrue(doc.source().contains("\nput 64 #c:ingots into Output # destination\n"), op + " changed untouched destination line: " + doc.source());
            assertTrue(doc.source().endsWith("\n"), op + " lost final newline");
            if (!op.equals("delete")) assertTrue(doc.source().contains("# source"), op + " lost comment on moved/copied line");
            assertTrue(doc.parsed(), op + " emitted invalid source: " + doc.parseError());
            assertNotNull(FactoryCompiler.compile(doc.source(), false), op);
            assertTrue(doc.undo(), op);
            assertEquals(raw, doc.source(), op + " undo must restore exact original");
        }
        // Adding into a block and removing a final line without trailing newline also preserves trivia/end state.
        String noFinalNewline = "# top\nget minecraft:iron_ingot from storage # keep me\nput minecraft:gold_ingot into storage # tail";
        var doc = VisualDocument.parse(noFinalNewline);
        String get = doc.nodeIds().get(0), put = doc.nodeIds().get(1);
        assertNotNull(doc.addBlock("wait", put, true));
        assertTrue(doc.source().startsWith("# top\nget minecraft:iron_ingot from storage # keep me\n"));
        assertTrue(doc.source().contains("put minecraft:gold_ingot into storage # tail\nwait 1 tick"), doc.source());
        assertFalse(doc.source().endsWith("\n"), "original absence of a final newline is preserved");
        assertTrue(doc.undo());
        assertTrue(doc.deleteNode(put));
        assertEquals("# top\nget minecraft:iron_ingot from storage # keep me", doc.source());
        assertTrue(doc.undo());
        assertEquals(noFinalNewline, doc.source());
        assertNotNull(get);
    }

    @Test void sfmPaletteAliasOutputAndSfmTriviaSurvive() {
        String sfm = "-- header\nEVERY 2 TICKS DO\n    INPUT 1 minecraft:iron_ingot FROM \"Input\"\n\n    OUTPUT minecraft:iron_ingot TO \"Output\" -- keep\nEND\n";
        var doc = VisualDocument.parse(sfm);
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        var trigger = find(doc, SfmTrigger.class, 0);
        String created = doc.addBlock("output", trigger.id, true);
        assertNotNull(created, "SFM palette alias 'output' must be accepted");
        assertTrue(doc.parsed(), String.valueOf(doc.parseError()));
        assertTrue(doc.source().startsWith("-- header\nEVERY 2 TICKS DO\n    INPUT 1 minecraft:iron_ingot FROM \"Input\"\n\n    OUTPUT minecraft:iron_ingot TO \"Output\" -- keep\n"));
        assertTrue(doc.source().contains("    OUTPUT minecraft::item TO \"storage\"\nEND\n"), doc.source());
        assertNotNull(FactoryCompiler.compile(doc.source(), false));
        assertTrue(doc.undo());
        assertEquals(sfm, doc.source());
    }

    @Test void unsupportedAndInvalidSourceStayUntouched() {
        String broken = "if true do\n    wait nope tick\n";
        var doc = VisualDocument.parse(broken);
        assertFalse(doc.parsed());
        assertNotNull(doc.parseError());
        assertEquals(broken, doc.source());
        assertEquals(0, doc.rootNodes().size());
        // Raw fallback never edits or re-emits.
        assertNull(doc.addBlock("wait", null, false));
        assertFalse(doc.undo());
        String tabs = "if true do\n\twait 1 tick\n";
        var tabDoc = VisualDocument.parse(tabs);
        assertFalse(tabDoc.parsed());
        assertTrue(tabDoc.parseError().contains("tabs"));
        assertEquals(tabs, tabDoc.source());
    }
}
