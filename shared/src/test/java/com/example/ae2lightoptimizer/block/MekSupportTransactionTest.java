package com.example.ae2lightoptimizer.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class MekSupportTransactionTest {
    private static final class Support {
        final List<Object> patterns = new ArrayList<>();
        Set<Object> patternLookup = new HashSet<>();
        Set<Object> patternDefinitions = new HashSet<>();
    }

    private final Support support = new Support();
    private final Object original = new Object();
    private final Object originalKey = new Object();
    private final Object borrowed = new Object();
    private final Object borrowedKey = new Object();

    MekSupportTransactionTest() {
        support.patterns.add(original);
        support.patternLookup.add(original);
        support.patternDefinitions.add(originalKey);
    }

    private void assertRestored() {
        assertEquals(List.of(original), support.patterns);
        assertEquals(Set.of(original), support.patternLookup);
        assertEquals(Set.of(originalKey), support.patternDefinitions);
    }

    @Test
    void readOnlyLookupCannotLeakBorrowedPattern() {
        support.patternLookup = Set.copyOf(support.patternLookup);
        assertThrows(UnsupportedOperationException.class, () ->
                ExternalProviderBridge.borrowMekSupportCollections(support, borrowed, borrowedKey, () -> fail("push")));
        assertRestored();
    }

    @Test
    void readOnlyDefinitionsCannotLeakEitherEarlierWrite() {
        support.patternDefinitions = Set.copyOf(support.patternDefinitions);
        assertThrows(UnsupportedOperationException.class, () ->
                ExternalProviderBridge.borrowMekSupportCollections(support, borrowed, borrowedKey, () -> fail("push")));
        assertRestored();
    }

    @Test
    void rejectedAndNestedPushLeavePreexistingMembershipAlone() throws Exception {
        assertFalse(ExternalProviderBridge.borrowMekSupportCollections(support, borrowed, borrowedKey, () -> {
            assertEquals(List.of(original, borrowed), support.patterns);
            assertTrue(support.patternLookup.contains(borrowed));
            assertTrue(support.patternDefinitions.contains(borrowedKey));
            assertFalse(assertDoesNotThrow(() -> ExternalProviderBridge.borrowMekSupportCollections(
                    support, borrowed, borrowedKey, () -> fail("nested push"))));
            return false;
        }));
        assertRestored();
    }

    @Test
    void failureDuringPushPreservesOriginalAndAllowsRetry() throws Exception {
        assertThrows(IllegalStateException.class, () ->
                ExternalProviderBridge.borrowMekSupportCollections(support, borrowed, borrowedKey,
                        () -> { throw new IllegalStateException("push"); }));
        assertRestored();
        assertTrue(ExternalProviderBridge.borrowMekSupportCollections(support, borrowed, borrowedKey, () -> true));
        assertRestored();
    }
}
