package com.aamoreadditions.crusher;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CrusherRecipePlannerTest {

    @Test
    void allSevenDynamicRulesAndNonOverwrite() {
        Map<String, List<String>> tags = new HashMap<>();
        // Metal with raw_materials + dust + raw_block + ingot + storage_block
        tags.put("c:ores/tin", List.of("modA:tin_ore", "modB:deepslate_tin_ore"));
        tags.put("c:raw_materials/tin", List.of("modA:raw_tin"));
        tags.put("c:storage_blocks/raw_tin", List.of("modA:raw_tin_block"));
        tags.put("c:ingots/tin", List.of("modA:tin_ingot"));
        tags.put("c:storage_blocks/tin", List.of("modA:tin_block"));
        tags.put("c:dusts/tin", List.of("modA:tin_dust", "modB:tin_dust"));

        // Gem with NO raw_materials + dust
        tags.put("c:ores/ruby", List.of("modA:ruby_ore"));
        tags.put("c:gems/ruby", List.of("modA:ruby"));
        tags.put("c:dusts/ruby", List.of("modA:ruby_dust"));

        // Partial coverage: iron_ore is already in AA, nether_iron_ore is not
        tags.put("c:ores/iron", List.of("minecraft:iron_ore", "modC:nether_iron_ore"));
        tags.put("c:raw_materials/iron", List.of("minecraft:raw_iron"));

        Set<String> covered = Set.of("minecraft:iron_ore", "actuallyadditions:black_quartz_ore");
        List<CrusherRecipePlanner.PlannedRecipe> planned = CrusherRecipePlanner.plan(tags, covered, Set.of(), Set.of());

        var byId = new HashMap<String, CrusherRecipePlanner.PlannedRecipe>();
        for (var r : planned) byId.put(r.idPath(), r);

        // Rule 1: Ore -> Raw (2 @ 100%, 1 @ 25%)
        var tinOre = byId.get("dynamic/ore_to_raw/tin");
        assertNotNull(tinOre);
        assertTrue(tinOre.useFullTag());
        assertEquals(2, tinOre.outputs().size());
        assertEquals(2, tinOre.outputs().get(0).count());
        assertEquals(1.0f, tinOre.outputs().get(0).chance());
        assertEquals(1, tinOre.outputs().get(1).count());
        assertEquals(0.25f, tinOre.outputs().get(1).chance());
        assertEquals(1, tinOre.timeMultiplier());

        // Partial coverage on iron: only nether_iron_ore, NOT vanilla iron_ore
        var ironOre = byId.get("dynamic/ore_to_raw/iron");
        assertNotNull(ironOre);
        assertFalse(ironOre.useFullTag());
        assertEquals(List.of("modC:nether_iron_ore"), ironOre.inputItems());

        // Rule 2: Ore -> Gem (only when no raw_materials) (2 @ 100%, 1 @ 50%)
        var rubyOre = byId.get("dynamic/ore_to_gem/ruby");
        assertNotNull(rubyOre);
        assertEquals(2, rubyOre.outputs().get(0).count());
        assertEquals(1.0f, rubyOre.outputs().get(0).chance());
        assertEquals(1, rubyOre.outputs().get(1).count());
        assertEquals(0.5f, rubyOre.outputs().get(1).chance());
        assertNull(byId.get("dynamic/ore_to_gem/tin"));

        // Rule 3: Raw -> Dust (1 @ 100%, 1 @ 50%)
        var rawTin = byId.get("dynamic/raw_to_dust/tin");
        assertNotNull(rawTin);
        assertEquals(1, rawTin.outputs().get(0).count());
        assertEquals(1.0f, rawTin.outputs().get(0).chance());
        assertEquals(1, rawTin.outputs().get(1).count());
        assertEquals(0.5f, rawTin.outputs().get(1).chance());

        // Rule 4: Raw Block -> Dust (13 @ 100%, 2 @ 50%, 2 @ 25%, 8x time)
        var rawBlockTin = byId.get("dynamic/raw_block_to_dust/tin");
        assertNotNull(rawBlockTin);
        assertEquals(8, rawBlockTin.timeMultiplier());
        assertEquals(3, rawBlockTin.outputs().size());
        assertEquals(13, rawBlockTin.outputs().get(0).count());
        assertEquals(1.0f, rawBlockTin.outputs().get(0).chance());
        assertEquals(2, rawBlockTin.outputs().get(1).count());
        assertEquals(0.5f, rawBlockTin.outputs().get(1).chance());
        assertEquals(2, rawBlockTin.outputs().get(2).count());
        assertEquals(0.25f, rawBlockTin.outputs().get(2).chance());

        // Rule 5: Ingot -> Dust (1 @ 100%)
        var ingotTin = byId.get("dynamic/ingot_to_dust/tin");
        assertNotNull(ingotTin);
        assertEquals(1, ingotTin.outputs().size());
        assertEquals(1, ingotTin.outputs().get(0).count());

        // Rule 6: Storage Block -> Dust (9 @ 100%, excludes raw_tin)
        var blockTin = byId.get("dynamic/block_to_dust/tin");
        assertNotNull(blockTin);
        assertEquals(9, blockTin.outputs().get(0).count());
        assertNull(byId.get("dynamic/block_to_dust/raw_tin"));

        // Rule 7: Gem -> Dust (1 @ 100%)
        var gemRuby = byId.get("dynamic/gem_to_dust/ruby");
        assertNotNull(gemRuby);
        assertEquals(1, gemRuby.outputs().get(0).count());
    }

    @Test
    void blackQuartzPriorityOverGenericGemRule() {
        Map<String, List<String>> tags = Map.of(
                "c:ores/black_quartz", List.of("actuallyadditions:black_quartz_ore"),
                "c:gems/black_quartz", List.of("actuallyadditions:black_quartz")
        );
        Set<String> items = Set.of("actuallyadditions:black_quartz_ore", "actuallyadditions:black_quartz");
        var planned = CrusherRecipePlanner.plan(tags, Set.of(), Set.of(), items);
        assertEquals(1, planned.size());
        assertEquals("special/black_quartz_ore", planned.get(0).idPath());
        assertEquals(2, planned.get(0).outputs().get(0).count());
        assertEquals(1.0f, planned.get(0).outputs().get(0).chance());
        assertEquals(2, planned.get(0).outputs().get(1).count());
        assertEquals(0.5f, planned.get(0).outputs().get(1).chance());
    }

    @Test
    void specialModConditionalRecipes() {
        Map<String, List<String>> tags = Map.of(
                "create:stone_types/crimsite", List.of("create:crimsite", "create:cut_crimsite"),
                "create:stone_types/ochrum", List.of("create:ochrum"),
                "create:stone_types/asurine", List.of("create:asurine"),
                "create:stone_types/veridium", List.of("create:veridium"),
                "createnuclear:stone_types/autunite", List.of("createnuclear:autunite", "createnuclear:cut_autunite")
        );
        Set<String> items = Set.of(
                "create:crushed_raw_iron", "minecraft:iron_nugget",
                "create:crushed_raw_gold", "minecraft:gold_nugget",
                "create:crushed_raw_zinc", "create:zinc_nugget",
                "create:crushed_raw_copper", "create:copper_nugget",
                "create_new_age:thorium_ore", "create_new_age:thorium", "create_new_age:radioactive_thorium",
                "createnuclear:uranium_powder"
        );

        // When mods are NOT loaded -> none emitted
        assertTrue(CrusherRecipePlanner.plan(tags, Set.of(), Set.of(), items).isEmpty());

        // When all 3 mods ARE loaded -> all 7 special recipes emitted
        var planned = CrusherRecipePlanner.plan(tags, Set.of(), Set.of("create", "create_new_age", "createnuclear"), items);
        assertEquals(7, planned.size());

        var byId = new HashMap<String, CrusherRecipePlanner.PlannedRecipe>();
        for (var r : planned) byId.put(r.idPath(), r);

        assertEquals(0.4f, byId.get("special/create_crimsite").outputs().get(0).chance());
        assertEquals(0.2f, byId.get("special/create_ochrum").outputs().get(0).chance());
        assertEquals(0.3f, byId.get("special/create_asurine").outputs().get(0).chance());
        assertEquals(0.8f, byId.get("special/create_veridium").outputs().get(0).chance());

        var thoriumOre = byId.get("special/create_new_age_thorium_ore");
        assertEquals(2, thoriumOre.outputs().get(0).count());
        assertEquals(2, thoriumOre.outputs().get(1).count());
        assertEquals(0.5f, thoriumOre.outputs().get(1).chance());

        var thorium = byId.get("special/create_new_age_thorium");
        assertEquals(4, thorium.outputs().size());
        for (var o : thorium.outputs()) {
            assertEquals("create_new_age:radioactive_thorium", o.fixedItemId());
            assertEquals(1, o.count());
            assertEquals(0.1f, o.chance());
        }

        var autunite = byId.get("special/createnuclear_autunite");
        assertEquals(4, autunite.outputs().size());
        assertTrue(autunite.useFullTag());
        for (var o : autunite.outputs()) {
            assertEquals("createnuclear:uranium_powder", o.fixedItemId());
            assertEquals(1, o.count());
            assertEquals(0.1f, o.chance());
        }
    }

    @Test
    void resourcesAndTexturesExist() throws Exception {
        Path bq = Path.of("src/main/resources/data/actuallyadditions/recipe/crushing/black_quartz_ore.json");
        assertTrue(Files.exists(bq));
        String json = Files.readString(bq);
        assertTrue(json.contains("actuallyadditions:black_quartz_ore"));
        assertTrue(json.contains("0.5"));

        for (String tex : List.of("gui_grinder_4slot.png", "gui_grinder_double_4slot.png")) {
            File f = new File("src/main/resources/assets/aamoreadditions/textures/gui/" + tex);
            assertTrue(f.exists(), "Missing texture: " + tex);
            BufferedImage img = ImageIO.read(f);
            assertEquals(256, img.getWidth());
            assertEquals(256, img.getHeight());
        }
    }
}
