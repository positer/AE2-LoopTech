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
    private static final Set<String> ADDONS = Set.of(
            "advanced_ae", "ae2_gvt", "ae2cs", "ae2lt", "ae2mm", "ae2omnicells", "ae2_split_cpu", "ae2ve", "ae2wtlib",
            "appflux", "appliedenhancements", "create", "data_energistics", "extendedae", "extendedae_plus",
            "megacells", "mekanism", "molecularmanipulator", "neoecoae", "neoecoprototype");
    private static final Set<String> INPUT_FIELDS = Set.of(
            "addition", "base", "depths", "ingredient", "ingredients", "input", "input_a", "input_b", "input_c",
            "input_items", "inputItems", "inputs", "key", "template");
    private static final Set<String> OUTPUT_FIELDS = Set.of("itemOutput", "output", "outputs", "result", "results");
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
        var variants = new HashMap<String, String>();
        var additions = new HashMap<K, JsonElement>();
        var research = new ArrayList<K>();
        recipes.replaceAll((id, element) -> {
            String fullId = id.toString();
            int colon = fullId.indexOf(':');
            if (colon < 0 || !ADDONS.contains(fullId.substring(0, colon)) || !element.isJsonObject()) {
                return element;
            }

            JsonObject original = element.getAsJsonObject();
            if ("molecularmanipulator:matter_research".equals(string(original.get("type")))) {
                research.add(id);
            }
            var candidate = original.deepCopy();
            if (!rewriteFields(candidate, OUTPUT_FIELDS, LOOP_PARTS, false)) {
                return rewriteFields(candidate, INPUT_FIELDS, COMPATIBLE_PARTS, true) ? candidate : element;
            }

            // Both production recipes must have distinct inputs, even in single-recipe machines.
            if (rewriteFields(candidate, INPUT_FIELDS, LOOP_MATERIALS, true)) {
                String loopId = "ae2lpt:compat/loop_components/" + fullId.replace(':', '/');
                K key = recipeId.apply(loopId);
                if (!recipes.containsKey(key)) additions.put(key, candidate);
                variants.put(fullId, loopId);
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

    private static boolean rewriteFields(JsonObject recipe, Set<String> fields, Map<String, String> replacements,
            boolean ingredient) {
        boolean changed = false;
        for (var field : fields) {
            if (recipe.has(field)) {
                var original = recipe.get(field);
                var replacement = rewrite(original, replacements, ingredient);
                if (original != replacement) {
                    recipe.add(field, replacement);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static JsonElement rewrite(JsonElement element, Map<String, String> replacements, boolean ingredient) {
        if (element instanceof JsonArray array) {
            var updated = new JsonArray();
            boolean changed = false;
            for (var entry : array) {
                var replaced = rewrite(entry, replacements, ingredient);
                updated.add(replaced);
                changed |= entry != replaced;
            }
            return changed ? updated : element;
        }
        if (!(element instanceof JsonObject object)) {
            String value = replacements.getOrDefault(string(element), "");
            return value.isEmpty() ? element : new JsonPrimitive(value);
        }

        var updated = new JsonObject();
        boolean changed = false;
        for (var entry : object.entrySet()) {
            String field = entry.getKey();
            JsonElement value = entry.getValue();
            if (ingredient && !object.has("type") && (field.equals("item") || field.equals("tag"))) {
                String from = (field.equals("tag") ? "#" : "") + string(value);
                String to = replacements.get(from);
                if (to != null) {
                    updated.addProperty(to.startsWith("#") ? "tag" : "item", to.startsWith("#") ? to.substring(1) : to);
                    changed = true;
                    continue;
                }
            }
            // Components and custom ingredient criteria carry exact IDs.
            if (field.equals("components") || field.equals("type") || (ingredient && object.has("type"))) {
                updated.add(field, value);
                continue;
            }
            var replaced = rewrite(value, replacements, ingredient);
            updated.add(field, replaced);
            changed |= value != replaced;
        }
        return changed ? updated : element;
    }

    private static String string(JsonElement value) {
        return value instanceof JsonPrimitive primitive && primitive.isString() ? primitive.getAsString() : "";
    }
}
