package com.aamoreadditions.p2p;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class P2PDistributionTest {
    @Test void buttonCycleOrderKeepsOrdinals() {
        // ordinals: 0 Priority, 1 Polling, 2 Force Polling, 3 Split, 4 Force Split, 5 Sync
        int cur = 0;
        List<Integer> seq = new ArrayList<>();
        for (int i = 0; i < 6; i++) { cur = P2PDistributionMode.cycle(cur, 1); seq.add(cur); }
        assertEquals(List.of(3, 4, 1, 2, 5, 0), seq);
        assertEquals(5, P2PDistributionMode.cycle(0, -1));
        assertEquals(4, P2PDistributionMode.cycle(1, -1));
    }

    @Test void effectiveFallsBackToPriority() {
        assertEquals(P2PDistributionMode.PRIORITY, P2PDistribution.effective(P2PDistributionMode.SPLIT, false, true));
        assertEquals(P2PDistributionMode.SPLIT, P2PDistribution.effective(P2PDistributionMode.SPLIT, true, false));
        assertEquals(P2PDistributionMode.PRIORITY, P2PDistribution.effective(P2PDistributionMode.SYNC_FORCE, true, false));
        assertEquals(P2PDistributionMode.SYNC_FORCE, P2PDistribution.effective(P2PDistributionMode.SYNC_FORCE, false, true));
    }

    @Test void pollingRegularSkipsAndForceWaits() {
        boolean[] can = {false, true, true};
        P2PDistribution.Poll r = P2PDistribution.poll(0, can, false);
        assertEquals(1, r.index());
        assertEquals(2, r.nextPointer());
        P2PDistribution.Poll f = P2PDistribution.poll(0, can, true);
        assertEquals(-1, f.index());
        assertEquals(0, f.nextPointer());
        P2PDistribution.Poll wrap = P2PDistribution.poll(2, new boolean[]{true, false, false}, false);
        assertEquals(0, wrap.index());
        assertEquals(1, wrap.nextPointer());
    }

    @Test void splitRegularRemainderNearestFirst() {
        // 7 items, 8 OMs with room: nearest 7 get 1
        int[] caps = new int[8];
        java.util.Arrays.fill(caps, 64);
        assertArrayEquals(new int[]{1, 1, 1, 1, 1, 1, 1, 0}, P2PDistribution.splitRegular(7, caps));
        // 10 among 3: 4,3,3
        assertArrayEquals(new int[]{4, 3, 3}, P2PDistribution.splitRegular(10, new int[]{64, 64, 64}));
    }

    @Test void splitRegularDoesNotRedistributeWhenAnOmCannotFit() {
        // 7 among 3 would be 3,2,2; nearest has room 1 → it gets 1, others keep 2, leftover stays in source
        assertArrayEquals(new int[]{1, 2, 2}, P2PDistribution.splitRegular(7, new int[]{1, 64, 64}));
        // a full OM still counts in N, so 10 among 3 is still 4,3,3 — the 4 is not given to the others
        assertArrayEquals(new int[]{0, 3, 3}, P2PDistribution.splitRegular(10, new int[]{0, 64, 64}));
        // 100 among 4, cap 32, one OM has room 10 → 25 each planned, that OM gets 10, others 25
        assertArrayEquals(new int[]{10, 25, 25, 25},
                P2PDistribution.splitRegular(P2PDistribution.splitTotal(100, 32, 4), new int[]{10, 64, 64, 64}));
    }

    @Test void splitForceMovesTheLargestEvenShareAndWaitsIfBlocked() {
        // 4 OMs, 101 items → 100 moved (25 each), 1 stays; already-even totals unchanged
        assertArrayEquals(new int[]{25, 25, 25, 25}, P2PDistribution.splitForce(101, new int[]{64, 64, 64, 64}));
        assertArrayEquals(new int[]{2, 2, 2}, P2PDistribution.splitForce(6, new int[]{5, 5, 5}));
        assertArrayEquals(new int[]{2, 2, 2}, P2PDistribution.splitForce(7, new int[]{64, 64, 64}));
        // fewer items than OMs → nothing evenly movable, wait
        assertNull(P2PDistribution.splitForce(3, new int[]{64, 64, 64, 64}));
        assertNull(P2PDistribution.splitForce(0, new int[]{64, 64}));
        // an OM cannot fit its (rounded-down) share → wait
        assertNull(P2PDistribution.splitForce(6, new int[]{5, 1, 5}));
        assertNull(P2PDistribution.splitForce(101, new int[]{64, 64, 20, 64}));
    }

    @Test void omOnTwoRelayLinesCountsForEachAndIsNotOwnedByOne() {
        // EM -- RM1 -- OM -- RM2 -- (and RM1 also has OA, RM2 also has OB)
        // The shared OM is in both RM sections, so both count it for in-effect, and both
        // lines list it. Direct line is empty here (EM only reaches OMs through RMs).
        Map<String, List<String>> adj = new HashMap<>();
        java.util.function.BiConsumer<String, String> link = (a, b) -> {
            adj.computeIfAbsent(a, k -> new ArrayList<>()).add(b);
            adj.computeIfAbsent(b, k -> new ArrayList<>()).add(a);
        };
        link.accept("EM", "RM1"); link.accept("RM1", "OM"); link.accept("RM1", "OA");
        link.accept("OM", "RM2"); link.accept("RM2", "OB"); link.accept("EM", "RM2");
        var rm = java.util.Set.of("RM1", "RM2"); java.util.function.Predicate<String> isRm = rm::contains;
        java.util.function.Function<String, Iterable<String>> nbrs = k -> adj.getOrDefault(k, List.of());
        List<String> s1 = P2PDistribution.section("RM1", nbrs, isRm, null);
        List<String> s2 = P2PDistribution.section("RM2", nbrs, isRm, null);
        assertTrue(s1.contains("OM") && s1.contains("OA"));
        assertTrue(s2.contains("OM") && s2.contains("OB"));
        // each RM has 2 OMs in its own section (shared OM counts for both) → polling/split can be in effect on both
        long oms1 = s1.stream().filter(n -> n.startsWith("O")).count();
        long oms2 = s2.stream().filter(n -> n.startsWith("O")).count();
        assertEquals(2, oms1);
        assertEquals(2, oms2);
        List<String> exporters = List.of("OM", "OA", "OB");
        List<String> line1 = P2PDistribution.relayLineOms("RM1", nbrs, isRm, exporters, "EM");
        List<String> line2 = P2PDistribution.relayLineOms("RM2", nbrs, isRm, exporters, "EM");
        assertEquals(Set.of("OM", "OA"), new HashSet<>(line1));
        assertEquals(Set.of("OM", "OB"), new HashSet<>(line2));
    }

    @Test void omOnDirectAndRelayPathAppearsOnBothLines() {
        // EM -- OM (direct) and EM -- RM -- OM (same OM). OM2 is only direct; OA is only through RM.
        // Activation: OM is in the EM section and the RM section, so it counts on both lines.
        Map<String, List<String>> adj = new HashMap<>();
        java.util.function.BiConsumer<String, String> link = (a, b) -> {
            adj.computeIfAbsent(a, k -> new ArrayList<>()).add(b);
            adj.computeIfAbsent(b, k -> new ArrayList<>()).add(a);
        };
        link.accept("EM", "OM"); link.accept("EM", "RM"); link.accept("RM", "OM");
        link.accept("EM", "OM2"); link.accept("RM", "OA");
        var rm = java.util.Set.of("RM"); java.util.function.Predicate<String> isRm = rm::contains;
        java.util.function.Function<String, Iterable<String>> nbrs = k -> adj.getOrDefault(k, List.of());
        List<String> emSec = P2PDistribution.section("EM", nbrs, isRm, null);
        List<String> rmSec = P2PDistribution.section("RM", nbrs, isRm, null);
        assertTrue(emSec.contains("OM") && emSec.contains("OM2"));
        assertFalse(emSec.contains("OA")); // OA is only through the RM, not on the direct line
        assertTrue(rmSec.contains("OM") && rmSec.contains("OA"));
        // OM counts toward both the EM's and the RM's polling/split activation
        long emOms = emSec.stream().filter(n -> n.startsWith("O")).count();
        long rmOms = rmSec.stream().filter(n -> n.startsWith("O")).count();
        assertTrue(emOms >= 2);
        assertTrue(rmOms >= 2);
        List<String> exporters = List.of("OM", "OM2", "OA");
        List<String> rmLine = P2PDistribution.relayLineOms("RM", nbrs, isRm, exporters, "EM");
        assertEquals(Set.of("OM", "OA"), new HashSet<>(rmLine));
        // OM2 has only a direct link (no path through RM that does not go back through EM)
        assertFalse(rmLine.contains("OM2"));
        // the direct line is the EM section's exporters
        assertEquals(Set.of("OM", "OM2"), new HashSet<>(exporters.stream().filter(emSec::contains).toList()));
    }

    @Test void wrapPointerStaysInRangeWhenOmListChanges() {
        assertEquals(0, P2PDistribution.wrapPointer(0, 4));
        assertEquals(3, P2PDistribution.wrapPointer(3, 4));
        // list shrinks: old index 4 of 5 OMs → 0 of 4; index 5 of 5 would have been next-after-last
        assertEquals(0, P2PDistribution.wrapPointer(4, 4));
        assertEquals(1, P2PDistribution.wrapPointer(5, 4));
        assertEquals(0, P2PDistribution.wrapPointer(0, 1));
        assertEquals(0, P2PDistribution.wrapPointer(99, 1));
        // missing / empty
        assertEquals(0, P2PDistribution.wrapPointer(0, 0));
        assertEquals(0, P2PDistribution.wrapPointer(3, 0));
        // negative wraps, not clamped to 0
        assertEquals(3, P2PDistribution.wrapPointer(-1, 4));
        assertEquals(0, P2PDistribution.wrapPointer(-4, 4));
    }

    @Test void sectionStopsAtRelayMode() {
        // EM - OM1 - RM - OM2 ; EM - RM2
        Map<String, List<String>> adj = new HashMap<>();
        java.util.function.BiConsumer<String, String> link = (a, b) -> {
            adj.computeIfAbsent(a, k -> new ArrayList<>()).add(b);
            adj.computeIfAbsent(b, k -> new ArrayList<>()).add(a);
        };
        link.accept("EM", "OM1"); link.accept("OM1", "RM"); link.accept("RM", "OM2"); link.accept("EM", "RM2");
        var rm = java.util.Set.of("RM", "RM2");
        List<String> borders = new ArrayList<>();
        List<String> sec = P2PDistribution.section("EM", k -> adj.getOrDefault(k, List.of()), rm::contains, borders::add);
        assertEquals(java.util.Set.of("EM", "OM1"), new java.util.HashSet<>(sec));
        assertEquals(java.util.Set.of("RM", "RM2"), new java.util.HashSet<>(borders));
        List<String> rmSec = P2PDistribution.section("RM", k -> adj.getOrDefault(k, List.of()), rm::contains, null);
        assertEquals(java.util.Set.of("EM", "OM1", "OM2"), new java.util.HashSet<>(rmSec));
    }

    @Test void syncOnlyCoversTransfersThroughTheSyncRelay() {
        // EM1's direct line has OM-A (Sync) and OM-B (no Sync): only OM-A waits for the group.
        List<String> oms = List.of("OM-A", "OM-B", "OM-C");
        P2PDistribution.SyncSplit<String> s = P2PDistribution.splitBySync(oms, n -> n.equals("OM-A"));
        assertEquals(List.of("OM-A"), s.sync());
        assertEquals(List.of("OM-B", "OM-C"), s.normal());
        // no Sync relay at all: everything is a normal line
        P2PDistribution.SyncSplit<String> none = P2PDistribution.splitBySync(oms, n -> false);
        assertTrue(none.sync().isEmpty());
        assertEquals(oms, none.normal());
    }

    @Test void splitTotalIsAvailableCappedByTransferCapTimesOmCount() {
        // 4 OMs, cap 32: 100 items → 100 (25 each); 1000 items → 128 (32 each)
        assertEquals(100, P2PDistribution.splitTotal(100, 32, 4));
        assertEquals(128, P2PDistribution.splitTotal(1000, 32, 4));
        int[] room = {32, 32, 32, 32};
        assertArrayEquals(new int[]{25, 25, 25, 25},
                P2PDistribution.splitRegular(P2PDistribution.splitTotal(100, 32, 4), room));
        assertArrayEquals(new int[]{32, 32, 32, 32},
                P2PDistribution.splitRegular(P2PDistribution.splitTotal(1000, 32, 4), room));
        // 0 = unlimited cap (via budget → MAX_VALUE)
        assertEquals(1000, P2PDistribution.splitTotal(1000, Integer.MAX_VALUE, 4));
        assertEquals(0, P2PDistribution.splitTotal(100, 32, 0));
        assertEquals(0, P2PDistribution.splitTotal(0, 32, 4));
        // no int overflow when cap × count is huge
        assertEquals(50, P2PDistribution.splitTotal(50, Integer.MAX_VALUE - 1, 4));
    }

    @Test void forcePollingWaitsWhenRoomIsBelowTheShipment() {
        // Regular: any free space is enough (send what fits). Force: room must hold the whole shipment.
        assertTrue(P2PDistribution.canAccept(20, 32, false));
        assertFalse(P2PDistribution.canAccept(20, 32, true));
        assertTrue(P2PDistribution.canAccept(32, 32, true));
        assertTrue(P2PDistribution.canAccept(10, 10, true));
        assertFalse(P2PDistribution.canAccept(0, 10, false));
        assertFalse(P2PDistribution.canAccept(0, 10, true));
    }

    @Test void priorityEachOmGetsUpToTheTransferCap() {
        // Same walk as the game: high→low priority, each OM min(remaining, cap, room), until the source runs out.
        int[] room = {100, 100, 100, 100};
        assertArrayEquals(new int[]{32, 32, 32, 32}, shares(200, 32, room));
        assertArrayEquals(new int[]{32, 18, 0, 0}, shares(50, 32, room));
        assertArrayEquals(new int[]{10, 0, 0, 0}, shares(10, 32, room));
        assertArrayEquals(new int[]{100, 50, 0, 0}, shares(150, Integer.MAX_VALUE, room));
        // first OM has only 20 room; later OMs still each get up to cap until the source runs out
        assertArrayEquals(new int[]{20, 32, 32}, shares(100, 32, new int[]{20, 80, 80}));
    }

    @Test void activationCountSkipsChannelMismatchedRelays() {
        record R(String name, String channel, boolean inEffect) {}
        List<R> section = List.of(
                new R("OM-a", "a", true),
                new R("OM-b", "b", true),
                new R("OM-A", "A", true),   // case-sensitive: not the same as "a"
                new R("OM-empty", "", true),
                new R("EM-a", "a", true),
                new R("EM-b", "b", true));
        java.util.function.Predicate<R> om = n -> n.name.startsWith("OM");
        java.util.function.Predicate<R> em = n -> n.name.startsWith("EM");
        java.util.function.Predicate<R> effect = R::inEffect;
        java.util.function.Function<R, String> ch = R::channel;

        // Governor (EM or RM) channel "a" in effect: only same-channel OMs/EMs count
        List<R> omsA = P2PDistribution.compatible(section, om, true, "a", effect, ch);
        List<R> emsA = P2PDistribution.compatible(section, em, true, "a", effect, ch);
        assertEquals(List.of("OM-a"), omsA.stream().map(R::name).toList());
        assertEquals(List.of("EM-a"), emsA.stream().map(R::name).toList());
        assertTrue(omsA.size() < 2); // two physical OMs, but only one can transfer → polling/split stays off
        assertTrue(emsA.size() < 2); // sync stays off

        // Two compatible OMs → polling/split can be in effect
        List<R> two = List.of(new R("OM1", "a", true), new R("OM2", "a", true), new R("OM3", "b", true));
        assertEquals(2, P2PDistribution.compatible(two, om, true, "a", effect, ch).size());

        // Empty matches only empty
        assertEquals(List.of("OM-empty"),
                P2PDistribution.compatible(section, om, true, "", effect, ch).stream().map(R::name).toList());
    }

    @Test void activationCountIgnoresChannelWhenGovernorNotInEffect() {
        // RM whose channel is not in effect: mismatch check is skipped (same as grey laser), all count
        record R(String name, String channel, boolean inEffect) {}
        List<R> section = List.of(new R("OM-a", "a", true), new R("OM-b", "b", true), new R("EM-a", "a", true), new R("EM-b", "b", true));
        assertEquals(2, P2PDistribution.compatible(section, n -> n.name.startsWith("OM"), false, "x", R::inEffect, R::channel).size());
        assertEquals(2, P2PDistribution.compatible(section, n -> n.name.startsWith("EM"), false, "x", R::inEffect, R::channel).size());
        // Candidate whose own channel is not in effect also still counts
        List<R> mixed = List.of(new R("OM-a", "a", true), new R("OM-quiet", "other", false));
        assertEquals(2, P2PDistribution.compatible(mixed, n -> true, true, "a", R::inEffect, R::channel).size());
    }

    private static int[] shares(int available, int cap, int[] capacity) {
        int[] share = new int[capacity.length];
        int left = available;
        for (int i = 0; i < capacity.length && left > 0; i++) {
            int n = (int) Math.min(left, Math.min((long) cap, capacity[i]));
            if (n > 0) { share[i] = n; left -= n; }
        }
        return share;
    }


    @Test void syncReadyCacheIsPerLineAndPerTick() {
        // One EM on a direct sync line and two RM sync lines: each line keeps its own answer.
        var cache = new P2PDistribution.SyncReadyCache();
        var direct = P2PDistribution.SyncLineId.directLine();
        var rm1 = P2PDistribution.SyncLineId.relayLine("RM1");
        var rm2 = P2PDistribution.SyncLineId.relayLine("RM2");

        cache.put(10L, direct, true);
        assertEquals(Boolean.TRUE, cache.get(10L, direct));
        // Same tick, other lines are not yet known — must not reuse the direct line's result.
        assertEquals(null, cache.get(10L, rm1));
        assertEquals(null, cache.get(10L, rm2));

        cache.put(10L, rm1, false);
        assertEquals(Boolean.FALSE, cache.get(10L, rm1));
        assertEquals(Boolean.TRUE, cache.get(10L, direct));
        assertEquals(null, cache.get(10L, rm2));

        // A new tick drops every previous answer.
        assertEquals(null, cache.get(11L, direct));
        assertEquals(null, cache.get(11L, rm1));
        cache.put(11L, rm2, true);
        assertEquals(Boolean.TRUE, cache.get(11L, rm2));
        assertEquals(null, cache.get(11L, direct));
        assertEquals(null, cache.get(11L, rm1));

        // Same governor id is the same line; a different governor is not.
        assertEquals(P2PDistribution.SyncLineId.relayLine("RM1"), P2PDistribution.SyncLineId.relayLine("RM1"));
        assertTrue(!P2PDistribution.SyncLineId.relayLine("RM1").equals(P2PDistribution.SyncLineId.relayLine("RM2")));
        assertTrue(!direct.equals(rm1));

        cache.clear();
        assertEquals(null, cache.get(11L, rm2));
    }


    @Test void syncLineKeepsSectionOmWhenDirectLinkWasPruned() {
        // Farther EM of a cluster: normal direct line drops OM, Sync line must still list it.
        List<String> sectionOms = List.of("OM-sync", "OM-normal");
        List<String> directOms = List.of("OM-normal"); // OM-sync pruned as farther duplicate
        var split = P2PDistribution.splitBySync(sectionOms, n -> n.equals("OM-sync"));
        assertEquals(List.of("OM-sync"), split.sync());
        assertEquals(List.of("OM-normal"), split.normal());
        List<String> normalKept = split.normal().stream().filter(directOms::contains).toList();
        assertEquals(List.of("OM-normal"), normalKept);
        // Sync OMs are NOT filtered by the pruned direct-link list:
        assertEquals(List.of("OM-sync"), split.sync());
        assertTrue(!directOms.contains("OM-sync"));
    }

    @Test void chainSingleOmSyncIsOnlyOnSyncLineNotAlsoNormal() {
        // EM chain + one OM with Sync: that OM must not also sit on the normal line (would 2×).
        List<String> sectionOms = List.of("OM");
        var split = P2PDistribution.splitBySync(sectionOms, n -> true);
        assertEquals(List.of("OM"), split.sync());
        assertTrue(split.normal().isEmpty());
        // Same OM must not be served twice via sync ∩ directOms on a normal line:
        List<String> directOms = List.of("OM");
        List<String> normalKept = split.normal().stream().filter(directOms::contains).toList();
        assertTrue(normalKept.isEmpty());
    }

    @Test void syncGroupClaimIsOncePerTickEvenAfterLineFlagWouldReset() {
        // Models EM-chain Sync: every EM invokes the group; only the first claim runs work.
        // A Line-object flag would be lost when lines are rebuilt; SyncTickSet on State is not.
        var firstClaim = new P2PDistribution.SyncTickSet();
        var lineId = P2PDistribution.SyncLineId.directLine();
        long now = 400L; // aligned extract-rate tick
        int runs = 0;
        // five EMs each "tick" and try to drive the sync group
        for (int em = 0; em < 5; em++) {
            // simulate ensureCache replacing Line objects (old Line.syncDoneTick gone)
            long orphanLineFlag = Long.MIN_VALUE;
            if (orphanLineFlag == now) continue; // old Line-based check would not skip after rebuild
            if (!firstClaim.claim(now, lineId)) continue;
            runs++; // transfer 5×extractAmount once
        }
        assertEquals(1, runs, "group must transfer once per tick, not once per EM (~2×+ over-delivery)");
        // same tick, another enter after a "rebuild" still blocked
        assertTrue(firstClaim.contains(now, lineId));
        assertTrue(!firstClaim.claim(now, lineId));
        // next extract-rate tick may run again
        assertTrue(firstClaim.claim(now + 20, lineId));
    }

    @Test void syncMemberRanPreventsDoublePullWhenGroupReenters() {
        // Each EM's own syncLineRan stops a second pull of the same sources in one tick.
        var member = new P2PDistribution.SyncTickSet();
        var id = P2PDistribution.SyncLineId.directLine();
        long now = 20L;
        int pulled = 0;
        int extractAmount = 4;
        // first group run
        if (member.claim(now, id)) pulled += extractAmount;
        // second group run (claim on first EM lost / re-entered)
        if (member.claim(now, id)) pulled += extractAmount;
        assertEquals(4, pulled, "one EM must not contribute 2×extractAmount in one sync tick");
    }

    @Test void eachOmKeepsItsOwnCapAcrossItemTypes() {
        // Cap 4. One OM, two types: that OM gets at most 4 total.
        var budgets = new P2PDistribution.OmLineBudgets();
        int cap = P2PRouting.budget(4);
        long now = 40L;
        var om1 = new P2PDistribution.OmTransferKey(true, null, "OM1");
        int typeA = Math.min(3, budgets.remaining(now, om1, cap));
        budgets.consume(now, om1, cap, typeA);
        int typeB = Math.min(4, budgets.remaining(now, om1, cap));
        budgets.consume(now, om1, cap, typeB);
        assertEquals(3, typeA);
        assertEquals(1, typeB);
        assertEquals(0, budgets.remaining(now, om1, cap));
    }

    @Test void twoOmsEachGetAFullCapInTheSameCycle() {
        // 1 EM, 2 OMs, 1 type, cap 4, both accept → 4+4.
        var budgets = new P2PDistribution.OmLineBudgets();
        int cap = P2PRouting.budget(4);
        long now = 40L;
        var om1 = new P2PDistribution.OmTransferKey(true, null, "OM1");
        var om2 = new P2PDistribution.OmTransferKey(true, null, "OM2");
        int a = Math.min(4, budgets.remaining(now, om1, cap));
        budgets.consume(now, om1, cap, a);
        int b = Math.min(4, budgets.remaining(now, om2, cap));
        budgets.consume(now, om2, cap, b);
        assertEquals(4, a);
        assertEquals(4, b);
        assertEquals(8, a + b);
    }

    @Test void twoOmsTwoTypesEachOmSharesItsOwnCap() {
        // Each OM up to 4 across types; the other OM still has its own 4.
        var budgets = new P2PDistribution.OmLineBudgets();
        int cap = P2PRouting.budget(4);
        long now = 80L;
        var om1 = new P2PDistribution.OmTransferKey(true, null, "OM1");
        var om2 = new P2PDistribution.OmTransferKey(true, null, "OM2");
        budgets.consume(now, om1, cap, 4); // type A filled OM1
        assertEquals(0, budgets.remaining(now, om1, cap));
        assertEquals(4, budgets.remaining(now, om2, cap)); // OM2 untouched
        budgets.consume(now, om2, cap, 3);
        assertEquals(1, budgets.remaining(now, om2, cap)); // type B can still use 1 of OM2
    }

    @Test void sameOmOnTwoLinesHasSeparateCaps() {
        // Lines are independent: direct line and an RM line each allow the cap to the same OM.
        var budgets = new P2PDistribution.OmLineBudgets();
        int cap = P2PRouting.budget(4);
        long now = 20L;
        var direct = new P2PDistribution.OmTransferKey(true, null, "OM");
        var rm = new P2PDistribution.OmTransferKey(false, "RM", "OM");
        budgets.consume(now, direct, cap, 4);
        assertEquals(0, budgets.remaining(now, direct, cap));
        assertEquals(4, budgets.remaining(now, rm, cap));
        // next cycle refreshes
        assertEquals(4, budgets.remaining(now + 20, direct, cap));
    }

    @Test void omLineBudgetZeroIsUnlimited() {
        var budgets = new P2PDistribution.OmLineBudgets();
        int cap = P2PRouting.budget(0);
        long now = 20L;
        var om = new P2PDistribution.OmTransferKey(true, null, "OM");
        budgets.consume(now, om, cap, 1000);
        assertEquals(Integer.MAX_VALUE, budgets.remaining(now, om, cap));
    }
}
