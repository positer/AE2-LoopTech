package com.example.ae2lightoptimizer.mixin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

final class TooltipsByteAmountGuardTest {
    private static final long[] EXTENDED_BYTE_NUMS = {
        1L << 10, 1L << 20, 1L << 30, 1L << 40, 1L << 50, 1L << 60
    };
    private static final String[] EXTENDED_BYTE_UNITS = {
        "k", "M", "G", "T", "P", "E"
    };

    private static int selectExtendedUnitIndex(long amount) {
        int i = 0;
        while (i < EXTENDED_BYTE_NUMS.length - 1 && amount / EXTENDED_BYTE_NUMS[i] >= 1000L) {
            i++;
        }
        return i;
    }

    @Test
    void mixinRegisteredAndHandlesLargeInfiniteCellByteAmounts() throws Exception {
        var mixinsJson = JsonParser.parseString(
                Files.readString(Path.of("src/main/resources/ae2lightoptimizer.mixins.json"))).getAsJsonObject();
        var mixins = mixinsJson.getAsJsonArray("mixins");
        boolean registered = false;
        for (var element : mixins) {
            if ("TooltipsByteAmountMixin".equals(element.getAsString())) {
                registered = true;
                break;
            }
        }
        assertTrue(registered, "TooltipsByteAmountMixin must be registered in ae2lightoptimizer.mixins.json");

        String mixinSrc = Files.readString(
                Path.of("src/main/java/com/example/ae2lightoptimizer/mixin/TooltipsByteAmountMixin.java"));
        assertTrue(mixinSrc.contains("@Mixin(value = Tooltips.class, remap = false)"));
        assertTrue(mixinSrc.contains("getByteAmount(J)Lappeng/core/localization/Tooltips$Amount;"));
        assertTrue(mixinSrc.contains("1L << 50") && mixinSrc.contains("1L << 60"));
        assertTrue(mixinSrc.contains("\"P\"") && mixinSrc.contains("\"E\""));
        assertTrue(mixinSrc.contains("AE2LPT_EXTENDED_BYTE_NUMS.length - 1"));

        for (long sample : List.of(1000L * (1L << 40), 1L << 50, 1L << 60, Long.MAX_VALUE)) {
            int idx = selectExtendedUnitIndex(sample);
            assertTrue(idx >= 0 && idx < EXTENDED_BYTE_UNITS.length);
        }
        int maxIdx = selectExtendedUnitIndex(Long.MAX_VALUE);
        assertEquals("E", EXTENDED_BYTE_UNITS[maxIdx]);
        assertEquals(8.0d, (double) Long.MAX_VALUE / EXTENDED_BYTE_NUMS[maxIdx], 1e-6d);
    }
}
