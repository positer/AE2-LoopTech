package com.example.ae2lightoptimizer.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Allocates inventory against overlapping ingredient predicates with the simulator's three roles:
 * raw materials (deducted once per batch), fuel (deducted once per settlement), and catalysts
 * (deducted never; shared catalysts need one copy per plan while per-batch catalysts need one copy per batch).
 */
final class BatchAllocation {
    record Demand(int slots, int raw, int fuel, int catalyst, int catalystPerBatch) {
        Demand(int slots, int consumed, int retained) {
            this(slots, consumed, 0, retained, 0);
        }

        Demand(int slots, int consumed, int retained, int retainedPerBatch) {
            this(slots, consumed, 0, retained, retainedPerBatch);
        }
    }

    record Result(int batches, int[] consumed) {}

    static Result maximum(int[] stock, List<Demand> demands, int limit) {
        Result best = null;
        int low = 1;
        while (low <= limit) {
            int batches = low + (limit - low) / 2;
            int[] consumed = allocate(stock, demands, batches);
            if (consumed == null) {
                limit = batches - 1;
            } else {
                best = new Result(batches, consumed);
                low = batches + 1;
            }
        }
        return best;
    }

    private static int[] allocate(int[] stock, List<Demand> demands, int batches) {
        int source = 0;
        int firstSlot = 1;
        int firstDemand = firstSlot + stock.length;
        int sink = firstDemand + 3 * demands.size();
        var edges = new ArrayList<List<Integer>>(sink + 1);
        int[][] capacity = new int[sink + 1][sink + 1];
        for (int vertex = 0; vertex <= sink; vertex++) {
            edges.add(new ArrayList<>());
        }
        int total = 0;
        for (int slot = 0; slot < stock.length; slot++) {
            edge(edges, capacity, source, firstSlot + slot, stock[slot]);
        }
        for (int i = 0; i < demands.size(); i++) {
            Demand demand = demands.get(i);
            // [0] raw × batches + fuel once, [1] shared catalyst once, [2] per-batch catalyst × batches.
            int[] flows = {demand.raw * batches + demand.fuel, demand.catalyst, demand.catalystPerBatch * batches};
            for (int role = 0; role < flows.length; role++) {
                int amount = flows[role];
                if (amount <= 0) continue;
                int target = firstDemand + 3 * i + role;
                total += amount;
                edge(edges, capacity, target, sink, amount);
                for (int slot = 0; slot < stock.length; slot++) {
                    if ((demand.slots & (1 << slot)) != 0) {
                        edge(edges, capacity, firstSlot + slot, target, amount);
                    }
                }
            }
        }
        int[] parents = new int[sink + 1];
        int[] queue = new int[sink + 1];
        while (total > 0) {
            Arrays.fill(parents, -1);
            parents[source] = source;
            queue[0] = source;
            int end = 1;
            for (int start = 0; start < end && parents[sink] == -1; start++) {
                int from = queue[start];
                for (int to : edges.get(from)) {
                    if (parents[to] == -1 && capacity[from][to] > 0) {
                        parents[to] = from;
                        queue[end++] = to;
                    }
                }
            }
            if (parents[sink] == -1) {
                return null;
            }
            int amount = total;
            for (int to = sink; to != source; to = parents[to]) {
                amount = Math.min(amount, capacity[parents[to]][to]);
            }
            for (int to = sink; to != source; to = parents[to]) {
                int from = parents[to];
                capacity[from][to] -= amount;
                capacity[to][from] += amount;
            }
            total -= amount;
        }
        int[] consumed = new int[stock.length];
        for (int slot = 0; slot < stock.length; slot++) {
            for (int i = 0; i < demands.size(); i++) {
                // Only the first target is actually deducted; catalysts are accounted for but retained.
                consumed[slot] += capacity[firstDemand + 3 * i][slot + firstSlot];
            }
        }
        return consumed;
    }

    private static void edge(List<List<Integer>> edges, int[][] capacity, int from, int to, int amount) {
        if (amount > 0) {
            edges.get(from).add(to);
            edges.get(to).add(from);
            capacity[from][to] = amount;
        }
    }
}
