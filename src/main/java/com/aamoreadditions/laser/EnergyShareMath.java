package com.aamoreadditions.laser;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure energy-share math for laser relays.
 * Weighted even split: a receiver with weight W gets W shares and is delivered W times
 * (as W separate slots in the plan). Unused planned amounts are redistributed before any
 * real transfer. Integer-division remainders are never part of the plan (stay in the source).
 */
public final class EnergyShareMath {
    private EnergyShareMath() {}

    /** One planned delivery: receiver index in the weighted slot list, and FE to send. */
    public record Share(int slot, int amount) {}

    /**
     * Build weighted slots: receiver {@code i} appears {@code weights[i]} times.
     * Returns planned per-slot amounts that sum to {@code (total / slotCount) * slotCount}
     * after redistribution of simulated shortfalls.
     *
     * {@code canTake[slot]} = how much that weighted slot's receiver can accept right now
     * (same receiver may appear multiple times; each slot is planned independently then
     * capped by remaining room tracked outside when applying).
     *
     * Algorithm:
     * 1. amountPer = total / slotCount (remainder stays in source — not in the plan)
     * 2. First pass: each slot wants min(amountPer, canTake[slot])
     * 3. Unused = sum of (amountPer - taken) over slots that took less
     * 4. Redistribute unused round-robin to slots that still have room, until unused is 0
     *    or no slot can take more
     */
    public static List<Share> plan(int total, int[] weights, int[] canTakePerSlot) {
        List<Share> out = new ArrayList<>();
        if (total <= 0 || weights == null || canTakePerSlot == null) return out;
        int slots = canTakePerSlot.length;
        if (slots <= 0) return out;
        int amountPer = total / slots;
        if (amountPer <= 0) {
            // AA behaviour: if the equal split rounds to 0, try to send the whole total once.
            // With weights we still only plan what fits; remainder of total stays in source.
            amountPer = total;
        }
        int[] planned = new int[slots];
        int used = 0;
        for (int i = 0; i < slots; i++) {
            int take = Math.min(amountPer, Math.max(0, canTakePerSlot[i]));
            planned[i] = take;
            used += take;
        }
        int pool = Math.min(total, amountPer * slots) - used;
        if (amountPer == total && slots > 1) {
            // special path when amountPer was bumped to total: only first slot got a chance;
            // treat planned sum against total and redistribute leftover to other slots.
            pool = total - used;
        } else {
            pool = (amountPer * slots) - used;
        }
        boolean progress = true;
        while (pool > 0 && progress) {
            progress = false;
            for (int i = 0; i < slots && pool > 0; i++) {
                int room = Math.max(0, canTakePerSlot[i]) - planned[i];
                if (room <= 0) continue;
                int add = Math.min(room, pool);
                planned[i] += add;
                pool -= add;
                progress = true;
            }
        }
        for (int i = 0; i < slots; i++) {
            if (planned[i] > 0) out.add(new Share(i, planned[i]));
        }
        return out;
    }

    /** Expand receiver weights into a flat slot→receiverIndex map. */
    public static int[] expandSlots(int[] weights) {
        int n = 0;
        for (int w : weights) n += Math.max(0, w);
        int[] slots = new int[n];
        int p = 0;
        for (int i = 0; i < weights.length; i++) {
            for (int k = 0; k < Math.max(0, weights[i]); k++) slots[p++] = i;
        }
        return slots;
    }

    /** Total FE the plan will extract from the source (sum of share amounts). */
    public static int plannedTotal(List<Share> plan) {
        int s = 0;
        for (Share sh : plan) s += sh.amount();
        return s;
    }
    /** Coordinate priority: Y, then Z, then X, smaller first. Negative if a ranks before b. */
    public static int compareRank(int[] a, int[] b) {
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) return Integer.compare(a[i], b[i]);
        }
        return 0;
    }

    /**
     * Delivery plan for several relay bases touching one machine.
     * {@code plannedPerBase[i]} = FE planned for base i this transfer; {@code coords[i]} = {Y, Z, X} of that relay;
     * {@code room} = FE the machine can still accept.
     * If room covers the sum of planned inputs, each base keeps its planned amount.
     * Otherwise only the best-ranked base (smallest Y, then Z, then X) delivers, up to {@code room}
     * (never more than the planned sum, so other machines' planned energy is not taken); the rest stays in the source.
     */
    public static int[] allocateSharedMachine(int[] plannedPerBase, int[][] coords, int room) {
        int n = plannedPerBase.length;
        int[] out = new int[n];
        long sum = 0;
        for (int p : plannedPerBase) sum += Math.max(0, p);
        if (sum <= 0 || n == 0) return out;
        if (room >= sum) {
            for (int i = 0; i < n; i++) out[i] = Math.max(0, plannedPerBase[i]);
            return out;
        }
        if (room <= 0) return out;
        int best = 0;
        for (int i = 1; i < n; i++) {
            if (compareRank(coords[i], coords[best]) < 0) best = i;
        }
        out[best] = (int) Math.min(room, sum);
        return out;
    }
}
