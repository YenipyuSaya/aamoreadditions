package com.aamoreadditions.crusher;

import com.aamoreadditions.recipe.OutputChoices;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure (Minecraft-free) 4-slot Crusher output fitting, insertion, and multi-row OutputChoices logic.
 */
public final class CrusherOutputLogic {
    private CrusherOutputLogic() {}

    /** Mutable snapshot of one output slot (itemKey == null when empty). */
    public static final class SlotState {
        public String itemKey;
        public int count;
        public int maxStack;

        public SlotState(String itemKey, int count, int maxStack) {
            this.itemKey = (itemKey == null || count <= 0) ? null : itemKey;
            this.count = (this.itemKey == null) ? 0 : count;
            this.maxStack = maxStack <= 0 ? 64 : maxStack;
        }

        public SlotState copy() { return new SlotState(itemKey, count, maxStack); }
        public boolean isEmpty() { return itemKey == null || count <= 0; }
    }

    /** One planned output entry to check or insert. */
    public record OutputEntry(String itemKey, int count, int maxStack, float chance) {}

    /**
     * Worst-case fit check: simulates inserting every output with count > 0 and chance > 0
     * into the lane's output slots (merge into matching stacks first, then empty slots).
     * Ensures no item is ever voided even if every probabilistic output succeeds.
     */
    public static boolean canFitAll(List<SlotState> slots, List<OutputEntry> outputs) {
        if (slots == null || slots.isEmpty() || outputs == null || outputs.isEmpty()) return false;
        List<SlotState> sim = new ArrayList<>(slots.size());
        for (SlotState s : slots) sim.add(s.copy());

        boolean anyPositive = false;
        for (OutputEntry out : outputs) {
            if (out == null || out.itemKey() == null || out.count() <= 0 || out.chance() <= 0f) continue;
            anyPositive = true;
            if (!insertOne(sim, out.itemKey(), out.count(), out.maxStack())) return false;
        }
        return anyPositive;
    }

    /**
     * Inserts a single stack into {@code slots} (mutating in-place): merges into existing matching stacks first,
     * then spills into empty slots. Returns true if the entire count fit.
     */
    public static boolean insertOne(List<SlotState> slots, String itemKey, int count, int maxStack) {
        if (itemKey == null || count <= 0) return true;
        int limit = maxStack <= 0 ? 64 : maxStack;
        int rem = count;
        for (SlotState s : slots) {
            if (rem <= 0) break;
            if (!s.isEmpty() && itemKey.equals(s.itemKey)) {
                int cap = Math.min(limit, s.maxStack);
                int room = cap - s.count;
                if (room > 0) {
                    int add = Math.min(rem, room);
                    s.count += add;
                    rem -= add;
                }
            }
        }
        for (SlotState s : slots) {
            if (rem <= 0) break;
            if (s.isEmpty()) {
                int add = Math.min(rem, limit);
                s.itemKey = itemKey;
                s.count = add;
                s.maxStack = limit;
                rem -= add;
            }
        }
        return rem == 0;
    }

    /**
     * Rolls chance outputs using {@code randomFloats} (one float in [0, 1) per output) and inserts
     * all winning outputs into {@code slots}.
     */
    public static void rollAndInsert(List<SlotState> slots, List<OutputEntry> outputs, float[] randomFloats) {
        for (int i = 0; i < outputs.size(); i++) {
            OutputEntry out = outputs.get(i);
            if (out == null || out.itemKey() == null || out.count() <= 0 || out.chance() <= 0f) continue;
            boolean won = out.chance() >= 1.0f || (randomFloats != null && i < randomFloats.length && randomFloats[i] < out.chance());
            if (won) {
                insertOne(slots, out.itemKey(), out.count(), out.maxStack());
            }
        }
    }

    /**
     * Immutable copy of a recipe's per-output tag list. Entries are intentionally {@code null} for fixed-item
     * outputs, so this must allow nulls ({@code List.copyOf} throws NullPointerException on them).
     */
    public static List<String> copyOutputTags(List<String> tags) {
        if (tags == null) return List.of();
        return Collections.unmodifiableList(new ArrayList<>(tags));
    }

    /** One multi-candidate tag group for the Crusher selection overlay (one row per distinct tag). */
    public record ChoiceRow(String tagId, List<String> candidates, OutputChoices.Resolution resolution) {}

    /**
     * Collects distinct multi-candidate output tag rows across one or more lanes (preserving order).
     * Each entry in {@code laneTagGroups} maps tagId -> sorted candidate item IDs for an output of an active recipe.
     */
    public static List<ChoiceRow> collectActiveRows(List<Map<String, List<String>>> laneTagGroups, OutputChoices choices) {
        Map<String, List<String>> distinct = new LinkedHashMap<>();
        if (laneTagGroups != null) {
            for (Map<String, List<String>> lane : laneTagGroups) {
                if (lane == null) continue;
                for (var e : lane.entrySet()) {
                    if (e.getKey() != null && e.getValue() != null && e.getValue().size() > 1) {
                        distinct.putIfAbsent(e.getKey(), e.getValue());
                    }
                }
            }
        }
        List<ChoiceRow> rows = new ArrayList<>(distinct.size());
        for (var e : distinct.entrySet()) {
            rows.add(new ChoiceRow(e.getKey(), e.getValue(), choices.resolve(e.getKey(), e.getValue())));
        }
        return rows;
    }

    /**
     * Combined 10x10 button look across all active rows (single or double crusher):
     * - ALERT (red !) if ANY row needs a choice;
     * - CHECK (green check) if no row needs a choice and at least one row is CHOSEN;
     * - DARK (inert) otherwise.
     */
    public static OutputChoices.Look combinedButtonLook(List<ChoiceRow> rows) {
        if (rows == null || rows.isEmpty()) return OutputChoices.Look.DARK;
        boolean hasChosen = false;
        for (ChoiceRow row : rows) {
            if (row.resolution().kind() == OutputChoices.Kind.NEEDS_CHOICE) return OutputChoices.Look.ALERT;
            if (row.resolution().kind() == OutputChoices.Kind.CHOSEN) hasChosen = true;
        }
        return hasChosen ? OutputChoices.Look.CHECK : OutputChoices.Look.DARK;
    }

    /** True if a lane's recipe outputs are blocked waiting for a player choice (or missing output tag). */
    public static boolean isLaneBlocked(Map<String, List<String>> laneTagGroups, OutputChoices choices) {
        if (laneTagGroups == null || laneTagGroups.isEmpty()) return false;
        for (var e : laneTagGroups.entrySet()) {
            OutputChoices.Resolution res = choices.resolve(e.getKey(), e.getValue());
            if (!res.producible()) return true;
        }
        return false;
    }
}
