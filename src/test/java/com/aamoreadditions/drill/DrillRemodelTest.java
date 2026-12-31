package com.aamoreadditions.drill;

import com.aamoreadditions.client.drill.Drill3DGeometry;
import com.aamoreadditions.client.drill.DrillAnimationState;
import com.aamoreadditions.client.drill.DrillGuiLayout;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DrillRemodelTest {

    private static DrillAnimationState.Inputs idleInputs() {
        return new DrillAnimationState.Inputs(
                true, 0, "actuallyadditions:drill_light_blue",
                false, false, false, false, 0f, false, 0f
        );
    }

    @Test
    void combatStatsReach12DamageAnd08Speed() {
        assertEquals(12.0D,
                DrillCombatStats.PLAYER_BASE_ATTACK_DAMAGE + DrillCombatStats.POWERED_ATTACK_DAMAGE_MODIFIER,
                1e-6);
        assertEquals(0.8D,
                DrillCombatStats.PLAYER_BASE_ATTACK_SPEED + DrillCombatStats.ATTACK_SPEED_MODIFIER,
                1e-6);
        assertEquals(11.0D, DrillCombatStats.POWERED_ATTACK_DAMAGE_MODIFIER, 1e-6);
        assertEquals(-3.2D, DrillCombatStats.ATTACK_SPEED_MODIFIER, 1e-6);
    }

    @Test
    void all16DrillColorsAreMappedAndDistinct() {
        assertEquals(16, DrillColorPalette.allColors().size());
        assertEquals(0x5BC4F5, DrillColorPalette.colorForPath("drill_light_blue"));
        Set<Integer> unique = new HashSet<>(DrillColorPalette.allColors().values());
        assertEquals(16, unique.size(), "All 16 drill dye colors must be distinct");
        assertEquals(DrillColorPalette.DEFAULT_LIGHT_BLUE, DrillColorPalette.colorForPath("unknown_drill"));
    }

    @Test
    void miningSpinRampsIn10TicksCoastsIn40TicksAndResetsImmediatelyOnSwitch() {
        DrillAnimationState state = new DrillAnimationState();
        DrillAnimationState.Inputs mining = new DrillAnimationState.Inputs(
                true, 0, "actuallyadditions:drill_light_blue",
                true, false, false, false, 0f, false, 0f
        );

        // 10-tick ramp-up
        for (int i = 0; i < DrillAnimationState.SPIN_RAMP_TICKS; i++) {
            state.tick(mining);
        }
        assertEquals(1.0f, state.getSpinNorm(), 1e-5f);
        assertTrue(state.getSpinAngle() > 0f);

        // 20 ticks of coasting -> halfway down (0.5)
        for (int i = 0; i < 20; i++) {
            state.tick(idleInputs());
        }
        assertEquals(0.5f, state.getSpinNorm(), 1e-4f);

        // Seamlessly re-trigger mid-coast -> climbs back up from 0.5 without resetting to 0
        state.tick(mining);
        assertEquals(0.6f, state.getSpinNorm(), 1e-4f);

        // Full 40-tick coast from 1.0 reaches 0.0
        for (int i = 0; i < 10; i++) state.tick(mining);
        assertEquals(1.0f, state.getSpinNorm(), 1e-5f);
        for (int i = 0; i < DrillAnimationState.SPIN_COAST_TICKS; i++) {
            state.tick(idleInputs());
        }
        assertEquals(0.0f, state.getSpinNorm(), 1e-5f);

        // Instant stop & reset on hotbar slot switch
        for (int i = 0; i < 10; i++) state.tick(mining);
        assertEquals(1.0f, state.getSpinNorm(), 1e-5f);
        state.tick(new DrillAnimationState.Inputs(
                true, 1, "actuallyadditions:drill_light_blue",
                false, false, false, false, 0f, false, 0f
        ));
        assertEquals(0.0f, state.getSpinNorm(), 1e-5f);
        assertEquals(0.0f, state.getSpinAngle(), 1e-5f);

        // Instant stop & reset on dropping / losing drill
        for (int i = 0; i < 10; i++) state.tick(mining);
        state.tick(new DrillAnimationState.Inputs(
                false, 1, "", false, false, false, false, 0f, false, 0f
        ));
        assertEquals(0.0f, state.getSpinNorm(), 1e-5f);
    }

    @Test
    void attackAnimationRuns25TicksWithOuterArcAndReturnsToRest() {
        DrillAnimationState state = new DrillAnimationState();
        state.tick(idleInputs());
        state.triggerAttack();

        float minDx = 0f;
        float minDy = 0f;
        for (int t = 0; t < DrillAnimationState.ATTACK_DURATION_TICKS; t++) {
            DrillAnimationState.Pose p = state.sample(0.5f);
            minDx = Math.min(minDx, p.dx());
            minDy = Math.min(minDy, p.dy());
            state.tick(idleInputs());
        }
        assertTrue(minDx < -22.0f, "Attack must sweep far left along outer arc, got minDx=" + minDx);
        assertTrue(minDy < -10.0f, "Attack must dip below viewport on return arc, got minDy=" + minDy);
        assertEquals(-1, state.getAttackTick(), "Attack must finish after 25 ticks");

        DrillAnimationState.Pose rest = state.sample(1.0f);
        assertEquals(0f, rest.dx(), 1e-3f);
        assertEquals(0f, rest.dy(), 1e-3f);
    }

    @Test
    void jumpTransitionIsSnappyUnderOneSecondAndCloserToCamera() {
        DrillAnimationState state = new DrillAnimationState();
        DrillAnimationState.Inputs airborne = new DrillAnimationState.Inputs(
                true, 0, "actuallyadditions:drill_light_blue",
                false, true, false, false, 0f, false, 0.3f
        );

        // Reaches full tuck well under 1 second (4 ticks = 0.20s)
        for (int i = 0; i < 5; i++) state.tick(airborne);
        assertEquals(1.0f, state.getJumpBlend(), 1e-5f);
        DrillAnimationState.Pose p = state.sample(1.0f);
        assertEquals(0.0f, p.roll(), 1e-3f);
        assertEquals(15f, p.pitch(), 1e-3f);
        assertTrue(p.dz() > 0f, "Jump pose should be closer to camera (larger) than resting, got dz=" + p.dz());
        assertEquals(-0.6f, p.dx(), 1e-3f);

        // Returns to rest well under 1 second (5 ticks = 0.25s)
        for (int i = 0; i < 6; i++) state.tick(idleInputs());
        assertEquals(0.0f, state.getJumpBlend(), 1e-5f);
    }

    @Test
    void walkBobIsDisabledWhenBobViewIsOff() {
        DrillAnimationState state = new DrillAnimationState();
        DrillAnimationState.Inputs walkNoBob = new DrillAnimationState.Inputs(
                true, 0, "actuallyadditions:drill_light_blue",
                false, false, false, false, 1.0f, true, -0.4f
        );
        for (int i = 0; i < 15; i++) state.tick(walkNoBob);
        DrillAnimationState.Pose pOff = state.sample(1.0f);
        assertEquals(0f, pOff.dx(), 1e-5f);
        assertEquals(0f, pOff.dy(), 1e-5f);
        assertEquals(0f, pOff.roll(), 1e-5f);

        DrillAnimationState.Inputs walkWithBob = new DrillAnimationState.Inputs(
                true, 0, "actuallyadditions:drill_light_blue",
                false, false, false, true, 1.0f, true, -0.4f
        );
        for (int i = 0; i < 15; i++) state.tick(walkWithBob);
        DrillAnimationState.Pose pOn = state.sample(1.0f);
        assertTrue(Math.abs(pOn.dx()) + Math.abs(pOn.dy()) + Math.abs(pOn.roll()) > 0.05f);
    }

    @Test
    void upgradeSlotOpensHatch112DegAndPopsCoreWithoutFloating() {
        DrillAnimationState state = new DrillAnimationState();
        DrillAnimationState.Inputs open = new DrillAnimationState.Inputs(
                true, 0, "actuallyadditions:drill_light_blue",
                false, false, true, false, 0f, false, 0f
        );
        for (int i = 0; i < 20; i++) state.tick(open);
        DrillAnimationState.Pose p = state.sample(1.0f);
        assertEquals(112.0f, p.hatchDeg(), 1e-3f);
        assertEquals(5.25f, p.coreLiftPx(), 1e-3f);
        // Lower plate remains engaged in the bay at full lift.
        assertTrue(5.20f + p.coreLiftPx() < 11.0f, "Core lower plate must stay seated in body");

        for (int i = 0; i < 20; i++) state.tick(idleInputs());
        DrillAnimationState.Pose closed = state.sample(1.0f);
        assertEquals(0f, closed.hatchDeg(), 1e-3f);
        assertEquals(0f, closed.coreLiftPx(), 1e-3f);
    }

    @Test
    void geometryPartitionsAreCompleteAndTintsOnlyTwoParts() {
        assertFalse(Drill3DGeometry.STATIC_BODY.isEmpty());
        assertEquals(4, Drill3DGeometry.TINTED_PARTS.size(),
                "Only right-side panel (3 cubes) + left side-handle end cap (1 cube) should be tinted");
        assertFalse(Drill3DGeometry.ENERGY_GLOW.isEmpty());
        assertFalse(Drill3DGeometry.DRILL_HEAD_ATLAS.isEmpty());
        assertFalse(Drill3DGeometry.DRILL_HEAD_DIAMOND.isEmpty());
        assertFalse(Drill3DGeometry.DRILL_HEAD_DIAMOND_GROOVE.isEmpty());
        assertEquals(3, Drill3DGeometry.UPGRADE_HATCH.size());
        assertEquals(7, Drill3DGeometry.UPGRADE_CORE_BODY.size());
        assertEquals(2, Drill3DGeometry.UPGRADE_CORE_GLOW.size());
    }

    @Test
    void guiLayoutPositionsEightSlotsInCenter() {
        int left = DrillGuiLayout.computeLeftPos(480);
        assertEquals(480, left * 2 + DrillGuiLayout.IMAGE_WIDTH);
        assertEquals(0x33, DrillGuiLayout.SUBTLE_DIM_ARGB >>> 24);
        assertEquals(8, DrillGuiLayout.GRID_SLOTS);
        assertTrue(DrillGuiLayout.upgradeSlotX(1) > DrillGuiLayout.upgradeSlotX(0));
        assertTrue(DrillGuiLayout.upgradeSlotY(2) > DrillGuiLayout.upgradeSlotY(0));
    }
}
