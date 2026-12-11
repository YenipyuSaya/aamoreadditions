package com.aamoreadditions.p2p;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Pure (Minecraft-free) distribution-mode logic: which modes are in effect, the transfer
 * "lines" of an extractor, and the polling / split arithmetic.
 */
public final class P2PDistribution {
    private P2PDistribution() {}

    /**
     * Nodes of one endpoint section: {@code start} plus every relay reachable without passing
     * through a Relay-mode relay. {@code start} may itself be Relay-mode (then only its
     * endpoint neighbours are expanded). All nodes are participating (P2P on, redstone-active).
     */
    public static <N> List<N> section(N start, Function<N, Iterable<N>> neighbours,
                                      Predicate<N> isRelayMode, java.util.function.Consumer<N> relayNeighbours) {
        List<N> out = new ArrayList<>();
        java.util.Set<N> seen = new java.util.HashSet<>();
        ArrayDeque<N> q = new ArrayDeque<>();
        seen.add(start);
        if (!isRelayMode.test(start)) {
            out.add(start);
            q.add(start);
        } else {
            for (N v : neighbours.apply(start)) {
                if (!seen.add(v)) continue;
                if (isRelayMode.test(v)) { if (relayNeighbours != null) relayNeighbours.accept(v); continue; }
                out.add(v);
                q.add(v);
            }
        }
        while (!q.isEmpty()) {
            N u = q.poll();
            for (N v : neighbours.apply(u)) {
                if (!seen.add(v)) continue;
                if (isRelayMode.test(v)) { if (relayNeighbours != null) relayNeighbours.accept(v); continue; }
                out.add(v);
                q.add(v);
            }
        }
        return out;
    }

    /** OMs of one line split by whether their transfers go through a Sync relay. */
    public record SyncSplit<N>(List<N> sync, List<N> normal) {}

    /**
     * Exporters on one Relay-mode line of {@code extractor}: OMs reachable from {@code rm}
     * without passing through another RM or back through {@code extractor}. An OM that also
     * has a direct link to the extractor is still included when there is a distinct path
     * through this RM; the two lines are independent and each uses its own mode and cap.
     * An OM reachable through several RMs appears on each of those lines (no exclusive owner).
     */
    public static <N> List<N> relayLineOms(N rm, Function<N, Iterable<N>> neighbours,
                                           Predicate<N> isRelayMode, Collection<N> exporters, N extractor) {
        java.util.Set<N> seen = new java.util.HashSet<>();
        ArrayDeque<N> q = new ArrayDeque<>();
        seen.add(rm);
        if (extractor != null) seen.add(extractor);
        q.add(rm);
        while (!q.isEmpty()) {
            N u = q.poll();
            for (N v : neighbours.apply(u)) {
                if (!seen.add(v) || isRelayMode.test(v)) continue;
                q.add(v);
            }
        }
        List<N> oms = new ArrayList<>();
        for (N n : exporters) if (seen.contains(n)) oms.add(n);
        return oms;
    }

    /**
     * Wrap a stored polling pointer into {@code [0, omCount)}. An empty list, or a missing
     * pointer treated as 0, yields 0. Out-of-range and negative values wrap (not clamp to the end).
     */
    public static int wrapPointer(int stored, int omCount) {
        if (omCount <= 0) return 0;
        return Math.floorMod(stored, omCount);
    }

    /**
     * Members of {@code nodes} that pass {@code include} and can actually transfer with the
     * governor: channel-mismatched relays (same rule as the grey laser) are left out. A relay
     * whose channel is not in effect is ignored for the mismatch check and still counts.
     */
    public static <N> List<N> compatible(Iterable<N> nodes, Predicate<N> include,
                                         boolean govInEffect, String govChannel,
                                         Predicate<N> inEffect, Function<N, String> channel) {
        List<N> out = new ArrayList<>();
        for (N n : nodes) {
            if (!include.test(n)) continue;
            if (P2PRouting.channelMismatch(govInEffect, govChannel, inEffect.test(n), channel.apply(n))) continue;
            out.add(n);
        }
        return out;
    }

