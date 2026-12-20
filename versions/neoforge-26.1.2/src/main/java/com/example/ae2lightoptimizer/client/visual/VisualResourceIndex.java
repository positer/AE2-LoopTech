package com.example.ae2lightoptimizer.client.visual;

import appeng.api.stacks.AEItemKey;
import com.example.ae2lightoptimizer.factory.FactoryResourceSelector;
import com.example.ae2lightoptimizer.factory.FactorySelector;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Client-side read-only registry index used for family carousels and the item picker.
 * It enumerates real registered items through FactoryResourceSelector semantics and never edits source.
 */
public final class VisualResourceIndex {
    public record Entry(String id, Item item, AEItemKey key, String name) {}
    public record Family(String status, String reason, List<String> members, String canonical) {
        public boolean previewable() { return !members.isEmpty(); }
    }

    private List<Entry> entries = List.of();
    private final Map<String, Entry> byId = new HashMap<>();
    private final Map<String, Family> cache = new HashMap<>();

    public VisualResourceIndex() { rebuild(); }

    /** Re-enumerates the live registry and clears all cached family resolutions. */
    public void refresh() { rebuild(); cache.clear(); }

    private void rebuild() {
        var list = new ArrayList<Entry>();
        var map = new HashMap<String, Entry>();
        BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).forEach(item -> {
            try {
                Identifier key = BuiltInRegistries.ITEM.getKey(item);
                if (key == null) return;
                AEItemKey ae = AEItemKey.of(item);
                if (ae == null) return;
                String name;
                try { name = new ItemStack(item).getHoverName().getString(); } catch (RuntimeException e) { name = key.toString(); }
                var entry = new Entry(key.toString(), item, ae, name);
                list.add(entry); map.put(entry.id, entry);
            } catch (RuntimeException ignored) { }
        });
        list.sort(Comparator.comparing(Entry::id));
        entries = List.copyOf(list);
        byId.clear(); byId.putAll(map);
    }

    public List<Entry> entries() { return entries; }

    public Entry entry(String id) {
        String normalized = normalizeItemId(id);
        return normalized == null ? null : byId.get(normalized);
    }

    public ItemStack stack(String id) {
        Entry entry = entry(id);
        return entry == null ? ItemStack.EMPTY : new ItemStack(entry.item);
    }

    /** Accepts a plain registered item ID or the explicit minecraft::item/ prefix; rejects fluids and unknown IDs. */
    public static String normalizeItemId(String raw) {
        if (raw == null) return null;
        String text = raw.strip();
        if (text.startsWith("minecraft::item/")) text = text.substring("minecraft::item/".length());
        if (text.isEmpty() || text.length() > 256 || !text.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+")) return null;
        Identifier id = Identifier.tryParse(text);
        if (id == null) return null;
        return BuiltInRegistries.ITEM.containsKey(id) ? id.toString() : null;
    }

    public List<Entry> search(String query) {
        String needle = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) return entries;
        var result = new ArrayList<Entry>();
        for (Entry entry : entries) {
            if (entry.id.toLowerCase(Locale.ROOT).contains(needle) || entry.name.toLowerCase(Locale.ROOT).contains(needle)) result.add(entry);
        }
        return result;
    }

    public Family resolve(String canonical) {
        String key = canonical == null ? "" : canonical.strip();
        Family cached = cache.get(key);
        if (cached != null) return cached;
        Family family = compute(key);
        cache.put(key, family);
        return family;
    }

    private Family compute(String canonical) {
        if (canonical.isEmpty()) return new Family("empty", "blank", List.of(), canonical);
        FactorySelector selector;
        try { selector = FactorySelector.parse(canonical); }
        catch (IllegalArgumentException e) { return new Family("invalid", "invalid-selector", List.of(), canonical); }
        if (selector.usesRecipeSets() || !selector.parameters().isEmpty())
            return new Family("recipe-parameter", "recipe-parameter", List.of(), canonical);
        if (!hasItemTypedOperand(canonical)) return new Family("non-item", "non-item-type", List.of(), canonical);
        try {
            var predicate = FactoryResourceSelector.parse(canonical);
            var members = new ArrayList<String>();
            for (Entry entry : entries) if (predicate.test(entry.key)) members.add(entry.id);
            if (members.isEmpty()) return new Family("empty", "no-members", List.of(), canonical);
            return new Family(members.size() == 1 ? "single" : "multi", "members", List.copyOf(members), canonical);
        } catch (RuntimeException e) {
            return new Family("unknown", "unresolved", List.of(), canonical);
        }
    }

    /** True only for a parseable, non-recipe, item-compatible single leaf (or an empty/default selector). */
    public static boolean acceptsItemDrop(String canonical, String raw) {
        String key = canonical == null ? "" : canonical.strip();
        if (key.isEmpty()) return true;
        FactorySelector selector;
        try { selector = FactorySelector.parse(key); }
        catch (IllegalArgumentException e) { return false; }
        if (selector.usesRecipeSets() || !selector.parameters().isEmpty()) return false;
        if (!hasItemTypedOperand(key)) return false;
        if (hasCompositeOperator(key)) return false;
        return raw == null || !hasCompositeOperator(raw.strip());
    }

    private static boolean hasCompositeOperator(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '&' || c == '!' || c == '(' || c == ')' || c == ',') return true;
        }
        return false;
    }

    /** Canonical selectors use operators only as syntax, so a leaf scan is unambiguous here. */
    private static boolean hasItemTypedOperand(String canonical) {
        for (String token : canonical.split("[&!(),\\s]+")) {
            if (token.isEmpty()) continue;
            if (token.startsWith("#")) return true;
            int separator = token.indexOf("::");
            if (separator < 0) return true;
            int slash = token.indexOf('/', separator + 2);
            String type = slash < 0 ? token : token.substring(0, slash);
            if (type.equals("minecraft::item")) return true;
        }
        return false;
    }
}
