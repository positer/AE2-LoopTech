package com.example.ae2lightoptimizer.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class ScheduledTaskEntriesTest {
    @Test
    void removesOnlyCurrentBatchFromTheLiveCpuLedger() {
        var tasks = new LinkedHashMap<>(Map.of("current", 4, "later", 2));
        var selected = ScheduledTaskEntries.only(tasks, "current");
        assertEquals(1, selected.size());
        var it = selected.iterator();
        assertThrows(IllegalStateException.class, it::remove);
        assertTrue(it.hasNext());
        assertEquals(Map.entry("current", 4), it.next());
        assertFalse(it.hasNext());
        assertThrows(NoSuchElementException.class, it::next);
        it.remove();
        assertEquals(Map.of("later", 2), tasks);
        assertThrows(IllegalStateException.class, it::remove);
        assertTrue(ScheduledTaskEntries.only(tasks, "current").isEmpty());
    }

    @Test
    void readsLiveProgressRatherThanCopyingOrStealingOtherBatches() {
        var tasks = new LinkedHashMap<>(Map.of("current", 4, "later", 2));
        var selected = ScheduledTaskEntries.only(tasks, "current");
        tasks.put("current", 1);
        assertEquals(Map.entry("current", 1), selected.iterator().next());
        assertEquals(Map.of("current", 1, "later", 2), tasks);
    }
}
