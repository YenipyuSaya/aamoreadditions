package com.aamoreadditions.crusher;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CrusherRecipeFixesTest {

    private static Map<String, CrusherRecipePlanner.PlannedRecipe> byId(List<CrusherRecipePlanner.PlannedRecipe> planned) {
        Map<String, CrusherRecipePlanner.PlannedRecipe> m = new HashMap<>();
        for (var r : planned) m.put(r.idPath(), r);
        return m;
    }

    private static boolean inputsContain(List<CrusherRecipePlanner.PlannedRecipe> planned, String item) {
        for (var r : planned) if (r.idPath().startsWith("dynamic/") && r.inputItems().contains(item)) return true;
        return false;
    }

    // ---- Issue 1: reverse prismarine recipe ----

    @Test
    void prismarineCrystalsNeverCrushedBackIntoPrismarineOrShard() {
        Map<String, List<String>> tags = new HashMap<>();
        // A mod tags prismarine crystals as a gem and prismarine shard / prismarine as its "dust".
        tags.put("c:gems/prismarine", List.of("minecraft:prismarine_crystals"));
        tags.put("c:dusts/prismarine", List.of("minecraft:prismarine_shard", "minecraft:prismarine"));
        Map<String, Set<String>> existing = Map.of("minecraft:prismarine_shard", Set.of("minecraft:prismarine_crystals"));

        var planned = CrusherRecipePlanner.plan(tags, Set.of("minecraft:prismarine_shard"), Set.of(), Set.of(), existing, Map.of());
        assertFalse(inputsContain(planned, "minecraft:prismarine_crystals"), planned.toString());
    }

    @Test
    void prismarineCrystalsExcludedEvenWithoutExistingEdgeInfo() {
        Map<String, List<String>> tags = new HashMap<>();
        tags.put("c:gems/prismarine", List.of("minecraft:prismarine_crystals"));
        tags.put("c:dusts/prismarine", List.of("minecraft:prismarine_shard"));
        var planned = CrusherRecipePlanner.plan(tags, Set.of(), Set.of(), Set.of());
        assertFalse(inputsContain(planned, "minecraft:prismarine_crystals"), planned.toString());
    }

    @Test
    void genericReverseGuardBlocksUndoingAnExistingRecipe() {
        Map<String, List<String>> tags = new HashMap<>();
        tags.put("c:gems/foo", List.of("mod:foo_dust_like"));
        tags.put("c:dusts/foo", List.of("mod:foo_gem_like"));
        // existing recipe: mod:foo_gem_like -> mod:foo_dust_like ; dynamic gem->dust would reverse it
        Map<String, Set<String>> existing = Map.of("mod:foo_gem_like", Set.of("mod:foo_dust_like"));
        var planned = CrusherRecipePlanner.plan(tags, Set.of("mod:foo_gem_like"), Set.of(), Set.of(), existing, Map.of());
        assertFalse(inputsContain(planned, "mod:foo_dust_like"), planned.toString());

        // without that existing recipe the same tags produce the normal gem -> dust recipe
        var normal = CrusherRecipePlanner.plan(tags, Set.of(), Set.of(), Set.of());
        assertTrue(inputsContain(normal, "mod:foo_dust_like"));
    }

    @Test
    void normalGemToDustStillGeneratedForOtherMaterials() {
        Map<String, List<String>> tags = new HashMap<>();
        tags.put("c:gems/ruby", List.of("modA:ruby"));
        tags.put("c:dusts/ruby", List.of("modA:ruby_dust"));
        var planned = CrusherRecipePlanner.plan(tags, Set.of(), Set.of(), Set.of());
        assertNotNull(byId(planned).get("dynamic/gem_to_dust/ruby"));
    }

    // ---- Issue 2: storage block yield ----

    private static List<String> repeat(String id, int n) {
        return java.util.Collections.nCopies(n, id);
    }

    private static List<List<String>> slots(String id, int n) {
        List<List<String>> l = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) l.add(List.of(id));
        return l;
    }

    @Test
    void detectsFourAndNineCraftBlocks() {
        Map<String, List<String>> tags = new HashMap<>();
        tags.put("c:storage_blocks/quartz", List.of("minecraft:quartz_block"));
        tags.put("c:gems/quartz", List.of("minecraft:quartz"));
        tags.put("c:storage_blocks/iron", List.of("minecraft:iron_block"));
        tags.put("c:ingots/iron", List.of("minecraft:iron_ingot"));
        var crafting = List.of(
                new CrusherStorageYield.CraftingView("minecraft:quartz_block", 1, slots("minecraft:quartz", 4)),
                new CrusherStorageYield.CraftingView("minecraft:iron_block", 1, slots("minecraft:iron_ingot", 9)),
                // unpacking recipe (block -> 9 ingots) doesn't craft the block
                new CrusherStorageYield.CraftingView("minecraft:iron_ingot", 9, slots("minecraft:iron_block", 1))
        );
        var y = CrusherStorageYield.detect(tags, crafting);
        assertEquals(4, y.get("minecraft:quartz_block"));
        assertEquals(9, y.get("minecraft:iron_block"));
    }

    @Test
    void tagIngredientsAndMinimumYieldAntiDuplication() {
        Map<String, List<String>> tags = new HashMap<>();
        tags.put("c:storage_blocks/amethyst", List.of("minecraft:amethyst_block"));
        tags.put("c:gems/amethyst", List.of("minecraft:amethyst_shard", "modB:amethyst_shard"));
        var crafting = List.of(
                // tag ingredient: all four slots accept the gems/amethyst tag items
                new CrusherStorageYield.CraftingView("minecraft:amethyst_block", 1,
                        java.util.Collections.nCopies(4, List.of("minecraft:amethyst_shard", "modB:amethyst_shard"))),
                // another uniform recipe with 9 slots -> minimum yield (4) wins
                new CrusherStorageYield.CraftingView("minecraft:amethyst_block", 1, slots("minecraft:amethyst_shard", 9)),
                // result count > 1: 8 ingredients -> 2 blocks = 4 each
                new CrusherStorageYield.CraftingView("minecraft:amethyst_block", 2, slots("minecraft:amethyst_shard", 8))
        );
        assertEquals(4, CrusherStorageYield.detect(tags, crafting).get("minecraft:amethyst_block"));
    }

    @Test
    void nonUniformRecipesAreIgnored() {
        Map<String, List<String>> tags = new HashMap<>();
        tags.put("c:storage_blocks/dark_prismarine", List.of("minecraft:dark_prismarine"));
        tags.put("c:gems/dark_prismarine", List.of("minecraft:prismarine_shard"));
        var crafting = List.of(
                new CrusherStorageYield.CraftingView("minecraft:dark_prismarine", 1, List.of(
                        List.of("minecraft:prismarine_shard"), List.of("minecraft:prismarine_shard"),
                        List.of("minecraft:prismarine_shard"), List.of("minecraft:ink_sac")))
        );
        assertNull(CrusherStorageYield.detect(tags, crafting).get("minecraft:dark_prismarine"));
        assertEquals(9, CrusherRecipePlanner.fallbackBlockYield("dark_prismarine"));
        assertEquals(4, CrusherRecipePlanner.fallbackBlockYield("quartz"));
        assertEquals(4, CrusherRecipePlanner.fallbackBlockYield("certus_quartz"));
    }

    @Test
    void plannerUsesDetectedYieldAndGroupsMixedTags() {
        Map<String, List<String>> tags = new HashMap<>();
        tags.put("c:storage_blocks/quartz", List.of("minecraft:quartz_block"));
        tags.put("c:dusts/quartz", List.of("modA:quartz_dust"));
        tags.put("c:storage_blocks/iron", List.of("minecraft:iron_block"));
        tags.put("c:dusts/iron", List.of("modA:iron_dust"));
        // mixed tag: one 4-craft block and one 9-craft block
        tags.put("c:storage_blocks/mix", List.of("modA:mix_block4", "modB:mix_block9"));
        tags.put("c:dusts/mix", List.of("modA:mix_dust"));
        // fallback: no crafting info, known 2x2 material
        tags.put("c:storage_blocks/fluix", List.of("ae2:fluix_block"));
        tags.put("c:dusts/fluix", List.of("ae2:fluix_dust"));

        Map<String, Integer> yields = Map.of(
                "minecraft:quartz_block", 4,
                "minecraft:iron_block", 9,
                "modA:mix_block4", 4,
                "modB:mix_block9", 9);
        var ids = byId(CrusherRecipePlanner.plan(tags, Set.of(), Set.of(), Set.of(), Map.of(), yields));

        assertEquals(4, ids.get("dynamic/block_to_dust/quartz").outputs().get(0).count());
        assertEquals(9, ids.get("dynamic/block_to_dust/iron").outputs().get(0).count());
        assertEquals(4, ids.get("dynamic/block_to_dust/fluix").outputs().get(0).count());

        var m4 = ids.get("dynamic/block_to_dust/mix_x4");
        var m9 = ids.get("dynamic/block_to_dust/mix_x9");
        assertNotNull(m4);
        assertNotNull(m9);
        assertEquals(List.of("modA:mix_block4"), m4.inputItems());
        assertEquals(4, m4.outputs().get(0).count());
        assertFalse(m4.useFullTag());
        assertEquals(List.of("modB:mix_block9"), m9.inputItems());
        assertEquals(9, m9.outputs().get(0).count());
        assertFalse(m9.useFullTag());
        assertNull(ids.get("dynamic/block_to_dust/mix"));
    }

    // ---- Issue 3: JEI multiplier text removed ----

    @Test
    void jeiCrusherCategoryNoLongerDrawsTimeMultiplier() throws Exception {
        String src = Files.readString(Path.of("src/main/java/com/aamoreadditions/mixin/JeiCrusherCategoryMixin.java"));
        assertFalse(src.contains("timeMultiplier"));
        assertFalse(src.contains("+ \"x\""));
        // crushing time logic itself stays
        String tile = Files.readString(Path.of("src/main/java/com/aamoreadditions/mixin/TileEntityCrusherMixin.java"));
        assertTrue(tile.contains("CrushingRecipeExt.timeMultiplier"));
    }
}
