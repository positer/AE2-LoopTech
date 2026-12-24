package com.example.ae2lightoptimizer.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

final class WorldRecipeCatalogLightningContractTest {
    @Test
    void supportsLightningTransformWithSingleRetainedLightningRodAndKeepsStrikeAtOne() throws Exception {
        String source = Files.readString(Path.of(
                "src/main/java/com/example/ae2lightoptimizer/world/WorldRecipeCatalog.java"));

        assertTrue(source.contains("\"ae2lt:lightning_strike\""));
        assertTrue(source.contains("\"ae2lt:lightning_transform\""));
        assertTrue(source.contains("case \"ae2lt:lightning_transform\" -> lightningTransform(id, encode(recipe, registries), registries);"));
        assertTrue(source.contains("Ingredient.CODEC_NONEMPTY.parse(ops, input.get(\"ingredient\"))"));
        assertTrue(source.contains("ItemStack.STRICT_CODEC.parse(ops, json.get(\"result\"))"));
        assertTrue(source.contains("Comparator.comparingInt(Entry::priority).reversed()"));
        assertTrue(source.contains("Comparator.comparingInt(Entry::totalRequired).reversed()"));

        int strikeStart = source.indexOf("private static Entry lightning(");
        int strikeEnd = source.indexOf("private static Entry lightningTransform(");
        assertTrue(strikeStart >= 0 && strikeEnd > strikeStart);
        String strikeMethod = source.substring(strikeStart, strikeEnd);
        assertEquals(1, countOccurrences(strikeMethod, "Items.LIGHTNING_ROD"));
        assertTrue(strikeMethod.contains("requirements.add(Requirement.catalyst(stack -> stack.is(Items.LIGHTNING_ROD), 1));"));

        String transformMethod = source.substring(strikeEnd, source.indexOf("private static Item blockItem("));
        assertEquals(1, countOccurrences(transformMethod, "Items.LIGHTNING_ROD"));
        assertTrue(transformMethod.contains("requirements.add(Requirement.catalyst(stack -> stack.is(Items.LIGHTNING_ROD), 1));"));
        assertTrue(transformMethod.contains("Requirement.raw(ingredient::test, count)"));
    }

    private static int countOccurrences(String haystack, String needle) {
        int count = 0;
        int idx = 0;
        while ((idx = haystack.indexOf(needle, idx)) >= 0) {
            count++;
            idx += needle.length();
        }
        return count;
    }
}
