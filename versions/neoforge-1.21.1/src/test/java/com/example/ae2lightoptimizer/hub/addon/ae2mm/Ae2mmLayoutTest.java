package com.example.ae2lightoptimizer.hub.addon.ae2mm;

import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.DisplayHint;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.Group;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.Kind;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.Part;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.StructureType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class Ae2mmLayoutTest {
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void pairsFactoriesDualFirstAndLeavesOddTrailingControllerSingle() {
        List<Part> parts = List.of(
                Part.of(Kind.FACTORY_CONTROLLER, 0, 0, 0),
                Part.of(Kind.FACTORY_CONTROLLER, 1, 0, 0),
                Part.of(Kind.FACTORY_CONTROLLER, 10, 0, 0),
                Part.of(Kind.FACTORY_PATTERN, 0, 1, 0),
                Part.of(Kind.FACTORY_PATTERN, 10, 1, 0),
                Part.of(Kind.FACTORY_PATTERN, 10, 2, 0),
                Part.upgrade("NUCLEOSYNTHESIZER", 1, 1, 0),
                Part.upgrade("NUCLEOSYNTHESIZER", 9, 0, 0),
                Part.upgrade("ACTIVATOR", 10, 0, 1));

        List<Group> groups = Ae2mmLayout.assign(parts, false, false);
        assertEquals(2, groups.size());

        Group first = groups.get(0);
        assertEquals(StructureType.FACTORY, first.type());
        assertEquals(2, first.allControllers().size());
        assertEquals(1, first.patternParts().size());
        assertEquals(java.util.Set.of("NUCLEOSYNTHESIZER"), first.upgrades());

        Group second = groups.get(1);
        assertEquals(StructureType.FACTORY, second.type());
        assertEquals(1, second.allControllers().size());
        assertEquals(2, second.patternParts().size());
        assertEquals(java.util.Set.of("NUCLEOSYNTHESIZER", "ACTIVATOR"), second.upgrades());
    }

    @Test
    void respectsPatternCapsAndDependencyGating() {
        var parts = new ArrayList<Part>();
        parts.add(Part.of(Kind.FACTORY_CONTROLLER, 0, 0, 0));
        for (int i = 0; i < 30; i++) {
            parts.add(Part.of(Kind.FACTORY_PATTERN, i, 1, 0));
        }
        parts.add(Part.of(Kind.REACTOR_CONTROLLER, 0, 2, 0));
        parts.add(Part.of(Kind.REACTOR_PATTERN, 0, 3, 0));
        parts.add(Part.of(Kind.REACTOR_PATTERN, 1, 3, 0));
        parts.add(Part.of(Kind.REACTOR_PATTERN, 2, 3, 0));
        parts.add(Part.display(0, 4, 0, DisplayHint.MYSTIC_CONTROLLER, OWNER, false, false, true));
        parts.add(Part.display(1, 4, 0, DisplayHint.NONE, OWNER, false, false, false));
        parts.add(Part.display(2, 4, 0, DisplayHint.NONE, OWNER, false, false, false));

        List<Group> gated = Ae2mmLayout.assign(parts, false, false);
        assertEquals(1, gated.size());
        assertEquals(Ae2mmLayout.MAX_FACTORY_PATTERNS, gated.getFirst().patternParts().size());

        List<Group> unlocked = Ae2mmLayout.assign(parts, true, true);
        assertEquals(3, unlocked.size());
        Group reactor = unlocked.stream().filter(g -> g.type() == StructureType.REACTOR).findFirst().orElseThrow();
        assertEquals(Ae2mmLayout.MAX_REACTOR_PATTERNS, reactor.patternParts().size());
        Group mystic = unlocked.stream().filter(g -> g.type() == StructureType.MYSTIC_PROJECTION).findFirst().orElseThrow();
        assertNotNull(mystic.specialSlot());
        assertEquals(1, mystic.patternParts().size());
    }

    @Test
    void mysticReleasesProjectionScreenWhenNoPatternScreenRemains() {
        List<Part> displays = List.of(
                Part.display(0, 0, 0, DisplayHint.MYSTIC_CONTROLLER, OWNER, false, false, true),
                Part.display(5, 0, 0, DisplayHint.ENERGY_CONTROLLER, OWNER, true, false, false),
                Part.display(1, 0, 0, DisplayHint.NONE, OWNER, false, false, false));

        List<Group> groups = Ae2mmLayout.assignDisplaysOnly(displays, true);
        assertEquals(1, groups.size());
        assertEquals(StructureType.ENERGY_HUB, groups.getFirst().type());
        assertEquals(1, groups.getFirst().specialSlot().x());
    }

    @Test
    void towerAndEnergyAssignDisplaysDeterministicallyAcrossInputOrder() {
        List<Part> base = List.of(
                Part.display(0, 0, 0, DisplayHint.ENERGY_CONTROLLER, OWNER, true, false, false),
                Part.display(0, 1, 0, DisplayHint.ENERGY_UPGRADE, OWNER, false, false, false),
                Part.display(4, 0, 0, DisplayHint.TOWER_CONTROLLER, OWNER, false, true, false),
                Part.display(4, 1, 0, DisplayHint.NONE, OWNER, false, false, false),
                Part.display(4, 2, 0, DisplayHint.TOWER_PATTERN, OWNER, false, false, false),
                Part.display(4, 3, 0, DisplayHint.TOWER_PATTERN, OWNER, false, false, false),
                Part.display(4, 4, 0, DisplayHint.TOWER_PATTERN, OWNER, false, false, false),
                Part.display(4, 5, 0, DisplayHint.TOWER_PATTERN, OWNER, false, false, false),
                Part.display(4, 6, 0, DisplayHint.TOWER_PATTERN, OWNER, false, false, false),
                Part.display(4, 7, 0, DisplayHint.TOWER_PATTERN, OWNER, false, false, false));

        List<Group> expected = Ae2mmLayout.assignDisplaysOnly(base, false);
        assertEquals(2, expected.size());
        Group energy = expected.stream().filter(g -> g.type() == StructureType.ENERGY_HUB).findFirst().orElseThrow();
        assertEquals(1, energy.specialSlot().y());
        Group tower = expected.stream().filter(g -> g.type() == StructureType.IMMERSIVE_TOWER).findFirst().orElseThrow();
        assertEquals(Ae2mmLayout.MAX_TOWER_PATTERNS, tower.patternParts().size());

        var shuffled = new ArrayList<>(base);
        Collections.shuffle(shuffled, new Random(42L));
        assertEquals(expected, Ae2mmLayout.assignDisplaysOnly(shuffled, false));
    }
}
