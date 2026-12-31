package com.aamoreadditions.phantomface;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Universal Phantomface: toggle defaults, watch registry bookkeeping, event-driven refresh wiring, recipe and GUI panel. */
public class UniversalPhantomfaceTest {
    private static final Path MAIN = Path.of("src/main/java/com/aamoreadditions");
    private static final Path RES = Path.of("src/main/resources");

    private static String src(String rel) throws Exception {
        return Files.readString(MAIN.resolve(rel));
    }

    @Test
    void defaultTogglesAndNbtKeys() throws Exception {
        String be = src("phantomface/UniversalPhantomfaceBlockEntity.java");
        assertTrue(be.contains("private boolean itemEnabled = true;"));
        assertTrue(be.contains("private boolean fluidEnabled = true;"));
        assertTrue(be.contains("private boolean energyEnabled = true;"));
        assertTrue(be.contains("private boolean redstoneEnabled = false;"));
        for (String key : List.of("UPFItem", "UPFFluid", "UPFEnergy", "UPFRedstone")) {
            assertTrue(be.contains("compound.putBoolean(\"" + key + "\""), key + " written");
        }
        // Missing keys (fresh block / old data) fall back to the defaults: ON for the three, OFF for redstone.
        assertTrue(be.contains("itemEnabled = !compound.contains(\"UPFItem\") || compound.getBoolean(\"UPFItem\");"));
        assertTrue(be.contains("fluidEnabled = !compound.contains(\"UPFFluid\") || compound.getBoolean(\"UPFFluid\");"));
        assertTrue(be.contains("energyEnabled = !compound.contains(\"UPFEnergy\") || compound.getBoolean(\"UPFEnergy\");"));
        assertTrue(be.contains("redstoneEnabled = compound.getBoolean(\"UPFRedstone\");"));
    }

    @Test
    void snapshotIsEventDrivenNotPolled() throws Exception {
        String be = src("phantomface/UniversalPhantomfaceBlockEntity.java");
        // No serverTick override: the tick never probes.
        assertFalse(be.contains("protected void serverTick()"));
        // Refresh triggers: capability invalidation (bind / restore / target caps changed), toggle, neighbour notify.
        assertTrue(be.contains("public void invalidateCapabilities()"));
        String toggle = be.substring(be.indexOf("public void toggleChannel("));
        assertTrue(toggle.substring(0, toggle.indexOf("\n    }")).contains("refreshSnapshot();"));
        assertTrue(src("phantomface/UniversalPhantomfaceEvents.java").contains("face.refreshSnapshot()"));
        // Getters return early from the snapshot without probing.
        for (String getter : List.of("getItemHandler", "getFluidHandler", "getEnergyStorage")) {
            String g = be.substring(be.indexOf(getter + "(Direction facing)"));
            g = g.substring(0, g.indexOf("\n    }"));
            int early = g.indexOf("return null;");
            int probe = g.indexOf("BoundTargets.capability(");
            assertTrue(early > 0 && probe > early, getter + " checks snapshot before probing");
        }
        assertTrue(be.contains("BoundTargets.resolveIfLoaded(this)"));
        assertTrue(be.contains("TileEntityLaserRelayEnergy"));
        assertTrue(be.contains("TileEntityLaserRelayFluids"));
    }

    @Test
    void planAActivePushOnlyForAASharingProviders() throws Exception {
        String be = src("phantomface/UniversalPhantomfaceBlockEntity.java");
        assertTrue(be.contains("implements MenuProvider, ISharingEnergyProvider, ISharingFluidHandler"));
        assertTrue(be.contains("if (energy && be instanceof ISharingEnergyProvider p) shareE = p;"));
        assertTrue(be.contains("if (fluid && be instanceof ISharingFluidHandler h) shareF = h;"));
        String share = be.substring(be.indexOf("public boolean doesShareEnergy()"));
        assertTrue(share.substring(0, share.indexOf("\n    }")).contains("p.doesShareEnergy()"));
        String shareF = be.substring(be.indexOf("public boolean doesShareFluid()"));
        assertTrue(shareF.substring(0, shareF.indexOf("\n    }")).contains("h.doesShareFluid()"));
    }

    @Test
    void watchRegistryAddsMovesAndCleansUp() {
        PhantomfaceWatchRegistry<String> reg = new PhantomfaceWatchRegistry<>();
        BlockPos target = new BlockPos(10, 64, 10);
        reg.watch("a", Level.OVERWORLD, target);
        reg.watch("b", Level.OVERWORLD, target);
        reg.watch("c", Level.NETHER, target);
        reg.watch("d", Level.OVERWORLD, target.offset(20, 0, 0));

        assertEquals(List.of("a", "b").stream().sorted().toList(), reg.affected(Level.OVERWORLD, target).stream().sorted().toList());
        // A neighbour notification next to the bound block reaches its watchers.
        for (Direction dir : Direction.values()) {
            assertTrue(reg.affected(Level.OVERWORLD, target.relative(dir)).containsAll(List.of("a", "b")), dir.toString());
        }
        // Two blocks away does not.
        assertFalse(reg.affected(Level.OVERWORLD, target.offset(2, 0, 0)).contains("a"));
        assertFalse(reg.affected(Level.OVERWORLD, target).contains("c"), "other dimension isolated");

        // Rebinding moves the watch.
        reg.watch("a", Level.OVERWORLD, target.offset(20, 0, 0));
        assertFalse(reg.affected(Level.OVERWORLD, target).contains("a"));
        assertTrue(reg.affected(Level.OVERWORLD, target.offset(20, 0, 0)).contains("a"));

        reg.unwatch("b");
        assertFalse(reg.isWatching("b"));
        assertTrue(reg.affected(Level.OVERWORLD, target).isEmpty());

        reg.clearDimension(Level.OVERWORLD);
        assertFalse(reg.isWatching("a"));
        assertFalse(reg.isWatching("d"));
        assertTrue(reg.isWatching("c"));
        assertEquals(1, reg.watchedPositions());
        reg.unwatch("c");
        assertEquals(0, reg.watchedPositions());
    }