    /**
     * Sync only covers the transfers that go through the sync relay: OMs for which
     * {@code syncGoverned} is true wait for the sync group; every other OM of the same line is
     * served on the extractor's own interval as normal.
     */
    public static <N> SyncSplit<N> splitBySync(List<N> oms, Predicate<N> syncGoverned) {
        List<N> sync = new ArrayList<>(), normal = new ArrayList<>();
        for (N n : oms) (syncGoverned.test(n) ? sync : normal).add(n);
        return new SyncSplit<>(sync, normal);
    }

    /**
     * Selected mode actually used by a governing relay: Priority when the selection is not in
     * effect. {@code pollingSplitOk} / {@code syncOk} are the relay's in-effect flags.
     */
    public static P2PDistributionMode effective(P2PDistributionMode selected, boolean pollingSplitOk, boolean syncOk) {
        if (selected.isPollingOrSplit()) return pollingSplitOk ? selected : P2PDistributionMode.PRIORITY;
        if (selected == P2PDistributionMode.SYNC_FORCE) return syncOk ? selected : P2PDistributionMode.PRIORITY;
        return P2PDistributionMode.PRIORITY;
    }

    /** Result of planning one polling step. {@code index} = -1: nothing delivered. */
    public record Poll(int index, int nextPointer) {}

    /**
     * Polling: deliver to one OM per cycle. {@code canAccept[i]}: OM i can take at least one item
     * of this shipment, in priority order.
     * Regular: from the pointer, skip OMs that cannot accept; deliver to the first that can;
     * next pointer = the one after it. Force: only the pointer's OM; if it cannot accept, deliver
     * nothing and keep the pointer.
     */
    public static Poll poll(int pointer, boolean[] canAccept, boolean force) {
        int n = canAccept.length;
        if (n == 0) return new Poll(-1, 0);
        int p = Math.floorMod(pointer, n);
        if (force) return canAccept[p] ? new Poll(p, (p + 1) % n) : new Poll(-1, p);
        for (int k = 0; k < n; k++) {
            int i = (p + k) % n;
            if (canAccept[i]) return new Poll(i, (i + 1) % n);
        }
        return new Poll(-1, p);
    }

    /**
     * Items to split this cycle: {@code min(available in source, cap × number of OMs)}.
     * {@code cap} is the per-transfer cap ({@link P2PRouting#budget}); {@link Integer#MAX_VALUE}
     * means unlimited. Each OM still receives at most {@code cap} after the equal split.
     */
    public static int splitTotal(int available, int cap, int omCount) {
        if (available <= 0 || omCount <= 0) return 0;
        if (cap == Integer.MAX_VALUE) return available;
        long max = (long) cap * (long) omCount;
        return max >= available ? available : (int) max;
    }

    /**
     * Whether this OM can take the polling shipment. Regular: any free space is enough
     * (send what fits). Force: free space must be at least the amount to move, otherwise wait.
     */
    public static boolean canAccept(int room, int shipment, boolean force) {
        return force ? room >= shipment : room > 0;
    }

    /**
     * Regular split shares for {@code total} items among {@code n = capacity.length} OMs, given
     * in nearest-first order. The shares are fixed up front from that count:
     * {@code total / n} each, remainder to the nearest OMs. An OM that cannot fit its full share
     * receives only what fits; the shortfall stays in the source and is not given to other OMs.
     * A full (zero-capacity) OM still counts in {@code n} and does not raise the others' shares.
     */
    public static int[] splitRegular(int total, int[] capacity) {
        int n = capacity.length;
        int[] share = new int[n];
        if (n == 0 || total <= 0) return share;
        int base = total / n;
        int rem = total % n;
        for (int i = 0; i < n; i++) {
            int want = base + (i < rem ? 1 : 0);
            int room = Math.max(0, capacity[i]);
            share[i] = Math.min(want, room);
        }
        return share;
    }

    /**
     * Force split shares: equal among all {@code n} targeted OMs. If {@code total} is not
     * divisible by n, only the largest multiple of n is moved ({@code each = total / n});
     * the leftover stays in the source for a later cycle. Returns {@code null} (wait) if
     * that multiple is 0 (fewer items than OMs) or some OM cannot take its share.
     */
    public static int[] splitForce(int total, int[] capacity) {
        int n = capacity.length;
        if (n == 0 || total <= 0) return null;
        int each = total / n;
        if (each <= 0) return null;
        for (int c : capacity) if (c < each) return null;
        int[] share = new int[n];
        java.util.Arrays.fill(share, each);
        return share;
    }

