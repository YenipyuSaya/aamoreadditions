package com.aamoreadditions.laser;

import com.aamoreadditions.block.UniversalEnergyState;
import com.aamoreadditions.block.UniversalFluidState;
import com.aamoreadditions.block.UniversalLaserRelayBlockEntity;
import com.aamoreadditions.menu.UniversalLaserRelayMenu;
import com.aamoreadditions.p2p.P2PRedstoneMode;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityBase;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Stage 2 tests for Universal Laser Relay:
 * - Independent Energy / Fluid / Item states and NBT round-trips
 * - Default item priority = 20 and compass scoped strictly to item priority
 * - Pixel-exact PNG slot frame alignment for Fluid 12 (3x4), Item P2P 24 (6x4), Item Vanilla 12+12
 * - Strict FLR / ILR filter slot isolation (disjoint indices, active-state truth table, network guards)
 * - Clean removal of replaced Stage 1 scaffolding
 */
public class UniversalLaserRelayStage2Test {
    private static final int DARK_BEVEL = 0x373737;
    private static final int INNER_FILL = 0x8B8B8B;
    private static final int LIGHT_BEVEL = 0xFFFFFF;

    private static int rgb(BufferedImage img, int x, int y) {
        return img.getRGB(x, y) & 0xFFFFFF;
    }

    private static void assertSlotFrameExact(BufferedImage img, int panelOffsetX, int panelOffsetY,
                                             int slotX, int slotY, String label) {
        int gx = panelOffsetX + slotX;
        int gy = panelOffsetY + slotY;
        assertEquals(DARK_BEVEL, rgb(img, gx - 1, gy - 1), label + " top-left corner");
        assertEquals(DARK_BEVEL, rgb(img, gx + 7, gy - 1), label + " top border mid");
        assertEquals(DARK_BEVEL, rgb(img, gx - 1, gy + 7), label + " left border mid");
        assertEquals(INNER_FILL, rgb(img, gx, gy), label + " inner top-left");
        assertEquals(INNER_FILL, rgb(img, gx + 15, gy), label + " inner top-right");
        assertEquals(INNER_FILL, rgb(img, gx, gy + 15), label + " inner bottom-left");
        assertEquals(INNER_FILL, rgb(img, gx + 15, gy + 15), label + " inner bottom-right");
        assertEquals(INNER_FILL, rgb(img, gx + 8, gy + 8), label + " inner center");
        assertEquals(LIGHT_BEVEL, rgb(img, gx + 16, gy + 16), label + " bottom-right corner");
        assertEquals(LIGHT_BEVEL, rgb(img, gx + 7, gy + 16), label + " bottom border mid");
        assertEquals(LIGHT_BEVEL, rgb(img, gx + 16, gy + 7), label + " right border mid");
    }

