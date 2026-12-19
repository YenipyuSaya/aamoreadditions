package com.aamoreadditions.laser;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static com.aamoreadditions.laser.LaserRelayKind.*;
import static org.junit.jupiter.api.Assertions.*;

/** Stage 1 (updated for Stage 2 Math.max distance rule): link rules, beam look, assets. */
public class UniversalLaserRelayStage1Test {
    private static String src(String rel) throws Exception {
        return Files.readString(Path.of("src/main/java/com/aamoreadditions/" + rel));
    }

    @Test
    void linkDistanceUsesLargerRangeRegardlessOfOrder() {
        assertEquals(96, LaserConnections.linkDistance(96, 24));
        assertEquals(96, LaserConnections.linkDistance(24, 96));
        assertEquals(72, LaserConnections.linkDistance(72, 10));
        assertEquals(72, LaserConnections.linkDistance(10, 72));
        assertEquals(30, LaserConnections.linkDistance(24, 30));
        assertEquals(40, LaserConnections.linkDistance(32, 40));
        assertEquals(96, LaserConnections.linkDistance(96, 90));
        assertEquals(LaserRelayConfig.rangedDistance(96),
                LaserConnections.linkDistance(LaserRelayConfig.rangedDistance(96), 16));
    }

    @Test
    void universalDefaults() {
        assertEquals(48, LaserRelayConfig.defaultConnections(UNIVERSAL));
        assertEquals(96, LaserRelayConfig.defaultDistance(UNIVERSAL));
        assertEquals(48, LaserRelayConfig.maxConnections(UNIVERSAL));
        assertEquals(96, LaserRelayConfig.maxDistance(UNIVERSAL));
    }

    @Test
    void oldSmallerRangeAndPriorityRulesAreGoneEverywhere() throws Exception {
        for (String f : new String[]{"laser/LaserRelayKind.java", "laser/LaserConnections.java",
                "item/UpgradeWrenchItem.java", "mixin/ItemLaserWrenchMixin.java",
                "mixin/LaserRelayConnectionHandlerMixin.java"}) {
            String s = src(f);
            assertFalse(s.contains("lowestRange"), f);
            assertFalse(s.contains("distancePriority"), f);
            assertFalse(s.contains("Math.min(relay.getMaxRange()"), f);
            assertFalse(s.contains("savedRelay.type != relay.type"), f);
            assertFalse(s.contains("savedRelay.type == relay.type"), f);
        }
        assertFalse(src("laser/LaserConnections.java").contains("canConnectDistance"));
        assertTrue(src("item/UpgradeWrenchItem.java").contains("LaserConnections.canLink(world, savedPos, pos)"));
        assertTrue(src("mixin/ItemLaserWrenchMixin.java").contains("LaserConnections.canLink(world, savedPos, pos)"));
        assertTrue(src("laser/LaserConnections.java").contains("if (!canLink(level, a, b)) return false;"));
    }

    @Test
    void ulrPulseRunsSixtyTickLoop() {
        assertEquals(UniversalLaserVisuals.ULR_WARM, UniversalLaserVisuals.ulrPulse(0, 0F));
        assertEquals(UniversalLaserVisuals.ULR_LIGHT, UniversalLaserVisuals.ulrPulse(30, 0F));
        assertEquals(UniversalLaserVisuals.ULR_WARM, UniversalLaserVisuals.ulrPulse(60, 0F));
        assertEquals(UniversalLaserVisuals.ulrPulse(7, 0.5F), UniversalLaserVisuals.ulrPulse(67, 0.5F));
        assertEquals(2F, UniversalLaserVisuals.ULR_WIDTH_FACTOR);
        assertEquals(0xFF0000, UniversalLaserVisuals.COLOR_ENERGY);
        assertEquals(0x0061C6, UniversalLaserVisuals.COLOR_FLUID);
        assertEquals(0x007C10, UniversalLaserVisuals.COLOR_ITEM);
    }

    @Test
    void assetsAreInPlace() throws Exception {
        Path res = Path.of("src/main/resources/assets/aamoreadditions/");
        String model = Files.readString(res.resolve("models/block/laser_relay_universal.json"));
        assertFalse(model.contains("actuallyadditions:block/models/"));
        assertTrue(model.contains("aamoreadditions:block/models/laser_relay_universal_band"));
        assertTrue(model.contains("actuallyadditions:block/base_texture"));
        assertTrue(Files.exists(res.resolve("textures/block/models/laser_relay_universal.png")));
        assertTrue(Files.exists(res.resolve("textures/block/models/laser_relay_universal_band.png")));
        assertTrue(Files.readString(res.resolve("textures/block/models/laser_relay_universal_band.png.mcmeta")).contains("interpolate"));
        assertTrue(Files.readString(res.resolve("blockstates/laser_relay_universal.json")).contains("facing=west"));
        assertTrue(Files.readString(res.resolve("models/item/laser_relay_universal.json")).contains("aamoreadditions:block/laser_relay_universal"));
    }
}
