package com.aamoreadditions.crusher;

/**
 * Slot index & GUI coordinate constants for the 4-slot Crusher overhaul (Minecraft-free).
 * Preserves AA's original slot indices (Single: 0..2, Double: 0..5) so existing worlds keep
 * every item in its exact slot when upgrading inventory size (Single: 3->5, Double: 6->10).
 */
public final class CrusherLayout {
    private CrusherLayout() {}

    // --- Inventory slot indices ---
    public static final int SLOT_INPUT_1 = 0;
    public static final int SLOT_OUTPUT_1_1 = 1;
    public static final int SLOT_OUTPUT_1_2 = 2;

    public static final int SINGLE_SLOT_OUTPUT_1_3 = 3;
    public static final int SINGLE_SLOT_OUTPUT_1_4 = 4;
    public static final int SINGLE_INV_SIZE = 5;

    public static final int DOUBLE_SLOT_INPUT_2 = 3;
    public static final int DOUBLE_SLOT_OUTPUT_2_1 = 4;
    public static final int DOUBLE_SLOT_OUTPUT_2_2 = 5;
    public static final int DOUBLE_SLOT_OUTPUT_1_3 = 6;
    public static final int DOUBLE_SLOT_OUTPUT_1_4 = 7;
    public static final int DOUBLE_SLOT_OUTPUT_2_3 = 8;
    public static final int DOUBLE_SLOT_OUTPUT_2_4 = 9;
    public static final int DOUBLE_INV_SIZE = 10;

    private static final int[] SINGLE_OUT_1 = {SLOT_OUTPUT_1_1, SLOT_OUTPUT_1_2, SINGLE_SLOT_OUTPUT_1_3, SINGLE_SLOT_OUTPUT_1_4};
    private static final int[] DOUBLE_OUT_1 = {SLOT_OUTPUT_1_1, SLOT_OUTPUT_1_2, DOUBLE_SLOT_OUTPUT_1_3, DOUBLE_SLOT_OUTPUT_1_4};
    private static final int[] DOUBLE_OUT_2 = {DOUBLE_SLOT_OUTPUT_2_1, DOUBLE_SLOT_OUTPUT_2_2, DOUBLE_SLOT_OUTPUT_2_3, DOUBLE_SLOT_OUTPUT_2_4};

    public static int inventorySize(boolean isDouble) {
        return isDouble ? DOUBLE_INV_SIZE : SINGLE_INV_SIZE;
    }

    public static int[] outputSlots(boolean isDouble, int lane) {
        if (!isDouble) return SINGLE_OUT_1;
        return lane == 0 ? DOUBLE_OUT_1 : DOUBLE_OUT_2;
    }

    public static int inputSlot(boolean isDouble, int lane) {
        return (!isDouble || lane == 0) ? SLOT_INPUT_1 : DOUBLE_SLOT_INPUT_2;
    }

    public static boolean isOutputSlot(boolean isDouble, int slot) {
        if (!isDouble) {
            return slot == SLOT_OUTPUT_1_1 || slot == SLOT_OUTPUT_1_2
                    || slot == SINGLE_SLOT_OUTPUT_1_3 || slot == SINGLE_SLOT_OUTPUT_1_4;
        }
        return slot == SLOT_OUTPUT_1_1 || slot == SLOT_OUTPUT_1_2
                || slot == DOUBLE_SLOT_OUTPUT_1_3 || slot == DOUBLE_SLOT_OUTPUT_1_4
                || slot == DOUBLE_SLOT_OUTPUT_2_1 || slot == DOUBLE_SLOT_OUTPUT_2_2
                || slot == DOUBLE_SLOT_OUTPUT_2_3 || slot == DOUBLE_SLOT_OUTPUT_2_4;
    }

    // --- GUI coordinates (approved v2: panel +14px, 99px energy bar, 2x2 outputs) ---
    public static final int DELTA_H = 14;
    public static final int PANEL_HEIGHT = 107;        // was 93
    public static final int INVENTORY_HEIGHT = 86;
    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = PANEL_HEIGHT + INVENTORY_HEIGHT; // 193

    public static final int ENERGY_Y = 5;
    public static final int ENERGY_WIDTH = 18;
    public static final int ENERGY_HEIGHT = 99;        // was 85 (+14), bottom at y=103 (3px above inv)
    public static final int ENERGY_FILL_HEIGHT = 97;   // was 83 (+14)

    public static final int INV_MAIN_Y = 111;          // was 97 (+14)
    public static final int INV_HOTBAR_Y = 169;        // was 155 (+14)

    // 2x2 output slot inner (16x16) coordinates
    public static final int[][] SINGLE_OUT_POS = {{71, 68}, {89, 68}, {71, 86}, {89, 86}};
    public static final int[][] DOUBLE_OUT_1_POS = {{42, 68}, {60, 68}, {42, 86}, {60, 86}};
    public static final int[][] DOUBLE_OUT_2_POS = {{100, 68}, {118, 68}, {100, 86}, {118, 86}};

    // Single 10x10 output-selection button directly below info button (y=15 -> y=26)
    public static final int SEL_SIZE = 10;
    public static final int SEL_Y = 26;
    public static int selectButtonX(boolean isDouble) { return isDouble ? 134 : 124; }
}
