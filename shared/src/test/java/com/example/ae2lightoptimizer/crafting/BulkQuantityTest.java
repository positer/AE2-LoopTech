package com.example.ae2lightoptimizer.crafting;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigInteger;
import java.util.List;
import org.junit.jupiter.api.Test;

class BulkQuantityTest {
    private static final BigInteger EXA = BigInteger.TEN.pow(18);
    private static final BigInteger ROOT = new BigInteger("387420489000000000000000000");

    @Test
    void exactTargetCountsRoundTripWithoutLongNarrowing() {
        assertEquals(EXA, BulkQuantity.parse("1E"));
        assertEquals(ROOT, BulkQuantity.parse("1E*9^9"));
        assertEquals(ROOT, BulkQuantity.parse("1e×9^9"));
        assertEquals(ROOT, BulkQuantity.parse("387420489E"));
        assertEquals(ROOT, BulkQuantity.parse(ROOT.toString()));
        assertEquals(EXA.multiply(BigInteger.valueOf(81)), BulkQuantity.parse("1E * 3^4"));
        assertEquals(EXA.multiply(BigInteger.valueOf(256)), BulkQuantity.parse("1T * 256M"));
        assertEquals(BigInteger.ONE.shiftLeft(80), BulkQuantity.parse("2^80"));
        assertEquals(new BigInteger("10000000000"), BulkQuantity.parse("10G"));
        assertEquals(BulkQuantity.MAX, BulkQuantity.parse("9".repeat(64)));
    }

    @Test
    void nativeRangeAndMissingAmountNeverBecomeBulkOrders() {
        for (var text : List.of("1", "2147483647", "0", "=1E", "1.5E", "0E", "-1E", "1E9",
                "2^99999999", "2^999", "1E*", "1E**4", "1E^2^3", "1E^-1", "0^0*1E", "pack 1E", "unpack 1E", "9".repeat(65), "9".repeat(64) + "E")) {
            assertNull(BulkQuantity.parse(text), text);
        }
        assertNull(BulkQuantity.parse(null));
        assertEquals(BigInteger.valueOf(2147483648L), BulkQuantity.parse("2147483648"));
        assertEquals(BigInteger.ONE.shiftLeft(64).add(BigInteger.ONE),
                BulkQuantity.parse("18446744073709551617"));
    }
}
