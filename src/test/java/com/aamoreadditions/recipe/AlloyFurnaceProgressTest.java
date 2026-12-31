package com.aamoreadditions.recipe;

import com.aamoreadditions.effect.UpgradeMath;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AlloyFurnaceProgressTest {
    @Test void rawBlockLeadAndEveryOtherBuiltInRawBlockUseTheLongDuration() throws Exception {
        var root = Path.of("src/main/resources/data/aamoreadditions/recipe/efficient_smelting");
        int count = 0;
        try (var entries = Files.walk(root)) {
            for (var path : entries.filter(p -> p.getFileName().toString().equals("raw_block.json")).toList()) {
                var recipe = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
                var tag = recipe.getAsJsonArray("ingredients").get(0).getAsJsonObject().get("tag").getAsString();
                int total = recipe.has("time") ? recipe.get("time").getAsInt()
                        : AlloyFurnaceRecipe.STANDARD_TIME * EfficientKind.ofTags(List.of(tag)).timeFactor;
                assertEquals(640, total, path.toString());
                // The old denominator (80) showed a full bar after 1/8 of this operation.
                assertEquals(1, UpgradeMath.alloyProgress(80, total, 14));
                assertEquals(7, UpgradeMath.alloyProgress(320, total, 14));
                assertEquals(13, UpgradeMath.alloyProgress(639, total, 14));
                count++;
            }
        }
        assertEquals(17, count);
        assertTrue(Files.isRegularFile(root.resolve("lead/raw_block.json")));
    }

    @Test void speedUpgradesAndCustomDurationsScaleAgainstTheSameServerThreshold() {
        for (int original : new int[]{80, 640, 215, Integer.MAX_VALUE}) {
            for (double speed : new double[]{1, 2, 4, 8}) {
                int total = UpgradeMath.time(original, speed);
                assertEquals(0, UpgradeMath.alloyProgress(0, total, 14));
                assertEquals((int)((long)(total - 1) * 14 / total), UpgradeMath.alloyProgress(total - 1, total, 14));
                assertEquals(14, UpgradeMath.alloyProgress(total, total, 14));
                assertEquals(14, UpgradeMath.alloyProgress(Integer.MAX_VALUE, total, 14));
            }
        }
    }

    @Test void missingSnapshotAndResetCannotShowFalseCompletion() {
        assertEquals(0, UpgradeMath.alloyProgress(80, 0, 14));
        assertEquals(0, UpgradeMath.alloyProgress(0, 640, 14));
        assertEquals(0, UpgradeMath.alloyProgress(-1, 640, 14));
        assertEquals(0, UpgradeMath.alloyProgress(80, 640, -1));
        // Same elapsed time, upgraded/raw-block/ordinary denominator is authoritative.
        assertEquals(7, UpgradeMath.alloyProgress(40, 80, 14));
        assertEquals(0, UpgradeMath.alloyProgress(40, 640, 14));
    }

    @Test void elapsedAndTotalUseSameServerSnapshotAndChangesTriggerUpdates() throws Exception {
        var be = Files.readString(Path.of("src/main/java/com/aamoreadditions/block/AlloyFurnaceBlockEntity.java"));
        var getter = be.substring(be.indexOf("public int currentMaxTime()"), be.indexOf("/** Lock slot index"));
        assertFalse(getter.contains("currentMatch()"));
        assertTrue(getter.contains("return smeltMaxTime;"));
        assertTrue(getter.contains("alloyProgress(firstSmeltTime, currentMaxTime(), i)"));
        assertTrue(be.contains("smeltMaxTime = match == null ? 0 :"));
        assertTrue(be.contains("if (++firstSmeltTime >= smeltMaxTime)"));
        assertTrue(be.contains("lastMaxTimeA != smeltMaxTime"));
        assertTrue(be.contains("lastMaxTimeA = smeltMaxTime;"));
        assertTrue(be.contains("compound.putInt(\"AAMASmeltMaxTime\", smeltMaxTime);"));
        assertTrue(be.contains("smeltMaxTime = Math.max(0, compound.getInt(\"AAMASmeltMaxTime\"));"));
    }
}
