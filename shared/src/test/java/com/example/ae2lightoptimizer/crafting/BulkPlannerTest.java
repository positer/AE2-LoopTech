package com.example.ae2lightoptimizer.crafting;

import static java.math.BigInteger.ONE;
import static java.math.BigInteger.ZERO;
import static org.junit.jupiter.api.Assertions.*;

import com.example.ae2lightoptimizer.crafting.BulkPlanner.Choice;
import com.example.ae2lightoptimizer.crafting.BulkPlanner.Input;
import com.example.ae2lightoptimizer.crafting.BulkPlanner.Recipe;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

final class BulkPlannerTest {
    private static final BigInteger E = BigInteger.TEN.pow(18);
    private final Map<String, List<Recipe<String>>> graph = new LinkedHashMap<>();

    private static Input<String> input(int slots, String... keys) {
        var choices = new ArrayList<Choice<String>>();
        for (var key : keys) choices.add(new Choice<>(key, 1, null));
        return new Input<>(slots, choices);
    }

    @SafeVarargs
    private final void recipe(String output, int yield, Input<String>... inputs) {
        graph.computeIfAbsent(output, ignored -> new ArrayList<>()).add(new Recipe<>(output, yield, List.of(inputs)));
    }

    private BulkPlanner.Plan<String, Recipe<String>> plan(Map<String, BigInteger> stock, String output, BigInteger amount) {
        var planner = new BulkPlanner<String, Recipe<String>>(stock, key -> graph.getOrDefault(key, List.of()),
                recipe -> recipe, (recipe, grid) -> true);
        return planner.plan(output, amount);
    }

    @Test
    void partiallyFilledMultiUnitInputOnlyMakesTheDeficit() {
        recipe("portion", 1, input(1, "seed"));
        recipe("assembly", 2, new Input<>(1, List.of(new Choice<>("portion", 7, null))));
        var result = plan(Map.of("portion", BigInteger.valueOf(5), "seed", BigInteger.TWO), "assembly", ONE);
        assertNotNull(result);
        assertEquals(Map.of("portion", BigInteger.valueOf(5), "seed", BigInteger.TWO), result.debits());
        assertEquals(Map.of("assembly", BigInteger.TWO), result.credits());
        assertEquals(BigInteger.valueOf(3), result.operations());
    }

    @Test
    void differentReusableKeysOccupyOneFrameAndSurviveEveryBatch() {
        recipe("print", 3, new Input<>(2, List.of(
                new Choice<>("tool-A", 1, "tool-A"), new Choice<>("tool-B", 1, "tool-B"))), input(1, "paper"));
        var result = plan(Map.of("tool-A", ONE, "tool-B", ONE, "paper", E), "print", E.multiply(BigInteger.valueOf(3)));
        assertNotNull(result);
        assertEquals(E, result.operations());
        assertEquals(1, result.steps().size());
        assertEquals(Map.of("tool-A", 1L, "tool-B", 1L), result.steps().getFirst().grid().getFirst());
        for (var key : List.of("tool-A", "tool-B")) {
            assertEquals(ONE, result.debits().get(key));
            assertEquals(ONE, result.credits().get(key));
        }
        assertNull(plan(Map.of("tool-A", ONE, "paper", E), "print", E));
    }

    @Test
    void combinesReturnedAndConsumedKeysOnlyWhenTheNativeGridAcceptsBoth() {
        recipe("sheet", 4, new Input<>(3, List.of(
                new Choice<>("stamp", 1, "stamp"), new Choice<>("clay", 1, null))));
        var request = E.multiply(BigInteger.valueOf(4)).subtract(ONE);
        var result = plan(Map.of("stamp", ONE, "clay", E.multiply(BigInteger.TWO)), "sheet", request);
        assertNotNull(result);
        assertEquals(Map.of("stamp", 1L, "clay", 2L), result.steps().getFirst().grid().getFirst());
        assertEquals(ONE, result.credits().get("stamp"));
        assertEquals(request.add(ONE), result.credits().get("sheet"));
        var reject = new BulkPlanner<String, Recipe<String>>(Map.of("stamp", ONE, "clay", E.multiply(BigInteger.TWO)),
                k -> graph.getOrDefault(k, List.of()), r -> r, (r, grid) -> grid.getFirst().size() == 1);
        assertNull(reject.plan("sheet", request));
    }

