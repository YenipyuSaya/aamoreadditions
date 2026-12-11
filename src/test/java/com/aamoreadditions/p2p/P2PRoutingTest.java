package com.aamoreadditions.p2p;

import com.aamoreadditions.p2p.P2PRouting.Role;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class P2PRoutingTest {
    /** Tiny graph: node name -> role, filter (set of allowed items; null = everything). */
    static final class G implements P2PRouting.Graph<String> {
        final Map<String, Role> roles = new HashMap<>();
        final Map<String, List<String>> adj = new HashMap<>();
        final Map<String, Set<String>> filters = new HashMap<>();
        final Map<String, String> channels = new HashMap<>();
        G node(String n, Role r) { roles.put(n, r); adj.putIfAbsent(n, new ArrayList<>()); return this; }
        G relay(String n, String... allowed) { node(n, Role.RELAY); if (allowed.length > 0) filters.put(n, Set.of(allowed)); return this; }
        G link(String a, String b) { adj.get(a).add(b); adj.get(b).add(a); return this; }
        @Override public Role role(String n) { return roles.get(n); }
        @Override public Iterable<String> neighbours(String n) { return adj.get(n); }
        Set<String> reach(String from, String item) {
            return reachVia(from, from, item);
        }
        Set<String> reachVia(String from, String via, String item) {
            // Same predicate shape as the game: a governing relay must match the source channel and pass the item.
            String ch = channels.getOrDefault(from, "");
            Predicate<String> pass = n -> ch.equals(channels.getOrDefault(n, ""))
                    && (!filters.containsKey(n) || filters.get(n).contains(item));
            return P2PRouting.reachableExportersVia(this, from, via, pass);
        }
    }

    @Test void relayFilterOnDirectRoute() {
        G g = new G().node("E", Role.EXTRACT).relay("R", "dirt").node("X", Role.EXPORT).link("E", "R").link("R", "X");
        assertEquals(Set.of("X"), g.reach("E", "dirt"));
        assertTrue(g.reach("E", "stone").isEmpty());
    }

    @Test void extractorBetweenTwoRelaysIsDirectional() {
        // X1 - A(dirt) - E - B(stone) - X2
        G g = new G().node("E", Role.EXTRACT).relay("A", "dirt").relay("B", "stone")
                .node("X1", Role.EXPORT).node("X2", Role.EXPORT)
                .link("X1", "A").link("A", "E").link("E", "B").link("B", "X2");
        assertEquals(Set.of("X1"), g.reach("E", "dirt"));
        assertEquals(Set.of("X2"), g.reach("E", "stone"));
        assertTrue(g.reach("E", "gold").isEmpty());
    }

    @Test void exporterBetweenTwoRelaysIsDirectional() {
        // E1 - A(dirt) - X - B(stone) - E2
        G g = new G().node("E1", Role.EXTRACT).node("E2", Role.EXTRACT).node("X", Role.EXPORT)
                .relay("A", "dirt").relay("B", "stone")
                .link("E1", "A").link("A", "X").link("X", "B").link("B", "E2");
        assertEquals(Set.of("X"), g.reach("E1", "dirt"));
        assertTrue(g.reach("E1", "stone").isEmpty());
        assertEquals(Set.of("X"), g.reach("E2", "stone"));
        assertTrue(g.reach("E2", "dirt").isEmpty());
    }

    @Test void relayWithOnlyRelayNeighboursHasNoEffect() {
        // E - R1 - R2(nothing allowed) - R3 - X
        G g = new G().node("E", Role.EXTRACT).relay("R1").relay("R2", "none").relay("R3").node("X", Role.EXPORT)
                .link("E", "R1").link("R1", "R2").link("R2", "R3").link("R3", "X");
        assertEquals(Set.of("X"), g.reach("E", "dirt"));
        // but a blocking filter right next to the extractor stops it
        g.filters.put("R1", Set.of("none"));
        assertTrue(g.reach("E", "dirt").isEmpty());
    }

    @Test void chainOfEndpointsIsGovernedUntilNextRelay() {
        // E - X1 - X2 - R(dirt) - X3 : stone reaches X1, X2 but not X3
        G g = new G().node("E", Role.EXTRACT).node("X1", Role.EXPORT).node("X2", Role.EXPORT)
                .relay("R", "dirt").node("X3", Role.EXPORT)
                .link("E", "X1").link("X1", "X2").link("X2", "R").link("R", "X3");
        assertEquals(Set.of("X1", "X2"), g.reach("E", "stone"));
        assertEquals(Set.of("X1", "X2", "X3"), g.reach("E", "dirt"));
    }

    @Test void anyPassingRouteIsEnough() {
        // E -R1(dirt)- X and E -R2(stone)- X
        G g = new G().node("E", Role.EXTRACT).relay("R1", "dirt").relay("R2", "stone").node("X", Role.EXPORT)
                .link("E", "R1").link("R1", "X").link("E", "R2").link("R2", "X");
        assertEquals(Set.of("X"), g.reach("E", "dirt"));
        assertEquals(Set.of("X"), g.reach("E", "stone"));
        assertTrue(g.reach("E", "gold").isEmpty());
    }

    @Test void budgetZeroIsUnlimited() {
        assertEquals(Integer.MAX_VALUE, P2PRouting.budget(0));
        assertEquals(5, P2PRouting.budget(5));
    }

    @Test void governingRelayChannelMustMatch() {
        G g = new G().node("E", Role.EXTRACT).relay("R").node("X", Role.EXPORT).link("E", "R").link("R", "X");
        g.channels.put("E", "a"); g.channels.put("X", "a"); g.channels.put("R", "b");
        assertTrue(g.reach("E", "dirt").isEmpty());
        g.channels.put("R", "a");
        assertEquals(Set.of("X"), g.reach("E", "dirt"));
    }

    @Test void relayOnlyBetweenRelaysIgnoresChannel() {
        // E - R1 - R2(other channel) - R3 - X : R2 governs nothing, so its channel does not matter
        G g = new G().node("E", Role.EXTRACT).relay("R1").relay("R2").relay("R3").node("X", Role.EXPORT)
                .link("E", "R1").link("R1", "R2").link("R2", "R3").link("R3", "X");
        g.channels.put("R2", "other");
        assertEquals(Set.of("X"), g.reach("E", "dirt"));
    }

    @Test void alignedTicksAndSmartSleep() {
        assertTrue(P2PRouting.isDue(40, 20));
        assertTrue(!P2PRouting.isDue(41, 20));
        assertEquals(120, P2PRouting.sleepUntil(100, 5, 0));   // short interval, idle: sleep 20
        assertEquals(0, P2PRouting.sleepUntil(100, 5, 3));     // moved something: no sleep
        assertEquals(0, P2PRouting.sleepUntil(100, 20, 0));    // interval >= 20: never sleeps
        assertEquals(0, P2PRouting.sleepUntil(100, 40, 0));
    }

    @Test void exporterOrderPriorityThenDistanceThenTie() {
        record X(String id, int prio, double d) {}
        List<X> list = new ArrayList<>(List.of(new X("far", 0, 100), new X("near", 0, 4),
                new X("hi", 5, 900), new X("nearB", 0, 4), new X("nearA", 0, 4)));
        list.sort(P2PRouting.<X>exporterOrder(X::prio, X::d, java.util.Comparator.comparing(X::id)));
        assertEquals(List.of("hi", "near", "nearA", "nearB", "far"), list.stream().map(X::id).toList());
    }

    @Test void channelMismatchExactAndCaseSensitive() {
        assertTrue(!P2PRouting.channelMismatch(true, "a", true, "a"));
        assertTrue(P2PRouting.channelMismatch(true, "a", true, "A"));
        assertTrue(P2PRouting.channelMismatch(true, "", true, "a"));
        assertTrue(!P2PRouting.channelMismatch(true, "", true, ""));
        assertTrue(!P2PRouting.channelMismatch(true, "", true, null));
        assertTrue(P2PRouting.channelMismatch(true, "foo", true, "bar"));
    }

    @Test void channelMismatchIgnoresInactiveEnds() {
        // Either end not in effect: no grey from the channel, even if the strings differ
        assertTrue(!P2PRouting.channelMismatch(false, "a", true, "b"));
        assertTrue(!P2PRouting.channelMismatch(true, "a", false, "b"));
        assertTrue(!P2PRouting.channelMismatch(false, "a", false, "b"));
        // Both in effect and different: grey
        assertTrue(P2PRouting.channelMismatch(true, "a", true, "b"));
    }

    @Test void hasActiveEndpointDirectAndSequential() {
        Map<String, List<String>> adj = new HashMap<>();
        java.util.function.BiConsumer<String, String> link = (a, b) -> {
            adj.computeIfAbsent(a, k -> new ArrayList<>()).add(b);
            adj.computeIfAbsent(b, k -> new ArrayList<>()).add(a);
        };
        // R -- Eoff -- Eon     (redstone-off Extract breaks the chain: Eon is not reached)
        // R -- EonDirect       (direct active Extract: in effect)
        // R -- R2 -- Eother    (another Relay in between: R does not walk through R2)
        // R -- EloneOff        (only a redstone-off extract)
        link.accept("R", "Eoff");
        link.accept("Eoff", "Eon");
        link.accept("R", "EonDirect");
        link.accept("R", "R2");
        link.accept("R2", "Eother");
        link.accept("R", "EloneOff");
        var endpoints = java.util.Set.of("Eoff", "Eon", "EonDirect", "Eother", "EloneOff");
        var active = java.util.Set.of("Eon", "EonDirect", "Eother");
        java.util.function.Function<String, Iterable<String>> n = k -> adj.getOrDefault(k, List.of());
        assertTrue(P2PRouting.hasActiveEndpoint("R", n, endpoints::contains, active::contains)); // EonDirect
        // Without the direct active neighbour, Eoff blocks the path to Eon
        Map<String, List<String>> blocked = new HashMap<>();
        blocked.computeIfAbsent("R", k -> new ArrayList<>()).add("Eoff");
        blocked.computeIfAbsent("Eoff", k -> new ArrayList<>()).add("R");
        blocked.computeIfAbsent("Eoff", k -> new ArrayList<>()).add("Eon");
        blocked.computeIfAbsent("Eon", k -> new ArrayList<>()).add("Eoff");
        assertTrue(!P2PRouting.hasActiveEndpoint("R", k -> blocked.getOrDefault(k, List.of()), endpoints::contains, active::contains));
        assertTrue(P2PRouting.hasActiveEndpoint("R2", n, endpoints::contains, active::contains));
        assertTrue(!P2PRouting.hasActiveEndpoint("R1missing", n, endpoints::contains, active::contains));

        // A relay that only has a redstone-off extract next to it
        Map<String, List<String>> lone = new HashMap<>();
        lone.computeIfAbsent("R", k -> new ArrayList<>()).add("EloneOff");
        lone.computeIfAbsent("EloneOff", k -> new ArrayList<>()).add("R");
        assertTrue(!P2PRouting.hasActiveEndpoint("R", k -> lone.getOrDefault(k, List.of()), endpoints::contains, active::contains));

        // R1 -- R2 -- Eother: R1 only connects to a Relay, so it is not in effect
        Map<String, List<String>> behind = new HashMap<>();
        behind.computeIfAbsent("R1", k -> new ArrayList<>()).add("R2");
        behind.computeIfAbsent("R2", k -> new ArrayList<>()).add("R1");
        behind.computeIfAbsent("R2", k -> new ArrayList<>()).add("Eother");
        behind.computeIfAbsent("Eother", k -> new ArrayList<>()).add("R2");
        assertTrue(!P2PRouting.hasActiveEndpoint("R1", k -> behind.getOrDefault(k, List.of()), endpoints::contains, active::contains));
        assertTrue(P2PRouting.hasActiveEndpoint("R2", k -> behind.getOrDefault(k, List.of()), endpoints::contains, active::contains));
    }


    @Test void lineReachIgnoresDetourThroughAnotherRelay() {
        // E -R1(dirt)- X and E -R2(stone)- X. Global reach still finds X either way,
        // but each RM line only counts routes that go through that RM.
        G g = new G().node("E", Role.EXTRACT).relay("R1", "dirt").relay("R2", "stone").node("X", Role.EXPORT)
                .link("E", "R1").link("R1", "X").link("E", "R2").link("R2", "X");
        assertEquals(Set.of("X"), g.reach("E", "dirt"));
        assertEquals(Set.of("X"), g.reach("E", "stone"));
        assertEquals(Set.of("X"), g.reachVia("E", "R1", "dirt"));
        assertTrue(g.reachVia("E", "R1", "stone").isEmpty());
        assertEquals(Set.of("X"), g.reachVia("E", "R2", "stone"));
        assertTrue(g.reachVia("E", "R2", "dirt").isEmpty());
        assertTrue(g.reachVia("E", "R1", "gold").isEmpty());
        assertTrue(g.reachVia("E", "R2", "gold").isEmpty());
    }

    @Test void blockingRelayStillBlocksItsOwnLineWhenADetourExists() {
        // E - R1(dirt) - X - R2(stone). X is on both lines. Dirt can reach X on R1's line;
        // R2's line must not use that detour to let dirt through.
        G g = new G().node("E", Role.EXTRACT).relay("R1", "dirt").relay("R2", "stone").node("X", Role.EXPORT)
                .link("E", "R1").link("R1", "X").link("X", "R2");
        assertEquals(Set.of("X"), g.reach("E", "dirt"));
        assertTrue(g.reach("E", "stone").isEmpty());
        assertEquals(Set.of("X"), g.reachVia("E", "R1", "dirt"));
        assertTrue(g.reachVia("E", "R2", "dirt").isEmpty());
        assertTrue(g.reachVia("E", "R1", "stone").isEmpty());
        assertTrue(g.reachVia("E", "R2", "stone").isEmpty());
    }

    @Test void lineReachStillAppliesOtherRelaysOnThePathToTheGovernor() {
        // E - R1(blocks dirt) - X - R2(allows dirt). The only way onto R2's line goes through
        // R1, so R2's line also cannot deliver dirt.
        G g = new G().node("E", Role.EXTRACT).relay("R1", "stone").relay("R2", "dirt").node("X", Role.EXPORT)
                .link("E", "R1").link("R1", "X").link("X", "R2");
        assertTrue(g.reach("E", "dirt").isEmpty());
        assertTrue(g.reachVia("E", "R2", "dirt").isEmpty());
        assertTrue(g.reachVia("E", "R1", "dirt").isEmpty());
    }

    @Test void lineReachViaSourceMatchesGlobal() {
        G g = new G().node("E", Role.EXTRACT).relay("R1", "dirt").relay("R2", "stone").node("X", Role.EXPORT)
                .link("E", "R1").link("R1", "X").link("E", "R2").link("R2", "X");
        assertEquals(g.reach("E", "dirt"), g.reachVia("E", "E", "dirt"));
        assertEquals(g.reach("E", "stone"), g.reachVia("E", "E", "stone"));
        assertEquals(g.reach("E", "gold"), g.reachVia("E", "E", "gold"));
    }

    @Test void twoExportersSharedAcrossTwoRelayLines() {
        // E - R1(dirt) - X1 - X2 and E - R2(stone) - X2. Both exporters sit on both lines
        // (reachable from each RM without passing another RM). Dirt may go to X1 and X2
        // on R1's line, but R2's line must not carry dirt just because X2 is also on it.
        G g = new G().node("E", Role.EXTRACT).relay("R1", "dirt").relay("R2", "stone")
                .node("X1", Role.EXPORT).node("X2", Role.EXPORT)
                .link("E", "R1").link("R1", "X1").link("X1", "X2").link("E", "R2").link("R2", "X2");
        assertEquals(Set.of("X1", "X2"), g.reachVia("E", "R1", "dirt"));
        assertTrue(g.reachVia("E", "R2", "dirt").isEmpty());
        assertEquals(Set.of("X1", "X2"), g.reachVia("E", "R2", "stone"));
        assertTrue(g.reachVia("E", "R1", "stone").isEmpty());
    }


    @Test void channelMismatchAlsoBlocksRoutingLinks() {
        // Same predicate as grey lasers and as buildComponent neighbour filtering:
        // both ends in effect with different channels → link must not be traversable.
        assertTrue(P2PRouting.channelMismatch(true, "AA", true, "BB"));
        assertTrue(!P2PRouting.channelMismatch(true, "AA", true, "AA"));
        // RM whose channel is not in effect does not block (matches grey-laser rule).
        assertTrue(!P2PRouting.channelMismatch(false, "AA", true, "BB"));
    }
}

