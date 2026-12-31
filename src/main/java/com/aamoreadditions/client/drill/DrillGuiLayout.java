package com.aamoreadditions.client.drill;

import com.aamoreadditions.drill.DrillUpgradeSlots;

/** Centered two-column, four-row drill panel, seamlessly joined to AA inventory. */
public final class DrillGuiLayout {
    public static final int IMAGE_WIDTH = 176;
    public static final int UPPER_WIDTH = 72;
    public static final int UPPER_X = (IMAGE_WIDTH - UPPER_WIDTH) / 2;
    public static final int UPPER_HEIGHT = 96;
    public static final int GRID_COLS = 2;
    public static final int GRID_ROWS = 4;
    public static final int GRID_SLOTS = DrillUpgradeSlots.COUNT;
    public static final int SLOT_START_X = (IMAGE_WIDTH - GRID_COLS * 18) / 2 + 1;
    public static final int SLOT_START_Y = 20;
    public static final int SLOT_COL_STEP = 18;
    public static final int SLOT_ROW_STEP = 18;
    public static final int INV_Y = 108;
    public static final int IMAGE_HEIGHT = INV_Y + 86;
    public static final int INV_SLOT_START_X = 8;
    public static final int INV_SLOT_START_Y = INV_Y + 4;
    public static final int HOTBAR_SLOT_Y = INV_Y + 62;
    public static final int SUBTLE_DIM_ARGB = 0x33000000;

    private DrillGuiLayout() {}

    public static int computeLeftPos(int screenWidth) { return (screenWidth - IMAGE_WIDTH) / 2; }
    public static int computeTopPos(int screenHeight) { return (screenHeight - IMAGE_HEIGHT) / 2; }
    public static float headingScale(int textWidth) {
        return Math.min(1f, (UPPER_WIDTH - 8f) / Math.max(1, textWidth));
    }
    public static float headingLeft(int textWidth) {
        return (IMAGE_WIDTH - textWidth * headingScale(textWidth)) / 2f;
    }
    public static int upgradeSlotX(int index) { return SLOT_START_X + index % GRID_COLS * SLOT_COL_STEP; }
    public static int upgradeSlotY(int index) { return SLOT_START_Y + index / GRID_COLS * SLOT_ROW_STEP; }
}
