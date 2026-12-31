package com.aamoreadditions.crusher;

import com.aamoreadditions.recipe.OutputChoices;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CrusherOutputLogicTest {

    @Test
    void layoutPreservesOriginalSlotIndices() {
        // Single: 0=in, 1..2=orig out, 3..4=new out
        assertEquals(5, CrusherLayout.inventorySize(false));
        assertArrayEquals(new int[]{1, 2, 3, 4}, CrusherLayout.outputSlots(false, 0));
        assertFalse(CrusherLayout.isOutputSlot(false, 0));
        for (int s : new int[]{1, 2, 3, 4}) assertTrue(CrusherLayout.isOutputSlot(false, s));

        // Double: 0=in1, 1..2=orig out1, 3=in2, 4..5=orig out2, 6..7=new out1, 8..9=new out2
        assertEquals(10, CrusherLayout.inventorySize(true));
        assertArrayEquals(new int[]{1, 2, 6, 7}, CrusherLayout.outputSlots(true, 0));
        assertArrayEquals(new int[]{4, 5, 8, 9}, CrusherLayout.outputSlots(true, 1));
        assertFalse(CrusherLayout.isOutputSlot(true, 0));
        assertFalse(CrusherLayout.isOutputSlot(true, 3));
        for (int s : new int[]{1, 2, 4, 5, 6, 7, 8, 9}) assertTrue(CrusherLayout.isOutputSlot(true, s));
    }

    @Test
    void canFitAllSupportsFourDistinctOutputsAndBuffering() {
        List<CrusherOutputLogic.SlotState> empty4 = List.of(
                new CrusherOutputLogic.SlotState(null, 0, 64),
                new CrusherOutputLogic.SlotState(null, 0, 64),
                new CrusherOutputLogic.SlotState(null, 0, 64),
                new CrusherOutputLogic.SlotState(null, 0, 64)
        );
        List<CrusherOutputLogic.OutputEntry> fourDistinct = List.of(
                new CrusherOutputLogic.OutputEntry("a:item1", 1, 64, 1.0f),
                new CrusherOutputLogic.OutputEntry("a:item2", 1, 64, 0.5f),
                new CrusherOutputLogic.OutputEntry("a:item3", 1, 64, 0.25f),
                new CrusherOutputLogic.OutputEntry("a:item4", 1, 64, 0.1f)
        );
        assertTrue(CrusherOutputLogic.canFitAll(empty4, fourDistinct));

        // Buffering: slot 0 full (64 iron dust), slot 1 has 55 iron dust, slot 2 empty -> raw block 13+2+2=17 fits!
        List<CrusherOutputLogic.SlotState> buffered = List.of(
                new CrusherOutputLogic.SlotState("c:iron_dust", 64, 64),
                new CrusherOutputLogic.SlotState("c:iron_dust", 55, 64),
                new CrusherOutputLogic.SlotState(null, 0, 64),
                new CrusherOutputLogic.SlotState("other:stone", 64, 64)
        );
        List<CrusherOutputLogic.OutputEntry> rawBlock = List.of(
                new CrusherOutputLogic.OutputEntry("c:iron_dust", 13, 64, 1.0f),
                new CrusherOutputLogic.OutputEntry("c:iron_dust", 2, 64, 0.5f),
                new CrusherOutputLogic.OutputEntry("c:iron_dust", 2, 64, 0.25f)
        );
        assertTrue(CrusherOutputLogic.canFitAll(buffered, rawBlock));

        // If slot 2 is also occupied by another item, 9 room left < 17 worst-case -> must reject to avoid voiding
        List<CrusherOutputLogic.SlotState> tooFull = List.of(
                new CrusherOutputLogic.SlotState("c:iron_dust", 64, 64),
                new CrusherOutputLogic.SlotState("c:iron_dust", 55, 64),
                new CrusherOutputLogic.SlotState("other:dirt", 1, 64),
                new CrusherOutputLogic.SlotState("other:stone", 64, 64)
        );
        assertFalse(CrusherOutputLogic.canFitAll(tooFull, rawBlock));
    }

    @Test
    void rollAndInsertFourTenPercentNoBase() {
        List<CrusherOutputLogic.SlotState> slots = List.of(
                new CrusherOutputLogic.SlotState(null, 0, 64),
                new CrusherOutputLogic.SlotState(null, 0, 64),
                new CrusherOutputLogic.SlotState(null, 0, 64),
                new CrusherOutputLogic.SlotState(null, 0, 64)
        );
        List<CrusherOutputLogic.OutputEntry> thorium = List.of(
                new CrusherOutputLogic.OutputEntry("create_new_age:radioactive_thorium", 1, 64, 0.1f),
                new CrusherOutputLogic.OutputEntry("create_new_age:radioactive_thorium", 1, 64, 0.1f),
                new CrusherOutputLogic.OutputEntry("create_new_age:radioactive_thorium", 1, 64, 0.1f),
                new CrusherOutputLogic.OutputEntry("create_new_age:radioactive_thorium", 1, 64, 0.1f)
        );
        // All rolls >= 0.1 -> 0 output (no guaranteed base)
        CrusherOutputLogic.rollAndInsert(slots, thorium, new float[]{0.1f, 0.5f, 0.9f, 0.2f});
        assertTrue(slots.stream().allMatch(CrusherOutputLogic.SlotState::isEmpty));

        // 2 rolls < 0.1 -> 2 items merged into slot 0
        CrusherOutputLogic.rollAndInsert(slots, thorium, new float[]{0.05f, 0.5f, 0.09f, 0.2f});
        assertEquals("create_new_age:radioactive_thorium", slots.get(0).itemKey);
        assertEquals(2, slots.get(0).count);
        assertTrue(slots.get(1).isEmpty());
    }

    @Test
    void multiRowOutputChoicesAndCombinedButtonLook() {
        OutputChoices choices = new OutputChoices();
        Map<String, List<String>> lane1 = new LinkedHashMap<>();
        lane1.put("c:dusts/iron", List.of("modA:iron_dust", "modB:iron_dust"));
        lane1.put("c:dusts/tin", List.of("modA:tin_dust")); // single candidate -> ignored

        Map<String, List<String>> lane2 = new LinkedHashMap<>();
        lane2.put("c:dusts/copper", List.of("modA:copper_dust", "modB:copper_dust"));
        lane2.put("c:dusts/iron", List.of("modA:iron_dust", "modB:iron_dust")); // duplicate across lanes -> deduped

        var rows = CrusherOutputLogic.collectActiveRows(List.of(lane1, lane2), choices);
        assertEquals(2, rows.size());
        assertEquals("c:dusts/iron", rows.get(0).tagId());
        assertEquals("c:dusts/copper", rows.get(1).tagId());
        assertEquals(OutputChoices.Look.ALERT, CrusherOutputLogic.combinedButtonLook(rows));
        assertTrue(CrusherOutputLogic.isLaneBlocked(lane1, choices));

        // Choose iron only -> lane1 unblocked, but overall button still ALERT because lane2 copper is unchosen
        choices.choose("c:dusts/iron", "modB:iron_dust", lane1.get("c:dusts/iron"));
        assertFalse(CrusherOutputLogic.isLaneBlocked(lane1, choices));
        assertTrue(CrusherOutputLogic.isLaneBlocked(lane2, choices));
        rows = CrusherOutputLogic.collectActiveRows(List.of(lane1, lane2), choices);
        assertEquals(OutputChoices.Look.ALERT, CrusherOutputLogic.combinedButtonLook(rows));

        // Choose copper -> both lanes unblocked, button turns CHECK
        choices.choose("c:dusts/copper", "modA:copper_dust", lane2.get("c:dusts/copper"));
        rows = CrusherOutputLogic.collectActiveRows(List.of(lane1, lane2), choices);
        assertEquals(OutputChoices.Look.CHECK, CrusherOutputLogic.combinedButtonLook(rows));

        // No multi-candidate rows -> DARK
        assertEquals(OutputChoices.Look.DARK, CrusherOutputLogic.combinedButtonLook(List.of()));
    }
}
