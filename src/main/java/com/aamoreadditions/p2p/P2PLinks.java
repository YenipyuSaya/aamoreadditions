package com.aamoreadditions.p2p;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleBiFunction;

/**
 * Pure (Minecraft-free) duplicate-link rule for direct Extract→Export laser links.
 *
 * <p>Extract relays that are connected to each other through a chain of Extract–Extract links
 * form one cluster. If more than one relay of a cluster is DIRECTLY linked to the same Export
 * relay, only the shortest of those links (straight-line distance between the two relays; a tie
 * goes to the lower coordinate order of the Extract relay) stays valid. The others carry no
 * items on the direct line (the lasers themselves look normal). The rule uses only topology
 * and roles, not distribution mode. Links that go through a Relay-mode relay are not part of
 * this rule; those are a separate transfer line. Two Extract relays that are NOT chained to
 * each other (only meeting at the same Export relay) never invalidate each other.
 */
public final class P2PLinks {
    public record Link<N>(N em, N om) {}

    private P2PLinks() {}

    public static <N> List<Link<N>> invalidDirectLinks(Collection<N> nodes,
                                                        Function<N, Iterable<N>> neighbours,
                                                        Predicate<N> isEM, Predicate<N> isOM,
                                                        ToDoubleBiFunction<N, N> distSqr,
                                                        Comparator<N> order) {
        // Clusters of Extract relays joined by Extract–Extract links.
        Map<N, N> parent = new HashMap<>();
        List<N> ems = new ArrayList<>();
        for (N n : nodes) if (isEM.test(n)) { ems.add(n); parent.put(n, n); }
        for (N a : ems) {
            for (N b : neighbours.apply(a)) {
                if (!isEM.test(b) || !parent.containsKey(b)) continue;
                N ra = find(parent, a), rb = find(parent, b);
                if (ra != rb) parent.put(ra, rb);
            }
        }
        List<Link<N>> invalid = new ArrayList<>();
        for (N om : nodes) {
            if (!isOM.test(om)) continue;
            Map<N, List<N>> byCluster = new HashMap<>();
            for (N em : neighbours.apply(om)) {
                if (isEM.test(em) && parent.containsKey(em)) byCluster.computeIfAbsent(find(parent, em), k -> new ArrayList<>()).add(em);
            }
            for (List<N> group : byCluster.values()) {
                if (group.size() < 2) continue;
                N best = null;
                for (N em : group) {
                    if (best == null) { best = em; continue; }
                    int c = Double.compare(distSqr.applyAsDouble(em, om), distSqr.applyAsDouble(best, om));
                    if (c < 0 || (c == 0 && order.compare(em, best) < 0)) best = em;
                }
                for (N em : group) if (em != best) invalid.add(new Link<>(em, om));
            }
        }
        return invalid;
    }

    /** True if the direct {@code em}→{@code om} link was marked invalid (farther duplicate). */
    public static <N> boolean isInvalid(N em, N om, Collection<Link<N>> invalid) {
        for (Link<N> l : invalid) if (l.em().equals(em) && l.om().equals(om)) return true;
        return false;
    }

    /**
     * Direct-line exporters for {@code em}: OMs in the extractor's section, minus those whose
     * direct link from this EM is a farther duplicate. An OM dropped here can still appear on
     * a Relay-mode line if it is reachable through an RM.
     */
    public static <N> List<N> directLineOms(Collection<N> section, Collection<N> exporters,
                                            N em, Collection<Link<N>> invalid) {
        List<N> oms = new ArrayList<>();
        for (N n : exporters) {
            if (!section.contains(n) || isInvalid(em, n, invalid)) continue;
            oms.add(n);
        }
        return oms;
    }

    private static <N> N find(Map<N, N> parent, N n) {
        N root = n;
        while (parent.get(root) != root) root = parent.get(root);
        while (parent.get(n) != root) { N next = parent.get(n); parent.put(n, root); n = next; }
        return root;
    }
}
