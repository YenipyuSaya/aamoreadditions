package com.aamoreadditions.crusher;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Pure (Minecraft-free) planner for AAMA's special mod-conditional and dynamic tag-based Crusher recipes.
 * Guarantees:
 * - Never overwrites input items already covered by existing AA / datapack / KubeJS recipes.
 * - Special recipes (Black Quartz, Create stones, Create: New Age, Create Nuclear) take priority over generic tag rules.
 * - Partial tag coverage (e.g. vanilla iron_ore already in AA, modded nether_iron_ore uncovered) filters the dynamic
 *   input to ONLY the uncovered items so JEI and matching never duplicate vanilla recipes.
 */
public final class CrusherRecipePlanner {
    private CrusherRecipePlanner() {}

    /** One planned output: either a tag (tagId != null, fixedItemId == null) or a fixed item (fixedItemId != null). */
    public record PlannedOutput(String tagId, String fixedItemId, int count, float chance) {
        public static PlannedOutput ofTag(String tagId, int count, float chance) {
            return new PlannedOutput(tagId, null, count, chance);
        }
        public static PlannedOutput ofItem(String itemId, int count, float chance) {
            return new PlannedOutput(null, itemId, count, chance);
        }
    }

    /**
     * One planned dynamic/special recipe.
     * If {@code inputTag != null && useFullTag}, the whole tag is uncovered and can be represented as a tag Ingredient;
     * otherwise {@code inputItems} lists the exact uncovered item IDs.
     */
    public record PlannedRecipe(
            String idPath,
            String inputTag,
            boolean useFullTag,
            List<String> inputItems,
            List<PlannedOutput> outputs,
            int timeMultiplier
    ) {}

    public static List<PlannedRecipe> plan(
            Map<String, List<String>> tagToItems,
            Set<String> alreadyCoveredInputs,
            Set<String> loadedMods,
            Set<String> existingItems
    ) {
        return plan(tagToItems, alreadyCoveredInputs, loadedMods, existingItems, Map.of(), Map.of());
    }

