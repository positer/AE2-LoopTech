package com.example.ae2lightoptimizer.factory;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import java.util.function.Predicate;

/** Adapts the common A!(B,C) selector to the generation's registered AE key types. */
public final class FactoryResourceSelector {
    private FactoryResourceSelector() {}
    public static Predicate<AEKey> parse(String source) {
        return parse(source, index -> { throw new IllegalArgumentException("Recipe parameter requires assigned materials"); });
    }
    public static Predicate<AEKey> parse(String source, java.util.function.IntFunction<java.util.Set<AEKey>> parameters) {
        var selector = FactorySelector.parse(source);
        return key -> selector.matches(resourceType(key), key.getId().toString(),
                index -> parameters.apply(index).contains(key), RESOURCE_TAGS);
    }

    /** A fuzzy recipe binds concrete keys once at admission. P/O mirror Pn/On, including components. */
    static Predicate<AEKey> parseBound(String source, java.util.function.IntFunction<java.util.Set<AEKey>> parameters,
            java.util.function.IntFunction<java.util.Set<AEKey>> sets) {
        var selector = FactorySelector.parse(source);
        return key -> selector.matches(resourceType(key), key.getId().toString(),
                index -> parameters.apply(index).contains(key), RESOURCE_TAGS,
                (kind, type, id) -> sets.apply(kind).contains(key));
    }
    /** Canonical factory resource type of a concrete key, shared by matching and recipe-set resolution. */
    public static String resourceType(AEKey key) {
        if (FactoryNativeTransfers.isChemicalKey(key)) return "mekanism::chemical";
        return key.getType() == AEKeyType.items() ? "minecraft::item"
                : key.getType() == AEKeyType.fluids() ? "minecraft::fluid"
                : com.example.ae2lightoptimizer.storage.PortableEnergyMath.isForgeEnergy(key.getType().getId().toString(),key.getId().toString()) ? "neoforge::fe"
                : key.getType().getId().toString().replace(":", "::");
    }
    /**
     * {@code #namespace:path} operands resolve against the tag registry of the key's own type, so
     * vanilla, mod and datapack tags for items and fluids all work without listing them here.
     */
    public static final FactorySelector.TagLookup RESOURCE_TAGS = (tag, keyType, id) -> switch (keyType) {
        case "minecraft::item" -> inTag(net.minecraft.core.registries.BuiltInRegistries.ITEM, tag, id);
        case "minecraft::fluid" -> inTag(net.minecraft.core.registries.BuiltInRegistries.FLUID, tag, id);
        default -> false;
    };

    private static <T> boolean inTag(net.minecraft.core.Registry<T> registry, String tag, String id) {
        var tagId = net.minecraft.resources.ResourceLocation.tryParse(tag);
        var resourceId = net.minecraft.resources.ResourceLocation.tryParse(id);
        if (tagId == null || resourceId == null) return false;
        return registry.getHolder(resourceId)
                .map(holder -> holder.is(net.minecraft.tags.TagKey.create(registry.key(), tagId)))
                .orElse(false);
    }
}
