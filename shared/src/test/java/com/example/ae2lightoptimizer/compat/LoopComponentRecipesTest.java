package com.example.ae2lightoptimizer.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.LinkedHashMap;
import org.junit.jupiter.api.Test;

class LoopComponentRecipesTest {
    @Test
    void preservesCountAndAcceptsBothEngineeringAndLoopIngredients() {
        var recipes = new LinkedHashMap<String, JsonElement>();
        var gravity = json("""
                {"ingredients":[{"item":"ae2:engineering_processor","count":16}],
                "result":{"id":"ae2_gvt:network_core","count":1}}
                """);
        var extended = json("""
                {"input_items":[{"ingredient":"ae2:printed_engineering_processor","amount":4}],
                "output":{"id":"extendedae:some_component"}}
                """);
        recipes.put("ae2_gvt:network_core", gravity);
        recipes.put("extendedae:component", extended);
        recipes.put("another_addon:network_core", gravity);

        LoopComponentRecipes.extend(recipes, id -> id);

        assertEquals(json("""
                {"ingredients":[{"tag":"ae2lpt:engineering_processors","count":16}],
                "result":{"id":"ae2_gvt:network_core","count":1}}
                """), recipes.get("ae2_gvt:network_core"));
        assertEquals(json("""
                {"input_items":[{"ingredient":"#ae2lpt:printed_engineering_circuits","amount":4}],
                "output":{"id":"extendedae:some_component"}}
                """), recipes.get("extendedae:component"));
        assertSame(gravity, recipes.get("another_addon:network_core"));
    }

    @Test
    void addsDistinctProductionAndResearchUnlockWithoutRewritingOriginal() {
        var recipes = new LinkedHashMap<String, JsonElement>();
        var processor = json("""
                {"ingredients":[{"ingredient":{"tag":"c:gems/diamond"},"count":64}],
                "results":[{"id":"ae2:engineering_processor","count":128}],
                "ae_per_tick":512,"requires_research":true}
                """);
        recipes.put("molecularmanipulator:engineering", processor);
        recipes.put("molecularmanipulator:research", json("""
                {"type":"molecularmanipulator:matter_research","unlocks":["molecularmanipulator:engineering"]}
                """));

        LoopComponentRecipes.extend(recipes, id -> id);
        LoopComponentRecipes.extend(recipes, id -> id);

        assertEquals(3, recipes.size());
        assertSame(processor, recipes.get("molecularmanipulator:engineering"));
        assertEquals(json("""
                {"ingredients":[{"ingredient":{"item":"ae2lpt:loop_crystal"},"count":64}],
                "results":[{"id":"ae2lpt:loop_processor","count":128}],
                "ae_per_tick":512,"requires_research":true}
                """), recipes.get("ae2lpt:compat/loop_components/molecularmanipulator/engineering"));
        assertEquals(json("""
                ["molecularmanipulator:engineering","ae2lpt:compat/loop_components/molecularmanipulator/engineering"]
                """), recipes.get("molecularmanipulator:research").getAsJsonObject().get("unlocks"));
    }

    private static JsonElement json(String source) {
        return JsonParser.parseString(source);
    }
}