    /**
     * @param existingCrushOutputs input item id -> item ids produced by crushing it with an existing
     *                             (AA / datapack / KubeJS) crusher recipe; used by the reverse-recipe guard
     * @param storageBlockYields   storage block item id -> detected crafting yield (see {@link CrusherStorageYield});
     *                             blocks missing here use the fallback
     */
    public static List<PlannedRecipe> plan(
            Map<String, List<String>> tagToItems,
            Set<String> alreadyCoveredInputs,
            Set<String> loadedMods,
            Set<String> existingItems,
            Map<String, ? extends Collection<String>> existingCrushOutputs,
            Map<String, Integer> storageBlockYields
    ) {
        List<PlannedRecipe> out = new ArrayList<>();
        Set<String> covered = new HashSet<>(alreadyCoveredInputs == null ? Set.of() : alreadyCoveredInputs);
        Map<String, List<String>> tags = tagToItems == null ? Map.of() : tagToItems;
        Set<String> mods = loadedMods == null ? Set.of() : loadedMods;
        Set<String> items = existingItems == null ? Set.of() : existingItems;
        Guard guard = new Guard(tags, existingCrushOutputs);
        Map<String, Integer> yields = storageBlockYields == null ? Map.of() : storageBlockYields;

        // 0. Black Quartz Ore fallback (normally provided via datapack override data/actuallyadditions/recipe/crushing/black_quartz_ore.json;
        //    if somehow uncovered, emit here with higher priority than generic c:gems).
        String bqOre = "actuallyadditions:black_quartz_ore";
        String bqGem = "actuallyadditions:black_quartz";
        if (!covered.contains(bqOre) && items.contains(bqOre) && items.contains(bqGem)) {
            out.add(new PlannedRecipe(
                    "special/black_quartz_ore", null, false, List.of(bqOre),
                    List.of(PlannedOutput.ofItem(bqGem, 2, 1.0f), PlannedOutput.ofItem(bqGem, 2, 0.5f)),
                    1
            ));
            covered.add(bqOre);
            guard.record(List.of(bqOre), List.of(PlannedOutput.ofItem(bqGem, 2, 1.0f)));
        }

        // 1. Special mod-conditional recipes
        if (mods.contains("create")) {
            addSpecialTag(out, tags, covered, items, guard, "special/create_crimsite",
                    "create:stone_types/crimsite",
                    List.of(PlannedOutput.ofItem("create:crushed_raw_iron", 1, 0.4f),
                            PlannedOutput.ofItem("minecraft:iron_nugget", 1, 0.4f)));
            addSpecialTag(out, tags, covered, items, guard, "special/create_ochrum",
                    "create:stone_types/ochrum",
                    List.of(PlannedOutput.ofItem("create:crushed_raw_gold", 1, 0.2f),
                            PlannedOutput.ofItem("minecraft:gold_nugget", 1, 0.2f)));
            addSpecialTag(out, tags, covered, items, guard, "special/create_asurine",
                    "create:stone_types/asurine",
                    List.of(PlannedOutput.ofItem("create:crushed_raw_zinc", 1, 0.3f),
                            PlannedOutput.ofItem("create:zinc_nugget", 1, 0.3f)));
            addSpecialTag(out, tags, covered, items, guard, "special/create_veridium",
                    "create:stone_types/veridium",
                    List.of(PlannedOutput.ofItem("create:crushed_raw_copper", 1, 0.8f),
                            PlannedOutput.ofItem("create:copper_nugget", 1, 0.8f)));
        }

        if (mods.contains("create_new_age")) {
            addSpecialItem(out, covered, items, guard, "special/create_new_age_thorium_ore",
                    "create_new_age:thorium_ore",
                    List.of(PlannedOutput.ofItem("create_new_age:thorium", 2, 1.0f),
                            PlannedOutput.ofItem("create_new_age:thorium", 2, 0.5f)));
            addSpecialItem(out, covered, items, guard, "special/create_new_age_thorium",
                    "create_new_age:thorium",
                    List.of(PlannedOutput.ofItem("create_new_age:radioactive_thorium", 1, 0.1f),
                            PlannedOutput.ofItem("create_new_age:radioactive_thorium", 1, 0.1f),
                            PlannedOutput.ofItem("create_new_age:radioactive_thorium", 1, 0.1f),
                            PlannedOutput.ofItem("create_new_age:radioactive_thorium", 1, 0.1f)));
        }

        if (mods.contains("createnuclear")) {
            addSpecialTag(out, tags, covered, items, guard, "special/createnuclear_autunite",
                    "createnuclear:stone_types/autunite",
                    List.of(PlannedOutput.ofItem("createnuclear:uranium_powder", 1, 0.1f),
                            PlannedOutput.ofItem("createnuclear:uranium_powder", 1, 0.1f),
                            PlannedOutput.ofItem("createnuclear:uranium_powder", 1, 0.1f),
                            PlannedOutput.ofItem("createnuclear:uranium_powder", 1, 0.1f)));
        }

        // 2. Dynamic tag-based recipes (7 rules)
        TreeSet<String> oreMats = extractMaterials(tags, "c:ores/");
        TreeSet<String> rawMats = extractMaterials(tags, "c:raw_materials/");
        TreeSet<String> rawBlockMats = extractMaterials(tags, "c:storage_blocks/raw_");
        TreeSet<String> ingotMats = extractMaterials(tags, "c:ingots/");
        TreeSet<String> storageBlockMats = extractMaterials(tags, "c:storage_blocks/");
        TreeSet<String> gemMats = extractMaterials(tags, "c:gems/");

        // Rule 1: Ore -> Raw Material (2 @ 100%, 1 @ 25%)
        for (String mat : oreMats) {
            String rawTag = "c:raw_materials/" + mat;
            if (!hasItems(tags, rawTag)) continue;
            addDynamicTag(out, tags, covered, guard, "dynamic/ore_to_raw/" + sanitize(mat),
                    "c:ores/" + mat,
                    List.of(PlannedOutput.ofTag(rawTag, 2, 1.0f),
                            PlannedOutput.ofTag(rawTag, 1, 0.25f)),
                    1);
        }

        // Rule 2: Ore -> Gem (ONLY when c:raw_materials/<mat> has no items) (2 @ 100%, 1 @ 50%)
        for (String mat : oreMats) {
            if (hasItems(tags, "c:raw_materials/" + mat)) continue;
            String gemTag = "c:gems/" + mat;
            if (!hasItems(tags, gemTag)) continue;
            addDynamicTag(out, tags, covered, guard, "dynamic/ore_to_gem/" + sanitize(mat),
                    "c:ores/" + mat,
                    List.of(PlannedOutput.ofTag(gemTag, 2, 1.0f),
                            PlannedOutput.ofTag(gemTag, 1, 0.5f)),
                    1);
        }

        // Rule 3: Raw Material -> Dust (1 @ 100%, 1 @ 50%)
        for (String mat : rawMats) {
            String dustTag = "c:dusts/" + mat;
            if (!hasItems(tags, dustTag)) continue;
            addDynamicTag(out, tags, covered, guard, "dynamic/raw_to_dust/" + sanitize(mat),
                    "c:raw_materials/" + mat,
                    List.of(PlannedOutput.ofTag(dustTag, 1, 1.0f),
                            PlannedOutput.ofTag(dustTag, 1, 0.5f)),
                    1);
        }

        // Rule 4: Raw Material Block -> Dust (13 @ 100%, 2 @ 50%, 2 @ 25%, 8x time)
        for (String mat : rawBlockMats) {
            String dustTag = "c:dusts/" + mat;
            if (!hasItems(tags, dustTag)) continue;
            addDynamicTag(out, tags, covered, guard, "dynamic/raw_block_to_dust/" + sanitize(mat),
                    "c:storage_blocks/raw_" + mat,
                    List.of(PlannedOutput.ofTag(dustTag, 13, 1.0f),
                            PlannedOutput.ofTag(dustTag, 2, 0.5f),
                            PlannedOutput.ofTag(dustTag, 2, 0.25f)),
                    8);
        }

        // Rule 5: Ingot -> Dust (1 @ 100%)
        for (String mat : ingotMats) {
            String dustTag = "c:dusts/" + mat;
            if (!hasItems(tags, dustTag)) continue;
            addDynamicTag(out, tags, covered, guard, "dynamic/ingot_to_dust/" + sanitize(mat),
                    "c:ingots/" + mat,
                    List.of(PlannedOutput.ofTag(dustTag, 1, 1.0f)),
                    1);
        }

        // Rule 6: Storage Block -> Dust (non-raw): as many dusts as the block is crafted from
        // (4 for 2x2 blocks such as quartz blocks, 9 for 3x3 blocks). Items of one tag are grouped by yield.
        for (String mat : storageBlockMats) {
            if (mat.startsWith("raw_")) continue;
            String dustTag = "c:dusts/" + mat;
            if (!hasItems(tags, dustTag)) continue;
            String blockTag = "c:storage_blocks/" + mat;
            Map<Integer, List<String>> byYield = new TreeMap<>();
            for (String block : tags.get(blockTag)) {
                Integer y = yields.get(block);
                int yield = (y != null && y > 0) ? y : fallbackBlockYield(mat);
                byYield.computeIfAbsent(yield, k -> new ArrayList<>()).add(block);
            }
            boolean split = byYield.size() > 1;
            for (var g : byYield.entrySet()) {
                String idPath = "dynamic/block_to_dust/" + sanitize(mat) + (split ? "_x" + g.getKey() : "");
                addDynamicItems(out, tags, covered, guard, idPath, blockTag,
                        List.of(PlannedOutput.ofTag(dustTag, g.getKey(), 1.0f)), 1, g.getValue());
            }
        }

        // Rule 7: Gem/Crystal -> Dust (1 @ 100%)
        for (String mat : gemMats) {
            String dustTag = "c:dusts/" + mat;
            if (!hasItems(tags, dustTag)) continue;
            addDynamicTag(out, tags, covered, guard, "dynamic/gem_to_dust/" + sanitize(mat),
                    "c:gems/" + mat,
                    List.of(PlannedOutput.ofTag(dustTag, 1, 1.0f)),
                    1);
        }

        return out;
    }

