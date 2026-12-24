package com.example.ae2lightoptimizer.world;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

final class BatchAllocationTest {
    @Test
    void reassignsOverlappingIngredientsToReachTheMaximum() {
        var stock = new int[]{4, 3, 1};
        var demands = List.of(new BatchAllocation.Demand(0b011, 1, 0),
                new BatchAllocation.Demand(0b001, 1, 0),
                new BatchAllocation.Demand(0b100, 0, 1));
        var result = BatchAllocation.maximum(stock, demands, 4);
        assertEquals(3, result.batches());
        assertEquals(6, result.consumed()[0] + result.consumed()[1]);
        assertEquals(0, result.consumed()[2]);
    }

    @Test
    void reservesCatalystsThatMatchAConsumedIngredient() {
        var demand = List.of(new BatchAllocation.Demand(0b001, 2, 1));
        assertNull(BatchAllocation.maximum(new int[]{2}, demand, 10));
        var result = BatchAllocation.maximum(new int[]{8}, demand, 10);
        assertEquals(3, result.batches());
        assertArrayEquals(new int[]{6}, result.consumed());
    }

    @Test
    void respectsTheOutputBound() {
        var result = BatchAllocation.maximum(new int[]{64}, List.of(new BatchAllocation.Demand(1, 1, 0)), 2);
        assertEquals(2, result.batches());
        assertArrayEquals(new int[]{2}, result.consumed());
    }

    @Test
    void consumesRecipeLightningRodWhileKeepingExtraCatalystRod() {
        var demands = List.of(
                new BatchAllocation.Demand(0b01, 1, 1),
                new BatchAllocation.Demand(0b10, 4, 0));
        assertNull(BatchAllocation.maximum(new int[]{1, 8}, demands, 10));

        var singleBatch = BatchAllocation.maximum(new int[]{2, 8}, demands, 10);
        assertEquals(1, singleBatch.batches());
        assertArrayEquals(new int[]{1, 4}, singleBatch.consumed());

        var multiBatch = BatchAllocation.maximum(new int[]{5, 20}, demands, 10);
        assertEquals(4, multiBatch.batches());
        assertArrayEquals(new int[]{4, 16}, multiBatch.consumed());
    }

    @Test
    void handlesHighCountMultiIngredientLightningTransformWithCatalyst() {
        var demands = List.of(
                new BatchAllocation.Demand(0b0001, 64, 0),
                new BatchAllocation.Demand(0b0010, 64, 0),
                new BatchAllocation.Demand(0b0100, 64, 0),
                new BatchAllocation.Demand(0b1000, 0, 1));
        assertNull(BatchAllocation.maximum(new int[]{64, 64, 64, 0}, demands, 10));

        var oneBatch = BatchAllocation.maximum(new int[]{64, 64, 64, 1}, demands, 10);
        assertEquals(1, oneBatch.batches());
        assertArrayEquals(new int[]{64, 64, 64, 0}, oneBatch.consumed());

        var twoBatches = BatchAllocation.maximum(new int[]{128, 128, 128, 1}, demands, 10);
        assertEquals(2, twoBatches.batches());
        assertArrayEquals(new int[]{128, 128, 128, 0}, twoBatches.consumed());
    }

    @Test
    void retainedPerBatchCatalystCapsBatchesWithoutBeingConsumed() {
        var demand = List.of(new BatchAllocation.Demand(0b001, 0, 0, 1));
        var one = BatchAllocation.maximum(new int[]{1}, demand, 16);
        assertEquals(1, one.batches());
        assertArrayEquals(new int[]{0}, one.consumed());
        var four = BatchAllocation.maximum(new int[]{4}, demand, 16);
        assertEquals(4, four.batches());
        assertArrayEquals(new int[]{0}, four.consumed());
        assertNull(BatchAllocation.maximum(new int[]{0}, demand, 16));
    }

    @Test
    void rawMaterialsScaleWithBatchesWhileFuelIsDeductedOncePerSettlement() {
        var rawAndFuel = List.of(
                new BatchAllocation.Demand(0b01, 1, 0, 0, 0),
                new BatchAllocation.Demand(0b10, 0, 1, 0, 0));
        var three = BatchAllocation.maximum(new int[]{3, 1}, rawAndFuel, 8);
        assertEquals(3, three.batches());
        assertArrayEquals(new int[]{3, 1}, three.consumed());
        assertNull(BatchAllocation.maximum(new int[]{3, 0}, rawAndFuel, 8));

        var fuelAndCatalyst = List.of(
                new BatchAllocation.Demand(0b01, 0, 1, 0, 0),
                new BatchAllocation.Demand(0b10, 0, 0, 1, 0),
                new BatchAllocation.Demand(0b100, 0, 0, 0, 1));
        var mixed = BatchAllocation.maximum(new int[]{1, 1, 4}, fuelAndCatalyst, 16);
        assertEquals(4, mixed.batches());
        assertArrayEquals(new int[]{1, 0, 0}, mixed.consumed());
    }
}
