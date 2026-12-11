package com.aamoreadditions.p2p;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Pure (Minecraft-free) path model for P2P item routing. Nodes are the participating P2P
 * relays (P2P on, redstone-active, loaded); edges are their laser connections.
 *
 * <p><b>Filter model.</b> An item may travel from extractor {@code E} to exporter {@code X} if
 * there is at least one route E → … → X on which every <i>applicable</i> Relay-mode filter lets
 * the item through. A Relay-mode relay R on the route is applicable exactly when, on that
 * route, R is directly next to an Extract or Export relay (the node just before R or just
 * after R is Extract/Export). So R filters items entering or leaving the Extract/Export
 * "section" it borders; a Relay-mode relay with only Relay-mode neighbours on the route has
 * no effect. Extract/Export relays in the middle of a route are pass-through and do not apply
 * their own filters (those only govern their own container; the caller checks E's and X's own
 * filters).
 *
 * <p>Implemented as a BFS over states (node, "previous node was Extract/Export"). Visiting a
 * node twice can only add checks, never remove them, so a walk that passes always shortens
 * to a simple route that passes: the search is exact.
 */
public final class P2PRouting {
    public enum Role { RELAY, EXTRACT, EXPORT }

    public interface Graph<N> {
        Role role(N node);
        Iterable<N> neighbours(N node);
    }

    private P2PRouting() {}

    private static boolean isEndpoint(Role r) {
        return r == Role.EXTRACT || r == Role.EXPORT;
    }

    /**
     * Export nodes (other than {@code source}) that the item can reach from {@code source}
     * along any passing route. {@code relayPasses} tests a Relay-mode node's filter for this
     * item (called at most once per node). Iteration order follows discovery order (callers sort).
     */
    public static <N> Set<N> reachableExporters(Graph<N> graph, N source, Predicate<N> relayPasses) {
        return reachableExportersVia(graph, source, source, relayPasses);
    }

    /**
     * Export nodes the item can reach from {@code source} along passing routes that visit
     * {@code via} (the line's governor: the extractor itself on a direct line, or that
     * line's Relay-mode relay). Routes that never visit {@code via} do not count, even if
     * they would reach the same exporter another way. Filters and channel checks on a
     * route that does visit {@code via} still apply, including other applicable Relay-mode
     * relays on that route. When {@code via} equals {@code source}, this is identical to
     * {@link #reachableExporters}.
     */
    public static <N> Set<N> reachableExportersVia(Graph<N> graph, N source, N via, Predicate<N> relayPasses) {
        Map<N, Boolean> passCache = new HashMap<>();
        Map<N, boolean[]> visited = new HashMap<>();
        Set<N> result = new LinkedHashSet<>();
        ArrayDeque<Walk<N>> queue = new ArrayDeque<>();
        boolean startVia = source.equals(via);
        visited.computeIfAbsent(source, k -> new boolean[4])[startVia ? 2 : 0] = true;
        queue.add(new Walk<>(source, false, startVia));
        while (!queue.isEmpty()) {
            Walk<N> state = queue.poll();
            N u = state.node;
            boolean viaNow = state.via || u.equals(via);
            Role ru = graph.role(u);
            boolean nextFlag = isEndpoint(ru);
            for (N v : graph.neighbours(u)) {
                Role rv = graph.role(v);
                if (ru == Role.RELAY && (state.prevEndpoint || isEndpoint(rv))
                        && !passCache.computeIfAbsent(u, relayPasses::test)) continue;
                boolean nextVia = viaNow || v.equals(via);
                if (rv == Role.EXPORT && !v.equals(source) && nextVia) result.add(v);
                boolean[] seen = visited.computeIfAbsent(v, k -> new boolean[4]);
                int idx = (nextFlag ? 1 : 0) | (nextVia ? 2 : 0);
                if (seen[idx]) continue;
                seen[idx] = true;
                queue.add(new Walk<>(v, nextFlag, nextVia));
            }
        }
        return result;
    }

    private record Walk<N>(N node, boolean prevEndpoint, boolean via) {}

    /** Smart sleep length; intervals at or above this never sleep. */
    public static final int SLEEP_TICKS = 20;

    /** An extractor runs on aligned ticks: every {@code interval} ticks of game time. */
    public static boolean isDue(long gameTime, int interval) {
        return gameTime % Math.max(1, interval) == 0;
    }

    /** Game time before which an extractor stays asleep after a cycle (0 = not asleep). */
    public static long sleepUntil(long now, int interval, int delivered) {
        return delivered == 0 && interval < SLEEP_TICKS ? now + SLEEP_TICKS : 0;
    }

    /** Exporter order: higher priority first, then nearer (straight-line), then {@code tie}. */
    public static <N> java.util.Comparator<N> exporterOrder(java.util.function.ToIntFunction<N> priority,
                                                             java.util.function.ToDoubleFunction<N> distSqr,
                                                             java.util.Comparator<N> tie) {
        return java.util.Comparator.<N>comparingInt(n -> -priority.applyAsInt(n))
                .thenComparingDouble(distSqr).thenComparing(tie);
    }

    /**
     * A Relay-mode relay's filter and channel are in effect if there is at least one
     * active (redstone-on) Extract/Export relay connected to it directly, or through a
     * consecutive chain of active Extract/Export relays. Relay-mode, non-P2P, and
     * redstone-off Extract/Export relays all break the chain and are not walked.
     * {@code start} is not tested.
     */
    public static <N> boolean hasActiveEndpoint(N start,
                                                java.util.function.Function<N, Iterable<N>> neighbours,
                                                java.util.function.Predicate<N> isExtractOrExport,
                                                java.util.function.Predicate<N> isActive) {
        java.util.Set<N> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<N> queue = new java.util.ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            N u = queue.poll();
            for (N v : neighbours.apply(u)) {
                if (!seen.add(v) || !isExtractOrExport.test(v) || !isActive.test(v)) continue;
                return true;   // redstone-off Extract/Export is not enqueued: it breaks the chain
            }
        }
        return false;
    }

    /**
     * Channel-mismatch grey laser: both ends must have their channel in effect.
     * A Relay-mode relay whose channel is not in effect is skipped (its lasers do not go grey
     * because of a channel difference). Comparison is exact and case-sensitive; empty matches
     * only empty. {@code null} is treated as empty.
     */
    public static boolean channelMismatch(boolean aInEffect, String aChannel, boolean bInEffect, String bChannel) {
        if (!aInEffect || !bInEffect) return false;
        String a = aChannel == null ? "" : aChannel;
        String b = bChannel == null ? "" : bChannel;
        return !a.equals(b);
    }

    /**
     * Per-transfer cap to one Export relay on one line: 0 (or less) = unlimited. Each OM on
     * each line gets this cap; all item types of that EM→OM transfer share it
     * (see {@link P2PDistribution.OmLineBudgets}).
     */
    public static int budget(int extractAmount) {
        return extractAmount <= 0 ? Integer.MAX_VALUE : extractAmount;
    }
}