    private static void addSpecialItem(
            List<PlannedRecipe> out, Set<String> covered, Set<String> existingItems, Guard guard,
            String idPath, String inputItem, List<PlannedOutput> outputs
    ) {
        if (covered.contains(inputItem) || !existingItems.contains(inputItem)) return;
        for (PlannedOutput o : outputs) {
            if (o.fixedItemId() != null && !existingItems.contains(o.fixedItemId())) return;
        }
        out.add(new PlannedRecipe(idPath, null, false, List.of(inputItem), outputs, 1));
        covered.add(inputItem);
        guard.record(List.of(inputItem), outputs);
    }

    private static void addSpecialTag(
            List<PlannedRecipe> out, Map<String, List<String>> tags, Set<String> covered, Set<String> existingItems, Guard guard,
            String idPath, String inputTag, List<PlannedOutput> outputs
    ) {
        for (PlannedOutput o : outputs) {
            if (o.fixedItemId() != null && !existingItems.contains(o.fixedItemId())) return;
        }
        addDynamicTag(out, tags, covered, guard, idPath, inputTag, outputs, 1);
    }

    private static void addDynamicTag(
            List<PlannedRecipe> out, Map<String, List<String>> tags, Set<String> covered, Guard guard,
            String idPath, String inputTag, List<PlannedOutput> outputs, int timeMultiplier
    ) {
        addDynamicItems(out, tags, covered, guard, idPath, inputTag, outputs, timeMultiplier, tags.get(inputTag));
    }

