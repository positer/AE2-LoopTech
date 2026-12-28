package com.example.ae2lightoptimizer.crafting;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * Builds a private, exact inventory for one synchronous order. Keys include components.
 * Each step represents identical complete crafting grids, not individual items.
 * Alternatives are retried from the immutable initial inventory, including when a later
 * ingredient needs the only stock consumed by an earlier choice.
 */
public final class BulkPlanner<K, P> {
    private static final BigInteger ZERO = BigInteger.ZERO;
    private static final BigInteger ONE = BigInteger.ONE;
    // Bound work on cyclic, malicious or extremely ambiguous recipe graphs, independent of quantity.
    private static final int MAX_DEPTH = 128;
    private static final int WORK_LIMIT = 16_384;

    public record Choice<K>(K key, long unit, K remainder) {
        public Choice {
            if (key == null || unit <= 0) throw new IllegalArgumentException("Invalid input");
        }
        boolean catalyst() { return unit == 1 && key.equals(remainder); }
    }

    public record Input<K>(int slots, List<Choice<K>> choices) {
        public Input {
            choices = List.copyOf(choices);
            if (slots <= 0 || slots > 64 || choices.isEmpty()) throw new IllegalArgumentException("Invalid slots");
        }
    }

    public record Recipe<K>(K output, long yield, List<Input<K>> inputs) {
        public Recipe {
            inputs = List.copyOf(inputs);
            if (output == null || yield <= 0 || inputs.isEmpty()) throw new IllegalArgumentException("Invalid recipe");
        }
    }

    public record Step<K, P>(P pattern, List<Map<K, Long>> grid, BigInteger repetitions) {}

    /** Debits include any temporary catalyst reservation. Credits include its return and surplus. */
    public record Plan<K, P>(Map<K, BigInteger> debits, Map<K, BigInteger> credits,
            List<Step<K, P>> steps, BigInteger operations) {}

    /** A deficit on one attempted route. Never add shortages from mutually exclusive alternatives. */
    public record Shortage<K>(K item, BigInteger amount) {}

    private record Segment<K>(Choice<K> choice, BigInteger count) {}
    private record Selection<K>(List<Segment<K>> consumed, Map<K, Long> reserved) {}

    private final Map<K, BigInteger> stock;
    private final Function<K, List<P>> producers;
    private final Function<P, Recipe<K>> recipes;
    private final BiPredicate<P, List<Map<K, Long>>> validate;
    private final List<Integer> decisions = new ArrayList<>();
    private final List<Integer> widths = new ArrayList<>();
    private final Map<K, BigInteger> delta = new LinkedHashMap<>();
    private final Map<K, BigInteger> debits = new LinkedHashMap<>();
    private final List<Step<K, P>> steps = new ArrayList<>();
    private final Set<K> path = new HashSet<>();
    private int work;
    private int cursor;
    private Shortage<K> shortage;
    private boolean limited;

    public BulkPlanner(Map<K, BigInteger> stock, Function<K, List<P>> producers,
            Function<P, Recipe<K>> recipes, BiPredicate<P, List<Map<K, Long>>> validate) {
        this.stock = Map.copyOf(stock);
        this.producers = producers;
        this.recipes = recipes;
        this.validate = validate;
    }

    public Shortage<K> shortage() { return shortage; }
    public boolean limited() { return limited; }

    public Plan<K, P> plan(K target, BigInteger amount) {
        shortage = null;
        limited = false;
        if (target == null || amount == null || amount.signum() <= 0 || amount.compareTo(BulkQuantity.MAX) > 0) return null;
        decisions.clear();
        widths.clear();
        work = WORK_LIMIT;
        do {
            cursor = 0;
            delta.clear();
            debits.clear();
            steps.clear();
            path.clear();
            // Existing target stock never pays for a request to manufacture more of that target.
            if (make(target, amount) && delta.getOrDefault(target, ZERO).compareTo(amount) >= 0) {
                var credits = new LinkedHashMap<K, BigInteger>();
                delta.forEach((key, change) -> {
                    var count = change.add(debits.getOrDefault(key, ZERO));
                    if (count.signum() > 0) credits.put(key, count);
                });
                var operations = steps.stream().map(Step::repetitions).reduce(ZERO, BigInteger::add);
                shortage = null;
                limited = false;
                return new Plan<>(Map.copyOf(debits), Map.copyOf(credits), List.copyOf(steps), operations);
            }
        } while (work > 0 && retry());
        if (work <= 0) limited = true;
        if (limited) shortage = null;
        return null;
    }