    @Test
    void recipeUsesExactAAIds() throws Exception {
        JsonObject recipe = JsonParser.parseString(Files.readString(
                RES.resolve("data/aamoreadditions/recipe/phantomface_universal.json"))).getAsJsonObject();
        assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
        var pattern = recipe.getAsJsonArray("pattern");
        assertEquals("AIA", pattern.get(0).getAsString());
        assertEquals("FCE", pattern.get(1).getAsString());
        assertEquals("ARA", pattern.get(2).getAsString());
        JsonObject key = recipe.getAsJsonObject("key");
        assertEquals("actuallyadditions:advanced_coil", key.getAsJsonObject("A").get("item").getAsString());
        assertEquals("actuallyadditions:phantom_itemface", key.getAsJsonObject("I").get("item").getAsString());
        assertEquals("actuallyadditions:phantom_liquiface", key.getAsJsonObject("F").get("item").getAsString());
        assertEquals("actuallyadditions:phantom_connector", key.getAsJsonObject("C").get("item").getAsString());
        assertEquals("actuallyadditions:phantom_energyface", key.getAsJsonObject("E").get("item").getAsString());
        assertEquals("actuallyadditions:phantom_redstoneface", key.getAsJsonObject("R").get("item").getAsString());
        assertEquals("aamoreadditions:phantomface_universal", recipe.getAsJsonObject("result").get("id").getAsString());
        assertEquals(1, recipe.getAsJsonObject("result").get("count").getAsInt());
    }

    @Test
    void guiPanelIsStandalone88x93WithClosedBorder() throws Exception {
        BufferedImage img = ImageIO.read(RES.resolve("assets/aamoreadditions/textures/gui/gui_universal_phantomface.png").toFile());
        assertEquals(88, img.getWidth());
        assertEquals(93, img.getHeight());
        int black = 0xFF000000;
        // Top and bottom outer black rows, left and right outer black columns.
        assertEquals(black, img.getRGB(44, 0));
        assertEquals(black, img.getRGB(44, 92));
        assertEquals(black, img.getRGB(0, 46));
        assertEquals(black, img.getRGB(87, 46));
        // Rounded transparent corners.
        assertEquals(0, img.getRGB(0, 0) >>> 24);
        assertEquals(0, img.getRGB(87, 92) >>> 24);
        // Every pixel inside is opaque: no open seam at the bottom.
        for (int y = 3; y < 90; y++) {
            for (int x = 1; x < 87; x++) assertEquals(255, img.getRGB(x, y) >>> 24, x + "," + y);
        }
    }

    @Test
    void assetsAndRegistrationPresent() throws Exception {
        BufferedImage tex = ImageIO.read(RES.resolve("assets/aamoreadditions/textures/block/phantomface_universal.png").toFile());
        assertEquals(16, tex.getWidth());
        assertEquals(16, tex.getHeight());
        String model = Files.readString(RES.resolve("assets/aamoreadditions/models/block/phantomface_universal.json"));
        assertEquals(19, model.split("\"from\"").length - 1);
        assertFalse(model.contains("actuallyadditions:block/phantomface"));
        assertTrue(Files.readString(RES.resolve("data/minecraft/tags/block/mineable/pickaxe.json")).contains("aamoreadditions:phantomface_universal"));
        assertTrue(Files.exists(RES.resolve("data/aamoreadditions/loot_table/blocks/phantomface_universal.json")));
        JsonObject blockstate = JsonParser.parseString(Files.readString(
                RES.resolve("assets/aamoreadditions/blockstates/phantomface_universal.json"))).getAsJsonObject();
        assertEquals("aamoreadditions:block/phantomface_universal",
                blockstate.getAsJsonObject("variants").getAsJsonObject("").get("model").getAsString());
        JsonObject itemModel = JsonParser.parseString(Files.readString(
                RES.resolve("assets/aamoreadditions/models/item/phantomface_universal.json"))).getAsJsonObject();
        assertEquals("aamoreadditions:block/phantomface_universal", itemModel.get("parent").getAsString());
        assertTrue(src("client/screen/UniversalPhantomfaceScreen.java").contains(
                "graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, this.imageWidth, this.imageHeight);"));
        String caps = src("block/ModBlocks.java");
        assertTrue(caps.contains("Capabilities.ItemHandler.BLOCK, PHANTOMFACE_UNIVERSAL_BE"));
        assertTrue(caps.contains("Capabilities.EnergyStorage.BLOCK, PHANTOMFACE_UNIVERSAL_BE"));
        assertTrue(caps.contains("Capabilities.FluidHandler.BLOCK, PHANTOMFACE_UNIVERSAL_BE"));
    }
}
