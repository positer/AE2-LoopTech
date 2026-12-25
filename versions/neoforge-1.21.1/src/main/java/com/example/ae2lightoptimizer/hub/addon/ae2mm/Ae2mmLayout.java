package com.example.ae2lightoptimizer.hub.addon.ae2mm;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Deterministic, Minecraft-free layout planner for AE2MM multiblocks inside a Loop Integration Hub. */
final class Ae2mmLayout {
    static final int MAX_FACTORY_PATTERNS = 22;
    static final int MAX_REACTOR_PATTERNS = 2;
    static final int MAX_TOWER_PATTERNS = 5;
    static final int MAX_MYSTIC_PATTERNS = 3;

    enum Kind {
        FACTORY_CONTROLLER,
        FACTORY_PATTERN,
        FACTORY_UPGRADE,
        REACTOR_CONTROLLER,
        REACTOR_PATTERN,
        DISPLAY
    }

    enum DisplayHint {
        NONE,
        ENERGY_CONTROLLER,
        ENERGY_UPGRADE,
        TOWER_CONTROLLER,
        TOWER_PATTERN,
        MYSTIC_CONTROLLER,
        MYSTIC_PROJECTION,
        MYSTIC_PATTERN
    }

    enum StructureType {
        FACTORY,
        REACTOR,
        ENERGY_HUB,
        IMMERSIVE_TOWER,
        MYSTIC_PROJECTION
    }

    static final Map<String, String> UPGRADE_BLOCKS = Map.of(
            "mekanism:antiprotonic_nucleosynthesizer", "NUCLEOSYNTHESIZER",
            "mekanism:solar_neutron_activator", "ACTIVATOR",
            "mekanism:isotopic_centrifuge", "CENTRIFUGE",
            "mekanismgenerators:fission_reactor_port", "FISSION",
            "mekanism:sps_port", "SPS",
            "enderio:alloy_smelter", "ALLOY_SMELTER",
            "enderio:sag_mill", "SAG_MILL",
            "mekanism_extras:naquadah_reactor_controller", "NAQUADAH",
            "mekmm:ambient_gas_collector", "AMBIENT_COLLECTOR"
    );