    private int choose(int width) {
        if (width == 1) return 0;
        if (cursor == decisions.size()) {
            decisions.add(0);
            widths.add(width);
        }
        return decisions.get(cursor++);
    }

    private boolean retry() {
        for (int i = cursor - 1; i >= 0; i--) {
            if (decisions.get(i) + 1 < widths.get(i)) {
                decisions.set(i, decisions.get(i) + 1);
                decisions.subList(i + 1, decisions.size()).clear();
                widths.subList(i + 1, widths.size()).clear();
                return true;
            }
        }
        return false;
    }

    private BigInteger available(K key) {
        return stock.getOrDefault(key, ZERO).add(delta.getOrDefault(key, ZERO));
    }

    private void take(K key, BigInteger count) {
        var change = delta.merge(key, count.negate(), BigInteger::add);
        if (change.signum() < 0) debits.merge(key, change.negate(), BigInteger::max);
    }

    private boolean make(K key, BigInteger needed) {
        if (--work < 0 || path.size() >= MAX_DEPTH) {
            limited = true;
            return false;
        }
        if (!path.add(key)) return false;
        try {
            var candidates = producers.apply(key);
            if (candidates.size() > work) {
                limited = true;
                return false;
            }
            if (candidates.isEmpty()) return false;
            var sources = new ArrayList<>(candidates);
            while (needed.signum() > 0 && !sources.isEmpty()) {
                var source = sources.remove(choose(sources.size()));
                var recipe = recipes.apply(source);
                if (recipe == null || !key.equals(recipe.output())) return false;
                var yield = BigInteger.valueOf(recipe.yield());
                var times = needed.subtract(ONE).divide(yield).add(ONE);
                if (!sources.isEmpty()) {
                    // A second recipe may supply the balance, e.g. from a different material.
                    // Never loop over items. Each partial allocation removes an entire producer.
                    var direct = directBatches(recipe, times);
                    if (direct.signum() > 0 && direct.compareTo(times) < 0 && choose(2) == 1) times = direct;
                }
                var selections = new ArrayList<Selection<K>>();
                var returns = new LinkedHashMap<K, BigInteger>();
                for (var input : recipe.inputs()) {
                    var selected = select(input, times, returns);
                    if (selected == null) return false;
                    selections.add(selected);
                }
                if (!assemble(source, recipe.inputs(), selections, times)) return false;
                returns.forEach((item, count) -> delta.merge(item, count, BigInteger::add));
                var made = times.multiply(yield);
                delta.merge(key, made, BigInteger::add);
                needed = needed.subtract(made);
            }
            return needed.signum() <= 0;
        } finally {
            path.remove(key);
        }
    }
    /** A possible split point only. Actual selection, exact stock and every grid are still checked. */
    private BigInteger directBatches(Recipe<K> recipe, BigInteger limit) {
        for (var input : recipe.inputs()) {
            var count = ZERO;
            var slots = BigInteger.valueOf(input.slots());
            for (var option : input.choices()) {
                if (--work < 0) return ZERO;
                if (path.contains(option.key())) continue;
                var have = available(option.key()).divide(BigInteger.valueOf(option.unit()));
                if (option.catalyst()) count = count.add(have.min(slots).multiply(limit));
                else count = count.add(have);
            }
            limit = limit.min(count.divide(slots));
            if (limit.signum() == 0) break;
        }
        return limit;
    }

