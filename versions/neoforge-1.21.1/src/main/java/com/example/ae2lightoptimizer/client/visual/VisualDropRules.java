package com.example.ae2lightoptimizer.client.visual;

import java.util.regex.Pattern;

/** Shared rules for external item drops; an item id must carry an explicit namespace:path. */
public final class VisualDropRules {
    private static final Pattern ITEM_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_/.-]+");
    private VisualDropRules() {}

    /** Accepts namespace:path, optionally prefixed by minecraft::item/. Never adds a default namespace. */
    public static String normalizeItemId(String raw) {
        if (raw == null) return null;
        String text = raw.trim();
        if (text.startsWith("minecraft::item/")) text = text.substring("minecraft::item/".length());
        return ITEM_ID.matcher(text).matches() ? text : null;
    }

    /** Drop legality for a selector or item reference: empty or one item-compatible leaf. */
    public static boolean acceptsItemDrop(String selectorText) {
        var info = VisualSelector.analyze(selectorText);
        return info.acceptsItemDrop();
    }
}
