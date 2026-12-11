package com.aamoreadditions.booster;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BoundHudTextTest {
    @Test void dimensionLangKeyAndFallbackMatchVanillaShape() {
        assertEquals("dimension.minecraft.overworld", BoundHudText.dimensionLangKey("minecraft", "overworld"));
        assertEquals("dimension.minecraft.the_nether", BoundHudText.dimensionLangKey("minecraft", "the_nether"));
        assertEquals("dimension.minecraft.the_end", BoundHudText.dimensionLangKey("minecraft", "the_end"));
        assertEquals("minecraft:the_nether", BoundHudText.dimensionFallback("minecraft", "the_nether"));
        assertEquals("dimension.modid.custom_dim", BoundHudText.dimensionLangKey("modid", "custom_dim"));
        assertEquals("modid:custom_dim", BoundHudText.dimensionFallback("modid", "custom_dim"));
    }

    @Test void crossDimensionalLineDropsDistanceAndPutsDimOnTheRight() {
        assertEquals(
                "The connected Block is Chest at 10, 64, -3 Overworld. Cross-Dimensional",
                BoundHudText.previewCross("Chest", 10, 64, -3, "Overworld", "Cross-Dimensional"));
        assertEquals(
                "The connected Block is 箱子 at 10, 64, -3 主世界. 跨维度",
                BoundHudText.previewCross("箱子", 10, 64, -3, "主世界", "跨维度"));
    }

    @Test void sameDimensionAppendsDimensionToTheRightOfTheAaSentence() {
        String aa = "The connected Block is Chest at 10, 64, -3 that is 5 Blocks away.";
        assertEquals(aa + " Overworld", BoundHudText.previewSameDimAppend(aa, "Overworld"));
        String zh = "连接的方块箱子在10,64,-3有5个方块远.";
        assertEquals(zh + " 主世界", BoundHudText.previewSameDimAppend(zh, "主世界"));
    }
}
