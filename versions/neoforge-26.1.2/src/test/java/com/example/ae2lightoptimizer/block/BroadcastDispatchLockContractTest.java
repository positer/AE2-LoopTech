package com.example.ae2lightoptimizer.block;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Guards broadcaster dispatch against its unreachable LOCK_UNTIL_RESULT return path. */
class BroadcastDispatchLockContractTest {
    @Test
    void broadcasterNeverLocksItselfWaitingForAResultItCannotReceive() throws Exception {
        String logic = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/block/LoopPatternProviderProviderLogic.java"));
        assertTrue(logic.contains("@Override public LockCraftingMode getCraftingLockedReason() {"));
        assertTrue(logic.contains("var reason = super.getCraftingLockedReason();"));
        assertTrue(logic.contains("return reason == LockCraftingMode.LOCK_UNTIL_RESULT ? LockCraftingMode.NONE : reason;"));
        assertTrue(logic.contains("if (!host.getMainNode().isActive() || getCraftingLockedReason() != LockCraftingMode.NONE) return true;"));
        assertTrue(logic.contains("if (!host.getMainNode().isActive() || getCraftingLockedReason() != LockCraftingMode.NONE) {"));
    }
}
