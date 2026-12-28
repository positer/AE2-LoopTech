package com.example.ae2lightoptimizer.compat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Extends the recipe data selected by the active resource packs before the native codecs parse it. */
public final class LoopComponentRecipes {
    private static final Set<String> INPUT_FIELDS = Set.of(
            "addition", "base", "depths", "ingredient", "ingredients", "input", "input_a", "input_b", "input_c",
            "input_items", "item_inputs", "inputItems", "inputs", "key", "template");
    private static final Set<String> OUTPUT_FIELDS = Set.of(
            "itemOutput", "item_outputs", "output", "outputs", "result", "results");
    private static final Set<String> INPUT_CONTAINERS = Set.of(
            "top", "bottom", "middle", "items", "materials", "material", "ingredients", "ingredient");
    private static final Set<String> OUTPUT_CONTAINERS = Set.of("items", "item", "id", "result", "stack");
    private static final String ENGINEERING_PROCESSOR = "ae2:engineering_processor";
    private static final String PRINTED_ENGINEERING = "ae2:printed_engineering_processor";
    private static final Map<String, String> LOOP_PARTS = Map.of(
            ENGINEERING_PROCESSOR, "ae2lpt:loop_processor",
            PRINTED_ENGINEERING, "ae2lpt:loop_circuit_board");
    private static final Map<String, String> COMPATIBLE_PARTS = Map.of(
            ENGINEERING_PROCESSOR, "#ae2lpt:engineering_processors",
            PRINTED_ENGINEERING, "#ae2lpt:printed_engineering_circuits");
    private static final Map<String, String> LOOP_MATERIALS = Map.of(
            ENGINEERING_PROCESSOR, "ae2lpt:loop_processor",
            PRINTED_ENGINEERING, "ae2lpt:loop_circuit_board",
            "minecraft:diamond", "ae2lpt:loop_crystal",
            "#c:gems/diamond", "ae2lpt:loop_crystal",
            "minecraft:diamond_block", "ae2lpt:loop_crystal_block",
            "#c:storage_blocks/diamond", "ae2lpt:loop_crystal_block");

    private LoopComponentRecipes() {}

    public static <K> void extend(Map<K, JsonElement> recipes, Function<String, K> recipeId) {
        var config = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.componentRecipes();
        if (!config.enableDynamicLoopComponentRecipes()) return;
        var variants = new HashMap<String, String>();
        var additions = new HashMap<K, JsonElement>();
        var research = new ArrayList<K>();
        recipes.replaceAll((id, element) -> {
            String fullId = id.toString();
            int colon = fullId.indexOf(':');
            // This extension concerns third-party recipes. The two base packs already
            // supply their own press recipes, with distinct tool and unlock requirements.
            if (colon < 1 || fullId.startsWith("ae2:") || fullId.startsWith("ae2lpt:")
                    || config.isExcluded(fullId)
                    || !(element instanceof JsonObject original)) {
                return element;
            }

            if ("molecularmanipulator:matter_research".equals(string(original.get("type")))) {
                research.add(id);
            }
            var candidate = rewriteFields(original, OUTPUT_FIELDS, LOOP_PARTS, false);
            if (candidate == original) {
                return rewriteFields(original, INPUT_FIELDS, COMPATIBLE_PARTS, true);
            }

            // Both production recipes must have distinct inputs, even in single-recipe machines.
            var variant = rewriteFields(candidate, INPUT_FIELDS, LOOP_MATERIALS, true);
            if (variant != candidate) {
                String loopId = "ae2lpt:compat/loop_components/" + fullId.replace(':', '/');
                K key = recipeId.apply(loopId);
                if (!recipes.containsKey(key)) additions.put(key, variant);
                if (!recipes.containsKey(key) || variant.equals(recipes.get(key))) variants.put(fullId, loopId);
            }
            return element;
        });
        recipes.putAll(additions);
        for (var id : research) {
            var recipe = recipes.get(id).getAsJsonObject();
            if (!(recipe.get("unlocks") instanceof JsonArray unlocks)) continue;
            var extended = unlocks.deepCopy();
            for (var entry : unlocks) {
                String variant = variants.get(string(entry));
                if (variant != null) {
                    var value = new JsonPrimitive(variant);
                    if (!extended.contains(value)) extended.add(value);
                }
            }
            if (extended.size() > unlocks.size()) {
                var updated = recipe.deepCopy();
                updated.add("unlocks", extended);
                recipes.put(id, updated);
            }
        }
    }

    private static JsonObject rewriteFields(JsonObject recipe, Set<String> fields, Map<String, String> replacements,
            boolean ingredient) {
        JsonObject result = recipe;
        for (var entry : recipe.entrySet()) {
            var field = entry.getKey();
            if (!fields.contains(field)) continue;
            var original = entry.getValue();
            var replacement = rewrite(original, replacements, ingredient, field.equals("key"));
            if (original != replacement) {
                if (result == recipe) result = recipe.deepCopy();
                result.add(field, replacement);
            }
        }
        return result;
    }

    private static JsonElement rewrite(JsonElement element, Map<String, String> replacements,
            boolean ingredient, boolean shapedKeys) {
        if (element instanceof JsonArray array) {
            var updated = array;
            for (int i = 0; i < array.size(); i++) {
                var entry = array.get(i);
                var replaced = rewrite(entry, replacements, ingredient, false);
                if (entry != replaced) {
                    if (updated == array) updated = array.deepCopy();
                    updated.set(i, replaced);
                }
            }
            return updated;
        }
        if (!(element instanceof JsonObject object)) {
            String value = replacements.getOrDefault(string(element), "");
            return value.isEmpty() ? element : new JsonPrimitive(value);
        }

        // A stack id is not an ingredient tag. Never loosen exact component, custom
        // predicate, fluid or metadata fields just because they contain an item id.
        if (object.has("components") || object.has("nbt") || object.has("type")
                || (ingredient && object.has("id"))) return element;
        if (ingredient && (object.has("item") || object.has("tag"))) {
            if (object.has("item") && object.has("tag")) return element;
            for (String name : object.keySet()) {
                if (!(name.equals("item") || name.equals("tag") || name.equals("count") || name.equals("amount"))) {
                    return element;
                }
            }
            String field = object.has("item") ? "item" : "tag";
            String from = (field.equals("tag") ? "#" : "") + string(object.get(field));
            String to = replacements.get(from);
            if (to == null) return element;
            var converted = object.deepCopy();
            converted.remove(field);
            converted.addProperty(to.startsWith("#") ? "tag" : "item", to.startsWith("#") ? to.substring(1) : to);
            return converted;
        }
        var updated = object;
        for (var entry : object.entrySet()) {
            String field = entry.getKey();
            if (shapedKeys ? field.length() != 1
                    : !(ingredient ? INPUT_CONTAINERS : OUTPUT_CONTAINERS).contains(field)) continue;
            JsonElement value = entry.getValue();
            var replaced = rewrite(value, replacements, ingredient, false);
            if (value != replaced) {
                if (updated == object) updated = object.deepCopy();
                updated.add(field, replaced);
            }
        }
        return updated;
    }

    private static String string(JsonElement value) {
        return value instanceof JsonPrimitive primitive && primitive.isString() ? primitive.getAsString() : "";
    }
}
