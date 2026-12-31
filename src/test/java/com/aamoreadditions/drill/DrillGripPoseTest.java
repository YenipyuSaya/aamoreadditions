package com.aamoreadditions.drill;

import com.aamoreadditions.client.drill.DrillGripPose;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DrillGripPoseTest {
    private static final float EPS = 1e-4f;
    private static float rad(float degrees) { return (float) Math.toRadians(degrees); }
    private static Matrix4f rotation(DrillGripPose p) {
        return new Matrix4f().rotateY(rad(p.rotY())).rotateX(rad(p.rotX())).rotateZ(rad(p.rotZ()));
    }
    private static Matrix4f matrix(DrillGripPose p) {
        return new Matrix4f().translation(p.x(),p.y(),p.z()).mul(rotation(p))
                .scale(DrillGripPose.ARM_SCALE)
                .translate(-p.handLocalX(),-p.handLocalY(),0f);
    }
    private static void expect(Vector3f v, float x, float y, float z) {
        assertEquals(x,v.x,EPS,"x"); assertEquals(y,v.y,EPS,"y"); assertEquals(z,v.z,EPS,"z");
    }
    @Test void palmNormalsAndAnchorsStayOnCorrectHandlesInEveryJumpPose() {
        for (boolean slim : new boolean[]{false,true})
            for (boolean right : new boolean[]{false,true})
                for (boolean side : new boolean[]{false,true})
                    for (int t=0;t<=20;t++) {
                        var p=DrillGripPose.of(right,side,slim,t/20f);
                        Vector3f hand=matrix(p).transformPosition(new Vector3f(p.handLocalX(),p.handLocalY(),0));
                        expect(hand,p.x(),p.y(),p.z());
                        Vector3f normal=rotation(p).transformDirection(new Vector3f(right?1:-1,0,0));
                        if(side) expect(normal,0,-1,0);
                        else expect(normal,right?-1:1,0,0);
                        float half=(slim?1.5f:2f)*DrillGripPose.ARM_SCALE;
                        Vector3f palm=new Vector3f(hand).fma(half,normal);
                        if(side) {
                            assertEquals(8.30f,palm.y,EPS); // slightly embedded in grip's upper face
                            assertTrue(palm.x>0.8f && palm.x<4f);
                            assertTrue(palm.z>9.1f && palm.z<10.9f);
                        } else {
                            assertEquals(right?9.15f:6.85f,palm.x,EPS);
                            assertTrue(palm.y>4.6f && palm.y<9.3f);
                            assertTrue(palm.z>17f && palm.z<18.5f);
                        }
                    }
    }

    @Test void sideGripTerminalAndWristRemainOnCorrectSides() {
        for (boolean slim : new boolean[]{false,true})
            for (boolean right : new boolean[]{false,true})
                for (int t=0; t<=20; t++) {
                    var p = DrillGripPose.of(right,true,slim,t/20f);
                    Matrix4f m = matrix(p);
                    assertEquals(10f,p.handLocalY(),EPS);
                    float palmX = p.handLocalX() + (right?1:-1)*(slim?1.5f:2f);
                    Vector3f tip = m.transformPosition(new Vector3f(palmX,10f,0));
                    assertTrue(tip.x >= 0.8f && tip.x <= 4f);
                    assertTrue(tip.y >= 7.3f && tip.y <= 8.7f);
                    assertTrue(tip.z >= 9.3f && tip.z <= 10.7f);
                    for(float z : new float[]{-2.25f,2.25f}) {
                        Vector3f wrist = m.transformPosition(new Vector3f(palmX,7f,z));
                        assertTrue(wrist.z > 11.1f);
                    }
                }
    }

    @Test void mainArmShoulderPointsTowardPlayerInRestAndFullJump() {
        var rest=DrillGripPose.of(true,false,false,0);
        var jump=DrillGripPose.of(true,false,false,1);
        var restRoot=new Matrix4f().rotateY(rad(16)).rotateX(rad(22));
        var jumpRoot=new Matrix4f().rotateY(rad(-3)).rotateX(rad(15)).rotateZ(rad(0))
                .rotateY(rad(16)).rotateX(rad(22));
        Vector3f a=restRoot.mul(rotation(rest)).transformDirection(new Vector3f(0,-1,0));
        Vector3f b=jumpRoot.mul(rotation(jump)).transformDirection(new Vector3f(0,-1,0));
        assertTrue(a.z>0.5f,"rest shoulder toward camera");
        assertTrue(b.z>0.5f,"jump shoulder toward camera, rather than projecting away");
        assertTrue(a.y<0f,"rest shoulder down");
    }
}