    record Part(
            Kind kind,
            int x,
            int y,
            int z,
            String upgradeName,
            DisplayHint hint,
            UUID owner,
            boolean energyAllowed,
            boolean towerAllowed,
            boolean mysticAllowed) {
        static Part of(Kind kind, int x, int y, int z) {
            return new Part(kind, x, y, z, "", DisplayHint.NONE, null, false, false, false);
        }

        static Part upgrade(String upgradeName, int x, int y, int z) {
            return new Part(Kind.FACTORY_UPGRADE, x, y, z, upgradeName, DisplayHint.NONE, null, false, false, false);
        }

        static Part display(int x, int y, int z, DisplayHint hint, UUID owner,
                boolean energyAllowed, boolean towerAllowed, boolean mysticAllowed) {
            return new Part(Kind.DISPLAY, x, y, z, "", hint == null ? DisplayHint.NONE : hint,
                    owner, energyAllowed, towerAllowed, mysticAllowed);
        }

        int distanceSq(Part other) {
            int dx = x - other.x;
            int dy = y - other.y;
            int dz = z - other.z;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    record Group(
            StructureType type,
            Part primaryController,
            Part secondaryController,
            Part specialSlot,
            List<Part> patternParts,
            Set<String> upgrades,
            List<Part> upgradeParts) {
        List<Part> allControllers() {
            return secondaryController == null ? List.of(primaryController) : List.of(primaryController, secondaryController);
        }
    }

    private static final Comparator<Part> POSITION = Comparator.comparingInt(Part::x)
            .thenComparingInt(Part::y)
            .thenComparingInt(Part::z);

    static List<Group> assign(List<Part> rawParts, boolean reactorEnabled, boolean occultismLoaded) {
        var sorted = new ArrayList<>(rawParts);
        sorted.sort(POSITION);
        var groups = new ArrayList<Group>();

        assignFactoryOrReactor(
                groups,
                StructureType.FACTORY,
                filterKind(sorted, Kind.FACTORY_CONTROLLER),
                filterKind(sorted, Kind.FACTORY_PATTERN),
                filterKind(sorted, Kind.FACTORY_UPGRADE),
                MAX_FACTORY_PATTERNS);

        if (reactorEnabled) {
            assignFactoryOrReactor(
                    groups,
                    StructureType.REACTOR,
                    filterKind(sorted, Kind.REACTOR_CONTROLLER),
                    filterKind(sorted, Kind.REACTOR_PATTERN),
                    List.of(),
                    MAX_REACTOR_PATTERNS);
        }

        assignDisplays(groups, filterKind(sorted, Kind.DISPLAY), occultismLoaded);
        return List.copyOf(groups);
    }

    static List<Group> assignDisplaysOnly(List<Part> displays, boolean occultismLoaded) {
        var sorted = new ArrayList<>(filterKind(displays, Kind.DISPLAY));
        sorted.sort(POSITION);
        var groups = new ArrayList<Group>();
        assignDisplays(groups, sorted, occultismLoaded);
        return List.copyOf(groups);
    }

    private static List<Part> filterKind(List<Part> parts, Kind kind) {
        var out = new ArrayList<Part>();
        for (var p : parts) {
            if (p.kind() == kind) out.add(p);
        }
        return out;
    }

    private static final class MachineSlot {
        final StructureType type;
        final Part primary;
        final Part secondary;
        final List<Part> patterns = new ArrayList<>();
        final Set<String> upgrades = new LinkedHashSet<>();
        final List<Part> upgradeParts = new ArrayList<>();

        MachineSlot(StructureType type, Part primary, Part secondary) {
            this.type = type;
            this.primary = primary;
            this.secondary = secondary;
        }
    }

    private static void assignFactoryOrReactor(
            List<Group> out,
            StructureType type,
            List<Part> controllers,
            List<Part> patterns,
            List<Part> upgrades,
            int maxPatterns) {
        if (controllers.isEmpty() || patterns.isEmpty()) return;
        var freePatterns = new ArrayList<>(patterns);
        var slots = new ArrayList<MachineSlot>();

        // Pair controllers into dual-controller structures first so full upgrade slots unlock naturally.
        // An odd trailing controller still forms a single-controller structure when a pattern assembly remains.
        int i = 0;
        while (i < controllers.size() && !freePatterns.isEmpty()) {
            Part primary = controllers.get(i++);
            Part secondary = (i < controllers.size()) ? controllers.get(i++) : null;
            Part reserved = takeNearest(primary, freePatterns);
            var slot = new MachineSlot(type, primary, secondary);
            slot.patterns.add(reserved);
            slots.add(slot);
        }
        if (slots.isEmpty()) return;

        // Distribute remaining pattern assemblies round-robin/nearest within each structure's native cap.
        for (var pattern : freePatterns) {
            MachineSlot best = null;
            for (var slot : slots) {
                if (slot.patterns.size() >= maxPatterns) continue;
                if (best == null || pattern.distanceSq(slot.primary) < pattern.distanceSq(best.primary)) {
                    best = slot;
                }
            }
            if (best != null) best.patterns.add(pattern);
        }

        // Assign each physical factory upgrade block exclusively to the nearest formed factory lacking that upgrade.
        if (type == StructureType.FACTORY && !upgrades.isEmpty()) {
            for (var upgrade : upgrades) {
                if (upgrade.upgradeName() == null || upgrade.upgradeName().isEmpty()) continue;
                MachineSlot best = null;
                for (var slot : slots) {
                    if (slot.upgrades.contains(upgrade.upgradeName())) continue;
                    if (best == null || upgrade.distanceSq(slot.primary) < upgrade.distanceSq(best.primary)) {
                        best = slot;
                    }
                }
                if (best != null) {
                    best.upgrades.add(upgrade.upgradeName());
                    best.upgradeParts.add(upgrade);
                }
            }
        }

        for (var slot : slots) {
            out.add(new Group(
                    slot.type,
                    slot.primary,
                    slot.secondary,
                    null,
                    List.copyOf(slot.patterns),
                    Set.copyOf(slot.upgrades),
                    List.copyOf(slot.upgradeParts)));
        }
    }

    private static void assignDisplays(List<Group> out, List<Part> displays, boolean occultismLoaded) {
        if (displays.isEmpty()) return;
        var used = new LinkedHashSet<Part>();
        var energyControllers = new ArrayList<Part>();
        var towerControllers = new ArrayList<Part>();
        var mysticControllers = new ArrayList<Part>();
        var existingEnergyUpgrades = new ArrayList<Part>();
        var existingTowerPatterns = new ArrayList<Part>();
        var existingMysticProjections = new ArrayList<Part>();
        var existingMysticPatterns = new ArrayList<Part>();
        var blanks = new ArrayList<Part>();

        for (var d : displays) {
            switch (d.hint()) {
                case ENERGY_CONTROLLER -> {
                    if (d.energyAllowed()) {
                        energyControllers.add(d);
                        used.add(d);
                    }
                }
                case TOWER_CONTROLLER -> {
                    if (d.towerAllowed()) {
                        towerControllers.add(d);
                        used.add(d);
                    }
                }
                case MYSTIC_CONTROLLER -> {
                    if (occultismLoaded && d.mysticAllowed()) {
                        mysticControllers.add(d);
                        used.add(d);
                    }
                }
                case ENERGY_UPGRADE -> existingEnergyUpgrades.add(d);
                case TOWER_PATTERN -> existingTowerPatterns.add(d);
                case MYSTIC_PROJECTION -> existingMysticProjections.add(d);
                case MYSTIC_PATTERN -> existingMysticPatterns.add(d);
                case NONE -> blanks.add(d);
            }
        }

        // First satisfy required partner screens using previously assigned roles, then blank screens.
        for (var ctrl : energyControllers) {
            Part upgrade = takeNearestAny(ctrl, existingEnergyUpgrades, blanks, used);
            if (upgrade != null) {
                out.add(new Group(StructureType.ENERGY_HUB, ctrl, null, upgrade, List.of(), Set.of(), List.of()));
            }
        }

        var towerSlots = new ArrayList<DisplaySlot>();
        for (var ctrl : towerControllers) {
            Part firstPattern = takeNearestAny(ctrl, existingTowerPatterns, blanks, used);
            if (firstPattern != null) {
                var slot = new DisplaySlot(StructureType.IMMERSIVE_TOWER, ctrl, null);
                slot.patterns.add(firstPattern);
                towerSlots.add(slot);
            }
        }

        var mysticSlots = new ArrayList<DisplaySlot>();
        for (var ctrl : mysticControllers) {
            Part projection = takeNearestAny(ctrl, existingMysticProjections, blanks, used);
            if (projection == null) continue;
            Part firstPattern = takeNearestAny(ctrl, existingMysticPatterns, blanks, used);
            if (firstPattern == null) {
                // Release the reserved projection screen back to blanks so other structures can use it.
                used.remove(projection);
                if (projection.hint() == DisplayHint.NONE) {
                    blanks.add(projection);
                    blanks.sort(POSITION);
                } else {
                    existingMysticProjections.add(projection);
                    existingMysticProjections.sort(POSITION);
                }
                continue;
            }
            var slot = new DisplaySlot(StructureType.MYSTIC_PROJECTION, ctrl, projection);
            slot.patterns.add(firstPattern);
            mysticSlots.add(slot);
        }

        // Attach remaining pre-assigned pattern screens (never steal blank screens automatically for optional slots).
        for (var pat : List.copyOf(existingTowerPatterns)) {
            if (used.contains(pat)) continue;
            DisplaySlot best = nearestSlot(pat, towerSlots, MAX_TOWER_PATTERNS);
            if (best != null) {
                best.patterns.add(pat);
                used.add(pat);
            }
        }
        for (var pat : List.copyOf(existingMysticPatterns)) {
            if (used.contains(pat)) continue;
            DisplaySlot best = nearestSlot(pat, mysticSlots, MAX_MYSTIC_PATTERNS);
            if (best != null) {
                best.patterns.add(pat);
                used.add(pat);
            }
        }

        for (var slot : towerSlots) {
            out.add(new Group(slot.type, slot.controller, null, null, List.copyOf(slot.patterns), Set.of(), List.of()));
        }
        for (var slot : mysticSlots) {
            out.add(new Group(slot.type, slot.controller, null, slot.specialSlot, List.copyOf(slot.patterns), Set.of(), List.of()));
        }
    }

    private static final class DisplaySlot {
        final StructureType type;
        final Part controller;
        final Part specialSlot;
        final List<Part> patterns = new ArrayList<>();

        DisplaySlot(StructureType type, Part controller, Part specialSlot) {
            this.type = type;
            this.controller = controller;
            this.specialSlot = specialSlot;
        }
    }

    private static DisplaySlot nearestSlot(Part part, List<DisplaySlot> slots, int cap) {
        DisplaySlot best = null;
        for (var slot : slots) {
            if (slot.patterns.size() >= cap) continue;
            if (best == null || part.distanceSq(slot.controller) < part.distanceSq(best.controller)) {
                best = slot;
            }
        }
        return best;
    }

    private static Part takeNearest(Part origin, List<Part> pool) {
        int bestIdx = 0;
        int bestDist = origin.distanceSq(pool.getFirst());
        for (int i = 1; i < pool.size(); i++) {
            int dist = origin.distanceSq(pool.get(i));
            if (dist < bestDist) {
                bestDist = dist;
                bestIdx = i;
            }
        }
        return pool.remove(bestIdx);
    }

    private static Part takeNearestAny(Part origin, List<Part> preferred, List<Part> fallback, Set<Part> used) {
        Part pick = takeNearestUnused(origin, preferred, used);
        if (pick != null) return pick;
        return takeNearestUnused(origin, fallback, used);
    }

    private static Part takeNearestUnused(Part origin, List<Part> pool, Set<Part> used) {
        int bestIdx = -1;
        int bestDist = Integer.MAX_VALUE;
        for (int i = 0; i < pool.size(); i++) {
            Part candidate = pool.get(i);
            if (used.contains(candidate)) continue;
            int dist = origin.distanceSq(candidate);
            if (dist < bestDist) {
                bestDist = dist;
                bestIdx = i;
            }
        }
        if (bestIdx < 0) return null;
        Part chosen = pool.remove(bestIdx);
        used.add(chosen);
        return chosen;
    }

    private Ae2mmLayout() {}
}
