package com.example.ae2lightoptimizer.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ConsumptionRoleTest {
    @Test
    void rawMaterialScalesWithBatchesFuelIsFixedOnceAndCatalystIsNeverConsumed() {
        assertEquals("原材料", ConsumptionRole.RAW_MATERIAL.label());
        assertEquals("燃料", ConsumptionRole.FUEL.label());
        assertEquals("催化剂", ConsumptionRole.CATALYST.label());
        assertTrue(ConsumptionRole.RAW_MATERIAL.consumed());
        assertTrue(ConsumptionRole.RAW_MATERIAL.perBatchMultiplier());
        assertEquals(12L, ConsumptionRole.RAW_MATERIAL.consumedAmount(3L, 4));
        assertEquals(4_000L, ConsumptionRole.RAW_MATERIAL.consumedAmount(1_000L, 4));
        assertTrue(ConsumptionRole.FUEL.consumed());
        assertFalse(ConsumptionRole.FUEL.perBatchMultiplier());
        assertEquals(1L, ConsumptionRole.FUEL.consumedAmount(1L, 4));
        assertEquals(1_000L, ConsumptionRole.FUEL.consumedAmount(1_000L, 4));
        assertFalse(ConsumptionRole.CATALYST.consumed());
        assertFalse(ConsumptionRole.CATALYST.perBatchMultiplier());
        assertEquals(0L, ConsumptionRole.CATALYST.consumedAmount(1L, 4));
        assertEquals(0L, ConsumptionRole.CATALYST.consumedAmount(1_000L, 4));
        assertEquals(0L, ConsumptionRole.RAW_MATERIAL.consumedAmount(1L, 0));
        assertEquals(0L, ConsumptionRole.FUEL.consumedAmount(1L, 0));
    }
}
