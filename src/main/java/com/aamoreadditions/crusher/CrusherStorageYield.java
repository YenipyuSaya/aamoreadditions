package com.aamoreadditions.crusher;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure (Minecraft-free) detection of how many base items craft a storage block, so that
 * {@code c:storage_blocks/<mat> -> c:dusts/<mat>} yields as many dusts as the block was crafted from
 * (4 for 2x2 blocks such as quartz / amethyst blocks, 9 for 3x3 metal blocks).
 *
 * A crafting recipe counts for a block when its result is that block and all of its non-empty ingredient
 * slots are "uniform": either every slot accepts exactly the same set of items, or every slot only accepts
 * items of the material's {@code c:ingots/<mat>}, {@code c:gems/<mat>} or {@code c:dusts/<mat>} tags.
 * Yield per recipe = max(1, non-empty ingredient slots / result count). When several recipes match, the
 * minimum yield wins (never duplicates items). Blocks without a matching recipe are left out; the planner
 * then applies its fallback.
 */
public final class CrusherStorageYield {
    private CrusherStorageYield() {}

    /** One crafting recipe: result item id, result count, and the acceptable item ids of each non-empty ingredient slot. */
    public record CraftingView(String resultItem, int resultCount, List<List<String>> ingredients) {}

    /** Detected yield per storage-block item id (only blocks with at least one uniform crafting recipe). */
    public static Map<String, Integer> detect(Map<String, List<String>> tagToItems, Collection<CraftingView> crafting) {
        Map<String, Integer> out = new HashMap<>();
        if (tagToItems == null || crafting == null) return out;
        Map<String, List<CraftingView>> byResult = new HashMap<>();
        for (CraftingView v : crafting) {
            if (v == null || v.resultItem() == null) continue;
            byResult.computeIfAbsent(v.resultItem(), k -> new java.util.ArrayList<>()).add(v);
        }
        for (var e : tagToItems.entrySet()) {
            String tag = e.getKey();
            String prefix = "c:storage_blocks/";
            if (!tag.startsWith(prefix) || e.getValue() == null) continue;
            String mat = tag.substring(prefix.length());
            if (mat.isEmpty() || mat.startsWith("raw_")) continue;
            Set<String> base = new HashSet<>();
            addAll(base, tagToItems.get("c:ingots/" + mat));
            addAll(base, tagToItems.get("c:gems/" + mat));
            addAll(base, tagToItems.get("c:dusts/" + mat));
            for (String block : e.getValue()) {
                List<CraftingView> views = byResult.get(block);
                if (views == null) continue;
                Integer best = null;
                for (CraftingView v : views) {
                    Integer y = yieldOf(v, base);
                    if (y != null && (best == null || y < best)) best = y;
                }
                if (best != null) out.merge(block, best, Math::min);
            }
        }
        return out;
    }

    /** Yield of one crafting recipe for a block of this material, or null if it is not a uniform recipe. */
    static Integer yieldOf(CraftingView v, Set<String> materialBase) {
        List<List<String>> ings = v.ingredients();
        if (ings == null || ings.isEmpty()) return null;
        int n = 0;
        Set<String> first = null;
        boolean identical = true;
        boolean inBase = !materialBase.isEmpty();
        for (List<String> slot : ings) {
            if (slot == null || slot.isEmpty()) continue;
            n++;
            Set<String> s = new HashSet<>(slot);
            if (first == null) first = s;
            else if (!first.equals(s)) identical = false;
            if (inBase && !materialBase.containsAll(s)) inBase = false;
        }
        if (n == 0 || !(identical || inBase)) return null;
        int r = Math.max(1, v.resultCount());
        return Math.max(1, n / r);
    }

    private static void addAll(Set<String> dst, List<String> src) {
        if (src != null) dst.addAll(src);
    }
}
