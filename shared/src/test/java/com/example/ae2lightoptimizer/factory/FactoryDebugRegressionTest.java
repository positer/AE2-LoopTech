package com.example.ae2lightoptimizer.factory;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Regression probes for factory language edge cases. */
class FactoryDebugRegressionTest {
    private static final class Host implements FactoryMachine.Host {
        final Map<String, Long> stock = new HashMap<>();
        @Override public long count(String tag, String resource) { return stock.getOrDefault(tag, 0L); }
        @Override public long transfer(boolean get, String resource, String tag, String face, long limit) {
            if (get) return 0;
            long moved = Math.min(limit, stock.getOrDefault(resource, 0L));
            stock.put(resource, stock.getOrDefault(resource, 0L) - moved);
            stock.merge(tag, moved, Long::sum);
            return moved;
        }
        @Override public void pulse(String tag, long ticks) {}
    }

    @Test
    void breakInsideFunctionDeclaredInLoopStopsProgramLikeDone() {
        var program = FactoryCompiler.compile("""
                import A,Dst
                while false do
                    func stop
                        break
                    end
                    wait 1 tick
                get 1 minecraft:iron_ingot from A
                stop
                put 1 minecraft:iron_ingot into Dst
                done
                """, false);
        var host = new Host();
        host.stock.put("A", 10L);
        var machine = new FactoryMachine(program);
        machine.tick(host);
        assertEquals("", machine.error());
        assertTrue(machine.stopped());
        assertEquals(0L, host.stock.getOrDefault("Dst", 0L));
    }

    @Test
    void tabsInCommentsAndBlankLinesAreIgnored() {
        assertDoesNotThrow(() -> FactoryCompiler.compile("# heading\twith tab\nimport A\n\n \t \n# trailing\tcomment\ndone\n", false));
        assertDoesNotThrow(() -> FactoryCompiler.compile("import A\nfunc work\n    wait 1 tick\t# trailing tab\nend\nwork\ndone\n", false));
    }
}
