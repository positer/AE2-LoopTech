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
            "items-blocks-machines/loop_pattern_provider_provider.md",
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


    @Test
    void shipsCompleteBilingualWorldSimulatorGuide() throws IOException {
        String english = read("items-blocks-machines/loop_world_simulator.md");
        String chinese = read("_zh_cn/items-blocks-machines/loop_world_simulator.md");
        for (String required : List.of("1,000 mB", "ae2lpt:concrete_solidification", "ae2lpt:crystal_growth",
                "ae2:certus_quartz_crystal", "neoecoprototype:grette_crystal", "unrefined_t2",
                "refined_t2", "unstable_portal_fluid_source", "portal_fluid_source",
                "justdirethings:goospreadrecipe", "justdirethings:fluiddroprecipe", "TNT",
                "ae2:matter_ball", "ae2:singularity")) {
            assertTrue(english.contains(required), "English simulator guide missing: " + required);
            assertTrue(chinese.contains(required), "Chinese simulator guide missing: " + required);
        }
        for (String required : List.of("Concrete solidification", "Crystal growth", "Parallel plans", "Direct ME Network Access", "goo spreading", "Recurrence entropy immersion", "four Singularities", "fixed 1,000 mB of water", "ExtendedAE entro yields 4 entro crystals per batch", "Three input roles: raw materials, fuel and catalysts", "charged once at a fixed amount per settlement round", "Food is fuel", "explosion transformations (AE2 transform explosions and Gravity Tech explosions) consume one TNT/Tiny TNT from the explosives tag as fuel", "the Overload TNT Mysterious Cell recipe consumes one Overload TNT as fuel", "returns exactly the same 1,000 mB of water once per settlement", "no extra water is generated", "Input rules (?)", "crafting-aware ME storage inventory", "2 Speed Cards = 5 ticks", "Lava renewal with dripstone and cauldron", "Pointed Dripstone", "1,250 mB of lava", "ae2lpt:lava_renewal", "actual 1,250 mB lava output")) {
            assertTrue(english.contains(required), "English simulator guide missing topic: " + required);
        }
        for (String required : List.of("混凝土固化", "水晶母岩生长", "并行计划与直接 ME 输出", "直接与 ME 网络交互", "凝胶蔓延", "回归熵浸入", "4 个奇点", "每轮固定消耗 1,000 mB 水", "ExtendedAE 恩特罗每批产出 4 个恩特罗水晶", "三类投入：原材料、燃料与催化剂", "每个计划每次结算只扣一次固定量", "食物是燃料", "以 1 个爆炸物标签中的 TNT/迷你 TNT 为燃料", "过载 TNT 的神秘元件配方以 1 个过载 TNT 为燃料", "不额外生水", "不会多出水", "投入规则（?）", "带合成结算能力的 ME 存储", "2 张加速卡为 5 tick", "滴水石锥与炼药锅岩浆再生", "滴水石锥", "1,250 mB 岩浆", "ae2lpt:lava_renewal", "实际的 1,250 mB 岩浆输出")) {
            assertTrue(chinese.contains(required), "Chinese simulator guide missing topic: " + required);
        }
        assertFalse(english.contains("sends products to ME after trying adjacent outputs"));
        assertFalse(english.contains("producing four matching crystal cluster blocks"));
        assertFalse(english.contains("Immerse one Singularity"));
        assertFalse(chinese.contains("将一个奇点浸入"));
        assertFalse(chinese.contains("64 个奇点"));
        assertFalse(chinese.contains("每轮产出 4 个对应晶簇方块"));
        assertFalse(chinese.contains("产物先送向相邻面，再送入 ME"));
        String providerEn = read("items-blocks-machines/loop_pattern_provider_provider.md");
        String providerZh = read("_zh_cn/items-blocks-machines/loop_pattern_provider_provider.md");
        assertTrue(providerEn.contains("Clicking a member row opens that machine's native UI directly"));
        assertTrue(providerZh.contains("点击成员条目主体直接打开该机器原生界面"));
    }

    @Test
    void languageTablesKeepBilingualParityAndCompleteJeiKeys() throws IOException {
        for (String namespace : List.of("ae2lpt", "ae2lpt_hub")) {
            var english = com.google.gson.JsonParser.parseString(readLang(namespace, "en_us")).getAsJsonObject();
            var chinese = com.google.gson.JsonParser.parseString(readLang(namespace, "zh_cn")).getAsJsonObject();
            assertEquals(english.keySet(), chinese.keySet(), namespace + " translation key mismatch");
            assertFalse(english.keySet().isEmpty(), namespace + " English translations are empty");
            for (String key : english.keySet()) {
                assertFalse(english.get(key).getAsString().isBlank(), namespace + " blank en_us value: " + key);
                assertFalse(chinese.get(key).getAsString().isBlank(), namespace + " blank zh_cn value: " + key);
            }
        }
        var english = com.google.gson.JsonParser.parseString(readLang("ae2lpt", "en_us")).getAsJsonObject();
        var chinese = com.google.gson.JsonParser.parseString(readLang("ae2lpt", "zh_cn")).getAsJsonObject();
        for (String jeiKey : List.of("jei.ae2lpt.cell_disassembly", "jei.ae2lpt.cell_disassembly.hint",
                "jei.ae2lpt.inscriber", "jei.ae2lpt.explosion")) {
            assertTrue(english.has(jeiKey), "Missing English JEI key: " + jeiKey);
            assertTrue(chinese.has(jeiKey), "Missing Chinese JEI key: " + jeiKey);
        }
    }

    @Test
    void loopRecipeJeiPluginRegistersAllLoopCategories() throws IOException {
        String plugin = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/client/LoopRecipeJeiPlugin.java"));
        assertTrue(plugin.contains("RecipeType.create(Ae2LightOptimizer.NAMESPACE, \"cell_disassembly\""));
        assertTrue(plugin.contains("RecipeType.create(Ae2LightOptimizer.NAMESPACE, \"inscriber\""));
        assertTrue(plugin.contains("RecipeType.create(Ae2LightOptimizer.NAMESPACE, \"explosion\""));
        assertTrue(plugin.contains("new Category(INSCRIBER, \"inscriber\""));
        assertTrue(plugin.contains("new Category(EXPLOSION, \"explosion\""));
        assertTrue(plugin.contains("registration.addRecipes(INSCRIBER"));
        assertTrue(plugin.contains("registration.addRecipes(EXPLOSION"));
        assertTrue(plugin.contains("registerRecipeCatalysts"));
        assertTrue(plugin.contains("AEBlocks.INSCRIBER.stack()"));
        assertTrue(plugin.contains("Items.TNT"));
        assertTrue(plugin.contains(".isExplosion()"));
    }

    private String readLang(String namespace, String language) throws IOException {
        URL resource = getClass().getClassLoader().getResource("assets/" + namespace + "/lang/" + language + ".json");
        assertNotNull(resource, namespace + "/" + language + " translation resource");
        try (var input = resource.openStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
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
