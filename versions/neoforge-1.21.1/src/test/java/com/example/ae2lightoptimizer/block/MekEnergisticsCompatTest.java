package com.example.ae2lightoptimizer.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MekEnergisticsCompatTest {
    enum ModeV3 {
        NONE(false, false),
        PATTERN_PROVIDER(true, false),
        OUTPUT_INTERFACE(false, true);

        private final boolean provider;
        private final boolean output;

        ModeV3(boolean provider, boolean output) {
            this.provider = provider;
            this.output = output;
        }

        public boolean isPatternProvider() { return provider; }
        public boolean isOutputInterface() { return output; }
    }

    enum ModeV4 {
        NONE(false, false, false),
        PATTERN_PROVIDER(true, false, false),
        OUTPUT_INTERFACE(false, true, true),
        COMBINED(true, true, false);

        private final boolean provider;
        private final boolean output;
        private final boolean interfaceOnly;

        ModeV4(boolean provider, boolean output, boolean interfaceOnly) {
            this.provider = provider;
            this.output = output;
            this.interfaceOnly = interfaceOnly;
        }

        public boolean isPatternProvider() { return provider; }
        public boolean isOutputInterface() { return output; }
        public boolean isInterfaceOnly() { return interfaceOnly; }
    }

    enum ModeLegacyOnlyOutput {
        OK(false),
        OUT(true);

        private final boolean output;
        ModeLegacyOnlyOutput(boolean output) { this.output = output; }
        public boolean isOutputInterface() { return output; }
    }

    static class SupportV3 {
        final List<Object> patterns = new ArrayList<>();
    }

    static class SupportV4 {
        final List<Object> patterns = new ArrayList<>();
        final Set<Object> patternLookup = new HashSet<>();
        final Set<Object> patternDefinitions = new HashSet<>();
    }

    @Test
    void excludesOnlyInterfaceOnlyModesAcrossV3AndV4() throws Exception {
        // Built-in ME machines default to NONE while still functioning as pattern providers in 3.x/4.x.
        assertFalse(ExternalProviderBridge.isExcludedMekMode(ModeV3.NONE));
        assertFalse(ExternalProviderBridge.isExcludedMekMode(ModeV3.PATTERN_PROVIDER));
        assertTrue(ExternalProviderBridge.isExcludedMekMode(ModeV3.OUTPUT_INTERFACE));

        assertFalse(ExternalProviderBridge.isExcludedMekMode(ModeV4.NONE));
        assertFalse(ExternalProviderBridge.isExcludedMekMode(ModeV4.PATTERN_PROVIDER));
        assertTrue(ExternalProviderBridge.isExcludedMekMode(ModeV4.OUTPUT_INTERFACE));
        assertFalse(ExternalProviderBridge.isExcludedMekMode(ModeV4.COMBINED));

        assertFalse(ExternalProviderBridge.isExcludedMekMode(ModeLegacyOnlyOutput.OK));
        assertTrue(ExternalProviderBridge.isExcludedMekMode(ModeLegacyOnlyOutput.OUT));
        assertFalse(ExternalProviderBridge.isExcludedMekMode(null));
    }

    @Test
    void borrowsAndCleansPatternCollectionsWithoutResidueEvenOnException() throws Exception {
        var pat = new Object();
        var def = new Object();
        var s3 = new SupportV3();
        assertTrue(ExternalProviderBridge.borrowMekSupportCollections(s3, pat, def, () -> {
            assertEquals(List.of(pat), s3.patterns);
            return true;
        }));
        assertTrue(s3.patterns.isEmpty());

        var s4 = new SupportV4();
        assertTrue(ExternalProviderBridge.borrowMekSupportCollections(s4, pat, def, () -> {
            assertEquals(List.of(pat), s4.patterns);
            assertTrue(s4.patternLookup.contains(pat));
            assertTrue(s4.patternDefinitions.contains(def));
            return true;
        }));
        assertTrue(s4.patterns.isEmpty());
        assertTrue(s4.patternLookup.isEmpty());
        assertTrue(s4.patternDefinitions.isEmpty());

        // Reject if definition already exists in v4 cache
        s4.patternDefinitions.add(def);
        assertFalse(ExternalProviderBridge.borrowMekSupportCollections(s4, pat, def, () -> true));
        s4.patternDefinitions.clear();

        assertThrows(IllegalStateException.class,
                () -> ExternalProviderBridge.borrowMekSupportCollections(s4, pat, def, () -> {
                    assertTrue(s4.patternLookup.contains(pat));
                    assertTrue(s4.patternDefinitions.contains(def));
                    throw new IllegalStateException("boom");
                }));
        assertTrue(s4.patterns.isEmpty());
        assertTrue(s4.patternLookup.isEmpty());
        assertTrue(s4.patternDefinitions.isEmpty());
    }
}
