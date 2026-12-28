package com.example.ae2lightoptimizer.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class RecurrenceEntropyRecrystallizationContractTest {
    @Test
    void ancientDebrisDefaultsToSingleYieldAndReadsRuntimeConfig() throws Exception {
        var cfg = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.recrystallizer();
        assertEquals(1, cfg.ancientDebrisYield());
        assertEquals(10, cfg.ancientDebrisEntropyMb());
        assertFalse(cfg.ancientDebrisConsumesInput());
        String source = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/world/RecurrenceEntropyRecrystallization.java"));
        assertTrue(source.contains("ANCIENT_DEBRIS(List.of(Items.NETHERITE_SCRAP), 10, 1, false, Items.ANCIENT_DEBRIS)"));
        assertTrue(source.contains("ancientDebrisYield()"));
        assertTrue(source.contains("ancientDebrisEnabled()"));
        assertTrue(source.contains("ancientDebrisConsumesInput()"));
        assertTrue(source.contains("oreRecrystallizationEnabled()"));

        String jei = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/client/RecurrenceEntropyRecrystallizerJeiPlugin.java"));
        assertTrue(jei.contains("isEnabled"));
    }

    @Test
    void guideDocsReflectSingleAncientDebrisYield() throws Exception {
        String en = Files.readString(Path.of("src/main/resources/assets/ae2lpt/ae2guide/items-blocks-machines/recurrence_entropy_recrystallizer.md"));
        String zh = Files.readString(Path.of("src/main/resources/assets/ae2lpt/ae2guide/_zh_cn/items-blocks-machines/recurrence_entropy_recrystallizer.md"));
        assertFalse(en.contains("256"));
        assertFalse(zh.contains("256"));
        assertTrue(en.contains("64"));
        assertTrue(zh.contains("64"));
    }
}
