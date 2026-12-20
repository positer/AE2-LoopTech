package com.example.ae2lightoptimizer.client.visual;

import static org.junit.jupiter.api.Assertions.*;
import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import com.example.ae2lightoptimizer.factory.FactoryExpression;
import com.example.ae2lightoptimizer.factory.FactoryProgram;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Runs the shared 32 native/SFM logic review cases and 64-group count/short-circuit checks. */
class VisualLogicCasesTest {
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
    private static void assertSameBytecode(String original, String replaced, boolean recipe, int mats, int outs, String label) {
        FactoryProgram a = FactoryCompiler.compile(original, recipe, mats, outs);
        FactoryProgram b = FactoryCompiler.compile(replaced, recipe, mats, outs);
        assertEquals(normalized(a.instructions()), normalized(b.instructions()), label);
        assertEquals(a.tags(), b.tags(), label);
        assertEquals(a.name(), b.name(), label);
        assertEquals(a.functions(), b.functions(), label);
    }

    @Test void allThirtyTwoLogicReviewCasesRoundTripWithIdenticalBytecode() throws Exception {
        var stream = getClass().getClassLoader().getResourceAsStream("visual-logic-cases.json");
        assertNotNull(stream, "visual-logic-cases.json missing");
        var root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(32, root.size(), "logic cases count");
        int nativeChecked = 0, sfmChecked = 0, conditionsChecked = 0;
        for (String key : root.keySet()) {
            String source = root.get(key).getAsString();
            if (key.startsWith("sfm")) {
                // Replace every IF / ELSE IF condition with its round-tripped text.
                Pattern p = Pattern.compile("(?m)^(\\s*(?:ELSE\\s+)?IF\\s+)(.+?)(\\s+THEN\\s*)$");
                Matcher m = p.matcher(source);
                StringBuffer changed = new StringBuffer();
                int count = 0;
                while (m.find()) {
                    String cond = m.group(2);
                    String emitted = VisualExpression.emitSfm(VisualExpression.parseSfm(cond));
                    assertNotNull(emitted);
                    conditionsChecked++;
                    m.appendReplacement(changed, Matcher.quoteReplacement(m.group(1) + emitted + m.group(3)));
                    count++;
                }
                m.appendTail(changed);
                assertTrue(count >= 1, key + ": no IF condition found");
                assertDoesNotThrow(() -> assertSameBytecode(source, changed.toString(), false, 0, 0, key));
                sfmChecked++;
            } else {
                Pattern p = Pattern.compile("(?m)^(\\s*(?:else\\s+)?(?:if|while)\\s+)(.+?)(\\s+do\\b)");
                Matcher m = p.matcher(source);
                StringBuffer changed = new StringBuffer();
                int count = 0;
                while (m.find()) {
                    String cond = m.group(2);
                    String emitted = VisualExpression.emitNative(VisualExpression.parseNative(cond));
                    assertNotNull(emitted);
                    conditionsChecked++;
                    m.appendReplacement(changed, Matcher.quoteReplacement(m.group(1) + emitted + m.group(3)));
                    count++;
                }
                m.appendTail(changed);
                assertTrue(count >= 1, key + ": no condition found");
                assertDoesNotThrow(() -> assertSameBytecode(source, changed.toString(), true, 2, 2, key));
                nativeChecked++;
            }
        }
        assertEquals(22, nativeChecked, "native logic cases");
        assertEquals(10, sfmChecked, "sfm logic cases");
        assertTrue(conditionsChecked >= 34, "conditions checked");
        // Specific must-keep forms from the review cases: no parentheses added around has/count scalars.
        assertEquals("A has #c:ingots&#c:ingots = 1", semanticExpr("A has #c:ingots&#c:ingots = 1"));
        assertFalse(VisualExpression.emitNative(VisualExpression.parseNative("A has #c:ingots >= 4")).contains("(A has"));
    }

    private static String balancedOr(List<String> parts, int from, int to) {
        if (to - from == 1) return parts.get(from);
        int mid = (from + to) >>> 1;
        return "(" + balancedOr(parts, from, mid) + " or " + balancedOr(parts, mid, to) + ")";
    }

