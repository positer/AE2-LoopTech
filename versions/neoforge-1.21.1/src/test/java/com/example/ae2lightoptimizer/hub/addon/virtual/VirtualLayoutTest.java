package com.example.ae2lightoptimizer.hub.addon.virtual;

import static com.example.ae2lightoptimizer.hub.addon.virtual.VirtualLayout.Kind.*;
import static org.junit.jupiter.api.Assertions.*;
import com.example.ae2lightoptimizer.hub.addon.virtual.VirtualLayout.Group;
import com.example.ae2lightoptimizer.hub.addon.virtual.VirtualLayout.Kind;
import com.example.ae2lightoptimizer.hub.addon.virtual.VirtualLayout.Part;
import java.util.*;
import org.junit.jupiter.api.Test;

class VirtualLayoutTest {
    private static Part at(Kind kind, int x) { return new Part(kind, x, 0, 0, null); }
    private static List<Group> plan(Part... parts) { return VirtualLayout.assign(List.of(parts)); }
    private static List<Part> group(List<Group> groups, Part p) {
        return groups.stream().filter(g -> g.controller().equals(p)).findFirst().orElseThrow().parts();
    }

    @Test void physicalMembersAreRequired() {
        assertTrue(plan(at(STRIP, 2), at(STELLAR, 3), at(CELESTIAL, 5), at(POWER, 6), at(FLUID, 7)).isEmpty());
        assertEquals(1, plan(at(WEB, 1)).size());
        assertNull(Kind.of("executor"));
        assertNull(Kind.of("starweb_frame"));
        assertNull(Kind.of("me_output_assembly"));
        assertNull(Kind.of("me_constant_flow_assembly"));
        assertNull(Kind.of("machine_chamber"));
    }

    @Test void stellarPortsAndUpgradesHaveIndependentLimits() {
        Part core = at(STELLAR, 0);
        var parts = new ArrayList<>(List.of(core, at(POWER, 10), at(ASCENSION, 11), at(ASCENSION, 12)));
        for (int i=1; i<=9; i++) parts.add(at(ASSEMBLY, i));
        List<Part> assigned = group(VirtualLayout.assign(parts), core);
        assertEquals(10, assigned.size());
        assertEquals(8, assigned.stream().filter(p -> p.kind()==ASSEMBLY).count());
        assertTrue(assigned.containsAll(List.of(at(POWER,10),at(ASCENSION,11))));
        assertTrue(plan(core,at(ASSEMBLY,1),at(POWER,2),at(POWER,3)).isEmpty());
    }

    @Test void bothWebTiersRequireTheSameOwnerAndNoControllerCanBeReused() {
        UUID a = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID b = UUID.fromString("00000000-0000-0000-0000-000000000002");
        Part inner = new Part(WEB, 1, 0, 0, a);
        Part outer = new Part(CELESTIAL, 3, 0, 0, a);
        Part other = new Part(CELESTIAL, 2, 0, 0, b);
        Part duplicate = new Part(CELESTIAL, 4, 0, 0, a);
        assertEquals(1, plan(inner,other,at(CELESTIAL,5)).size());
        var result = plan(outer,duplicate,inner,other);
        assertEquals(2, result.size());
        assertEquals(List.of(inner),group(result,outer));
    }

    @Test void replacementControllerNeverBorrowsANearbyWeb() {
        Part inner = at(WEB, 3), outer = at(CELESTIAL, 5), assembly = at(ASSEMBLY, 8);
        assertEquals(List.of(assembly), group(VirtualLayout.assign(List.of(outer, assembly), true), outer));
        var result = VirtualLayout.assign(List.of(outer, inner, assembly), true);
        assertEquals(2, result.size());
        assertEquals(List.of(assembly), group(result, outer));
        assertTrue(group(result, inner).isEmpty());
        assertTrue(VirtualLayout.assign(List.of(outer, assembly), false).isEmpty());
    }

