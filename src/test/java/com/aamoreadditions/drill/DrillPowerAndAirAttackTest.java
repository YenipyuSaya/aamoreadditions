package com.aamoreadditions.drill;
import com.aamoreadditions.client.drill.DrillAnimationState;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class DrillPowerAndAirAttackTest {
    private static DrillAnimationState.Inputs in(boolean powered, boolean mining, boolean air) {
        return new DrillAnimationState.Inputs(true,0,"aa:drill",mining,air,false,false,0,false,0,powered);
    }
    @Test void fourSpinRates() {
        for(boolean p:new boolean[]{true,false}) for(boolean m:new boolean[]{true,false}) {
            var s=new DrillAnimationState();
            for(int i=0;i<60;i++)s.tick(in(p,m,false));
            float before=s.getSpinAngle();s.tick(in(p,m,false));
            assertEquals(p?(m?48:6):(m?6:0),s.getSpinAngle()-before,0.002);
        }
    }
    @Test void airAttackStartsFromAnyJumpProgressAndReturnsToAir() {
        for(int stage=0;stage<=4;stage++) {
            var s=new DrillAnimationState();s.tick(in(true,false,false));
            for(int i=0;i<stage;i++)s.tick(in(true,false,true));
            var before=s.sample(1);
            s.triggerAttack();var start=s.sample(1);
            assertEquals(before.dx(),start.dx(),1e-4);
            assertEquals(before.pitch(),start.pitch(),1e-4);
            for(int i=0;i<25;i++)s.tick(in(true,false,true));
            assertEquals(15,s.sample(1).pitch(),1e-4);
            assertEquals(-1,s.getAttackTick());
        }
    }
    @Test void airAttackReturnsToGroundWhenLandedAndUnpoweredDamageFive() {
        var s=new DrillAnimationState();for(int i=0;i<6;i++)s.tick(in(true,false,true));
        s.triggerAttack();for(int i=0;i<25;i++)s.tick(in(true,false,false));
        assertEquals(0,s.sample(1).pitch(),1e-4);
        assertEquals(5,DrillCombatStats.PLAYER_BASE_ATTACK_DAMAGE + DrillCombatStats.UNPOWERED_ATTACK_DAMAGE_MODIFIER);
    }
    @Test void landingAtAnyPointDuringJumpAttackKeepsEveryPhaseContinuous() {
        for (int jumpStage=0;jumpStage<=4;jumpStage++) for(int landingTick=1;landingTick<=25;landingTick++) {
            var s=new DrillAnimationState();
            s.tick(in(true,false,false));
            for(int i=0;i<jumpStage;i++)s.tick(in(true,false,true));
            var before=s.sample(1);
            s.triggerAttack();
            assertPose(before,s.sample(1));
            for(int t=1;t<=30;t++) {
                var prev=s.sample(1);
                s.tick(in(true,false,t<landingTick));
                assertPose(prev,s.sample(0));
                if(t==6) {
                    assertEquals(DrillAnimationState.SWEEP_X,s.sample(1).dx(),1e-3);
                    assertEquals(DrillAnimationState.SWEEP_YAW,s.sample(1).yaw(),1e-3);
                    assertEquals(DrillAnimationState.SWEEP_TWIST,s.sample(1).axialTwist(),1e-3);
                }
            }
            var end=s.sample(1);
            assertEquals(-1,s.getAttackTick());
            assertEquals(0,end.dx(),1e-3);
            assertEquals(0,end.dy(),1e-3);
            assertEquals(0,end.pitch(),1e-3);
        }
    }
    private static void assertPose(DrillAnimationState.Pose a,DrillAnimationState.Pose b) {
        assertEquals(a.dx(),b.dx(),1e-3);assertEquals(a.dy(),b.dy(),1e-3);
        assertEquals(a.dz(),b.dz(),1e-3);assertEquals(a.yaw(),b.yaw(),1e-3);
        assertEquals(a.pitch(),b.pitch(),1e-3);assertEquals(a.roll(),b.roll(),1e-3);
        assertEquals(a.axialTwist(),b.axialTwist(),1e-3);assertEquals(a.jumpWeight(),b.jumpWeight(),1e-3);
    }
}
