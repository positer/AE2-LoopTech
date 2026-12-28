package com.example.ae2lightoptimizer.crafting;

import java.math.BigInteger;
import java.util.regex.Pattern;

/** An exact target count. Units and factors are independent of the selected item and its recipes. */
public final class BulkQuantity {
    public static final BigInteger MAX = BigInteger.TEN.pow(64).subtract(BigInteger.ONE);
    public static final int MAX_INPUT_LENGTH = 128;
    private static final BigInteger NATIVE_MAX = BigInteger.valueOf(Integer.MAX_VALUE);
    private static final Pattern FACTOR = Pattern.compile("([1-9][0-9]{0,63})([kKmMgGtTpPeE]?)(?:\\^([0-9]{1,3}))?");

    private BulkQuantity() {}

    /** Return null for ordinary AE2 orders and unsupported expressions. Never truncate or wrap. */
    public static BigInteger parse(String text) {
        if (text == null || text.length() > MAX_INPUT_LENGTH) return null;
        var value = BigInteger.ONE;
        for (var term : text.split("[*×]", -1)) {
            var match = FACTOR.matcher(term.trim());
            if (!match.matches()) return null;
            var base = new BigInteger(match.group(1));
            if (!match.group(2).isEmpty()) {
                int unit = "KMGTPE".indexOf(Character.toUpperCase(match.group(2).charAt(0))) + 1;
                base = base.multiply(BigInteger.TEN.pow(3 * unit));
            }
            int exponent = match.group(3) == null ? 1 : Integer.parseInt(match.group(3));
            if (exponent > MAX.bitLength() || (base.bitLength() - 1) * exponent >= MAX.bitLength()) return null;
            value = value.multiply(base.pow(exponent));
            if (value.compareTo(MAX) > 0) return null;
        }
        return value.compareTo(NATIVE_MAX) > 0 ? value : null;
    }
}
