package com.aamoreadditions.drill;

import com.aamoreadditions.client.drill.DrillAnimationState;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DrillAnimationContinuityTest {
    private static final float EPS = 1e-3f;
    private static DrillAnimationState.Inputs input(boolean mine, boolean air, boolean gui,
                                                     boolean bob, float speed, float vy) {
        return new DrillAnimationState.Inputs(true, 0, "actuallyadditions:drill_light_blue",
                mine, air, gui, bob, speed, false, vy);
    }
    private static DrillAnimationState.Inputs idle() {
        return input(false, false, false, false, 0f, 0f);
    }
    private static void equalPose(DrillAnimationState.Pose a, DrillAnimationState.Pose b, float tolerance) {
        assertEquals(a.dx(), b.dx(), tolerance, "x");
        assertEquals(a.dy(), b.dy(), tolerance, "y");
        assertEquals(a.dz(), b.dz(), tolerance, "z");
        assertEquals(a.pitch(), b.pitch(), tolerance, "pitch");
        assertEquals(a.yaw(), b.yaw(), tolerance, "yaw");
        assertEquals(a.roll(), b.roll(), tolerance, "roll");
        assertEquals(a.axialTwist(), b.axialTwist(), tolerance, "axial twist");
        assertEquals(a.spinDeg(), b.spinDeg(), tolerance, "spin");
        assertEquals(a.hatchDeg(), b.hatchDeg(), tolerance, "hatch");
        assertEquals(a.coreLiftPx(), b.coreLiftPx(), tolerance, "core");
        assertEquals(a.vibration(), b.vibration(), tolerance, "vibration");
    }

    @Test void sweepAndReturnMatchAtEveryPhaseBoundary() {
        var state = new DrillAnimationState();
        state.tick(idle());
        state.triggerAttack();
        float minX = 0f, minY = 0f;
        var previous = state.sample(1f);
        for (int t = 1; t <= 26; t++) {
            state.tick(idle());
            equalPose(previous, state.sample(0), EPS);
            // Near the phase join, the complete pose should converge from either side.
            if (t == DrillAnimationState.ATTACK_SWEEP_TICKS || t == 25)
                equalPose(state.sample(0.999f), state.sample(1f), 0.01f);
            for (int sub = 0; sub <= 100; sub++) {
                var pose = state.sample(sub / 100f);
                minX = Math.min(minX, pose.dx());
                minY = Math.min(minY, pose.dy());
            }
            previous = state.sample(1f);
        }
        assertTrue(minX < -22f);
        assertTrue(minY < -10f);
        assertEquals(-1, state.getAttackTick());
        assertEquals(0f, previous.dx(), EPS);
        assertEquals(0f, previous.dy(), EPS);
        assertEquals(0f, previous.yaw(), EPS);
    }

    @Test void miningTakesPriorityOverAirborneTuckAndReturnsSmoothly() {
        var state = new DrillAnimationState();
        for (int i = 0; i < 5; i++) state.tick(input(false, true, false, false, 0f, 0.3f));
        assertEquals(15f, state.sample(1f).pitch(), EPS);
        var before = state.sample(1f);
        state.tick(input(true, true, false, false, 0f, 0.3f));
        equalPose(before, state.sample(0f), EPS);
        for (int i = 0; i < 10; i++) state.tick(input(true, true, false, false, 0f, 0.3f));
        assertEquals(0f, state.getJumpBlend(), EPS);
        assertEquals(0f, state.sample(1f).roll(), EPS);
        assertEquals(-4.5f, state.sample(1f).dz(), EPS);
        assertEquals(1f, state.getSpinNorm(), EPS);
        before = state.sample(1f);
        state.tick(input(false, true, false, false, 0f, 0.3f));
        equalPose(before, state.sample(0f), EPS);
        for (int i = 0; i < 6; i++) state.tick(input(false, true, false, false, 0f, 0.3f));
        assertEquals(15f, state.sample(1f).pitch(), EPS);
    }

    @Test void guiOpeningKeepsPreviousFrameAndEasesBobbingOut() {
        var state = new DrillAnimationState();
        var walking = input(false, false, false, true, 1f, -0.4f);
        var gui = input(false, false, true, true, 1f, -0.4f);
        for (int i = 0; i < 10; i++) state.tick(walking);
        var before = state.sample(1f);
        assertTrue(Math.abs(before.dx()) + Math.abs(before.roll()) > 0.1f);
        state.tick(gui);
        equalPose(before, state.sample(0f), EPS);
        for (int i = 0; i < 20; i++) {
            before = state.sample(1f);
            state.tick(gui);
            equalPose(before, state.sample(0f), EPS);
        }
        var opened = state.sample(1f);
        assertEquals(0f, opened.dx(), EPS);
        assertEquals(1.5f, opened.dy(), EPS);
        assertEquals(-6f, opened.roll(), EPS);
        assertEquals(112f, opened.hatchDeg(), EPS);
        assertEquals(5.25f, opened.coreLiftPx(), EPS);
    }

    @Test void firstMiningClickDoesNotStartAttackSweep() {
        var state = new DrillAnimationState();
        state.tick(idle());
        state.triggerAttack();
        state.tick(input(true, false, false, false, 0f, 0f));
        assertEquals(-1, state.getAttackTick());
        assertEquals(0f, state.sample(1f).yaw(), EPS);
        assertTrue(state.getSpinNorm() > 0f);
    }

    @Test void interruptedAttackDoesNotReappearAfterMiningStops() {
        var state = new DrillAnimationState();
        state.tick(idle());
        state.triggerAttack();
        for (int i = 0; i < 4; i++) state.tick(idle());
        assertTrue(Math.abs(state.sample(1f).yaw()) > 1f);
        var before = state.sample(1f);
        state.tick(input(true, false, false, false, 0f, 0f));
        equalPose(before, state.sample(0f), EPS);
        for (int i = 0; i < 5; i++) state.tick(idle());
        assertEquals(0f, state.sample(1f).yaw(), EPS);
        assertEquals(0f, state.sample(1f).roll(), EPS);
        assertEquals(0f, state.sample(1f).axialTwist(), EPS);
        assertTrue(Math.abs(state.sample(1f).dx()) < 0.1f);
    }

    @Test void attackSweepsImmediatelyAndRecoversOverRemainingNineteenTicks() {
        var state = new DrillAnimationState();
        state.tick(idle());
        state.triggerAttack();
        assertEquals(0f, state.sample(0).dx(), EPS);
        state.tick(idle());
        assertTrue(state.sample(0.1f).dx() < -0.5f, "first interpolated frame moves left");
        assertTrue(state.sample(1f).dx() < -6f, "fast opening sweep");
        for (int i = 1; i < DrillAnimationState.ATTACK_SWEEP_TICKS; i++) state.tick(idle());
        assertEquals(DrillAnimationState.SWEEP_X, state.sample(1f).dx(), EPS);
        assertEquals(DrillAnimationState.SWEEP_YAW, state.sample(1f).yaw(), EPS);
        assertEquals(DrillAnimationState.SWEEP_TWIST, state.sample(1f).axialTwist(), EPS);
        float dip = DrillAnimationState.smoothstep((DrillAnimationState.ATTACK_SWEEP_TICKS
                - DrillAnimationState.SWEEP_DROP_START) / (DrillAnimationState.SWEEP_DROP_BOTTOM
                - DrillAnimationState.SWEEP_DROP_START));
        assertEquals(-4.9f + 1.8f*dip, state.sample(1f).dz(), EPS);
        for (int i = DrillAnimationState.ATTACK_SWEEP_TICKS; i < 24; i++) state.tick(idle());
        assertEquals(24, state.getAttackTick());
        state.tick(idle());
        assertEquals(-1, state.getAttackTick());
        assertEquals(0f, state.sample(1f).dx(), EPS);
        assertEquals(0f, state.sample(1f).dy(), EPS);
        assertEquals(0f, state.sample(1f).yaw(), EPS);
    }

    @Test void spinAndCoastTimingRemainUnchanged() {
        var state = new DrillAnimationState();
        for (int i = 0; i < 10; i++) state.tick(input(true, false, false, false, 0f, 0f));
        assertEquals(1f, state.getSpinNorm(), EPS);
        for (int i = 0; i < 40; i++) state.tick(idle());
        assertEquals(0f, state.getSpinNorm(), EPS);
    }
    @Test void downturnAlreadyMovingAtSweepRecoveryJoinWithMatchingVelocity() {
        for(boolean air:new boolean[]{false,true}){
            var state=new DrillAnimationState();
            state.tick(idle());
            for(int i=0;i<5;i++)state.tick(input(false,air,false,false,0f,0f));
            state.triggerAttack();
            for(int t=1;t<=6;t++)state.tick(input(false,air,false,false,0f,0f));
            float epsilon=.01f;
            var before=state.sample(1-epsilon);
            var join=state.sample(1);
            state.tick(input(false,air,false,false,0f,0f));
            var after=state.sample(epsilon);
            double incoming=(join.dy()-before.dy())/epsilon;
            double outgoing=(after.dy()-join.dy())/epsilon;
            assertTrue(incoming < -3f,"must already be descending: "+incoming);
            assertTrue(outgoing < -3f,"must keep moving down: "+outgoing);
            assertEquals(incoming,outgoing,.2,"vertical velocity continuous across phase join");
            assertEquals((join.dz()-before.dz())/epsilon,(after.dz()-join.dz())/epsilon,.1,"depth velocity continuous");
            assertEquals(DrillAnimationState.SWEEP_YAW,join.yaw(),EPS);
            assertEquals(DrillAnimationState.SWEEP_TWIST,join.axialTwist(),EPS);
        }
    }
}
