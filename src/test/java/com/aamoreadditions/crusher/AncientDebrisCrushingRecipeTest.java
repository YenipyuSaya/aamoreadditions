package com.aamoreadditions.crusher;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AncientDebrisCrushingRecipeTest {
    private static final Path JSON = Path.of("src/main/resources/data/aamoreadditions/recipe/crushing/ancient_debris.json");

    @Test
    void jsonHasThreeNetheriteScrapOutputsAndDoubleTime() throws Exception {
        assertTrue(Files.exists(JSON));
        JsonObject o = JsonParser.parseString(Files.readString(JSON)).getAsJsonObject();
        assertEquals("actuallyadditions:crushing", o.get("type").getAsString());
        assertEquals("minecraft:ancient_debris", o.getAsJsonObject("ingredient").get("item").getAsString());
        assertEquals(2, o.get("time_multiplier").getAsInt());

        JsonArray results = o.getAsJsonArray("result");
        assertEquals(3, results.size());
        float[] chances = {1.0f, 0.5f, 0.25f};
        for (int i = 0; i < 3; i++) {
            JsonObject r = results.get(i).getAsJsonObject();
            JsonObject stack = r.getAsJsonObject("result");
            assertEquals("minecraft:netherite_scrap", stack.get("id").getAsString());
            assertEquals(1, stack.get("count").getAsInt());
            float chance = r.has("chance") ? r.get("chance").getAsFloat() : 1.0f;
            assertEquals(chances[i], chance, 1e-6f);
        }
    }

    @Test
    void plannerNeverDuplicatesCoveredAncientDebris() throws Exception {
        assertTrue(Files.exists(JSON), "datapack recipe must exist so it is part of the base recipes");
        Map<String, List<String>> tags = new HashMap<>();
        // Suppose a tag pack puts Ancient Debris into an ore tag that also has a modded ore.
        tags.put("c:ores/netherite", List.of("minecraft:ancient_debris", "modX:netherite_ore"));
        tags.put("c:raw_materials/netherite", List.of("modX:raw_netherite"));
        tags.put("c:ores/netherite_scrap", List.of("minecraft:ancient_debris"));
        tags.put("c:gems/netherite_scrap", List.of("minecraft:netherite_scrap"));

        // Datapack recipes (including ancient_debris.json) are collected as covered inputs.
        Set<String> covered = Set.of("minecraft:ancient_debris");
        var planned = CrusherRecipePlanner.plan(tags, covered, Set.of(), Set.of("minecraft:ancient_debris"));

        for (var r : planned) {
            assertFalse(r.inputItems().contains("minecraft:ancient_debris"), "dynamic recipe duplicates Ancient Debris: " + r.idPath());
            assertFalse(r.useFullTag() && r.inputTag() != null && tags.get(r.inputTag()).contains("minecraft:ancient_debris")
                    && tags.get(r.inputTag()).size() == 1, "full-tag dynamic recipe covers Ancient Debris: " + r.idPath());
        }
        // The modded ore sharing the tag is still covered by the dynamic rule, without Ancient Debris.
        List<CrusherRecipePlanner.PlannedRecipe> netherite = new ArrayList<>();
        for (var r : planned) if ("dynamic/ore_to_raw/netherite".equals(r.idPath())) netherite.add(r);
        assertEquals(1, netherite.size());
        assertFalse(netherite.get(0).useFullTag());
        assertEquals(List.of("modX:netherite_ore"), netherite.get(0).inputItems());
    }
}
