package com.example.ae2lightoptimizer.factory;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class FactoryEditorRegressionTest {
    @Test void missingConditionsAreRecoverable() {
        for (String keyword : new String[]{"if", "while"}) {
            for (int spaces = 1; spaces <= 3; spaces++) {
                String code = "wait 1 tick\n" + keyword + " ".repeat(spaces) + "do";
                var error = assertThrows(FactoryProgram.CompileException.class, () -> FactoryCompiler.compile(code, false));
                assertEquals("Line 2: Missing condition", error.getMessage());
            }
        }
    }

    @Test void hashCommentsPreserveTagsQuotesAndLocations() {
        String code = "name \"A # B\"\r\nimport 仓库 # label\r\nget #c:ingots from 仓库 # note\r\ndone #";
        var program = FactoryCompiler.compile(code, false);
        assertEquals(code, program.source());
        assertEquals("A # B", program.name());
        assertEquals(java.util.List.of("仓库"), FactoryCompletion.tags(code));
        assertEquals(3, program.instructions().getFirst().line());
        assertTrue(program.instructions().getFirst().argument().startsWith("#c:ingots "));
        assertEquals(3, FactorySyntaxHighlighter.highlight(code).stream()
                .filter(span -> span.kind() == FactorySyntaxHighlighter.Kind.COMMENT).count());
    }

    @Test void firstEmptyLineStaysIndependent() {
        assertEquals("    \ndone", FactoryCompletion.indent("\ndone", 0, 0, false).text());
        assertEquals("\n\n    done", FactoryCompletion.newline("\n    done", 0, 0).text());
        assertEquals("\n    \ndone", FactoryCompletion.indent("\n\ndone", 1, 1, false).text());
    }

    @Test void enterUsesIndentOfSelectionStart() {
        assertEquals("a\nb", FactoryCompletion.newline("a\n    b", 6, 1).text());
    }

    @Test void warningOnlyForLiteralIdsAndNeverRejectsTheProgram() {
        for (String selector : new String[]{"#c:ingots", "minecraft:*", "minecraft:water",
                "minecraft::fluid/minecraft:water", "minecraft:stone", "mod::gas/mod:oxygen"}) {
            var program = FactoryCompiler.compile("get " + selector + " from storage", false);
            assertEquals("Saved", program.saveStatus("minecraft:stone"::equals, "minecraft:water"::equals));
        }
        for (String code : new String[]{"import A\nhit A using minecraft:stnoe in A",
                "import A\nget minecraft::item/minecraft:stnoe from A",
                "EVERY TICK DO\nINPUT minecraft:stnoe FROM storage\nEND"}) {
            var program = FactoryCompiler.compile(code, false);
            assertEquals("Saved warning 2 minecraft:stnoe", program.saveStatus(id -> false, id -> false));
        }
    }

    @Test void incompleteCommandsShowSyntax() {
        for (String command : new String[]{"get", "put"}) {
            var error = assertThrows(FactoryProgram.CompileException.class, () -> FactoryCompiler.compile(command, false));
            assertTrue(error.getMessage().startsWith("Line 1: Expected resource "));
        }
    }
}
