package com.example.ae2lightoptimizer.client.visual;

import java.util.Objects;
import java.util.function.LongSupplier;

/** A workspace gesture commits at most one action, on release. All distances are GUI pixels. */
public final class BlockGesture<T> {
    public enum Action { NONE, TOGGLE, EDIT, DROP }

    static final int HOLD_MS = 320;
    static final int DOUBLE_MS = 280;
    private static final int SLOP = 3;

    private final LongSupplier clock;
    private T pressed, previous;
    private double x, y, previousX, previousY;
    private long start, previousRelease;
    private boolean second, dragging, slipped;

    public BlockGesture() { this(() -> System.nanoTime() / 1_000_000L); }
    BlockGesture(LongSupplier clock) { this.clock = clock; }

    public boolean active() { return pressed != null; }
    public T id() { return pressed; }
    public boolean dragging() { return dragging; }
    public boolean held() { return active() && !slipped && clock.getAsLong() - start >= HOLD_MS; }

    public void press(T id, double x, double y) {
        long now = clock.getAsLong();
        second = Objects.requireNonNull(id).equals(previous) && now - previousRelease <= DOUBLE_MS
                && Math.abs(x - previousX) <= SLOP && Math.abs(y - previousY) <= SLOP;
        previous = null;
        pressed = id;
        start = now;
        this.x = x;
        this.y = y;
        dragging = slipped = false;
    }

    public void move(double x, double y) {
        if (!active() || slipped || dragging) return;
        if (Math.abs(x - this.x) <= SLOP && Math.abs(y - this.y) <= SLOP) return;
        // Crossing the threshold before a hold is a slip, even if the pointer returns later.
        if (held()) dragging = true;
        else slipped = true;
    }

    public Action release(double x, double y, T underPointer) {
        if (!active()) return Action.NONE;
        move(x, y);
        Action action = Action.NONE;
        if (dragging) action = Action.DROP;
        else if (!slipped && !held() && pressed.equals(underPointer)) {
            if (second) action = Action.EDIT;
            else {
                previous = pressed;
                previousRelease = clock.getAsLong();
                previousX = this.x;
                previousY = this.y;
                action = Action.TOGGLE;
            }
        }
        pressed = null;
        dragging = false;
        return action;
    }

    public void cancel() {
        pressed = previous = null;
        dragging = second = slipped = false;
    }
}