    private Selection<K> select(Input<K> input, BigInteger times, Map<K, BigInteger> returns) {
        var selected = new ArrayList<Segment<K>>();
        var reserved = new LinkedHashMap<K, Long>();
        var slots = BigInteger.valueOf(input.slots());
        var needed = times.multiply(slots);
        if (shortage == null && input.choices().size() == 1) {
            var only = input.choices().get(0);
            if (!path.contains(only.key()) && producers.apply(only.key()).isEmpty()) {
                var required = only.catalyst() ? slots : needed.multiply(BigInteger.valueOf(only.unit()));
                var missing = required.subtract(available(only.key()));
                if (missing.signum() > 0) shortage = new Shortage<>(only.key(), missing);
            }
        }
        var options = new LinkedHashSet<Choice<K>>();
        var craftable = new LinkedHashSet<Choice<K>>();
        for (var option : input.choices()) {
            if (--work < 0) return null;
            if (path.contains(option.key())) continue;
            if (available(option.key()).compareTo(BigInteger.valueOf(option.unit())) >= 0) options.add(option);
            if (!producers.apply(option.key()).isEmpty()) craftable.add(option);
        }
        // Try available ingredients first, retaining alternatives for a later, stricter ingredient.
        options.addAll(craftable);
        if (options.isEmpty()) return null;
        var candidates = new ArrayList<>(options);
        int first = choose(candidates.size());
        for (int i = 0; i < candidates.size() && needed.signum() > 0; i++) {
            var choice = candidates.get((first + i) % candidates.size());
            var item = choice.key();
            var unit = BigInteger.valueOf(choice.unit());
            var have = available(item).divide(unit);
            if (choice.catalyst()) {
                // Reserve one physical grid. A fuzzy input can legitimately reserve
                // several different components; return each actual key exactly once.
                if (!selected.isEmpty()) continue;
                var freeSlots = needed.divide(times);
                var used = have.min(freeSlots);
                if (used.compareTo(freeSlots) < 0 && craftable.contains(choice)
                        && (i == candidates.size() - 1 || choose(2) == 1)) {
                    if (!make(item, freeSlots.subtract(used)) || available(item).compareTo(freeSlots) < 0) return null;
                    used = freeSlots;
                }
                if (used.signum() == 0) continue;
                take(item, used);
                returns.merge(item, used, BigInteger::add);
                reserved.merge(item, used.longValueExact(), Math::addExact);
                needed = needed.subtract(used.multiply(times));
                continue;
            }
            var count = needed.min(have);
            if (count.signum() > 0) {
                take(item, count.multiply(unit));
                selected.add(new Segment<>(choice, count));
                needed = needed.subtract(count);
            }
            if (needed.signum() > 0 && craftable.contains(choice) && (have.signum() == 0
                    || i == candidates.size() - 1 || choose(2) == 1)) {
                var required = needed.multiply(unit);
                // A partial unit left in stock still contributes to this ingredient.
                var missing = required.subtract(available(item));
                if (missing.signum() > 0 && !make(item, missing)) return null;
                if (available(item).compareTo(required) < 0) return null;
                take(item, required);
                selected.add(new Segment<>(choice, needed));
                needed = ZERO;
            }
        }
        if (needed.signum() != 0) return null;
        for (var segment : selected) {
            var remainder = segment.choice().remainder();
            if (remainder != null) returns.merge(remainder, segment.count(), BigInteger::add);
        }
        return new Selection<>(selected, reserved);
    }

    /** Jump to the next key boundary in any input. A mixed grid costs at most one extra frame. */
    private boolean assemble(P pattern, List<Input<K>> inputs, List<Selection<K>> selections, BigInteger times) {
        var indexes = new int[inputs.size()];
        var left = new BigInteger[inputs.size()];
        var changingSlots = new BigInteger[inputs.size()];
        for (int i = 0; i < left.length; i++) {
            var selection = selections.get(i);
            long count = inputs.get(i).slots();
            for (long reserved : selection.reserved().values()) count -= reserved;
            changingSlots[i] = BigInteger.valueOf(count);
            if (count > 0) left[i] = selection.consumed().get(0).count();
        }
        while (times.signum() > 0) {
            if (--work < 0) return false;
            var run = times;
            for (int i = 0; i < left.length; i++) {
                if (changingSlots[i].signum() > 0) run = run.min(left[i].divide(changingSlots[i]).max(ONE));
            }
            var grid = new ArrayList<Map<K, Long>>();
            for (int i = 0; i < left.length; i++) {
                var frame = new LinkedHashMap<>(selections.get(i).reserved());
                var queue = selections.get(i).consumed();
                var required = changingSlots[i].multiply(run);
                while (required.signum() > 0) {
                    if (--work < 0 || indexes[i] >= queue.size()) return false;
                    var choice = queue.get(indexes[i]).choice();
                    var moved = left[i].min(required);
                    long units = moved.divide(run).longValueExact();
                    frame.merge(choice.key(), Math.multiplyExact(units, choice.unit()), Math::addExact);
                    left[i] = left[i].subtract(moved);
                    required = required.subtract(moved);
                    if (left[i].signum() == 0 && ++indexes[i] < queue.size()) {
                        left[i] = queue.get(indexes[i]).count();
                    }
                }
                grid.add(Map.copyOf(frame));
            }
            var actual = List.copyOf(grid);
            if (!validate.test(pattern, actual)) return false;
            steps.add(new Step<>(pattern, actual, run));
            times = times.subtract(run);
        }
        return true;
    }
}
