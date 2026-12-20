package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.client.visual.VisualFamilies;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Real client-registry item index used by the visual page. All enumeration reads the live item
 * registry and item tags; nothing is simulated. Render code only receives genuine ItemStacks.
 */
public final class VisualItemIndex implements VisualFamilies.ItemIndex {
    public record SearchEntry(String id, ItemStack stack, String name) {}

    private final Map<String, VisualFamilies.Result> families = new HashMap<>();
    private final Map<String, List<SearchEntry>> searches = new HashMap<>();
    private List<String> ids;

    public synchronized void refresh() {
        families.clear();
        searches.clear();
        ids = null;
    }

    @Override public boolean available() {
        try { return !BuiltInRegistries.ITEM.keySet().isEmpty(); }
        catch (Throwable unavailable) { return false; }
    }

    @Override public List<String> itemIds() {
        if (ids != null) return ids;
        try {
            var air = ResourceLocation.withDefaultNamespace("air");
            ids = BuiltInRegistries.ITEM.keySet().stream()
                    .filter(id -> !id.equals(air) && BuiltInRegistries.ITEM.containsKey(id))
                    .map(ResourceLocation::toString).sorted().toList();
        } catch (Throwable unavailable) {
            ids = List.of();
        }
        return ids;
    }

    @Override public boolean itemExists(String id) {
        try {
            String explicit = id == null ? "" : id;
            if (!explicit.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+")) return false;
            var resource = ResourceLocation.tryParse(explicit);
            return resource != null && !resource.equals(ResourceLocation.withDefaultNamespace("air"))
                    && BuiltInRegistries.ITEM.containsKey(resource);
        } catch (Throwable unavailable) { return false; }
    }

    @Override public boolean hasItemTag(String tagId) {
        try {
            var resource = ResourceLocation.tryParse(tagId == null ? "" : tagId);
            if (resource == null) return false;
            return BuiltInRegistries.ITEM.getTagNames().anyMatch(tag -> tag.location().equals(resource));
        } catch (Throwable unavailable) { return false; }
    }

    @Override public boolean inItemTag(String tagId, String itemId) {
        try {
            var tag = ResourceLocation.tryParse(tagId == null ? "" : tagId);
            var item = ResourceLocation.tryParse(itemId == null ? "" : itemId);
            if (tag == null || item == null) return false;
            return BuiltInRegistries.ITEM.getHolder(item)
                    .map(holder -> holder.is(TagKey.create(Registries.ITEM, tag))).orElse(false);
        } catch (Throwable unavailable) { return false; }
    }

    /** Cached family resolution; refresh() clears it before re-enumerating the current registry. */
    public synchronized VisualFamilies.Result resolve(String selector) {
        String key = selector == null ? "" : selector.trim();
        var cached = families.get(key);
        if (cached != null) return cached;
        var resolved = VisualFamilies.resolve(key, this);
        families.put(key, resolved);
        return resolved;
    }

    /** Native ItemStack for a registered item id, or ItemStack.EMPTY when the registry cannot supply it. */
    public ItemStack stackFor(String id) {
        try {
            var resource = ResourceLocation.tryParse(id == null ? "" : id);
            if (resource == null) return ItemStack.EMPTY;
            var item = BuiltInRegistries.ITEM.get(resource);
            return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
        } catch (Throwable unavailable) { return ItemStack.EMPTY; }
    }

    /** Registered items filtered by localized name or id. Empty query lists every registered item. */
    public synchronized List<SearchEntry> search(String query) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        var cached = searches.get(normalized);
        if (cached != null) return cached;
        var result = new ArrayList<SearchEntry>();
        try {
            for (String id : itemIds()) {
                var resource = ResourceLocation.tryParse(id);
                if (resource == null) continue;
                var item = BuiltInRegistries.ITEM.get(resource);
                if (item == Items.AIR) continue;
                var stack = new ItemStack(item);
                String name = stack.getHoverName().getString();
                if (normalized.isEmpty() || id.toLowerCase(Locale.ROOT).contains(normalized)
                        || name.toLowerCase(Locale.ROOT).contains(normalized)) {
                    result.add(new SearchEntry(id, stack, name));
                }
            }
        } catch (Throwable unavailable) { result.clear(); }
        List<SearchEntry> immutable = List.copyOf(result);
        searches.put(normalized, immutable);
        return immutable;
    }
}
