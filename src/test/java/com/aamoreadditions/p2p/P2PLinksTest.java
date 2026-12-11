package com.aamoreadditions.p2p;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class P2PLinksTest {
    /** name -> (x, y, z); names starting with E are EMs, O are OMs, R are RMs. */
    static final class G {
        final Map<String, int[]> pos = new HashMap<>();
        final Map<String, List<String>> adj = new HashMap<>();
        G node(String n, int x, int y, int z) { pos.put(n, new int[]{x, y, z}); adj.put(n, new ArrayList<>()); return this; }
        G link(String a, String b) { adj.get(a).add(b); adj.get(b).add(a); return this; }
        double d(String a, String b) {
            int[] p = pos.get(a), q = pos.get(b);
            double dx = p[0] - q[0], dy = p[1] - q[1], dz = p[2] - q[2];
            return dx * dx + dy * dy + dz * dz;
        }
        /** Same order as BlockPos.compareTo: Y, then Z, then X. */
        int order(String a, String b) {
            int[] p = pos.get(a), q = pos.get(b);
            return p[1] != q[1] ? Integer.compare(p[1], q[1]) : p[2] != q[2] ? Integer.compare(p[2], q[2]) : Integer.compare(p[0], q[0]);
        }
        List<P2PLinks.Link<String>> invalidLinks() {
            return P2PLinks.invalidDirectLinks(pos.keySet(), k -> adj.get(k),
                    n -> n.startsWith("E"), n -> n.startsWith("O"), this::d, Comparator.comparing(n -> n, this::order));
        }
        Set<String> invalid() {
            Set<String> out = new HashSet<>();
            for (P2PLinks.Link<String> l : invalidLinks()) out.add(l.em() + "-" + l.om());
            return out;
        }
        void drop(P2PLinks.Link<String> l) {
            adj.get(l.em()).remove(l.om());
            adj.get(l.om()).remove(l.em());
        }
        java.util.function.Function<String, Iterable<String>> nbrs() { return k -> adj.getOrDefault(k, List.of()); }
        static final java.util.function.Predicate<String> IS_RM = n -> n.startsWith("R");
        List<String> section(String start) {
            return P2PDistribution.section(start, nbrs(), IS_RM, null);
        }
        List<String> exporters() {
            List<String> out = new ArrayList<>();
            for (String n : pos.keySet()) if (n.startsWith("O")) out.add(n);
            return out;
        }
    }

    @Test void chainKeepsShortestDirectLinkOnly() {
        // EM1-EM2-EM3 chain; EM1 and EM3 both link OM. EM3 is nearer.
        G g = new G().node("E1", 0, 0, 0).node("E2", 5, 0, 0).node("E3", 10, 0, 0).node("O", 12, 0, 0)
                .link("E1", "E2").link("E2", "E3").link("E1", "O").link("E3", "O");
        assertEquals(Set.of("E1-O"), g.invalid());
    }

    @Test void threeDirectLinksKeepOneInvalidateTwo() {
        G g = new G().node("E1", 0, 0, 0).node("E2", 4, 0, 0).node("E3", 8, 0, 0).node("O", 9, 0, 0)
                .link("E1", "E2").link("E2", "E3").link("E1", "O").link("E2", "O").link("E3", "O");
        assertEquals(Set.of("E1-O", "E2-O"), g.invalid());
    }

    @Test void distanceTieGoesToLowerCoordinateOrder() {
        // E1 and E2 are equally far from O; lower Y/Z/X wins (E1 at x=-3).
        G g = new G().node("E1", -3, 0, 0).node("E2", 3, 0, 0).node("O", 0, 0, 0).link("E1", "E2").link("E1", "O").link("E2", "O");
        assertEquals(Set.of("E2-O"), g.invalid());
    }

    @Test void unchainedExtractorsSharingAnExportAreBothValid() {
        // EM1 -- OM -- EM2 with no EM-EM link: the normal 'two EMs on one OM' (sync) setup.
        G g = new G().node("E1", 0, 0, 0).node("E2", 9, 0, 0).node("O", 4, 0, 0).link("E1", "O").link("E2", "O");
        assertTrue(g.invalid().isEmpty());
    }

    @Test void differentExportsAreIndependent() {
        G g = new G().node("E1", 0, 0, 0).node("E2", 5, 0, 0).node("O1", 1, 0, 0).node("O2", 6, 0, 0)
                .link("E1", "E2").link("E1", "O1").link("E2", "O2");
        assertTrue(g.invalid().isEmpty());
    }

    @Test void linkThroughRelayModeIsNotPartOfTheRule() {
        // E1-E2 chained; E1 -> O directly, E2 -> RM -> O. Only the direct link counts: no duplicate.
        G g = new G().node("E1", 0, 0, 0).node("E2", 5, 0, 0).node("R", 6, 0, 0).node("O", 1, 0, 0)
                .link("E1", "E2").link("E1", "O").link("E2", "R").link("R", "O");
        assertTrue(g.invalid().isEmpty());
    }

    @Test void invalidLinksAreDeterministicAndASinglePass() {
        G g = new G().node("E1", 0, 0, 0).node("E2", 4, 0, 0).node("E3", 8, 0, 0).node("O", 9, 0, 0)
                .link("E1", "E2").link("E2", "E3").link("E1", "O").link("E2", "O").link("E3", "O");
        List<P2PLinks.Link<String>> a = g.invalidLinks();
        List<P2PLinks.Link<String>> b = g.invalidLinks();
        assertEquals(a, b);
        assertEquals(Set.of("E1-O", "E2-O"), g.invalid());
        for (P2PLinks.Link<String> l : a) g.drop(l);
        // second pass on the pruned graph finds nothing more (no oscillation)
        assertTrue(g.invalid().isEmpty());
    }

    @Test void fartherDirectLinkIsDroppedFromThatEmDirectLineButRmLineStillServes() {
        // E1-E2-E3 chain; E1 and E3 both direct to O (E3 nearer). Also E1 -- R -- O.
        // Rule is topology-only (no distribution mode). After dropping the farther E1-O
        // edge, E1 must not serve O on the direct line, but still serves it on the RM line.
        G g = new G().node("E1", 0, 0, 0).node("E2", 5, 0, 0).node("E3", 10, 0, 0)
                .node("O", 12, 0, 0).node("R", 1, 0, 1)
                .link("E1", "E2").link("E2", "E3").link("E1", "O").link("E3", "O")
                .link("E1", "R").link("R", "O");
        List<P2PLinks.Link<String>> invalid = g.invalidLinks();
        assertEquals(Set.of("E1-O"), Set.copyOf(invalid.stream().map(l -> l.em() + "-" + l.om()).toList()));
        for (P2PLinks.Link<String> l : invalid) g.drop(l);

        List<String> exporters = g.exporters();
        List<String> e1Direct = P2PLinks.directLineOms(g.section("E1"), exporters, "E1", invalid);
        List<String> e3Direct = P2PLinks.directLineOms(g.section("E3"), exporters, "E3", invalid);
        assertTrue(g.section("E1").contains("O")); // still reachable through the EM chain
        assertEquals(List.of(), e1Direct);          // farther direct link carries nothing
        assertEquals(List.of("O"), e3Direct);       // nearest keeps the OM on its direct line
        assertEquals(1, e3Direct.size());           // not listed twice on one line

        List<String> e1Rm = P2PDistribution.relayLineOms("R", g.nbrs(), G.IS_RM, exporters, "E1");
        List<String> e3Rm = P2PDistribution.relayLineOms("R", g.nbrs(), G.IS_RM, exporters, "E3");
        assertEquals(List.of("O"), e1Rm);           // independent RM line still includes O
        assertEquals(List.of("O"), e3Rm);
        assertEquals(1, e1Rm.size());
        // an OM on the RM line and (for E3) the direct line is two lines, not a loop
    }
}
