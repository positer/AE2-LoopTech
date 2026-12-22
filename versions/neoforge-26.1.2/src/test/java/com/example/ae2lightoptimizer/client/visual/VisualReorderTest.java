package com.example.ae2lightoptimizer.client.visual;

import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import org.junit.jupiter.api.Test;
import static com.example.ae2lightoptimizer.client.visual.VisualDocument.Drop.*;
import static org.junit.jupiter.api.Assertions.*;

class VisualReorderTest {
    private static VisualDocument doc(String text) {
        var result = VisualDocument.parse(text);
        assertTrue(result.parsed(), result.parseError());
        return result;
    }

    @Test void swapsAcrossSeveralSiblingsAndPreservesTheExactUndoSnapshot() {
        String a = "    wait 1 tick # first", b = "    wait 2 tick", c = "    wait 3 tick # last";
        String prefix = "// header\r\nwhile true do\r\n";
        String gap = "\r\n    // middle\r\n\r\n" + b + "\r\n";
        String input = prefix + a + gap + c;
        var d = doc(input);
        assertTrue(d.reorder("n2", "n4", SWAP));
        assertEquals(prefix + c + gap + a, d.source());
        assertEquals(7, d.findNode("n2").line);
        assertEquals(3, d.findNode("n4").line);
        assertDoesNotThrow(() -> FactoryCompiler.compile(d.source(), false));
        assertEquals(1, d.undoDepth());
        assertTrue(d.undo());
        assertEquals(input, d.source());
        assertTrue(d.redo());
        assertEquals(prefix + c + gap + a, d.source());
    }

    @Test void aSeamMovesAnEntireIfWithItsElseAndKeepsMixedSeparators() {
        String branch = "if true do\n    wait 1 tick\nelse\n    wait 2 tick";
        String original = branch + "\r\nwait 3 tick\nwait 4 tick\n";
        var d = doc(original);
        assertTrue(d.reorder("n1", "n5", AFTER));
        assertEquals("wait 3 tick\nwait 4 tick\nif true do\n    wait 1 tick\r\nelse\n    wait 2 tick\n", d.source());
        assertEquals(4, d.findNode("n2").line);
        assertTrue(d.reorder("n1", "n4", BEFORE));
        assertEquals(original, d.source());
        assertEquals(2, d.undoDepth());
    }

    @Test void swapsWholeContainersAndRejectsSelfDescendantAndAdjacentSeams() {
        String a = "while false do\n    wait 1 tick", b = "wait 2 tick", c = "wait 3 tick";
        var d = doc(a + "\n" + b + "\n" + c);
        for (var drop : VisualDocument.Drop.values()) {
            assertFalse(d.reorder("n1", "n1", drop));
            assertFalse(d.reorder("n1", "n2", drop));
            assertFalse(d.reorder("n2", "n1", drop));
        }
        assertFalse(d.reorder("n1", "n3", BEFORE));
        assertFalse(d.reorder("n3", "n1", AFTER));
        assertEquals(0, d.undoDepth());
        assertTrue(d.reorder("n4", "n1", SWAP));
        assertEquals(c + "\n" + b + "\n" + a, d.source());
        assertEquals(4, d.findNode("n2").line);
        assertTrue(d.reorder("n4", "n1", SWAP));
        assertEquals(a + "\n" + b + "\n" + c, d.source());
    }

    @Test void movingIntoANestedSequenceAdoptsTheActualIndent() {
        var d = doc("import A\nwait 1 tick\nwhile true do\n  wait 2 tick\n");
        assertFalse(d.reorder("n1", "n4", BEFORE));
        assertTrue(d.reorder("n2", "n4", BEFORE));
        assertEquals("import A\nwhile true do\n  wait 1 tick\n  wait 2 tick\n", d.source());
        assertDoesNotThrow(() -> FactoryCompiler.compile(d.source(), false));
        assertEquals(1, d.undoDepth());
    }

    @Test void sfmMovesMultilineRoutesAndKeepsNameAndTriggerIntact() {
        String header = "NAME \"Sorter\"\nEVERY 20 TICKS DO\n";
        String input = "    INPUT 2 minecraft:iron_ingot\n        FROM A";
        String output = "    OUTPUT minecraft:iron_ingot TO B";
        String footer = "\nEND\n";
        var d = doc(header + input + "\n" + output + footer);
        assertFalse(d.reorder("n1", "n2", SWAP));
        assertFalse(d.reorder("n2", "n3", SWAP));
        assertTrue(d.reorder("n3", "n4", SWAP));
        assertEquals(header + output + "\n" + input + footer, d.source());
        assertTrue(d.undo());
        assertTrue(d.reorder("n4", "n3", BEFORE));
        assertEquals(header + output + "\n" + input + footer, d.source());
    }

    @Test void packedSfmAndUnparsedInputNeverLoseCode() {
        String raw = "EVERY 20 TICKS DO INPUT minecraft:stone FROM A OUTPUT minecraft:stone TO B END";
        var d = doc(raw);
        assertFalse(d.reorder("n2", "n3", SWAP));
        assertEquals(raw, d.source());
        assertFalse(d.canUndo());
        assertFalse(VisualDocument.parse("if @@@").reorder("n1", "n2", AFTER));
    }

    @Test void conditionSwapsAreTypedAndUndoableAndRejectCycles() {
        var original = ConditionExpr.parse(VisualAst.Dialect.NATIVE, "2 < 9 and not false");
        var editor = new ConditionEditor(VisualAst.Dialect.NATIVE, "n2", "condition", original);
        String left = "root.left.left", right = "root.left.right";
        assertFalse(editor.swap("root.left", right));
        assertFalse(editor.swap("root.right", right));
        assertFalse(editor.swap(left, left));
        assertFalse(editor.swap("root.unknown", right));
        assertFalse(editor.canUndo());
        assertTrue(editor.swap(left, right));
        assertEquals("9 < 2 and not false", editor.emitted());
        assertTrue(editor.undo());
        assertEquals("2 < 9 and not false", editor.emitted());
        assertFalse(editor.canUndo());
        assertTrue(editor.redo());
        assertEquals("9 < 2 and not false", editor.emitted());
    }
}