    @Test void celestialSharesEightSlotsAndDoesNotUsePowerCores() {
        var tier2 = at(CELESTIAL,1);
        var parts = new ArrayList<>(List.of(at(WEB,0),tier2,at(ASCENSION,2)));
        for (int i=3; i<=9; i++) parts.add(at(ASSEMBLY,i));
        parts.add(at(ASCENSION,10));
        var assigned = group(VirtualLayout.assign(parts),tier2);
        assertEquals(9,assigned.size());
        assertTrue(assigned.contains(at(WEB,0)));
        assertTrue(assigned.contains(at(ASCENSION,2)));
        assertFalse(assigned.contains(at(ASCENSION,10)));
    }

    @Test void stripsUseAtMostTwoHatchesAndOneOfEachUpgrade() {
        var result=plan(at(STRIP,0),at(HATCH,2),at(HATCH,3),at(HATCH,4),
                at(MOB,5),at(MOB,6),at(TERRAIN,7),at(FLUID,8),at(OVERCLOCK,9));
        var parts=group(result,at(STRIP,0));
        assertEquals(6,parts.size());
        assertEquals(2,parts.stream().filter(p -> p.kind()==HATCH).count());
        assertEquals(5,parts.stream().map(Part::kind).distinct().count());
    }

    @Test void reserveBeforeSharingAndResolveTiesByPosition() {
        var parts = new ArrayList<>(List.of(at(STELLAR,0),at(STELLAR,8),at(ASSEMBLY,1),at(ASSEMBLY,9),
                at(POWER,3),at(POWER,6),at(ASSEMBLY,7),at(ASCENSION,4),at(STRIP,10),at(HATCH,11)));
        var expected=VirtualLayout.assign(parts);
        assertEquals(3,expected.size());
        assertTrue(group(expected,at(STELLAR,0)).containsAll(List.of(at(ASSEMBLY,1),at(POWER,3),at(ASCENSION,4))));
        assertTrue(group(expected,at(STELLAR,8)).containsAll(List.of(at(ASSEMBLY,9),at(POWER,6),at(ASSEMBLY,7))));
        assertEquals(7,expected.stream().flatMap(g -> g.parts().stream()).distinct().count());
        var random = new Random(410);
        for (int i=0;i<64;i++) {
            Collections.shuffle(parts,random);
            assertEquals(expected,VirtualLayout.assign(parts));
        }
    }

    @Test void mixedStellarAndCelestialCannotDoubleCountPorts() {
        var result = plan(at(STELLAR,0),at(ASSEMBLY,2),at(WEB,6),at(CELESTIAL,7),at(ASCENSION,5),at(ASSEMBLY,8));
        assertEquals(List.of(at(ASSEMBLY,2)),group(result,at(STELLAR,0)));
        assertEquals(List.of(at(WEB,6),at(ASSEMBLY,8),at(ASCENSION,5)),group(result,at(CELESTIAL,7)));
    }

    @Test void powerCoreLimitComparesAgainstFormedStellarCountAndMissingInnerWebDoesNotStarveStellar() {
        assertTrue(plan(at(STELLAR,0),at(ASSEMBLY,1),at(STELLAR,10),at(ASSEMBLY,11),at(POWER,2),at(POWER,3),at(POWER,4)).isEmpty());
        var balanced = plan(at(STELLAR,0),at(ASSEMBLY,1),at(STELLAR,10),at(ASSEMBLY,11),at(POWER,2),at(POWER,9));
        assertEquals(2,balanced.size());
        assertTrue(group(balanced,at(STELLAR,0)).contains(at(POWER,2)));
        assertTrue(group(balanced,at(STELLAR,10)).contains(at(POWER,9)));

        var unformedT2 = plan(at(CELESTIAL,0),at(STELLAR,5),at(ASSEMBLY,1));
        assertEquals(1,unformedT2.size());
        assertEquals(List.of(at(ASSEMBLY,1)),group(unformedT2,at(STELLAR,5)));
    }
}
