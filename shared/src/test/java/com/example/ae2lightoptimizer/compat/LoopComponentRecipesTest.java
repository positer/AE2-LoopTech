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
        // An identical ingredient must not depend on who supplied the resource.
        assertEquals(recipes.get("ae2_gvt:network_core"), recipes.get("another_addon:network_core"));
        assertEquals("ae2:engineering_processor", gravity.getAsJsonObject().getAsJsonArray("ingredients")
                .get(0).getAsJsonObject().get("item").getAsString());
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

    @Test
    void rewritesAe2veConstructionAndCraftingEngineeringProcessorIngredients() {
        var recipes = new LinkedHashMap<String, JsonElement>();
        recipes.put("ae2ve:me_pattern_assembly", json("""
                {"type":"ae2ve:stable_construction",
                "ingredients":[{"item":"ae2:engineering_processor","count":8},{"item":"ae2:pattern_provider","count":8}],
                "result":{"id":"ae2ve:me_pattern_assembly","count":1},"ticks":1600,"ae_per_tick":128}
                """));
        recipes.put("ae2ve:stable_construction_chamber", json("""
                {"type":"minecraft:crafting_shaped","category":"misc","pattern":["IPI","FSF","IPI"],
                "key":{"I":{"item":"minecraft:iron_block"},"P":{"item":"ae2:engineering_processor"},"F":{"item":"ae2:fluix_block"},"S":{"item":"ae2:singularity"}},
                "result":{"id":"ae2ve:stable_construction_chamber","count":1}}
                """));

        LoopComponentRecipes.extend(recipes, id -> id);

        assertEquals(json("""
                {"type":"ae2ve:stable_construction",
                "ingredients":[{"tag":"ae2lpt:engineering_processors","count":8},{"item":"ae2:pattern_provider","count":8}],
                "result":{"id":"ae2ve:me_pattern_assembly","count":1},"ticks":1600,"ae_per_tick":128}
                """), recipes.get("ae2ve:me_pattern_assembly"));
        assertEquals(json("""
                {"type":"minecraft:crafting_shaped","category":"misc","pattern":["IPI","FSF","IPI"],
                "key":{"I":{"item":"minecraft:iron_block"},"P":{"tag":"ae2lpt:engineering_processors"},"F":{"item":"ae2:fluix_block"},"S":{"item":"ae2:singularity"}},
                "result":{"id":"ae2ve:stable_construction_chamber","count":1}}
                """), recipes.get("ae2ve:stable_construction_chamber"));
    }

    @Test
    void rewritesAe2mmReactorFuelRodEngineeringProcessorIngredients() {
        var recipes = new LinkedHashMap<String, JsonElement>();
        recipes.put("ae2mm:ae_reactors_fuelrod", json("""
                {"type":"minecraft:crafting_shaped","category":"misc","pattern":["PEP","EIE","PEP"],
                "key":{"P":{"item":"ae2:engineering_processor"},"E":{"item":"ae2:fluix_pearl"},"I":{"item":"minecraft:iron_block"}},
                "result":{"id":"ae2mm:ae_reactors_fuelrod","count":1}}
                """));

        LoopComponentRecipes.extend(recipes, id -> id);

        assertEquals(json("""
                {"type":"minecraft:crafting_shaped","category":"misc","pattern":["PEP","EIE","PEP"],
                "key":{"P":{"tag":"ae2lpt:engineering_processors"},"E":{"item":"ae2:fluix_pearl"},"I":{"item":"minecraft:iron_block"}},
                "result":{"id":"ae2mm:ae_reactors_fuelrod","count":1}}
                """), recipes.get("ae2mm:ae_reactors_fuelrod"));
    }

    @Test
    void handlesPackDefinedItemSlotsWithoutBroadeningComponentsAndPredicates() {
        var recipes = new LinkedHashMap<String, JsonElement>();
        var input = json("""
                {"type":"pack:assemble","inputs":{"items":[
                   {"ingredient":"ae2:engineering_processor","amount":11},
                   {"item":"ae2:engineering_processor","components":{"minecraft:damage":2}},
                   {"type":"pack:custom","item":"ae2:engineering_processor"},
                   {"item":"ae2:engineering_processor","predicate":"guard"},
                   {"id":"ae2:engineering_processor","count":14}],
                   "fluids":[{"ingredient":"ae2:engineering_processor","amount":88}]},
                 "result":{"id":"pack:other","components":{"description":"ae2:engineering_processor"}}}
                """);
        recipes.put("new_pack:machines/router", input);
        var expected = input.deepCopy().getAsJsonObject();
        expected.getAsJsonObject("inputs").getAsJsonArray("items").get(0).getAsJsonObject()
                .addProperty("ingredient", "#ae2lpt:engineering_processors");
        LoopComponentRecipes.extend(recipes, id -> id);
        assertEquals(expected, recipes.get("new_pack:machines/router"));
        LoopComponentRecipes.extend(recipes, id -> id);
        assertEquals(expected, recipes.get("new_pack:machines/router"));
    }

    @Test
    void unknownProductionRetainsOriginalAndDoesNotRecreateBasePresses() {
        var recipes = new LinkedHashMap<String, JsonElement>();
        var input = json("""
                {"type":"custom:press","ingredients":[{"ingredient":"#c:gems/diamond","count":7}],
                 "energy":3109,"result":{"id":"ae2:printed_engineering_processor","count":13}}
                """);
        recipes.put("demo:odd/print", input);
        recipes.put("ae2:original", input);
        recipes.put("ae2lpt:original", input);
        LoopComponentRecipes.extend(recipes, id -> id);
        assertSame(input, recipes.get("demo:odd/print"));
        assertSame(input, recipes.get("ae2:original"));
        assertSame(input, recipes.get("ae2lpt:original"));
        assertEquals(4, recipes.size());
        assertEquals(json("""
                {"type":"custom:press","ingredients":[{"ingredient":"ae2lpt:loop_crystal","count":7}],
                 "energy":3109,"result":{"id":"ae2lpt:loop_circuit_board","count":13}}
                """), recipes.get("ae2lpt:compat/loop_components/demo/odd/print"));
    }

    private static JsonElement json(String source) {
        return JsonParser.parseString(source);
    }
}
