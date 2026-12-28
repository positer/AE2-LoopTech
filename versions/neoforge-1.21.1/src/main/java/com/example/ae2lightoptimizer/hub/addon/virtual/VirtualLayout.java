package com.example.ae2lightoptimizer.hub.addon.virtual;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** One deterministic assignment per shell. Only live functional parts are supplied by the caller. */
final class VirtualLayout {
    enum Kind {
        STELLAR("stellar_executor"), STRIP("mundane_stripping_hub"),
        WEB("starweb_controller"), CELESTIAL("starweb_t2_controller"),
        ASSEMBLY("me_pattern_assembly"), ASCENSION("dimensional_module"), POWER("confluence_core"),
        HATCH("me_stripping_hatch"),
        OVERCLOCK("stripping_overclock_pylon"), MOB("mob_stripping_module"),
        TERRAIN("terrain_stripping_module"), FLUID("fluid_drilling_module");

        private final String id;
        private static final Map<String, Kind> IDS = new HashMap<>();
        static { for (var kind : values()) IDS.put(kind.id, kind); }
        Kind(String id) { this.id = id; }
        static Kind of(String id) { return IDS.get(id); }

        boolean controller() { return this == STELLAR || this == STRIP || this == WEB || this == CELESTIAL; }
        boolean panel() { return this == OVERCLOCK || this == MOB || this == TERRAIN || this == FLUID; }
    }

    record Part(Kind kind, int x, int y, int z, UUID owner) {
        int distance(Part p) {
            int dx = x - p.x, dy = y - p.y, dz = z - p.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    private static final Comparator<Part> POSITION = Comparator.comparingInt(Part::x)
            .thenComparingInt(Part::y).thenComparingInt(Part::z);

    record Group(Part controller, List<Part> parts) {}

    private static final class Slots {
        final Part controller;
        final List<Part> parts = new ArrayList<>(4);
        final EnumMap<Kind, Integer> counts = new EnumMap<>(Kind.class);

        Slots(Part controller) { this.controller = controller; }
        int count(Kind k) { return counts.getOrDefault(k, 0); }
        void take(Part p) { parts.add(p); counts.merge(p.kind, 1, Integer::sum); }

        boolean accepts(Kind k) {
            return switch (controller.kind) {
                case STELLAR -> switch (k) {
                    case ASSEMBLY -> count(Kind.ASSEMBLY) < 8;
                    case POWER, ASCENSION -> count(Kind.POWER) + count(Kind.ASCENSION) < 2
                            && (k != Kind.POWER || count(Kind.POWER) == 0);
                    default -> false;
                };
                case STRIP -> k == Kind.HATCH ? count(k) < 2 : k.panel() && count(k) == 0;
                case CELESTIAL -> (k == Kind.ASSEMBLY || k == Kind.ASCENSION)
                        && count(Kind.ASSEMBLY) + count(Kind.ASCENSION) < 8;
                default -> false;
            };
        }
    }

    static List<Group> assign(List<Part> parts) {
        return assign(parts, false);
    }

    static List<Group> assign(List<Part> parts, boolean replacesTierOne) {
        var pools = new EnumMap<Kind, List<Part>>(Kind.class);
        for (Kind kind : Kind.values()) pools.put(kind, new ArrayList<>());
        parts.stream().sorted(POSITION).forEach(p -> pools.get(p.kind).add(p));
        var machines = new ArrayList<Slots>();
        // Older webs remain controllers while enclosed. New webs replace the inner controller.
        for (var web : pools.get(Kind.WEB)) machines.add(new Slots(web));
        reserve(pools, machines, Kind.STELLAR, Kind.ASSEMBLY);
        // Two confluence cores in the same stellar unit are invalid in AE2VE.
        // If there are surplus cores, do not silently enable a subset of the offending installation.
        if (pools.get(Kind.POWER).size() > machines.stream().filter(s -> s.controller.kind == Kind.STELLAR).count()) {
            machines.removeIf(s -> s.controller.kind == Kind.STELLAR);
        }
        reserve(pools, machines, Kind.STRIP, Kind.HATCH);
        if (replacesTierOne) {
            for (var core : pools.get(Kind.CELESTIAL)) machines.add(new Slots(core));
        } else {
            reserve(pools, machines, Kind.CELESTIAL, Kind.WEB);
        }
        machines.sort(Comparator.comparing(s -> s.controller, POSITION));
        // Keep all real sockets exclusive. Give the unique power core priority over a second upgrade.
        for (var kind : List.of(Kind.POWER, Kind.ASSEMBLY, Kind.ASCENSION, Kind.HATCH,
                Kind.OVERCLOCK, Kind.MOB, Kind.TERRAIN, Kind.FLUID)) {
            for (var p : pools.get(kind)) {
                Slots best = null;
                for (var s : machines) {
                    if (s.accepts(kind) && (best == null || p.distance(s.controller) < p.distance(best.controller))) best = s;
                }
                if (best != null) best.take(p);
            }
        }
        return machines.stream().map(s -> new Group(s.controller, List.copyOf(s.parts))).toList();
    }

    private static void reserve(Map<Kind, List<Part>> pools, List<Slots> machines, Kind type, Kind required) {
        var available = pools.get(required);
        for (var controller : pools.get(type)) {
            Part best = null;
            for (var p : available) {
                if (required == Kind.WEB && !Objects.equals(p.owner, controller.owner)) continue;
                if (best == null || controller.distance(p) < controller.distance(best)) best = p;
            }
            if (best == null) continue;
            var group = new Slots(controller);
            group.take(best);
            available.remove(best);
            machines.add(group);
        }
    }

    private VirtualLayout() {}
}