    /** Like {@link #addDynamicTag} but only considers {@code candidates} (a subset of the tag, e.g. one yield group). */
    private static void addDynamicItems(
            List<PlannedRecipe> out, Map<String, List<String>> tags, Set<String> covered, Guard guard,
            String idPath, String inputTag, List<PlannedOutput> outputs, int timeMultiplier, List<String> candidates
    ) {
        List<String> all = tags.get(inputTag);
        if (all == null || all.isEmpty() || candidates == null) return;
        List<String> uncovered = new ArrayList<>();
        for (String item : candidates) {
            if (covered.contains(item)) continue;
            if (guard.isReverse(item, outputs)) continue; // would undo an existing/earlier crushing recipe
            uncovered.add(item);
        }
        if (uncovered.isEmpty()) return;
        boolean fullTag = uncovered.size() == all.size();
        out.add(new PlannedRecipe(idPath, inputTag, fullTag, List.copyOf(uncovered), outputs, timeMultiplier));
        covered.addAll(uncovered);
        guard.record(uncovered, outputs);
    }

    /** Fallback yield for storage blocks with no uniform crafting recipe: well-known 2x2 block materials give 4, else 9. */
    static int fallbackBlockYield(String mat) {
        return switch (mat) {
            case "quartz", "amethyst", "glowstone", "prismarine", "brick", "nether_brick", "fluix", "certus_quartz" -> 4;
            default -> 9;
        };
    }

    /**
     * Reverse-recipe / cycle guard. Tracks which items each crusher input produces (existing recipes first, then
     * recipes planned earlier in this pass). A dynamic recipe "input -> outputs" is rejected for an input item when
     * some output item can itself be crushed back into that input item, or into something that crafts it.
     */
    private static final class Guard {
        private static final String PRISMARINE_CRYSTALS = "minecraft:prismarine_crystals";
        private static final Set<String> PRISMARINE_REVERSE_OUTPUTS = Set.of("minecraft:prismarine", "minecraft:prismarine_shard");

        private final Map<String, List<String>> tags;
        /** crusher input item -> items obtained by crushing it. */
        private final Map<String, Set<String>> producedBy = new HashMap<>();

        Guard(Map<String, List<String>> tags, Map<String, ? extends Collection<String>> existing) {
            this.tags = tags;
            if (existing != null) {
                for (var e : existing.entrySet()) {
                    if (e.getKey() == null || e.getValue() == null) continue;
                    producedBy.computeIfAbsent(e.getKey(), k -> new HashSet<>()).addAll(e.getValue());
                }
            }
        }

        void record(List<String> inputs, List<PlannedOutput> outputs) {
            Set<String> outs = resolve(outputs);
            for (String in : inputs) producedBy.computeIfAbsent(in, k -> new HashSet<>()).addAll(outs);
        }

        boolean isReverse(String input, List<PlannedOutput> outputs) {
            Set<String> outs = resolve(outputs);
            if (PRISMARINE_CRYSTALS.equals(input)) {
                for (String o : outs) if (PRISMARINE_REVERSE_OUTPUTS.contains(o)) return true;
            }
            // Items that, when crushed, give back our input: they must not be produced by crushing our input.
            Set<String> sources = new HashSet<>();
            for (var e : producedBy.entrySet()) if (e.getValue().contains(input)) sources.add(e.getKey());
            if (sources.isEmpty()) return false;
            for (String o : outs) {
                if (sources.contains(o)) return true;
                // e.g. prismarine block-likes crafted from prismarine_shard
                for (String src : sources) if (isCraftedFrom(o, src)) return true;
            }
            return false;
        }

        /** True if {@code product} is in a storage-block tag that also contains {@code component}. */
        private boolean isCraftedFrom(String product, String component) {
            if (product.equals(component)) return false;
            for (var e : tags.entrySet()) {
                if (!e.getKey().startsWith("c:storage_blocks/") || e.getValue() == null) continue;
                if (e.getValue().contains(product) && e.getValue().contains(component)) return true;
            }
            return false;
        }

        private Set<String> resolve(List<PlannedOutput> outputs) {
            Set<String> r = new HashSet<>();
            if (outputs == null) return r;
            for (PlannedOutput o : outputs) {
                if (o == null) continue;
                if (o.tagId() != null) {
                    List<String> l = tags.get(o.tagId());
                    if (l != null) r.addAll(l);
                } else if (o.fixedItemId() != null) {
                    r.add(o.fixedItemId());
                }
            }
            return r;
        }
    }

    private static boolean hasItems(Map<String, List<String>> tags, String tagId) {
        List<String> l = tags.get(tagId);
        return l != null && !l.isEmpty();
    }

    private static TreeSet<String> extractMaterials(Map<String, List<String>> tags, String prefix) {
        TreeSet<String> mats = new TreeSet<>();
        for (var e : tags.entrySet()) {
            String k = e.getKey();
            if (k.startsWith(prefix) && k.length() > prefix.length() && e.getValue() != null && !e.getValue().isEmpty()) {
                mats.add(k.substring(prefix.length()));
            }
        }
        return mats;
    }

    private static String sanitize(String mat) {
        return mat.replaceAll("[^a-z0-9_./-]", "_");
    }
}
