package com.example.ae2lightoptimizer.client.visual;

import com.example.ae2lightoptimizer.factory.FactorySelector;
import java.util.ArrayList;
import java.util.List;

/**
 * Enumerates deterministic item families for read-only previews. Recipe parameters, unknown tags,
 * non-item types and unavailable registries never guess members.
 */
public final class VisualFamilies {
    public static final String EMPTY = "empty";
    public static final String LITERAL = "literal";
    public static final String SINGLE = "single";
    public static final String MULTI = "multi";
    public static final String NO_MEMBERS = "no-members";
    public static final String UNKNOWN = "unknown";
    public static final String NON_ITEM = "non-item";
    public static final String RECIPE_PARAMETER = "recipe-parameter";

    /** Client registry view. Implementations may cache; tests supply a deterministic fake. */
    public interface ItemIndex {
        boolean available();
        List<String> itemIds();
        boolean itemExists(String id);
        boolean hasItemTag(String tagId);
        boolean inItemTag(String tagId, String itemId);
    }

    public record Result(String status, List<String> members) {
        public Result { members = List.copyOf(members); }
        public boolean hasIcon() { return status.equals(LITERAL) || status.equals(SINGLE) || status.equals(MULTI); }
    }

    private VisualFamilies() {}

    public static Result resolve(String selector, ItemIndex index) {
        String text = selector == null ? "" : selector.trim();
        VisualSelector.Info info = VisualSelector.analyze(text);
        if (info.empty) return new Result(EMPTY, List.of());
        if (!info.valid) return new Result(UNKNOWN, List.of());
        if (info.usesParameters) return new Result(RECIPE_PARAMETER, List.of());
        if (info.nonItem) return new Result(NON_ITEM, List.of());
        if (index == null || !index.available()) return new Result(UNKNOWN, List.of());
        if (info.literalItem != null) {
            if (!index.itemExists(info.literalItem)) return new Result(NO_MEMBERS, List.of());
            return new Result(LITERAL, List.of(info.literalItem));
        }
        for (VisualSelector.Leaf leaf : info.leaves) {
            if (leaf.tag() && !index.hasItemTag(leaf.resource())) return new Result(UNKNOWN, List.of());
        }
        FactorySelector parsed;
        try { parsed = FactorySelector.parse(text); }
        catch (RuntimeException e) { return new Result(UNKNOWN, List.of()); }
        String keyType = "minecraft::item";
        FactorySelector.TagLookup tags = (tag, type, id) -> keyType.equals(type) && index.inItemTag(tag, id);
        FactorySelector.RecipeSet noSets = (kind, type, id) -> false;
        var members = new ArrayList<String>();
        for (String id : index.itemIds()) {
            try {
                if (parsed.matches(keyType, id, parameter -> false, tags, noSets)) members.add(id);
            } catch (RuntimeException ignored) { }
        }
        if (members.isEmpty()) return new Result(NO_MEMBERS, List.of());
        return new Result(members.size() == 1 ? SINGLE : MULTI, members);
    }
}
