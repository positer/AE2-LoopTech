package com.example.ae2lightoptimizer.block;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class RecipeRingSolverTerminalContractTest {
    @Test
    void exposesAStableAe2GridHostAndThe1211NbtContract() throws IOException {
        String registration = Files.readString(Path.of(
                "src/main/java/com/example/ae2lightoptimizer/block/ModBlocks.java"));
        String blockEntity = Files.readString(Path.of(
                "src/main/java/com/example/ae2lightoptimizer/block/RecipeRingSolverTerminalBlockEntity.java"));
        String block = Files.readString(Path.of(
                "src/main/java/com/example/ae2lightoptimizer/block/RecipeRingSolverTerminalBlock.java"));

        assertTrue(registration.contains("\"recipe_ring_solver_terminal\""));
        assertTrue(blockEntity.contains("implements IInWorldGridNodeHost"));
        assertTrue(blockEntity.contains("GridFlags.REQUIRE_CHANNEL"));
        assertTrue(blockEntity.contains("setIdlePowerUsage(2.0)"));
        assertTrue(blockEntity.contains("mainNode.saveToNBT(tag)"));
        assertTrue(blockEntity.contains("mainNode.loadFromNBT(tag)"));
        assertUiFree(block + blockEntity);
    }

    @Test
    void packagesAllBlockResourcesWithARecipe() {
        ClassLoader loader = getClass().getClassLoader();
        assertNotNull(loader.getResource("ae2lightoptimizer.png"));
        assertNotNull(loader.getResource(
                "assets/ae2lpt/blockstates/recipe_ring_solver_terminal.json"));
        assertNotNull(loader.getResource(
                "assets/ae2lpt/models/block/recipe_ring_solver_terminal.json"));
        assertNotNull(loader.getResource(
                "assets/ae2lpt/textures/block/recipe_ring_solver_terminal.png"));
        assertNotNull(loader.getResource(
                "data/ae2lpt/loot_table/blocks/recipe_ring_solver_terminal.json"));
        assertNotNull(loader.getResource(
                "data/ae2lpt/recipe/recipe_ring_solver_terminal.json"));
    }

    @Test
    void recipeBuildsAnInputOutputRingAroundACraftingUnit() throws IOException {
        JsonObject recipe = JsonParser.parseString(Files.readString(Path.of(
                "src/main/resources/data/ae2lpt/recipe/recipe_ring_solver_terminal.json")))
                .getAsJsonObject();

        assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
        assertEquals("ICI", recipe.getAsJsonArray("pattern").get(0).getAsString());
        assertEquals("LRL", recipe.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals("ICI", recipe.getAsJsonArray("pattern").get(2).getAsString());
        assertEquals("minecraft:iron_ingot", ingredient(recipe, "I"));
        assertEquals("ae2:logic_processor", ingredient(recipe, "L"));
        assertEquals("#c:gems/loop_crystal", ingredient(recipe, "R"));
        assertEquals("ae2:calculation_processor", ingredient(recipe, "C"));
        assertEquals("ae2lpt:recipe_ring_solver_terminal",
                recipe.getAsJsonObject("result").get("id").getAsString());
    }

    @Test
    void usesTheOriginalLoopCrystalFrameAsTheModIcon() throws IOException {
        String metadata = Files.readString(Path.of("src/main/resources/META-INF/neoforge.mods.toml"));
        assertTrue(metadata.contains("logoFile=\"ae2lightoptimizer.png\""));
        var icon = ImageIO.read(Path.of("src/main/resources/ae2lightoptimizer.png").toFile());
        assertNotNull(icon);
        assertEquals(64, icon.getWidth());
        assertEquals(64, icon.getHeight());
        var sheet = ImageIO.read(Path.of("src/main/resources/assets/ae2lpt/textures/item/loop_crystal.png").toFile());
        for (int y = 5; y < 59; y++) {
            for (int x = 5; x < 59; x++) {
                int pixel = x >= 8 && x < 56 && y >= 8 && y < 56
                        ? sheet.getRGB((x - 8) / 3, 48 + (y - 8) / 3) : 0;
                assertEquals((pixel >>> 24) == 0 ? 0xFF0B1119 : pixel, icon.getRGB(x, y));
            }
        }
        for (int offset = 0; offset < 64; offset++) {
            assertTrue((icon.getRGB(offset, 0) >>> 24) != 0);
            assertTrue((icon.getRGB(offset, 63) >>> 24) != 0);
            assertTrue((icon.getRGB(0, offset) >>> 24) != 0);
            assertTrue((icon.getRGB(63, offset) >>> 24) != 0);
        }
    }

    @Test
    void independentlyOwnsCyclicGraphsWithoutTakingOverAcyclicGraphs() throws IOException {
        String integration = Files.readString(Path.of(
                "src/main/java/com/example/ae2lightoptimizer/integration/Ae2GlobalCraftingOptimizer.java"));

        assertTrue(integration.contains("ringTerminalOnline"));
        assertTrue(integration.contains("plan.cyclic()"));
        assertTrue(integration.contains("new CraftingTakeoverPolicy(ringTerminalOnline, optimizerOnline)"));
        assertTrue(integration.contains("plan.cyclic() ? GraphKind.CYCLIC : GraphKind.ACYCLIC"));
        assertTrue(integration.contains("if (!takeoverPolicy.accepts(graphKind))"));
        assertTrue(integration.contains("RESERVED_CYCLE_ROUNDS = 16"));
        assertTrue(integration.contains("CraftingExecutionSchedule.Owner.RING_TERMINAL"));
        String cpuMixin = Files.readString(Path.of(
                "src/main/java/com/example/ae2lightoptimizer/mixin/CraftingCpuLogicMixin.java"));
        assertTrue(cpuMixin.contains("ae2lightoptimizer$currentPattern"));
        assertTrue(cpuMixin.contains("ScheduledTaskEntries.only(tasks, current)"));
        var liveLedger = new java.util.LinkedHashMap<>(java.util.Map.of("current", 4, "later", 2));
        var selected = com.example.ae2lightoptimizer.integration.ScheduledTaskEntries.only(liveLedger, "current").iterator();
        assertEquals(java.util.Map.entry("current", 4), selected.next());
        assertFalse(selected.hasNext());
        selected.remove();
        assertEquals(java.util.Map.of("later", 2), liveLedger);
        assertTrue(cpuMixin.contains("ae2lightoptimizer$lockRingFinalOutput"));
        assertTrue(cpuMixin.contains("inventory.insert(what, accepted, Actionable.MODULATE)"));
        assertTrue(cpuMixin.contains("RingOutputLock.releasable"));
        assertTrue(cpuMixin.contains("RingCompletionGate.canFinish"));
        assertTrue(cpuMixin.contains("pendingFinalOutput"));
        assertTrue(cpuMixin.contains("ae2lightoptimizer$decrementRemainingRequest(releasable)"));
        assertFalse(cpuMixin.contains("ae2lightoptimizer$decrementRemainingRequest(routed)"));
        assertTrue(integration.contains("plan.requiredStock().getOrDefault(targetId, 0L)"));
    }

    private static void assertUiFree(String source) {
        assertFalse(source.contains("MenuProvider"));
        assertFalse(source.contains("openMenu"));
        assertFalse(source.contains("createMenu"));
        assertFalse(source.contains("AbstractContainerScreen"));
    }

    private static String ingredient(JsonObject recipe, String symbol) {
        var object = recipe.getAsJsonObject("key").getAsJsonObject(symbol);
        return object.has("tag") ? "#" + object.get("tag").getAsString() : object.get("item").getAsString();
    }
}
