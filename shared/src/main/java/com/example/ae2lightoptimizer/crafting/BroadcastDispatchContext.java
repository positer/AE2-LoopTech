package com.example.ae2lightoptimizer.crafting;

import java.util.ArrayDeque;
import java.util.Deque;

/** Thread-local authorization scope allowing a broadcaster to push its pattern to bound members. */
public final class BroadcastDispatchContext {
    private record Frame(Object target, Object pattern) {}

    private static final ThreadLocal<Deque<Frame>> STACK = ThreadLocal.withInitial(ArrayDeque::new);

    private BroadcastDispatchContext() {}

    public interface Scope extends AutoCloseable {
        @Override void close();
    }

    public static Scope enter(Object target, Object pattern) {
        if (target == null || pattern == null) return () -> {};
        Deque<Frame> stack = STACK.get();
        Frame frame = new Frame(target, pattern);
        stack.push(frame);
        return () -> {
            Deque<Frame> cur = STACK.get();
            if (!cur.isEmpty() && cur.peek() == frame) cur.pop();
            else cur.remove(frame);
            if (cur.isEmpty()) STACK.remove();
        };
    }

    public static boolean allows(Object target, Object pattern) {
        if (target == null || pattern == null) return false;
        Deque<Frame> stack = STACK.get();
        if (stack.isEmpty()) return false;
        for (Frame frame : stack) {
            if (frame.target() == target && frame.pattern() == pattern) return true;
        }
        return false;
    }
}