    /**
     * Identity of one sync line of an extractor: the extractor's direct sync line, or the
     * sync line of one Relay-mode relay. Two ids are equal when they describe the same line.
     */
    public record SyncLineId(boolean direct, Object governor) {
        public static SyncLineId directLine() { return new SyncLineId(true, null); }
        public static SyncLineId relayLine(Object governor) { return new SyncLineId(false, governor); }
    }

    /**
     * Per-extractor cache of "is this EM ready to move at least one item on this sync line
     * this tick". Each sync line has its own result; a second line evaluated on the same
     * tick must not reuse the first line's answer.
     */
    public static final class SyncReadyCache {
        private long tick = Long.MIN_VALUE;
        private final Map<SyncLineId, Boolean> values = new HashMap<>();

        /** Cached readiness, or {@code null} if this line has not been evaluated on {@code now}. */
        public Boolean get(long now, SyncLineId id) {
            if (id == null || tick != now) return null;
            return values.get(id);
        }

        public void put(long now, SyncLineId id, boolean ready) {
            if (id == null) return;
            if (tick != now) {
                values.clear();
                tick = now;
            }
            values.put(id, ready);
        }

        public void clear() {
            values.clear();
            tick = Long.MIN_VALUE;
        }
    }

    /**
     * Per-owner set of sync-line ids that have already claimed (or finished) work on a given
     * game tick. Survives line-list rebuilds: unlike a flag on a {@code Line} object, this is
     * not replaced when an extractor's cache is rebuilt mid-tick.
     */
    public static final class SyncTickSet {
        private long tick = Long.MIN_VALUE;
        private final java.util.Set<SyncLineId> ids = new java.util.HashSet<>();

        /** True if {@code id} was already recorded on {@code now}. */
        public boolean contains(long now, SyncLineId id) {
            return id != null && tick == now && ids.contains(id);
        }

        /**
         * Record {@code id} on {@code now}. Returns true if this was the first claim for that
         * id on this tick (caller should run the group); false if it was already claimed.
         */
        public boolean claim(long now, SyncLineId id) {
            if (id == null) return false;
            if (tick != now) {
                ids.clear();
                tick = now;
            }
            return ids.add(id);
        }

        public void clear() {
            ids.clear();
            tick = Long.MIN_VALUE;
        }
    }

    /**
     * Identity of one EM→OM transfer on one line. Lines are independent, so the same OM on two
     * lines (direct and through a Relay-mode relay, or two Relay-mode relays) has a separate
     * budget on each line. The key uses stable positions, not {@code Line} objects, so it
     * survives a line-cache rebuild in the same tick.
     */
    public record OmTransferKey(boolean direct, Object lineGovernor, Object om) {}

    /**
     * Per-EM extract-amount budgets for one cycle (one due game tick), one budget per
     * {@link OmTransferKey}. The GUI extract amount is the maximum number of items in one
     * transfer to one OM on one line: each OM on each line may receive up to that amount, and
     * all item types sent to that OM on that line share the one budget (0 = unlimited,
     * {@link Integer#MAX_VALUE}). Keyed by game tick, so it is fresh on the next cycle.
     */
    public static final class OmLineBudgets {
        private long tick = Long.MIN_VALUE;
        private final Map<OmTransferKey, Integer> left = new HashMap<>();

        /** Items still allowed to this OM on this line on {@code now}. */
        public int remaining(long now, OmTransferKey key, int cap) {
            if (tick != now) {
                left.clear();
                tick = now;
            }
            Integer v = left.get(key);
            return v != null ? v : Math.max(0, cap);
        }

        /** Record {@code delivered} items sent to this OM on this line on {@code now}. */
        public void consume(long now, OmTransferKey key, int cap, int delivered) {
            int cur = remaining(now, key, cap);
            if (delivered <= 0 || cur == Integer.MAX_VALUE) return;
            left.put(key, (int) Math.max(0L, (long) cur - delivered));
        }
    }
}
