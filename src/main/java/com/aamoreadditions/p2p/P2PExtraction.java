package com.aamoreadditions.p2p;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Pure (Minecraft-free) extraction loop: simulate first, then move only what was simulated.
 * There is no buffer. Slot sizes are never assumed: every amount comes from the source's
 * simulated extraction and the sink's simulated insertion, so mods with larger stacks or
 * slot limits work. A slot is extracted from repeatedly (handlers such as vanilla's cap one
 * call at the item's max stack size) until the budget is used, the slot is empty, or nothing
 * more fits.
 */
public final class P2PExtraction {
    /** Item stack operations. */
    public interface Ops<T> {
        int count(T stack);
        T copyWithCount(T stack, int count);
        default boolean isEmpty(T stack) { return stack == null || count(stack) <= 0; }
    }

    /** Mirrors IItemHandler. */
    public interface Source<T> {
        int slots();
        T get(int slot);
        T extract(int slot, int amount, boolean simulate);
        /** Put a stack back into this source; returns what did not fit. */
        T insertBack(int slot, T stack);
    }

    /** Mirrors ItemHandlerHelper.insertItem on one destination container. */
    public interface Sink<T> {
        /** Returns the remainder that does not fit. */
        T insert(T stack, boolean simulate);
    }

    /** Max inner-loop iterations per slot (safety against handlers that misreport). */
    static final int MAX_STEPS_PER_SLOT = 256;

    private P2PExtraction() {}

    /**
     * Move up to {@code budget} items from {@code source} into the sinks returned by
     * {@code sinksFor} (already filtered and in priority order; empty = item not allowed).
     * Items that a sink refused after a successful simulation are offered to the other sinks,
     * then put back into the source, and only as a last resort passed to {@code overflow}
     * (never deleted). Returns the number of items delivered.
     */
    public static <T> int run(Source<T> source, Function<T, List<Sink<T>>> sinksFor, int budget,
                              Ops<T> ops, Consumer<T> overflow) {
        int delivered = 0;
        for (int slot = 0; slot < source.slots() && budget > 0; slot++) {
            T present = source.get(slot);
            if (ops.isEmpty(present)) continue;
            List<Sink<T>> sinks = sinksFor.apply(present);
            if (sinks == null || sinks.isEmpty()) continue;
            // Each item in the slot moves at most once per cycle, even when a sink is the
            // source container itself (items returned to the same container are not re-moved).
            int slotLeft = ops.count(present);
            for (int step = 0; step < MAX_STEPS_PER_SLOT && budget > 0 && slotLeft > 0; step++) {
                int movedThisStep = 0;
                for (Sink<T> sink : sinks) {
                    if (budget <= 0 || slotLeft <= 0) break;
                    T probe = source.extract(slot, Math.min(budget, slotLeft), true);
                    if (ops.isEmpty(probe)) break;
                    T rem = sink.insert(probe, true);
                    int accept = ops.count(probe) - (ops.isEmpty(rem) ? 0 : ops.count(rem));
                    if (accept <= 0) continue;
                    T taken = source.extract(slot, accept, false);
                    if (ops.isEmpty(taken)) break;
                    T left = sink.insert(taken, false);
                    int leftCount = ops.isEmpty(left) ? 0 : ops.count(left);
                    if (leftCount > 0) {
                        for (Sink<T> other : sinks) {
                            if (other == sink || ops.isEmpty(left)) continue;
                            left = other.insert(left, false);
                        }
                        // Whatever no sink took is not delivered: back to the source, else overflow.
                        leftCount = ops.isEmpty(left) ? 0 : ops.count(left);
                        if (!ops.isEmpty(left)) left = source.insertBack(slot, left);
                        if (!ops.isEmpty(left)) overflow.accept(left);
                    }
                    int moved = ops.count(taken) - leftCount;
                    if (moved > 0) {
                        delivered += moved;
                        budget -= moved;
                        slotLeft -= moved;
                        movedThisStep += moved;
                    }
                }
                if (movedThisStep <= 0) break;
                if (ops.isEmpty(source.get(slot))) break;
            }
        }
        return delivered;
    }
}