    @Test void sixtyFourGroupCountsAndShortCircuitQueryOrderMatchFactoryExpression() {
        // 64 groups, each a conjunction of two distinct count queries over aggregate tags A&B.
        List<String> groups = new ArrayList<>();
        List<String> queriesPerGroup = new ArrayList<>();
        for (int i = 0; i < 64; i++) {
            String r1 = "minecraft:group_item_" + i;
            String r2 = "minecraft:group_extra_" + i;
            queriesPerGroup.add("a&b:minecraft:group_item_" + i);
            queriesPerGroup.add("a&b:minecraft:group_extra_" + i);
            groups.add("(a&b has " + r1 + " >= " + (i + 1) + " and a&b has " + r2 + " = " + (i % 7) + ")");
        }
        String condition = balancedOr(groups, 0, groups.size());
        String source = "import a, b\nif " + condition + " do\n    wait 1 tick\n";
        String emitted = VisualExpression.emitNative(VisualExpression.parseNative(condition));
        String replaced = "import a, b\nif " + emitted + " do\n    wait 1 tick\n";
        FactoryProgram originalProgram = FactoryCompiler.compile(source, false, 0, 0);
        FactoryProgram emittedProgram = FactoryCompiler.compile(replaced, false, 0, 0);
        assertEquals(normalized(originalProgram.instructions()), normalized(emittedProgram.instructions()));
        String originalTest = originalProgram.instructions().get(0).argument();
        String emittedTest = emittedProgram.instructions().get(0).argument();

        // Case 1: 63 groups fail, group 64 succeeds; every count of every group is queried in order.
        Map<String, Long> counts = new LinkedHashMap<>();
        for (int i = 0; i < 63; i++) {
            counts.put("a&b\u0000minecraft:group_item_" + i, (long) (i + 1)); // first comparison true, second fails
            counts.put("a&b\u0000minecraft:group_extra_" + i, 99L); // != i%7 fails
        }
        counts.put("a&b\u0000minecraft:group_item_63", 64L);
        counts.put("a&b\u0000minecraft:group_extra_63", 63L % 7);
        List<String> logOriginal = new ArrayList<>();
        List<String> logEmitted = new ArrayList<>();
        long r1 = FactoryExpression.evaluate(originalTest, (tag, res) -> { logOriginal.add(tag + ":" + res); return counts.getOrDefault(tag + "\u0000" + res, 0L); });
        long r2 = FactoryExpression.evaluate(emittedTest, (tag, res) -> { logEmitted.add(tag + ":" + res); return counts.getOrDefault(tag + "\u0000" + res, 0L); });
        assertEquals(1L, r1);
        assertEquals(1L, r2);
        assertEquals(queriesPerGroup.subList(0, 63 * 2), logOriginal.subList(0, 126), "first 63 groups fully queried");
        assertTrue(logOriginal.contains("a&b:minecraft:group_extra_63"));
        assertEquals(logOriginal, logEmitted, "query order must match");

        // Case 2: first group true -> short-circuit must stop after its two queries.
        Map<String, Long> firstTrue = new LinkedHashMap<>(counts);
        firstTrue.put("a&b\u0000minecraft:group_item_0", 1L);
        firstTrue.put("a&b\u0000minecraft:group_extra_0", 0L);
        List<String> shortOriginal = new ArrayList<>();
        List<String> shortEmitted = new ArrayList<>();
        long s1 = FactoryExpression.evaluate(originalTest, (tag, res) -> { shortOriginal.add(tag + ":" + res); return firstTrue.getOrDefault(tag + "\u0000" + res, 0L); });
        long s2 = FactoryExpression.evaluate(emittedTest, (tag, res) -> { shortEmitted.add(tag + ":" + res); return firstTrue.getOrDefault(tag + "\u0000" + res, 0L); });
        assertEquals(1L, s1);
        assertEquals(1L, s2);
        assertEquals(List.of("a&b:minecraft:group_item_0", "a&b:minecraft:group_extra_0"), shortOriginal, "short-circuit OR stops at first true group");
        assertEquals(shortOriginal, shortEmitted);
    }

    @Test void shortCircuitAndInsideGroupStopsAtFirstFalseCount() {
        String condition = "not (a has minecraft:one = 0 and a has minecraft:two = 1 and a has minecraft:three = 2) or a has minecraft:four = 3";
        String emitted = VisualExpression.emitNative(VisualExpression.parseNative(condition));
        // First inner comparison false: AND short-circuits, NOT becomes true, OR short-circuits.
        Map<String, Long> countsFalseFirst = Map.of("a\u0000minecraft:one", 5L, "a\u0000minecraft:two", 1L, "a\u0000minecraft:three", 2L, "a\u0000minecraft:four", 3L);
        List<String> logA = new ArrayList<>(), logB = new ArrayList<>();
        long a = FactoryExpression.evaluate(condition, (t, r) -> { logA.add(r); return countsFalseFirst.getOrDefault(t + "\u0000" + r, 0L); });
        long b = FactoryExpression.evaluate(emitted, (t, r) -> { logB.add(r); return countsFalseFirst.getOrDefault(t + "\u0000" + r, 0L); });
        assertEquals(1L, a); assertEquals(a, b);
        assertEquals(List.of("minecraft:one"), logA);
        assertEquals(logA, logB);
        // All inner comparisons true: AND evaluates all three, NOT false, OR evaluates the fourth count.
        Map<String, Long> countsAllTrue = Map.of("a\u0000minecraft:one", 0L, "a\u0000minecraft:two", 1L, "a\u0000minecraft:three", 2L, "a\u0000minecraft:four", 3L);
        logA.clear(); logB.clear();
        long c = FactoryExpression.evaluate(condition, (t, r) -> { logA.add(r); return countsAllTrue.getOrDefault(t + "\u0000" + r, 0L); });
        long d = FactoryExpression.evaluate(emitted, (t, r) -> { logB.add(r); return countsAllTrue.getOrDefault(t + "\u0000" + r, 0L); });
        assertEquals(1L, c); assertEquals(c, d);
        assertEquals(List.of("minecraft:one", "minecraft:two", "minecraft:three", "minecraft:four"), logA);
        assertEquals(logA, logB);
    }
}
