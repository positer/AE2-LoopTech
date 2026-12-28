package com.example.ae2lightoptimizer.integration;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class LoopTickerBlacklistContractTest {
    @Test
    void blacklistTagsExistAndAreValidEmptyJsonArrays() throws Exception {
        for (String rel : new String[] {
                "src/main/resources/data/ae2lpt/tags/block/loop_ticker_blacklist.json",
                "src/main/resources/data/ae2lpt/tags/block_entity_type/loop_ticker_blacklist.json"
        }) {
            String text = Files.readString(Path.of(rel));
            assertTrue(text.contains("\"replace\": false"), rel);
            assertTrue(text.contains("\"values\": []"), rel);
        }
    }

    @Test
    void targetBlockEntityAndPartRespectBlacklistAndConfig() throws Exception {
        String target = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/integration/LoopTickerTarget.java"));
        assertTrue(target.contains("loop_ticker_blacklist"));
        assertTrue(target.contains("BLOCK_BLACKLIST"));
        assertTrue(target.contains("BLOCK_ENTITY_BLACKLIST"));
        assertTrue(target.contains("state.is(BLOCK_BLACKLIST)"));
        assertTrue(target.contains(".is(BLOCK_ENTITY_BLACKLIST)"));
        assertTrue(target.contains("allowCascade"));
        assertTrue(target.contains("enabled()"));

        String be = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/block/LoopTickerBlockEntity.java"));
        assertTrue(be.contains("loopTicker()"));
        assertTrue(be.contains("energyPerAdvanceAe"));
        assertTrue(be.contains("entropyPerAdvanceMb"));

        String part = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/part/LoopTickerPart.java"));
        assertTrue(part.contains("loopTicker()"));
        assertTrue(part.contains("energyPerAdvanceAe"));
        assertTrue(part.contains("entropyPerAdvanceMb"));
    }
}
