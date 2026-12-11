package com.aamoreadditions.p2p;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class P2PExtractionTest {
    record S(String id, int count) {}

    static final P2PExtraction.Ops<S> OPS = new P2PExtraction.Ops<>() {
        @Override public int count(S s) { return s.count; }
        @Override public S copyWithCount(S s, int c) { return new S(s.id, c); }
    };

    /** Source slots; each extract call returns at most perCall items (like vanilla's max-stack cap). */
    static final class Src implements P2PExtraction.Source<S> {
        final S[] slots; final int perCall;
        Src(int perCall, S... slots) { this.slots = slots; this.perCall = perCall; }
        public int slots() { return slots.length; }
        public S get(int i) { return slots[i]; }
        public S extract(int i, int amount, boolean sim) {
            S s = slots[i]; if (s == null || s.count == 0) return null;
            int n = Math.min(Math.min(amount, perCall), s.count);
            if (!sim) slots[i] = s.count - n == 0 ? null : new S(s.id, s.count - n);
            return new S(s.id, n);
        }
        public S insertBack(int i, S st) {
            S s = slots[i];
            slots[i] = s == null ? st : new S(st.id, s.count + st.count);
            return null;
        }
    }

    /** Sink with a fixed capacity. */
    static final class Sink implements P2PExtraction.Sink<S> {
        int capacity; int received;
        Sink(int capacity) { this.capacity = capacity; }
        public S insert(S st, boolean sim) {
            int fit = Math.min(st.count, capacity - received);
            if (!sim) received += fit;
            return st.count - fit == 0 ? null : new S(st.id, st.count - fit);
        }
    }

    static int run(Src src, List<P2PExtraction.Sink<S>> sinks, int amount) {
        List<S> dropped = new ArrayList<>();
        int n = P2PExtraction.run(src, s -> sinks, P2PRouting.budget(amount), OPS, dropped::add);
        assertEquals(0, dropped.size());
        return n;
    }

    @Test void budgetSpansSlots() {
        Src src = new Src(64, new S("a", 3), null, new S("b", 10));
        Sink sink = new Sink(1000);
        assertEquals(8, run(src, List.of(sink), 8));
        assertEquals(null, src.slots[0]);
        assertEquals(5, src.slots[2].count());
    }

    @Test void bigSlotsAreNotCappedAt64() {
        // A mod slot holding 1000 items; handler gives 64 per call.
        Src src = new Src(64, new S("a", 1000));
        Sink sink = new Sink(5000);
        assertEquals(1000, run(src, List.of(sink), 0));
        Src src2 = new Src(4096, new S("a", 1000));
        assertEquals(300, run(src2, List.of(new Sink(5000)), 300));
    }

    @Test void onlyWhatFitsIsExtracted() {
        Src src = new Src(64, new S("a", 50));
        Sink sink = new Sink(7);
        assertEquals(7, run(src, List.of(sink), 0));
        assertEquals(43, src.slots[0].count());
    }

    @Test void nothingFitsMovesNothing() {
        Src src = new Src(64, new S("a", 50));
        assertEquals(0, run(src, List.of(new Sink(0)), 0));
        assertEquals(50, src.slots[0].count());
    }

    @Test void priorityOrderFillsFirstSinkFirst() {
        Src src = new Src(64, new S("a", 20));
        Sink hi = new Sink(15), lo = new Sink(100);
        assertEquals(20, run(src, List.of(hi, lo), 0));
        assertEquals(15, hi.received);
        assertEquals(5, lo.received);
    }

    @Test void noSinksMeansNoExtraction() {
        Src src = new Src(64, new S("a", 20));
        assertEquals(0, run(src, List.of(), 0));
        assertEquals(20, src.slots[0].count());
    }

    /** A sink that inserts back into the source container (exporter on the extractor's own container). */
    static final class SelfSink implements P2PExtraction.Sink<S> {
        final Src src; final int target; int calls;
        SelfSink(Src src, int target) { this.src = src; this.target = target; }
        public S insert(S st, boolean sim) {
            calls++;
            if (!sim) src.insertBack(target, st);
            return null;
        }
    }

    @Test void exporterOnOwnContainerParticipatesAndEachItemMovesOnce() {
        Src src = new Src(64, new S("a", 10), null);
        SelfSink self = new SelfSink(src, 0);          // straight back into the same slot
        assertEquals(10, run(src, List.of(self), 0));  // unlimited budget, but 10 items move once
        assertEquals(10, src.slots[0].count());
        assertEquals(2, self.calls);                   // one simulate + one real insert
    }

    @Test void ownContainerSinkSharesPriorityWithOthers() {
        Src src = new Src(64, new S("a", 10));
        Sink other = new Sink(4);
        SelfSink self = new SelfSink(src, 0);
        assertEquals(10, run(src, List.of(other, self), 0)); // 4 to the other, 6 back to the source
        assertEquals(4, other.received);
        assertEquals(10 - 4, src.slots[0].count());
    }

    /** Limits one transfer to {@code cap} items, like the game's per-OM QuotaSink. */
    static final class CapSink implements P2PExtraction.Sink<S> {
        final Sink inner; int cap;
        CapSink(Sink inner, int cap) { this.inner = inner; this.cap = cap; }
        public S insert(S st, boolean sim) {
            if (cap <= 0) return st;
            int n = Math.min(st.count, cap);
            S rem = inner.insert(new S(st.id, n), sim);
            int accepted = n - (rem == null ? 0 : rem.count);
            if (!sim) cap -= accepted;
            int leftover = st.count - accepted;
            return leftover == 0 ? null : new S(st.id, leftover);
        }
    }

    @Test void eachOmGetsItsOwnTransferCapInOneCycle() {
        // 4 OMs, cap 32, 200 items in the source → 4 transfers of 32 in the same run
        Src src = new Src(64, new S("a", 200));
        List<Sink> oms = List.of(new Sink(1000), new Sink(1000), new Sink(1000), new Sink(1000));
        List<P2PExtraction.Sink<S>> sinks = List.of(
                new CapSink(oms.get(0), 32), new CapSink(oms.get(1), 32),
                new CapSink(oms.get(2), 32), new CapSink(oms.get(3), 32));
        assertEquals(128, run(src, sinks, 0));
        for (Sink s : oms) assertEquals(32, s.received);
        assertEquals(72, src.slots[0].count());
    }

    @Test void priorityStopsWhenTheSourceRunsOut() {
        Src src = new Src(64, new S("a", 50));
        Sink a = new Sink(1000), b = new Sink(1000), c = new Sink(1000);
        assertEquals(50, run(src, List.of(new CapSink(a, 32), new CapSink(b, 32), new CapSink(c, 32)), 0));
        assertEquals(32, a.received);
        assertEquals(18, b.received);
        assertEquals(0, c.received);
        assertEquals(null, src.slots[0]);
    }

    @Test void oncePerCycleSlotMoveCapStillHoldsWithPerOmCaps() {
        // Items put back into the source must not be moved again in the same run, even with fresh per-OM caps.
        Src src = new Src(64, new S("a", 10), null);
        SelfSink self = new SelfSink(src, 0);
        Sink other = new Sink(1000);
        // First OM is the source itself (takes its cap of 10 and puts them back); second must not re-take them.
        assertEquals(10, run(src, List.of(self, new CapSink(other, 32)), 0));
        assertEquals(10, src.slots[0].count());
        assertEquals(0, other.received);
    }

    @Test void twoItemTypesShareOneCycleBudget() {
        // EM cap 4, chest has two item types: at most 4 items total that cycle, not 4+4.
        Src src = new Src(64, new S("a", 10), new S("b", 10));
        Sink sink = new Sink(1000);
        assertEquals(4, run(src, List.of(sink), 4));
        int leftA = src.slots[0] == null ? 0 : src.slots[0].count();
        int leftB = src.slots[1] == null ? 0 : src.slots[1].count();
        assertEquals(16, leftA + leftB);
    }
}
