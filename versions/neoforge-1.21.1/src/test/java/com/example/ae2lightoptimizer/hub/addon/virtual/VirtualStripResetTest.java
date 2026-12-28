package com.example.ae2lightoptimizer.hub.addon.virtual;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class VirtualStripResetTest {
    static class LegacyStrip {
        @SuppressWarnings("unused")
        private int progress = 42;
    }

    static class LedgerPowerStrip {
        @SuppressWarnings("unused")
        private Object runLedger = new Object();
        @SuppressWarnings("unused")
        private long actualPower = 123L;
    }

    static final class DummyPayment {
        static final DummyPayment NONE = new DummyPayment(0L, 0L);
        final long a;
        final long b;

        DummyPayment(long a, long b) {
            this.a = a;
            this.b = b;
        }
    }

    static class LedgerTickPowerStrip {
        @SuppressWarnings("unused")
        private Object runLedger = new Object();
        @SuppressWarnings("unused")
        private DummyPayment tickPower = new DummyPayment(10L, 20L);
    }

    static class MissingNonePayment {
        final long a = 0L;
    }

    static class UnsupportedStrip {
        @SuppressWarnings("unused")
        private Object runLedger = new Object();
        @SuppressWarnings("unused")
        private MissingNonePayment tickPower = new MissingNonePayment();
    }

    @Test
    void resolvesAllThreeAe2veStrippingLayoutsAndRejectsUnknown() throws Exception {
        var legacy = VirtualApi.resolveStripReset(LegacyStrip.class);
        var legacyInst = new LegacyStrip();
        assertEquals(0, legacy.value());
        legacy.field().set(legacyInst, legacy.value());
        assertEquals(0, legacyInst.progress);

        var power = VirtualApi.resolveStripReset(LedgerPowerStrip.class);
        var powerInst = new LedgerPowerStrip();
        assertEquals(0L, power.value());
        power.field().set(powerInst, power.value());
        assertEquals(0L, powerInst.actualPower);

        var tickPower = VirtualApi.resolveStripReset(LedgerTickPowerStrip.class);
        var tickInst = new LedgerTickPowerStrip();
        assertSame(DummyPayment.NONE, tickPower.value());
        tickPower.field().set(tickInst, tickPower.value());
        assertSame(DummyPayment.NONE, tickInst.tickPower);

        assertThrows(NoSuchFieldException.class, () -> VirtualApi.resolveStripReset(UnsupportedStrip.class));
    }
}