    @Test
    void fluidTab12SlotsPixelExactAlignment() throws Exception {
        Path png = Path.of("src/main/resources/assets/aamoreadditions/textures/gui/gui_universal_relay.png");
        assertTrue(Files.exists(png), "gui_universal_relay.png must exist");
        BufferedImage img = ImageIO.read(png.toFile());
        assertEquals(256, img.getWidth());
        assertEquals(256, img.getHeight());

        assertEquals(61, UniversalLaserRelayMenu.FLUID_ORIGIN_X);
        assertEquals(6, UniversalLaserRelayMenu.FLUID_ORIGIN_Y);
        assertEquals(12, UniversalLaserRelayMenu.FLUID_COUNT);
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 3; col++) {
                int sx = UniversalLaserRelayMenu.FLUID_ORIGIN_X + col * 18;
                int sy = UniversalLaserRelayMenu.FLUID_ORIGIN_Y + row * 18;
                assertSlotFrameExact(img, 0, 100, sx, sy, "Fluid slot (" + col + "," + row + ")");
            }
        }
    }

    @Test
    void itemP2P24SlotsPixelExactAlignment() throws Exception {
        Path png = Path.of("src/main/resources/assets/aamoreadditions/textures/gui/gui_item_relay_advanced_p2p.png");
        assertTrue(Files.exists(png), "gui_item_relay_advanced_p2p.png must exist");
        BufferedImage img = ImageIO.read(png.toFile());

        assertEquals(34, UniversalLaserRelayMenu.ITEM_P2P_ORIGIN_X);
        assertEquals(6, UniversalLaserRelayMenu.ITEM_P2P_ORIGIN_Y);
        assertEquals(24, UniversalLaserRelayMenu.ITEM_P2P_COUNT);
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 6; col++) {
                int sx = UniversalLaserRelayMenu.ITEM_P2P_ORIGIN_X + col * 18;
                int sy = UniversalLaserRelayMenu.ITEM_P2P_ORIGIN_Y + row * 18;
                assertSlotFrameExact(img, 0, 0, sx, sy, "Item P2P slot (" + col + "," + row + ")");
            }
        }
    }

    @Test
    void itemVanillaLeftAndRight12SlotsMatchAAWhitelistAndDoNotOverlap() {
        assertEquals(20, UniversalLaserRelayMenu.ITEM_LEFT_ORIGIN_X);
        assertEquals(6, UniversalLaserRelayMenu.ITEM_LEFT_ORIGIN_Y);
        assertEquals(12, UniversalLaserRelayMenu.ITEM_LEFT_COUNT);
        assertEquals(104, UniversalLaserRelayMenu.ITEM_RIGHT_ORIGIN_X);
        assertEquals(6, UniversalLaserRelayMenu.ITEM_RIGHT_ORIGIN_Y);
        assertEquals(12, UniversalLaserRelayMenu.ITEM_RIGHT_COUNT);
        assertTrue(UniversalLaserRelayMenu.ITEM_LEFT_ORIGIN_X + 2 * 18 + 16 < UniversalLaserRelayMenu.ITEM_RIGHT_ORIGIN_X - 1);
    }

    @Test
    void filterSlotRangesAreStrictlyDisjointAndNeverCrossContaminate() {
        assertEquals(0, UniversalLaserRelayMenu.FLUID_START);
        assertEquals(12, UniversalLaserRelayMenu.ITEM_P2P_START);
        assertEquals(36, UniversalLaserRelayMenu.ITEM_LEFT_START);
        assertEquals(48, UniversalLaserRelayMenu.ITEM_RIGHT_START);
        assertEquals(60, UniversalLaserRelayMenu.INV_START);

        int[] tabs = {UniversalLaserRelayMenu.TAB_ENERGY, UniversalLaserRelayMenu.TAB_FLUID, UniversalLaserRelayMenu.TAB_ITEM};
        for (int tab : tabs) {
            for (boolean p2p : new boolean[]{false, true}) {
                for (int idx = 0; idx < UniversalLaserRelayMenu.INV_START; idx++) {
                    boolean actual = UniversalLaserRelayMenu.isFilterSlotActive(idx, tab, p2p);
                    boolean expected;
                    if (tab == UniversalLaserRelayMenu.TAB_ENERGY) {
                        expected = false;
                    } else if (tab == UniversalLaserRelayMenu.TAB_FLUID) {
                        expected = idx < 12;
                    } else {
                        expected = p2p ? (idx >= 12 && idx < 36) : (idx >= 36 && idx < 60);
                    }
                    assertEquals(expected, actual,
                            "slot=" + idx + " tab=" + tab + " p2p=" + p2p);
                }
                assertFalse(UniversalLaserRelayMenu.isFilterSlotActive(UniversalLaserRelayMenu.INV_START, tab, p2p));
                assertFalse(UniversalLaserRelayMenu.isFilterSlotActive(-1, tab, p2p));
            }
        }
    }

    @Test
    void energyAndFluidStatesAreIndependentAndRoundTripNbt() {
        UniversalEnergyState energy = new UniversalEnergyState(null);
        UniversalFluidState fluid = new UniversalFluidState(null);

        energy.aamoreadditions$setMode(Mode.INPUT_ONLY);
        energy.aamoreadditions$setChannel("power_main");
        energy.aamoreadditions$setRedstoneMode(P2PRedstoneMode.WITH_SIGNAL.ordinal());
        energy.aamoreadditions$setExtractAmount(12345);
        energy.aamoreadditions$setExtractRate(7);

        fluid.aamoreadditions$setMode(Mode.OUTPUT_ONLY);
        fluid.aamoreadditions$setChannel("coolant");
        fluid.aamoreadditions$setRedstoneMode(P2PRedstoneMode.WITHOUT_SIGNAL.ordinal());
        fluid.aamoreadditions$setDistMode(FluidDistMode.POLLING.ordinal());
        fluid.aamoreadditions$setExtractAmount(4000);
        fluid.aamoreadditions$setExtractRate(15);
        fluid.aamoreadditions$setPollPointer(3);
        fluid.aamoreadditions$fluidFilter().whitelist = false;
        fluid.aamoreadditions$fluidFilter().strictTags = true;
        fluid.aamoreadditions$fluidFilter().respectMod = true;
        fluid.aamoreadditions$fluidFilter().set(0, ResourceLocation.fromNamespaceAndPath("minecraft", "water"));
        fluid.aamoreadditions$fluidFilter().set(11, ResourceLocation.fromNamespaceAndPath("minecraft", "lava"));

        // Mutating fluid never affects energy and vice versa.
        assertEquals(Mode.INPUT_ONLY, energy.aamoreadditions$getMode());
        assertEquals("power_main", energy.aamoreadditions$channel());
        assertEquals(Mode.OUTPUT_ONLY, fluid.aamoreadditions$getMode());
        assertEquals("coolant", fluid.aamoreadditions$channel());

        CompoundTag energyTag = new CompoundTag();
        CompoundTag fluidTag = new CompoundTag();
        energy.write(energyTag, TileEntityBase.NBTType.SAVE_TILE);
        fluid.write(fluidTag, TileEntityBase.NBTType.SAVE_TILE);

        UniversalEnergyState energy2 = new UniversalEnergyState(null);
        UniversalFluidState fluid2 = new UniversalFluidState(null);
        energy2.read(energyTag, TileEntityBase.NBTType.SAVE_TILE);
        fluid2.read(fluidTag, TileEntityBase.NBTType.SAVE_TILE);

        assertEquals(Mode.INPUT_ONLY, energy2.aamoreadditions$getMode());
        assertEquals("power_main", energy2.aamoreadditions$channel());
        assertEquals(P2PRedstoneMode.WITH_SIGNAL.ordinal(), energy2.aamoreadditions$redstoneMode());
        assertEquals(12345, energy2.aamoreadditions$extractAmount());
        assertEquals(7, energy2.aamoreadditions$extractRate());

        assertEquals(Mode.OUTPUT_ONLY, fluid2.aamoreadditions$getMode());
        assertEquals("coolant", fluid2.aamoreadditions$channel());
        assertEquals(P2PRedstoneMode.WITHOUT_SIGNAL.ordinal(), fluid2.aamoreadditions$redstoneMode());
        assertEquals(FluidDistMode.POLLING.ordinal(), fluid2.aamoreadditions$distMode());
        assertEquals(4000, fluid2.aamoreadditions$extractAmount());
        assertEquals(15, fluid2.aamoreadditions$extractRate());
        assertEquals(3, fluid2.aamoreadditions$pollPointer());
        assertFalse(fluid2.aamoreadditions$fluidFilter().whitelist);
        assertTrue(fluid2.aamoreadditions$fluidFilter().strictTags);
        assertTrue(fluid2.aamoreadditions$fluidFilter().respectMod);
        assertEquals(ResourceLocation.fromNamespaceAndPath("minecraft", "water"), fluid2.aamoreadditions$fluidFilter().get(0));
        assertEquals(ResourceLocation.fromNamespaceAndPath("minecraft", "lava"), fluid2.aamoreadditions$fluidFilter().get(11));
        assertNull(fluid2.aamoreadditions$fluidFilter().get(5));
    }

    @Test
    void defaultItemPriorityIs20AndCompassOnlyTouchesItemPriority() throws Exception {
        assertEquals(20, UniversalLaserRelayBlockEntity.DEFAULT_ITEM_PRIORITY);
        String beSrc = Files.readString(Path.of("src/main/java/com/aamoreadditions/block/UniversalLaserRelayBlockEntity.java"));
        assertTrue(beSrc.contains("this.priority = DEFAULT_ITEM_PRIORITY;"));
        assertTrue(beSrc.contains("super.onCompassAction(player);"));
        assertFalse(Files.exists(Path.of("src/main/java/com/aamoreadditions/block/UniversalChannelSettings.java")));
    }

    @Test
    void networkFilterHandlersEnforceActiveTabIsolation() throws Exception {
        String netSrc = Files.readString(Path.of("src/main/java/com/aamoreadditions/network/ModNetwork.java"));
        assertTrue(netSrc.contains("ulrMenu.getActiveTab() != com.aamoreadditions.menu.UniversalLaserRelayMenu.TAB_FLUID"));
        assertTrue(netSrc.contains("ulrMenu.getActiveTab() != com.aamoreadditions.menu.UniversalLaserRelayMenu.TAB_ITEM"));
        assertTrue(netSrc.contains("UniversalRelayTabPayload"));
    }
}
