package com.aamoreadditions.drill;

import com.aamoreadditions.client.drill.DrillAnimationState;
import com.aamoreadditions.client.drill.DrillGripPose;
import com.aamoreadditions.client.drill.DrillRearArmMesh;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DrillRearArmMeshTest {
    private static final float EPS=1e-4f;
    private static DrillAnimationState.Inputs in(boolean air,boolean mine,boolean gui) {
        return new DrillAnimationState.Inputs(true,0,"aa:drill",mine,air,gui,false,0,false,0);
    }
    private static float rad(float d){return (float)Math.toRadians(d);}
    // Independently reconstruct the old rigid palm transformation from the
    // renderer's established transform sequence (not the new mesh's code).
    private static Matrix4f oldGrip(DrillAnimationState.Pose p,boolean right,boolean slim){
        float sign=right?1:-1;
        var g=DrillGripPose.of(right,false,slim,p.jumpWeight());
        return new Matrix4f().translation(sign*(DrillAnimationState.BASE_X+p.dx()),
                DrillAnimationState.BASE_Y+p.dy(),DrillAnimationState.BASE_Z+p.dz())
                .rotateY(rad(sign*p.yaw())).rotateX(rad(p.pitch())).rotateZ(rad(sign*p.roll()))
                .rotateY(rad(sign*DrillAnimationState.BASE_YAW)).rotateX(rad(DrillAnimationState.BASE_PITCH))
                .rotateZ(rad(sign*DrillAnimationState.BASE_ROLL)).rotateZ(rad(p.axialTwist()))
                .translate(-7,-8,-8).translate(g.x(),g.y(),g.z())
                .rotateY(rad(g.rotY())).rotateX(rad(g.rotX())).rotateZ(rad(g.rotZ()))
                .scale(DrillGripPose.ARM_SCALE).translate(-g.handLocalX(),-g.handLocalY(),0);
    }
    private static void same(Vector3f a,Vector3f b){
        assertEquals(a.x,b.x,EPS);assertEquals(a.y,b.y,EPS);assertEquals(a.z,b.z,EPS);
    }
    private static void verify(DrillAnimationState.Pose p, boolean right,boolean slim,boolean sleeve,DrillRearArmMesh.Mesh baseline){
        var mesh=DrillRearArmMesh.build(p,right,slim,sleeve);
        same(baseline.shoulder(),mesh.shoulder());
        var g=DrillGripPose.of(right,false,slim,p.jumpWeight());
        var m=oldGrip(p,right,slim);
        same(m.transformPosition(new Vector3f(g.handLocalX(),g.handLocalY(),0)),mesh.hand());
        float hx=(slim?1.5f:2f)+(sleeve?.25f:0),hz=2f+(sleeve?.25f:0);
        float[] x={-hx,hx,hx,-hx},z={-hz,-hz,hz,hz};
        for(int i=0;i<4;i++){
            // Full shoulder cross-section is fixed and remains below even a
            // 110-degree vertical field of view, not just its centre.
            same(baseline.rings()[0][i],mesh.rings()[0][i]);
            var corner=mesh.rings()[0][i];
            assertTrue(corner.z<0);
            assertTrue(corner.y/-corner.z < -(float)Math.tan(Math.toRadians(55)));
            // All hand vertices retain the exact previous rigid transformation.
            same(m.transformPosition(new Vector3f(g.handLocalX()+x[i],6f,z[i])),mesh.rings()[2][i]);
            same(m.transformPosition(new Vector3f(g.handLocalX()+x[i],10f+(sleeve?.25f:0f),z[i])),mesh.rings()[3][i]);
            for(int r=0;r<4;r++) {
                var a=mesh.rings()[r][i];
                assertTrue(a.isFinite());
                assertTrue(a.distance(mesh.rings()[r][(i+1)%4])>1f);
            }
        }
    }
    @Test void shoulderNeverFollowsGroundOrAirSweepAndHandNeverLeavesHandle() {
        for(boolean right:new boolean[]{false,true}) for(boolean slim:new boolean[]{false,true})
            for(boolean sleeve:new boolean[]{false,true})for(boolean air:new boolean[]{false,true}){
                var s=new DrillAnimationState();s.tick(in(false,false,false));
                var baseline=DrillRearArmMesh.build(s.sample(1),right,slim,sleeve);
                for(int t=0;t<5;t++)s.tick(in(air,false,false));
                s.triggerAttack();
                for(int t=0;t<25;t++){
                    s.tick(in(air,false,false));
                    for(int sub=0;sub<=8;sub++)verify(s.sample(sub/8f),right,slim,sleeve,baseline);
                }
            }
    }
    @Test void restArmShapeIsUnchangedAndOtherPosesUseSameFixedShoulder(){
        var s=new DrillAnimationState();s.tick(in(false,false,false));
        for(boolean right:new boolean[]{false,true})for(boolean slim:new boolean[]{false,true}){
            var rest=s.sample(1);var mesh=DrillRearArmMesh.build(rest,right,slim,false);
            var g=DrillGripPose.of(right,false,slim,0);
            var matrix=oldGrip(rest,right,slim);
            float h=slim?1.5f:2f;
            float[] x={-h,h,h,-h},z={-2,-2,2,2},ys={-2,2,6,10};
            for(int r=0;r<4;r++)for(int c=0;c<4;c++)
                same(matrix.transformPosition(new Vector3f(g.handLocalX()+x[c],ys[r],z[c])),mesh.rings()[r][c]);
            for(int t=0;t<8;t++){s.tick(in(false,true,false));verify(s.sample(1),right,slim,false,mesh);}
            for(int t=0;t<10;t++){s.tick(in(false,false,true));verify(s.sample(1),right,slim,false,mesh);}
            for(int t=0;t<25;t++)s.tick(in(false,false,false));
        }
    }
}
