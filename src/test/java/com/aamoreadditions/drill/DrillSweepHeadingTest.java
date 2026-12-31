package com.aamoreadditions.drill;

import com.aamoreadditions.client.drill.DrillAnimationState;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DrillSweepHeadingTest {
    private static final DrillAnimationState.Inputs IDLE = new DrillAnimationState.Inputs(
            true,0,"aa:drill",false,false,false,false,0,false,0);
    private static float rad(float deg) { return (float)Math.toRadians(deg); }
    private static Matrix3f rotation(DrillAnimationState.Pose p) {
        return new Matrix3f().rotateY(rad(p.yaw())).rotateX(rad(p.pitch()))
                .rotateZ(rad(p.roll())).rotateY(rad(DrillAnimationState.BASE_YAW))
                .rotateX(rad(DrillAnimationState.BASE_PITCH)).rotateZ(rad(p.axialTwist()));
    }
    private static Vector3f project(DrillAnimationState.Pose p,float x,float y,float z) {
        var v=rotation(p).transform(new Vector3f(x-7,y-8,z-8))
                .add(DrillAnimationState.BASE_X+p.dx(),DrillAnimationState.BASE_Y+p.dy(),
                     DrillAnimationState.BASE_Z+p.dz());
        return new Vector3f(v.x/-v.z,v.y/-v.z,0);
    }
    private static double heading(DrillAnimationState.Pose p) {
        var axis=project(p,8,8,-3.8f).sub(project(p,8,7,18));
        return Math.toDegrees(Math.atan2(axis.x,axis.y));
    }
    @Test void tipProgressivelyLeadsSweepAndSideGripTurnsDown() {
        var s=new DrillAnimationState();s.tick(IDLE);s.triggerAttack();
        double previous=heading(s.sample(1));
        for(int t=1;t<=6;t++) {
            s.tick(IDLE);
            double v=heading(s.sample(1));
            assertTrue(v < previous, "screen-space heading must grow leftward: "+v+" > "+previous);
            previous=v;
        }
        var end=s.sample(1);
        assertTrue(previous < -60);
        assertTrue(rotation(end).transform(new Vector3f(-1,0,0)).y < -.45f);
        assertTrue(project(end,8,8,-3.8f).x < -.9f);
    }
    @Test void primaryRecoveryTravelIsBelowViewAndEndsAtRest() {
        var s=new DrillAnimationState();s.tick(IDLE);s.triggerAttack();
        for(int t=1;t<=25;t++){
            s.tick(IDLE);
            var p=s.sample(1);
            if(t>=11 && t<=19) assertTrue(project(p,8,8,-3.8f).y < -.7f, "tip below 70 deg vertical field, tick "+t);
        }
        assertEquals(0,s.sample(1).axialTwist(),1e-6);
        assertEquals(0,s.sample(1).dx(),1e-6);
        assertEquals(0,s.sample(1).dy(),1e-6);
    }
}
