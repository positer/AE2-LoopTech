package com.example.ae2lightoptimizer.block;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class LoopCrystalContentContractTest {
    @Test
    void packagesAllFourMaterialsWithNamesModelsRecipesAndSafeGlmDrop() throws IOException {
        ClassLoader loader = getClass().getClassLoader();
        for (String path : new String[] {
                "assets/ae2lpt/models/item/loop_crystal.json",
                "assets/ae2lpt/models/item/loop_crystal_fragment.json",
                "assets/ae2lpt/models/item/loop_crystal_powder.json",
                "assets/ae2lpt/textures/item/loop_crystal.png",
                "assets/ae2lpt/textures/item/loop_crystal_fragment.png",
                "assets/ae2lpt/textures/item/loop_crystal_powder.png",
                "assets/ae2lpt/textures/block/loop_crystal_block.png",
                "data/ae2lpt/recipe/loop_crystal_from_fragments.json",
                "data/ae2lpt/recipe/loop_crystal_to_fragments.json",
                "data/ae2lpt/loot_modifiers/mysterious_cube_loop_crystal.json",
                "data/neoforge/loot_modifiers/global_loot_modifiers.json"
        }) {
            assertNotNull(loader.getResource(path), path);
        }
        assertFalse(Files.exists(Path.of("build/resources/main/data/ae2/loot_table/blocks/mysterious_cube.json")),
                "Must not overwrite AE2 mysterious_cube loot table");
        assertFalse(Files.exists(Path.of("src/main/resources/data/ae2/loot_table/blocks/mysterious_cube.json")));

        String lang = Files.readString(Path.of("src/main/resources/assets/ae2lpt/lang/zh_cn.json"));
        assertTrue(lang.contains("\"item.ae2lpt.loop_crystal_powder\": \"循环水晶粉\""));
        String crushing = Files.readString(Path.of("src/main/resources/data/ae2lpt/recipe/loop_crystal_crushing_mekanism.json"));
        assertTrue(crushing.contains("\"modid\": \"mekanism\""));
        assertTrue(crushing.contains("\"type\": \"mekanism:crushing\""));
        assertTrue(crushing.contains("\"tag\": \"c:gems/loop_crystal\""));
        assertTrue(!crushing.contains("\"item\": \"ae2lpt:loop_crystal\""));
        assertTrue(crushing.contains("ae2lpt:loop_crystal_powder"));
        String create = Files.readString(Path.of("src/main/resources/data/ae2lpt/recipe/loop_crystal_milling_create.json"));
        assertTrue(create.contains("\"modid\": \"create\""));
        assertTrue(create.contains("\"type\": \"create:milling\""));
        assertTrue(create.contains("\"tag\": \"c:gems/loop_crystal\""));
        assertTrue(create.contains("ae2lpt:loop_crystal_powder"));
        String growth = Files.readString(Path.of("src/main/resources/data/ae2lpt/recipe/loop_crystal_shaped.json"));
        assertTrue(growth.contains("\"pattern\":[\"ABA\",\"B B\",\"ABA\"]"));
        assertTrue(!growth.contains("ae2:fluix"));

        String glm = Files.readString(Path.of("src/main/resources/data/ae2lpt/loot_modifiers/mysterious_cube_loop_crystal.json"));
        assertTrue(glm.contains("\"type\": \"ae2lpt:add_item\""));
        assertTrue(glm.contains("\"neoforge:loot_table_id\""));
        assertTrue(glm.contains("\"ae2:blocks/mysterious_cube\""));
        assertTrue(glm.contains("\"minecraft:survives_explosion\""));
        assertTrue(glm.contains("\"minecraft:inverted\""));
        assertTrue(glm.contains("\"minecraft:silk_touch\""));
        assertTrue(glm.contains("\"ae2lpt:loop_crystal\""));
        assertTrue(glm.contains("\"skip_if_self_dropped\": true"));

        String index = Files.readString(Path.of("src/main/resources/data/neoforge/loot_modifiers/global_loot_modifiers.json"));
        assertTrue(index.contains("\"replace\": false"));
        assertTrue(index.contains("\"ae2lpt:mysterious_cube_loop_crystal\""));
    }
}
