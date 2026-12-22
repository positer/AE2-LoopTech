package com.example.ae2lightoptimizer.client.visual;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.example.ae2lightoptimizer.client.visual.BlockGesture.Action.*;

class BlockGestureTest {
    private final AtomicLong time = new AtomicLong(5000);
    private final BlockGesture<String> gesture = new BlockGesture<>(time::get);

    @Test void sameBlockAndPositionRequiredForDoubleClick() {
        gesture.press("a", 8, 12);
        assertEquals(TOGGLE, gesture.release(8, 12, "a"));
        time.addAndGet(120);
        gesture.press("a", 10, 12);
        assertEquals(EDIT, gesture.release(10, 12, "a"));
        gesture.press("a", 10, 12);
        assertEquals(TOGGLE, gesture.release(10, 12, "a"));
        gesture.press("b", 10, 12);
        assertEquals(TOGGLE, gesture.release(10, 12, "b"));
        gesture.press("b", 22, 12);
        assertEquals(TOGGLE, gesture.release(22, 12, "b"));
        time.addAndGet(BlockGesture.DOUBLE_MS + 1);
        gesture.press("b", 22, 12);
        assertEquals(TOGGLE, gesture.release(22, 12, "b"));
    }

    @Test void aHoldArmsButDoesNotMoveUntilDragged() {
        gesture.press("a", 8, 12);
        time.addAndGet(BlockGesture.HOLD_MS - 1);
        assertFalse(gesture.held());
        time.incrementAndGet();
        assertTrue(gesture.held());
        gesture.move(9, 13);
        assertFalse(gesture.dragging());
        assertEquals(NONE, gesture.release(9, 13, "a"));
        gesture.press("a", 8, 12);
        time.addAndGet(BlockGesture.HOLD_MS);
        gesture.move(8, 30);
        assertTrue(gesture.dragging());
        assertEquals(DROP, gesture.release(8, 30, "b"));
        assertFalse(gesture.active());
        assertEquals(NONE, gesture.release(8, 30, "b"));
    }

    @Test void aSlipIsNotADragOrAClickAndCancelClearsClickHistory() {
        gesture.press("a", 8, 12);
        gesture.move(8, 30);
        time.addAndGet(1000);
        assertFalse(gesture.held());
        assertEquals(NONE, gesture.release(8, 12, "a"));
        gesture.press("a", 8, 12);
        assertEquals(NONE, gesture.release(8, 12, null));
        gesture.press("a", 8, 12);
        assertEquals(TOGGLE, gesture.release(8, 12, "a"));
        gesture.cancel();
        gesture.press("a", 8, 12);
        assertEquals(TOGGLE, gesture.release(8, 12, "a"));
        gesture.press("a", 8, 12);
        time.addAndGet(500);
        gesture.move(20, 12);
        gesture.cancel();
        assertEquals(NONE, gesture.release(20, 12, "b"));
    }
}
