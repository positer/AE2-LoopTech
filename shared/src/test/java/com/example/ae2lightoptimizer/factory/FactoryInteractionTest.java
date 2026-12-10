package com.example.ae2lightoptimizer.factory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FactoryInteractionTest {
    @Test
    void executesBothClicksAndResumesAfterTheFirst() {
        var program = FactoryCompiler.compile("""
                import 目标,容器
                touch 目标 on up using minecraft:stick in 容器 holding shift
                hit 目标 on north using minecraft::item/minecraft:stick in 容器 holding shift & C
                """, false);
        var clicks = new ArrayList<FactoryInteraction>();
        var host = new FactoryMachine.Host() {
            @Override public long count(String tag, String resource) { return 0; }
            @Override public long transfer(boolean get, String resource, String tag, String face, long limit) { return 0; }
            @Override public void pulse(String tag, long ticks) {}
            @Override public void interact(FactoryInteraction interaction) { clicks.add(interaction); }
        };
        var machine = new FactoryMachine(program);
        machine.tick(host);
        assertEquals(List.of(new FactoryInteraction(false, "目标", "up", "minecraft:stick", "容器", Set.of("shift"))), clicks);
        machine = FactoryMachine.restore(program, machine.snapshot());
        machine.tick(host);
        machine.tick(host);
        assertEquals(2, clicks.size());
        assertEquals(new FactoryInteraction(true, "目标", "north", "minecraft::item/minecraft:stick",
                "容器", Set.of("shift", "c")), clicks.getLast());
        assertTrue(machine.stopped());
        assertEquals("", machine.error());
    }

    @Test
    void validatesReferencesTagsAndExclusiveClauses() {
        for (String ref : List.of("P", "P1", "O", "O1")) {
            var compiled = FactoryCompiler.compile("import A,B\nhit A using " + ref + " in B", true, 1, 1);
            var interaction = compiled.instructions().getFirst().interaction();
            assertEquals(ref, interaction.item());
            assertEquals("up", interaction.face());
            assertTrue(interaction.keys().isEmpty());
        }
        for (String bad : List.of("touch A on front", "hit A using minecraft:stick",
                "touch A using minecraft:stick in Missing", "hit A holding shift&&C", "touch A using P2 in B",
                "touch A using minecraft::fluid/minecraft:water in B", "hit A using minecraft:* in B",
                "put minecraft:stick into A holding shift", "touch Missing")) {
            assertEquals(2, assertThrows(FactoryProgram.CompileException.class,
                    () -> FactoryCompiler.compile("import A,B\n" + bad, true, 1, 1), bad).line());
        }
        assertThrows(FactoryProgram.CompileException.class, () -> FactoryCompiler.compile(
                "import A,B\ntouch A using P in B", false));
        assertTrue(FactoryCompiler.compile("func touch\n    wait 1 tick\nend\ntouch", false)
                .functions().containsKey("touch"));
    }

    @Test
    void highlightsClickClausesWithoutReservingTheirNames() {
        String source = "import A,in\nhit A using minecraft:stick in in holding shift&C";
        var keywords = FactorySyntaxHighlighter.highlight(source).stream()
                .filter(span -> span.kind() == FactorySyntaxHighlighter.Kind.KEYWORD)
                .map(span -> source.substring(span.start(), span.end())).toList();
        assertEquals(List.of("import", "hit", "using", "in", "holding"), keywords);
    }
}