    @Test
    void givesExactShortagesAndClearsThemOnSuccessOrRetry() {
        recipe("beam", 3, input(4, "fiber"));
        var planner = new BulkPlanner<String, Recipe<String>>(Map.of("fiber", BigInteger.valueOf(13)),
                k -> graph.getOrDefault(k, List.of()), r -> r, (r, grid) -> true);
        assertNull(planner.plan("beam", E));
        assertEquals("fiber", planner.shortage().item());
        assertEquals(E.add(BigInteger.TWO).divide(BigInteger.valueOf(3))
                .multiply(BigInteger.valueOf(4)).subtract(BigInteger.valueOf(13)), planner.shortage().amount());
        assertNotNull(planner.plan("beam", ONE));
        assertNull(planner.shortage());
        recipe("beam", 2, input(1, "fiber"));
        assertNotNull(planner.plan("beam", BigInteger.TEN));
        assertNull(planner.shortage());
        assertFalse(planner.limited());
    }

    @Test
    void shuffledReversibleChainsFromOneToThirtyLevelsUseEveryActualRatio() {
        var random = new Random(2811);
        for (int length = 1; length <= 30; length++) {
            graph.clear();
            var raw = E;
            var operations = ZERO;
            for (int i = length; i > 0; i--) {
                int ratio = 2 + random.nextInt(8);
                recipe("k" + i, 1, input(ratio, "k" + (i - 1)));
                recipe("k" + (i - 1), ratio, input(1, "k" + i));
                operations = operations.add(raw);
                raw = raw.multiply(BigInteger.valueOf(ratio));
            }
            for (var alternatives : graph.values()) Collections.shuffle(alternatives, random);
            var pack = plan(Map.of("k0", raw), "k" + length, E);
            assertNotNull(pack, "length " + length);
            assertEquals(Map.of("k0", raw), pack.debits());
            assertEquals(Map.of("k" + length, E), pack.credits());
            assertEquals(operations, pack.operations());
            assertEquals(length, pack.steps().size());
            var unpack = plan(pack.credits(), "k0", raw);
            assertEquals(pack.credits(), unpack.debits());
            assertEquals(pack.debits(), unpack.credits());
            assertEquals(operations, unpack.operations());
        }
    }

    @Test
    void realMagnitudeIsOnlyARegressionFixture() {
        var root = new BigInteger("387420489000000000000000000");
        for (int i = 1; i <= 9; i++) {
            recipe("tier" + i, 1, input(9, "tier" + (i - 1)));
            recipe("tier" + (i - 1), 9, input(1, "tier" + i));
        }
        var made = plan(Map.of("tier0", root), "tier9", E);
        assertEquals(new BigInteger("48427561000000000000000000"), made.operations());
        var reverse = plan(made.credits(), "tier0", root);
        assertEquals(made.debits(), reverse.credits());
        assertEquals(made.operations(), reverse.operations());
        assertNull(plan(Map.of("tier0", root.subtract(ONE)), "tier9", E));
    }

    @Test
    void branchingSharesIntermediatesAndAccountsForEverySurplus() {
        recipe("plank", 4, input(1, "log"));
        recipe("stick", 4, input(2, "plank"));
        recipe("fence", 3, input(4, "plank"), input(2, "stick"));
        var batches = E.add(ONE);
        var planks = batches.multiply(BigInteger.valueOf(4));
        var sticks = batches.add(ONE).divide(BigInteger.TWO);
        var total = planks.add(sticks.multiply(BigInteger.TWO));
        var logs = total.subtract(ONE).add(BigInteger.valueOf(3)).divide(BigInteger.valueOf(4));
        var stock = Map.of("plank", ONE, "log", logs, "fence", E);
        var made = plan(stock, "fence", batches.multiply(BigInteger.valueOf(3)).subtract(ONE));
        assertEquals(Map.of("log", logs, "plank", ONE), made.debits());
        assertEquals(batches.multiply(BigInteger.valueOf(3)), made.credits().get("fence"));
        assertEquals(BigInteger.TWO, made.credits().get("stick"));
        assertEquals(logs.multiply(BigInteger.valueOf(4)).add(ONE).subtract(total), made.credits().getOrDefault("plank", ZERO));
        assertEquals(batches.add(sticks).add(logs), made.operations());
        assertNull(plan(Map.of("log", logs.subtract(ONE), "plank", ONE, "fence", E), "fence",
                batches.multiply(BigInteger.valueOf(3))));
    }

