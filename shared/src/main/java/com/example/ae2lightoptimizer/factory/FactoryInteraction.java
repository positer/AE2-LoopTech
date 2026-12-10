package com.example.ae2lightoptimizer.factory;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** One native block interaction with an optional item borrowed from a tagged container. */
public record FactoryInteraction(boolean leftClick, String target, String face, String item,
        String container, Set<String> keys) {
    private static final Pattern SYNTAX = Pattern.compile(
            "(touch|hit) +([^ ]+)(?: +on +([^ ]+))?(?: +using +([^ ]+) +in +([^ ]+))?(?: +holding +(.+))?");
    private static final Pattern ITEM = Pattern.compile(
            "(?:minecraft::item/)?[a-z0-9_.-]+:[a-z0-9_/.-]+|[PO](?:[1-9][0-9]*)?");
    private static final Pattern KEY = Pattern.compile("[a-z0-9][a-z0-9_.-]*");
    private static final Set<String> FACES = Set.of("up", "down", "north", "south", "east", "west");

    public FactoryInteraction {
        keys = Set.copyOf(keys);
    }

    static FactoryInteraction parse(String text, boolean recipe, int inputs, int outputs) {
        var match = SYNTAX.matcher(text);
        if (!match.matches()) {
            throw new IllegalArgumentException("Expected touch/hit tag [on face] [using item in container] [holding key&key]");
        }
        String face = match.group(3) == null ? "up" : match.group(3);
        if (!FACES.contains(face)) throw new IllegalArgumentException("Unknown face: " + face);

        String item = match.group(4);
        if (item != null) {
            if (!ITEM.matcher(item).matches()) {
                throw new IllegalArgumentException("using requires an item ID or a recipe reference");
            }
            FactorySelector.parse(item).validateParameters(recipe, inputs, outputs);
        }

        var keys = new LinkedHashSet<String>();
        String held = match.group(6);
        if (held != null) {
            for (String value : held.split("&", -1)) {
                String key = value.strip().toLowerCase(Locale.ROOT);
                if (!KEY.matcher(key).matches()) throw new IllegalArgumentException("Invalid held key: " + value);
                keys.add(key);
            }
        }
        return new FactoryInteraction(match.group(1).equals("hit"), match.group(2), face,
                item == null ? "" : item, item == null ? "" : match.group(5), keys);
    }
}
