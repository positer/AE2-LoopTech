package com.example.ae2lightoptimizer.client.visual;

import static org.junit.jupiter.api.Assertions.*;
import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VisualModelTest {
    private static final String NATIVE = "// header\nimport A, B, machine\nname \"Line\"\n\nget 4 minecraft:iron_ingot from A # keep\nput must 2 #c:ingots into storage on north\nif has flag do\n    wait 2 s\nelse\n    touch machine on east\nwhile false do\n    break\nfunc helper\n    helper\nend\nchannel\n    done\n";
    private static final String SFM = "-- header\nNAME \"Sorter\"\nEVERY 20 GLOBAL PLUS 5 TICKS DO\n    INPUT 2 minecraft:iron_ingot FROM A\n    OUTPUT item:minecraft:gold_ingot TO B, storage\n    IF tester HAS gt 3 minecraft:iron_ingot THEN\n        FORGET A, B\n    ELSE IF true THEN\n        INPUT minecraft:stone FROM storage\n    ELSE\n        OUTPUT minecraft:stone TO A\n    END\nEND\n";

    @Test void nativeRoundTripPreservesExactSourceAndCompiles() {
        var doc = VisualDocument.parse(NATIVE);
        assertTrue(doc.parsed(), doc.parseError());
        assertEquals(VisualAst.Dialect.NATIVE, doc.dialect());
        assertEquals(NATIVE, doc.source());
        assertNotNull(doc.findNode("n5"));
        assertDoesNotThrow(() -> FactoryCompiler.compile(NATIVE, false, 0, 0));
    }

    @Test void spanEditPreservesCommentsCrlfAndUndoRestoresBytes() {
        String source = "// head\r\nimport A\r\n\r\nget 4 minecraft:iron_ingot from A # tail\r\nput 2 minecraft:stone into storage\r\n";
        var doc = VisualDocument.parse(source);
        assertTrue(doc.parsed(), doc.parseError());
        String getNode = doc.rootNodes().stream().filter(n -> n.type().equals("get")).findFirst().orElseThrow().id;
        assertTrue(doc.setField(getNode, "selector", "minecraft:gold_ingot"));
        assertEquals("// head\r\nimport A\r\n\r\nget 4 minecraft:gold_ingot from A # tail\r\nput 2 minecraft:stone into storage\r\n", doc.source());
        assertTrue(doc.setField(getNode, "amount", "7"));
        assertTrue(doc.source().contains("get 7 minecraft:gold_ingot from A # tail"));
        assertTrue(doc.undo());
        assertTrue(doc.source().contains("get 4 minecraft:gold_ingot from A # tail"));
        assertTrue(doc.undo());
        assertEquals(source, doc.source());
        assertTrue(doc.redo());
        assertTrue(doc.redo());
        assertTrue(doc.source().contains("get 7 minecraft:gold_ingot from A # tail"));
        assertFalse(doc.redo());
    }

    @Test void structuralEditsEmitCompilableCodeAndPreserveIds() {
        var doc = VisualDocument.parse("import A\nget minecraft:iron_ingot from A\n");
        assertTrue(doc.parsed(), doc.parseError());
        String ifId = doc.addBlock("if", null, false);
        assertNotNull(ifId);
        String code = doc.source();
        assertTrue(code.contains("if true do"), code);
        assertTrue(code.contains("    done"), code);
        assertDoesNotThrow(() -> FactoryCompiler.compile(code, false, 0, 0), code);
        String waitId = doc.addBlock("wait", ifId, true);
        assertNotNull(waitId);
        assertTrue(doc.source().contains("wait 1 tick"), doc.source());
        assertTrue(doc.moveNode(waitId, -1));
        assertTrue(doc.deleteNode(waitId));
        String dup = doc.duplicateNode(ifId);
        assertNotNull(dup);
        assertNotEquals(ifId, dup);
        assertTrue(doc.source().contains("if true do"), doc.source());
    }

    @Test void everyNativePaletteBlockCanBeAddedAndCompiles() {
        for (String type : List.of("import", "name", "get", "put", "wait", "redstone", "touch", "hit", "if", "ifelse", "while", "func", "channel", "call", "break", "done")) {
            var doc = VisualDocument.parse("import a, machine\nfunc helper\n    done\nend\n");
            String id = doc.addBlock(type, null, false);
            assertNotNull(id, type);
            assertNull(VisualParser.parse(doc.source()).error(), type + " emitted unparseable: " + doc.source());
            if (!type.equals("func")) assertDoesNotThrow(() -> FactoryCompiler.compile(doc.source(), false, 0, 0), type + " emitted uncompilable: " + doc.source());
        }
    }

    @Test void sfmRoundTripAndFieldEdits() {
        var doc = VisualDocument.parse(SFM);
        assertTrue(doc.parsed(), doc.parseError());
        assertEquals(VisualAst.Dialect.SFM, doc.dialect());
        assertEquals(SFM, doc.source());
        var route = doc.rootNodes().stream().flatMap(n -> n instanceof VisualAst.SfmTrigger t ? t.body.stream() : java.util.stream.Stream.of(n))
                .filter(n -> n instanceof VisualAst.SfmRoute).map(n -> (VisualAst.SfmRoute) n).findFirst().orElseThrow();
        assertTrue(doc.setField(route.id, "resources[0].selector", "minecraft:gold_ingot"));
        assertTrue(doc.source().contains("INPUT 2 minecraft:gold_ingot FROM A"));
        route = (VisualAst.SfmRoute) doc.findNode(route.id);
        assertEquals("minecraft:gold_ingot", doc.fieldText(route, "resources[0].selector"));
        assertTrue(doc.setField(route.id, "destinations", "C, storage"));
        assertTrue(doc.source().contains("FROM \"C\", \"storage\""), doc.source());
        assertTrue(doc.setField(route.id, "side", "top"));
        assertTrue(doc.undo());
        assertTrue(doc.undo());
        assertTrue(doc.undo());
        assertEquals(SFM, doc.source());
    }

    @Test void sfmOmittedSelectorCanReceiveDrop() {
        var doc = VisualDocument.parse("EVERY 20 TICKS DO\n    INPUT FROM A\nEND\n");
        assertTrue(doc.parsed(), doc.parseError());
        var route = ((VisualAst.SfmTrigger) doc.rootNodes().get(0)).body.stream().filter(n -> n instanceof VisualAst.SfmRoute).map(n -> (VisualAst.SfmRoute) n).findFirst().orElseThrow();
        assertEquals("", doc.fieldText(route, "resources[0].selector"));
        assertNull(route.clauses.get(0).selectorSpan);
        assertTrue(doc.setField(route.id, "resources[0].selector", "minecraft:iron_ingot"));
        assertTrue(doc.source().contains("INPUT minecraft:iron_ingot FROM"), doc.source());
        assertDoesNotThrow(() -> FactoryCompiler.compile(doc.source(), false, 0, 0), doc.source());
        assertTrue(doc.undo());
        assertEquals("EVERY 20 TICKS DO\n    INPUT FROM A\nEND\n", doc.source());
    }

    @Test void selectorShapeAndDropLegality() {
        assertTrue(VisualSelector.analyze("minecraft:iron_ingot").acceptsItemDrop());
        assertTrue(VisualSelector.analyze("minecraft::item/minecraft:iron_ingot").acceptsItemDrop());
        assertTrue(VisualSelector.analyze("#c:ingots").acceptsItemDrop());
        assertTrue(VisualSelector.analyze("minecraft:*").acceptsItemDrop());
        assertTrue(VisualSelector.analyze("minecraft::item/*").acceptsItemDrop());
        assertTrue(VisualSelector.analyze("").acceptsItemDrop());
        assertFalse(VisualSelector.analyze("minecraft:* ! minecraft:stone").acceptsItemDrop());
        assertFalse(VisualSelector.analyze("minecraft:iron_ingot & minecraft:gold_ingot").acceptsItemDrop());
        assertFalse(VisualSelector.analyze("(minecraft:iron_ingot)").acceptsItemDrop());
        assertFalse(VisualSelector.analyze("P").acceptsItemDrop());
        assertFalse(VisualSelector.analyze("O").acceptsItemDrop());
        assertFalse(VisualSelector.analyze("P1").acceptsItemDrop());
        assertFalse(VisualSelector.analyze("O2").acceptsItemDrop());
        assertFalse(VisualSelector.analyze("minecraft::fluid/water").acceptsItemDrop());
        assertFalse(VisualSelector.analyze("neoforge::fe/*").acceptsItemDrop());
        assertEquals("minecraft:iron_ingot", VisualSelector.analyze("minecraft::item/minecraft:iron_ingot").literalItem);
        assertTrue(VisualSelector.analyze("minecraft:iron_ingot & minecraft:gold_ingot").compound);
        assertTrue(VisualSelector.analyze("P1").usesParameters);
        assertTrue(VisualSelector.analyze("minecraft::fluid/water").nonItem);
        assertTrue(VisualSelector.analyze("not a selector").valid == false);
    }

    private static final class FakeIndex implements VisualFamilies.ItemIndex {
        final Map<String, String> names = Map.ofEntries(
                Map.entry("minecraft:iron_ingot", "Iron Ingot"), Map.entry("minecraft:gold_ingot", "Gold Ingot"),
                Map.entry("minecraft:copper_ingot", "Copper Ingot"), Map.entry("minecraft:stone", "Stone"), Map.entry("minecraft:iron_block", "Block of Iron"),
                Map.entry("minecraft:oak_planks", "Oak Planks"), Map.entry("minecraft:spruce_planks", "Spruce Planks"), Map.entry("minecraft:birch_planks", "Birch Planks"));
        final Map<String, Set<String>> tags = Map.of(
                "c:ingots", Set.of("minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:copper_ingot"),
                "minecraft:planks", Set.of("minecraft:spruce_planks", "minecraft:oak_planks", "minecraft:birch_planks"));
        @Override public boolean available() { return true; }
        @Override public List<String> itemIds() { return names.keySet().stream().sorted().toList(); }
        @Override public boolean itemExists(String id) { return names.containsKey(id); }
        @Override public boolean hasItemTag(String tagId) { return tags.containsKey(tagId); }
        @Override public boolean inItemTag(String tagId, String itemId) { return tags.getOrDefault(tagId, Set.of()).contains(itemId); }
    }

    @Test void familiesNeverGuessParametersOrNonItems() {
        var index = new FakeIndex();
        assertEquals("literal", VisualFamilies.resolve("minecraft:iron_ingot", index).status());
        assertEquals(List.of("minecraft:iron_ingot"), VisualFamilies.resolve("minecraft::item/minecraft:iron_ingot", index).members());
        assertEquals(List.of("minecraft:copper_ingot", "minecraft:gold_ingot", "minecraft:iron_ingot"), VisualFamilies.resolve("#c:ingots", index).members());
        assertEquals("multi", VisualFamilies.resolve("minecraft:*_ingot", index).status());
        assertEquals(List.of("minecraft:iron_block", "minecraft:iron_ingot"), VisualFamilies.resolve("minecraft:iron_*", index).members());
        assertEquals(List.of("minecraft:copper_ingot", "minecraft:gold_ingot"), VisualFamilies.resolve("#c:ingots ! minecraft:iron_ingot", index).members());
        assertEquals("single", VisualFamilies.resolve("minecraft:iron_* ! minecraft:iron_block ! minecraft:gold_ingot", index).status());
        assertEquals("no-members", VisualFamilies.resolve("minecraft:stone ! minecraft:*", index).status());
        assertEquals("unknown", VisualFamilies.resolve("#missing:tag", index).status());
        assertEquals("recipe-parameter", VisualFamilies.resolve("P", index).status());
        assertEquals("recipe-parameter", VisualFamilies.resolve("O1", index).status());
        assertEquals("recipe-parameter", VisualFamilies.resolve("minecraft:iron_ingot & P2", index).status());
        assertEquals("non-item", VisualFamilies.resolve("minecraft::fluid/water", index).status());
        assertEquals("non-item", VisualFamilies.resolve("minecraft:iron_ingot & neoforge::fe/*", index).status());
        assertEquals("unknown", VisualFamilies.resolve("not a selector", index).status());
        assertEquals("empty", VisualFamilies.resolve("", index).status());
        assertFalse(VisualFamilies.resolve("P1", index).hasIcon());
        assertTrue(VisualFamilies.resolve("minecraft:iron_ingot", index).hasIcon());
    }

    @Test void structuralEditsPreserveUnrelatedTriviaBlankLinesAndTrailingNewline() {
        String raw = "# start\nimport Input,Output\n\nget 64 #c:ingots from Input # source\nput 64 #c:ingots into Output # destination\ndone\n";
        for (String op : List.of("add", "move", "duplicate", "delete")) {
            var doc = VisualDocument.parse(raw);
            assertTrue(doc.parsed(), doc.parseError());
            String id = doc.nodeIds().get(1);
            switch (op) {
                case "add" -> assertNotNull(doc.addBlock("wait", id, false));
                case "move" -> assertTrue(doc.moveNode(id, 1));
                case "duplicate" -> assertNotNull(doc.duplicateNode(id));
                case "delete" -> assertTrue(doc.deleteNode(id));
                default -> fail();
            }
            String changed = doc.source();
            assertTrue(changed.contains("# start"), op + ": " + changed);
            assertTrue(changed.contains("put 64 #c:ingots into Output # destination"), op + ": " + changed);
            assertTrue(changed.contains("\n\n"), op + ": blank line lost: " + changed);
            assertTrue(changed.endsWith("\n"), op + ": trailing newline lost: " + changed);
            assertTrue(doc.undo());
            assertEquals(raw, doc.source(), op + ": undo did not restore exact original");
            assertTrue(doc.redo());
            assertEquals(changed, doc.source(), op + ": redo mismatch");
        }
    }

    @Test void structuralEditsPreserveCrlfNoTrailingNewlineAndNestedComments() {
        String raw = "# start\r\nimport Input, Output\r\n\r\nfunc helper\r\n    # inside func\r\n    done\r\nend\r\n\r\nget 2 minecraft:iron_ingot from Input\r\nput 2 minecraft:iron_ingot into Output # destination\r\ndone";
        String id = VisualDocument.parse(raw).rootNodes().stream().filter(n -> n.type().equals("get")).findFirst().orElseThrow().id;
        for (String op : List.of("add", "move", "duplicate", "delete")) {
            var doc = VisualDocument.parse(raw);
            String target = doc.nodeIds().contains("n3") ? "n3" : doc.nodeIds().get(2);
            switch (op) {
                case "add" -> assertNotNull(doc.addBlock("wait", id, false), op);
                case "move" -> assertTrue(doc.moveNode(id, 1), op);
                case "duplicate" -> assertNotNull(doc.duplicateNode(id), op);
                case "delete" -> assertTrue(doc.deleteNode(id), op);
                default -> fail();
            }
            String changed = doc.source();
            assertTrue(changed.startsWith("# start\r\n"), op + ": header: " + changed);
            assertTrue(changed.contains("# inside func\r\n"), op + ": nested comment lost: " + changed);
            assertTrue(changed.contains("put 2 minecraft:iron_ingot into Output # destination"), op + ": put comment lost: " + changed);
            assertTrue(changed.contains("\r\n\r\n"), op + ": blank line lost");
            assertFalse(changed.endsWith("\n"), op + ": borrowed trailing newline");
            assertTrue(doc.undo());
            assertEquals(raw, doc.source(), op);
        }
    }

    @Test void fieldMutationThatRewritesSyntaxKeepsUnrelatedCommentsAndBlankLines() {
        String raw = "# start\nimport Input, Output\n\nget 64 #c:ingots from Input # source\n\nput 64 #c:ingots into Output # destination\n";
        var doc = VisualDocument.parse(raw);
        assertTrue(doc.parsed(), doc.parseError());
        String get = doc.nodeIds().get(1);
        assertTrue(doc.setField(get, "must", "true"));
        String changed = doc.source();
        assertTrue(changed.contains("# start\nimport Input, Output\n\n"), changed);
        assertTrue(changed.contains("get must 64 #c:ingots from Input"), changed);
        assertTrue(changed.contains("\n\nput 64 #c:ingots into Output # destination\n"), changed);
        assertNotNull(FactoryCompiler.compile(changed, false, 0, 0));
        assertTrue(doc.undo());
        assertEquals(raw, doc.source());
        assertTrue(doc.setField(get, "face", "north"));
        assertTrue(doc.source().contains("put 64 #c:ingots into Output # destination\n"));
        assertTrue(doc.source().contains("get 64 #c:ingots from Input on north"));
        assertTrue(doc.source().contains("# start"));
    }

    @Test void sfmPaletteAliasesAddOutputAndInputInsideTriggerPreservingTrivia() {
        String raw = "-- head\nEVERY 2 TICKS DO\n    -- inner\n    INPUT 1 minecraft:iron_ingot FROM \"Input\"\n\n    OUTPUT minecraft:iron_ingot TO \"Output\"\nEND\n";
        var doc = VisualDocument.parse(raw);
        assertTrue(doc.parsed(), doc.parseError());
        String trigger = doc.nodeIds().get(0);
        String added = doc.addBlock("output", trigger, true);
        assertNotNull(added);
        assertTrue(doc.source().contains("OUTPUT minecraft::item TO \"storage\""), doc.source());
        assertTrue(doc.source().contains("-- head\nEVERY 2 TICKS DO\n    -- inner\n"), doc.source());
        assertTrue(doc.source().contains("\n\n    OUTPUT minecraft:iron_ingot TO \"Output\""), doc.source());
        assertTrue(doc.source().endsWith("END\n"));
        assertDoesNotThrow(() -> FactoryCompiler.compile(doc.source(), false, 0, 0), doc.source());
        assertTrue(doc.undo());
        assertEquals(raw, doc.source());
        assertNotNull(doc.addBlock("get", trigger, true));
        assertTrue(doc.source().contains("INPUT minecraft::item FROM \"storage\""), doc.source());
        assertTrue(doc.undo());
        assertNotNull(doc.addBlock("put", trigger, true));
        assertTrue(doc.source().contains("OUTPUT minecraft::item TO \"storage\""), doc.source());
    }

    @Test void sfmTriggerFieldMutationKeepsBodyCommentsAndOtherLines() {
        String raw = "EVERY 20 TICKS DO\n    -- keep me\n\n    INPUT 1 minecraft:iron_ingot FROM \"A\"\nEND\n";
        var doc = VisualDocument.parse(raw);
        String trigger = doc.nodeIds().get(0);
        assertTrue(doc.setField(trigger, "global", "true"));
        assertTrue(doc.source().startsWith("EVERY 20 GLOBAL TICKS DO\n"), doc.source());
        assertTrue(doc.source().contains("    -- keep me\n\n    INPUT 1 minecraft:iron_ingot FROM \"A\"\nEND\n"), doc.source());
        assertDoesNotThrow(() -> FactoryCompiler.compile(doc.source(), false, 0, 0), doc.source());
        assertTrue(doc.undo());
        assertEquals(raw, doc.source());
    }

    @Test void familiesEnumeratePlanksAndCompoundExclusionsInStableSortedOrder() {
        var index = new FakeIndex();
        var planks = VisualFamilies.resolve("#minecraft:planks", index);
        assertEquals("multi", planks.status());
        assertEquals(List.of("minecraft:birch_planks", "minecraft:oak_planks", "minecraft:spruce_planks"), planks.members(), "tag members are sorted by item id, not tag iteration order");
        assertEquals(planks.members(), VisualFamilies.resolve("#minecraft:planks", index).members(), "stable repeated enumeration");
        var excludedGold = VisualFamilies.resolve("minecraft::item!(minecraft:gold_ingot)", index);
        assertEquals("multi", excludedGold.status());
        assertEquals(List.of("minecraft:birch_planks", "minecraft:copper_ingot", "minecraft:iron_block", "minecraft:iron_ingot", "minecraft:oak_planks", "minecraft:spruce_planks", "minecraft:stone"), excludedGold.members());
        assertTrue(VisualSelector.analyze("minecraft::item!(minecraft:gold_ingot)").compound);
        assertFalse(VisualSelector.analyze("minecraft::item!(minecraft:gold_ingot)").acceptsItemDrop());
        assertTrue(VisualSelector.analyze("#minecraft:planks").acceptsItemDrop());
    }
}
