package com.example.ae2lightoptimizer.integration;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * A filtered view of the live AE2 task ledger, kept outside the mixin so NeoForge's older
 * Mixin engine does not have to relocate a nested iterator class into AE2.
 */
public final class ScheduledTaskEntries {
    private ScheduledTaskEntries() {
    }

    public static Set<?> only(Map<?, ?> source, Object key) {
        return source.containsKey(key) ? new OneEntrySet(source, key) : Collections.emptySet();
    }

    private static final class OneEntrySet extends AbstractSet<Map.Entry<?, ?>> {
        private final Map<?, ?> source;
        private final Object key;

        private OneEntrySet(Map<?, ?> source, Object key) {
            this.source = source;
            this.key = key;
        }

        @Override
        public Iterator<Map.Entry<?, ?>> iterator() {
            return new LedgerIterator(source, key);
        }

        @Override
        public int size() {
            return 1;
        }
    }

    private static final class LedgerIterator implements Iterator<Map.Entry<?, ?>> {
        private final Map<?, ?> source;
        private final Object key;
        private boolean available = true;
        private boolean removable;

        private LedgerIterator(Map<?, ?> source, Object key) {
            this.source = source;
            this.key = key;
        }

        @Override
        public boolean hasNext() {
            return available;
        }

        @Override
        public Map.Entry<?, ?> next() {
            if (!available) {
                throw new NoSuchElementException();
            }
            available = false;
            removable = true;
            return new AbstractMap.SimpleImmutableEntry<>(key, source.get(key));
        }

        @Override
        public void remove() {
            if (!removable) {
                throw new IllegalStateException();
            }
            source.remove(key);
            removable = false;
        }
    }
}
