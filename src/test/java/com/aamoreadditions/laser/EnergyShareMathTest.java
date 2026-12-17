package com.aamoreadditions.laser;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class EnergyShareMathTest {
    @Test
    void weightedThreeReceiversWithDoubleA() {
        // A weight 2, B 1, C 1 → 4 slots, 1000 → 250 each slot → A 500, B 250, C 250
        int[] weights = {2, 1, 1};
        int[] slots = EnergyShareMath.expandSlots(weights);
        assertEquals(4, slots.length);
        int[] can = new int[slots.length];
        java.util.Arrays.fill(can, 1000);
        List<EnergyShareMath.Share> plan = EnergyShareMath.plan(1000, weights, can);
        int[] got = new int[3];
        for (EnergyShareMath.Share s : plan) got[slots[s.slot()]] += s.amount();
        assertEquals(500, got[0]);
        assertEquals(250, got[1]);
        assertEquals(250, got[2]);
        assertEquals(1000, EnergyShareMath.plannedTotal(plan));
    }

    @Test
    void redistributeUnusedShare() {
        // 3 equal slots, 999 → 333 each; A can only take 50 → leftover redistributed
        int[] weights = {1, 1, 1};
        int[] can = {50, 1000, 1000};
        List<EnergyShareMath.Share> plan = EnergyShareMath.plan(999, weights, can);
        int[] got = new int[3];
        int[] slots = EnergyShareMath.expandSlots(weights);
        for (EnergyShareMath.Share s : plan) got[slots[s.slot()]] += s.amount();
        assertEquals(50, got[0]);
        assertEquals(999, got[0] + got[1] + got[2]);
        assertTrue(got[1] >= 333);
        assertTrue(got[2] >= 333);
    }

    @Test
    void remainderStaysOutOfPlan() {
        int[] weights = {1, 1, 1};
        int[] can = {1000, 1000, 1000};
        List<EnergyShareMath.Share> plan = EnergyShareMath.plan(1000, weights, can);
        // 1000/3 = 333, remainder 1 never planned
        assertEquals(999, EnergyShareMath.plannedTotal(plan));
    }

    @Test
    void rangedDistanceFormula() {
        assertEquals(92, LaserRelayConfig.rangedDistance(48)); // 48+24+20
        assertEquals(56, LaserRelayConfig.rangedDistance(24)); // 24+12+20
        // odd: 15 → 15 + ceil(7.5)=8 + 20 = 43
        assertEquals(43, LaserRelayConfig.rangedDistance(15));
    }
    @Test
    void sharedMachineRoomCoversSumKeepsPlanned() {
        int[] planned = {300, 300};
        int[][] coords = {{5, 0, 0}, {1, 0, 0}};
        assertArrayEquals(new int[]{300, 300}, EnergyShareMath.allocateSharedMachine(planned, coords, 600));
        assertArrayEquals(new int[]{300, 300}, EnergyShareMath.allocateSharedMachine(planned, coords, 5000));
    }

    @Test
    void sharedMachineRoomShortOnlyBestRankDelivers() {
        int[] planned = {300, 300, 300};
        // ranks: index 2 has smallest Y
        int[][] coords = {{4, 0, 0}, {2, 9, 0}, {1, 9, 9}};
        assertArrayEquals(new int[]{0, 0, 500}, EnergyShareMath.allocateSharedMachine(planned, coords, 500));
    }

    @Test
    void sharedMachineRankTieBreaksByZThenX() {
        int[] planned = {100, 100, 100};
        int[][] coords = {{3, 2, 0}, {3, 1, 7}, {3, 1, 5}};
        assertArrayEquals(new int[]{0, 0, 250}, EnergyShareMath.allocateSharedMachine(planned, coords, 250));
    }

    @Test
    void sharedMachineBestNeverExceedsPlannedSum() {
        int[] planned = {50, 50};
        int[][] coords = {{0, 0, 0}, {1, 0, 0}};
        int[] got = EnergyShareMath.allocateSharedMachine(planned, coords, 1000 - 901); // room 99 < 100
        assertEquals(99, got[0]);
        assertEquals(0, got[1]);
        assertArrayEquals(new int[]{0, 0}, EnergyShareMath.allocateSharedMachine(planned, coords, 0));
    }
}
