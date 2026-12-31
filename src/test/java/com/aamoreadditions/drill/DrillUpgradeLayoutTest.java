package com.aamoreadditions.drill;
import com.aamoreadditions.client.drill.DrillGuiLayout;
import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;
class DrillUpgradeLayoutTest {
    @Test void allEightCellsFitAndNoInventoryOverlap() {
        assertEquals(8,DrillUpgradeSlots.COUNT);
        assertEquals(44,DrillUpgradeSlots.COUNT+DrillUpgradeSlots.PLAYER_INVENTORY_COUNT+DrillUpgradeSlots.HOTBAR_COUNT);
        assertEquals(DrillUpgradeSlots.COUNT,DrillGuiLayout.GRID_SLOTS);
        var seen=new HashSet<String>();
        for(int i=0;i<DrillUpgradeSlots.COUNT;i++) {
            int x=DrillGuiLayout.upgradeSlotX(i),y=DrillGuiLayout.upgradeSlotY(i);
            assertTrue(x>=DrillGuiLayout.UPPER_X+1 && x+16<DrillGuiLayout.UPPER_X+DrillGuiLayout.UPPER_WIDTH);
            assertTrue(y>=17&&y+16<DrillGuiLayout.UPPER_HEIGHT);
            assertTrue(seen.add(x+","+y));
        }
        assertEquals(DrillGuiLayout.IMAGE_WIDTH,
                DrillGuiLayout.upgradeSlotX(0)-1+DrillGuiLayout.upgradeSlotX(1)+17);
        assertEquals(72,DrillGuiLayout.UPPER_WIDTH);
        assertEquals(DrillGuiLayout.IMAGE_WIDTH,2*DrillGuiLayout.UPPER_X+DrillGuiLayout.UPPER_WIDTH);
        assertEquals(20,100*(DrillGuiLayout.SUBTLE_DIM_ARGB>>>24)/255);
        assertEquals(0,DrillGuiLayout.computeLeftPos(176));
        assertEquals(DrillGuiLayout.IMAGE_HEIGHT+2*DrillGuiLayout.computeTopPos(600),600);
    }
    @Test void titleAndBothPanelsShareExactlyTheSameCenter() {
        assertEquals(88f,DrillGuiLayout.UPPER_X + DrillGuiLayout.UPPER_WIDTH/2f);
        assertEquals(88f,(DrillGuiLayout.upgradeSlotX(0)-1 + DrillGuiLayout.upgradeSlotX(1)+17)/2f);
        assertEquals(88f,(DrillGuiLayout.INV_SLOT_START_X-1 + DrillGuiLayout.INV_SLOT_START_X+8*18+17)/2f);
        for(int width : new int[]{24,64,71,90,150}) {
            float scaled = width * DrillGuiLayout.headingScale(width);
            float left = DrillGuiLayout.headingLeft(width);
            assertEquals(88f,left+scaled/2f,1e-5);
            assertTrue(left >= DrillGuiLayout.UPPER_X+4-1e-5);
            assertTrue(left+scaled <= DrillGuiLayout.UPPER_X+DrillGuiLayout.UPPER_WIDTH-4+1e-5);
        }
    }
}
