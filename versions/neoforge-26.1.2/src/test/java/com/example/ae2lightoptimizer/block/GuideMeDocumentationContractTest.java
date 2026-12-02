package com.example.ae2lightoptimizer.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class GuideMeDocumentationContractTest {
    private static final String GUIDE_ROOT = "assets/ae2lpt/ae2guide/";
    private static final List<String> LOOP_STORAGE_TIERS = List.of(
            "1k", "4k", "16k", "64k", "256k", "1m", "4m", "16m", "64m", "256m");
    private static final List<String> MAIN_SUBPAGES = List.of(
            "items-blocks-machines/loop_integration_hub.md",
            "items-blocks-machines/omnidirectional_connector.md",
            "items-blocks-machines/loop_integrated_cpu.md",
            "items-blocks-machines/supercomputing_crafting_optimizer_interface.md",
            "items-blocks-machines/recipe_ring_solver_terminal.md",
            "items-blocks-machines/crafting_ripper.md",
            "items-blocks-machines/loop_factory.md",
            "items-blocks-machines/loop_ticker.md",
            "items-blocks-machines/loop_condenser.md",
            "items-blocks-machines/loop_world_simulator.md",
            "items-blocks-machines/loop_storage_cells.md",
            "items-blocks-machines/loop_card.md",
            "items-blocks-machines/loop_crystals.md");

    @Test
    void indexesBothBlocksInTopLevelLoopTechChapter() throws IOException {
        String ring = read("items-blocks-machines/recipe_ring_solver_terminal.md");
        String optimizer = read("items-blocks-machines/supercomputing_crafting_optimizer_interface.md");

        assertGuidePage(ring, "recipe_ring_solver_terminal");
        assertGuidePage(optimizer, "supercomputing_crafting_optimizer_interface");
        assertTrue(ring.contains("supercomputing_crafting_optimizer_interface.md"));
        assertTrue(optimizer.contains("recipe_ring_solver_terminal.md"));
        assertNull(getClass().getClassLoader().getResource(
                "assets/ae2lpt/guideme_guides/guide.json"));
    }

    @Test
    void shipsCompleteChineseMirrors() throws IOException {
        String ring = read("_zh_cn/items-blocks-machines/recipe_ring_solver_terminal.md");
        String optimizer = read("_zh_cn/items-blocks-machines/supercomputing_crafting_optimizer_interface.md");

        assertGuidePage(ring, "recipe_ring_solver_terminal");
        assertGuidePage(optimizer, "supercomputing_crafting_optimizer_interface");
        assertTrue(ring.contains("# \u914d\u65b9\u73af\u89e3\u7b97\u7ec8\u7aef"));
        assertTrue(ring.contains("16 \u6b21\u5faa\u73af"));
        assertTrue(optimizer.contains("# \u8d85\u7b97\u5408\u6210\u4f18\u5316\u63a5\u53e3"));
        assertTrue(optimizer.contains("\u5b89\u5168\u56de\u9000"));
    }

    @Test
    void shipsTheCompleteBilingualLoopStorageGuide() throws IOException {
        String english = read("items-blocks-machines/loop_storage_cells.md");
        String chinese = read("_zh_cn/items-blocks-machines/loop_storage_cells.md");

        assertLoopStorageGuide(english);
        assertLoopStorageGuide(chinese);
        assertTrue(english.contains("every storage key type registered with AE2"));
        assertTrue(english.contains("AE2 is the only required mod"));
        assertTrue(english.contains("exactly 64"));
        assertTrue(english.contains("TNT explosion"));
        assertTrue(chinese.contains("# \u5faa\u73af\u5b58\u50a8\u78c1\u76d8"));
        assertTrue(chinese.contains("\u53ea\u8981\u6c42 AE2 \u4f5c\u4e3a\u524d\u7f6e"));
        assertTrue(chinese.contains("\u6b63\u597d 64 \u4e2a"));
        assertTrue(chinese.contains("TNT \u7206\u70b8"));
    }

    @Test
    void shipsTopLevelLoopTechChapterIndex() throws IOException {
        for (String path : List.of("ae2lpt-index.md", "_zh_cn/ae2lpt-index.md")) {
            String index = read(path);
            assertFalse(index.startsWith("\uFEFF"), path + " has UTF-8 BOM");
            assertFalse(index.contains("<!--"), path + " has HTML comment");
            assertTrue(index.contains("navigation:"), path);
            assertTrue(index.contains("title:"), path);
            assertTrue(index.contains("icon: ae2lpt:loop_crystal"), path);
            assertTrue(index.contains("position: 85"), path);
            assertFalse(index.contains("parent:"), path + " must be a top-level root without parent");
            assertTrue(index.contains("<CategoryIndex category=\"ae2lpt-hub\" />"), path);
            assertTrue(index.contains("<CategoryIndex category=\"ae2lpt-crafting\" />"), path);
            assertTrue(index.contains("<CategoryIndex category=\"ae2lpt-factory-machines\" />"), path);
            assertTrue(index.contains("<CategoryIndex category=\"ae2lpt-storage-materials\" />"), path);
        }
    }

    @Test
    void allGuidePagesBelongToLoopTechChapterWithoutLegacyAe2Categories() throws IOException {
        for (String subpage : MAIN_SUBPAGES) {
            for (String prefix : List.of("", "_zh_cn/")) {
                String path = prefix + subpage;
                assertSubpageMigrated(read(path), path);
            }
        }
        Path crystalPack = Path.of("src/main/resources/resourcepacks/crystal_science/assets/ae2lpt/ae2guide");
        for (String prefix : List.of("", "_zh_cn/")) {
            Path p = crystalPack.resolve(prefix + "items-blocks-machines/purified_loop_crystals.md");
            assertTrue(Files.isRegularFile(p), "Missing optional resourcepack page: " + p);
            assertSubpageMigrated(Files.readString(p, StandardCharsets.UTF_8), p.toString());
        }
    }

    @Test
    void shipsIntegrationHubSharedEntryForFrameAndGlass() throws IOException {
        for (String prefix : List.of("", "_zh_cn/")) {
            String hub = read(prefix + "items-blocks-machines/loop_integration_hub.md");
            assertTrue(hub.contains("parent: ae2lpt:ae2lpt-index.md"), prefix);
            assertTrue(hub.contains("- ae2lpt-hub"), prefix);
            assertEquals(
                    List.of("ae2lpt:loop_integration_hub_frame", "ae2lpt:loop_integration_hub_glass"),
                    extractItemIds(hub),
                    prefix + " must bind exactly frame and glass as shared entry");
            assertTrue(hub.contains("<BlockImage id=\"ae2lpt:loop_integration_hub_frame\""), prefix);
            assertTrue(hub.contains("<BlockImage id=\"ae2lpt:loop_integration_hub_glass\""), prefix);
            assertTrue(hub.contains("<BlockImage id=\"ae2lpt:loop_integration_hub_placeholder\""), prefix);
            assertTrue(hub.contains("<RecipeFor id=\"ae2lpt:loop_integration_hub_frame\" />"), prefix);
            assertTrue(hub.contains("<RecipeFor id=\"ae2lpt:loop_integration_hub_glass\" />"), prefix);
            assertTrue(hub.contains("<RecipeFor id=\"ae2lpt:loop_integration_hub_placeholder\" />"), prefix);

            String sim = read(prefix + "items-blocks-machines/loop_world_simulator.md");
            assertGuidePage(sim, "loop_world_simulator");
        }
    }

    private static void assertSubpageMigrated(String page, String label) {
        assertFalse(page.startsWith("\uFEFF"), label + " has UTF-8 BOM");
        assertFalse(page.contains("<!--"), label + " has HTML comment");
        assertTrue(page.contains("parent: ae2lpt:ae2lpt-index.md"), label + " missing ae2lpt-index parent");
        assertFalse(page.contains("ae2:items-blocks-machines/items-blocks-machines-index.md"),
                label + " still references AE2 index");
        assertFalse(page.contains("\n- devices\n"), label + " still uses AE2 devices category");
        assertFalse(page.contains("\n- tools\n"), label + " still uses AE2 tools category");
    }

    private static List<String> extractItemIds(String page) {
        String normalized = page.replace("\r\n", "\n");
        int start = normalized.indexOf("item_ids:\n");
        assertTrue(start >= 0, "Missing item_ids block");
        String[] lines = normalized.substring(start + "item_ids:\n".length()).split("\n");
        java.util.ArrayList<String> ids = new java.util.ArrayList<>();
        for (String line : lines) {
            if (line.startsWith("- ")) {
                ids.add(line.substring(2).trim());
            } else {
                break;
            }
        }
        return ids;
    }

    private static void assertGuidePage(String page, String itemId) {
        assertTrue(page.contains("parent: ae2lpt:ae2lpt-index.md"));
        assertTrue(page.contains("item_ids:\n- ae2lpt:" + itemId));
        assertTrue(page.contains("<BlockImage id=\"ae2lpt:" + itemId + "\""));
        assertTrue(page.contains("<RecipeFor id=\"ae2lpt:" + itemId + "\" />"));
    }

    private static void assertLoopStorageGuide(String page) {
        assertTrue(page.contains("parent: ae2lpt:ae2lpt-index.md"));
        assertTrue(page.contains("- ae2lpt:loop_storage_cell_housing"));
        assertTrue(page.contains("<RecipeFor id=\"ae2lpt:loop_storage_cell_housing\" />"));
        for (String tier : LOOP_STORAGE_TIERS) {
            assertTrue(page.contains("- ae2lpt:" + tier + "_loop_storage_core"), tier);
            assertTrue(page.contains("- ae2lpt:" + tier + "_loop_storage_cell"), tier);
            assertTrue(page.contains("<RecipeFor id=\"ae2lpt:" + tier
                    + "_loop_storage_core\" />"), tier);
            assertTrue(page.contains("<RecipeFor id=\"ae2lpt:" + tier
                    + "_loop_storage_cell\" />"), tier);
        }
        assertTrue(page.contains("- ae2lpt:infinite_loop_storage_cell"));
        assertTrue(page.contains("<ItemImage id=\"ae2lpt:infinite_loop_storage_cell\""));
        assertTrue(page.contains("<RecipeFor id=\"ae2lpt:infinite_loop_storage_cell\" />"));
    }

    private String read(String relativePath) throws IOException {
        URL resource = getClass().getClassLoader().getResource(GUIDE_ROOT + relativePath);
        assertNotNull(resource, relativePath);
        try (var input = resource.openStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