    @Test
    void unavailableAndCyclicAlternativesDoNotUseExistingTargetAsFuel() {
        recipe("B", 2, input(1, "A"));
        recipe("A", 2, input(1, "B"));
        recipe("B", 1, input(1, "missing"));
        assertNull(plan(Map.of("A", E), "A", E));
        recipe("B", 1, input(1, "good"));
        var made = plan(Map.of("A", E, "good", E), "A", E);
        assertEquals(Map.of("good", E.divide(BigInteger.TWO)), made.debits());
        assertEquals(Map.of("A", E), made.credits());
    }

    @Test
    void differentRecipesMayJointlySupplyAnOrder() {
        recipe("ingot", 3, input(1, "ore"));
        recipe("ingot", 7, input(2, "scrap"));
        var stock = Map.of("ore", E, "scrap", E.multiply(BigInteger.TWO));
        var count = E.multiply(BigInteger.TEN);
        assertNull(plan(stock, "ingot", count.add(ONE)));
        var result = plan(stock, "ingot", count.subtract(ONE));
        assertEquals(stock, result.debits());
        assertEquals(Map.of("ingot", count), result.credits());
        assertEquals(E.multiply(BigInteger.TWO), result.operations());
    }

    @Test
    void laterExactInputCanForceEarlierSubstitutionToBacktrack() {
        recipe("result", 1, input(1, "A", "B"), input(1, "A"));
        var stock = Map.of("A", E, "B", E);
        var made = plan(stock, "result", E);
        assertEquals(stock, made.debits());
        assertEquals(Map.of("B", 1L), made.steps().getFirst().grid().getFirst());
    }

    @Test
    void componentBoundariesUseOneMixedGridWithoutLoopingPerItem() {
        recipe("out", 1, input(3, "oak:A", "oak:B"));
        var stock = Map.of("oak:A", E.add(ONE), "oak:B", E.multiply(BigInteger.TWO).subtract(ONE));
        var made = plan(stock, "out", E);
        assertEquals(stock, made.debits());
        assertEquals(3, made.steps().size());
        assertEquals(ONE, made.steps().get(1).repetitions());
        assertEquals(Map.of("oak:A", 2L, "oak:B", 1L), made.steps().get(1).grid().getFirst());
        assertEquals(E, made.operations());
        var denied = new BulkPlanner<String, Recipe<String>>(stock, key -> graph.getOrDefault(key, List.of()),
                recipe -> recipe, (recipe, grid) -> grid.getFirst().size() == 1);
        assertNull(denied.plan("out", E));
    }

    @Test
    void reservesReusableInputsAndReturnsContainersExactly() {
        recipe("result", 1, new Input<>(2, List.of(new Choice<>("stencil", 1, "stencil"))),
                new Input<>(1, List.of(new Choice<>("milk", 1, "bucket"))),
                new Input<>(1, List.of(new Choice<>("water", 1000, null))));
        var stock = new HashMap<>(Map.of("stencil", BigInteger.TWO, "milk", E, "water", E.multiply(BigInteger.valueOf(1000))));
        var made = plan(stock, "result", E);
        assertEquals(stock, made.debits());
        assertEquals(Map.of("result", E, "bucket", E, "stencil", BigInteger.TWO), made.credits());
        stock.put("stencil", ONE);
        assertNull(plan(stock, "result", E));
    }

    @Test
    void rejectsMalformedCountsRecipesAndDeepGraphsWithoutWritingInventory() {
        var stock = new HashMap<>(Map.of("x", E));
        recipe("A", 1, input(1, "x"));
        assertNull(plan(stock, "A", ZERO));
        assertNull(plan(stock, "A", BulkQuantity.MAX.add(ONE)));
        assertNull(plan(stock, "A", E.add(ONE)));
        for (int i = 0; i < 500; i++) recipe("p" + i, 1, input(2, "p" + (i + 1)));
        assertNull(plan(stock, "p0", E));
        assertEquals(Map.of("x", E), stock);
        assertThrows(IllegalArgumentException.class, () -> input(0, "x"));
        assertThrows(IllegalArgumentException.class, () -> recipe("x", 0, input(1, "x")));
    }
}
