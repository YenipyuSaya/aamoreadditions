package com.aamoreadditions.chainsaw;

import com.aamoreadditions.client.chainsaw.*;
import com.aamoreadditions.client.drill.DrillAnimationState;
import org.junit.jupiter.api.Test;
import org.joml.Vector3f;
import static org.junit.jupiter.api.Assertions.*;

class ChainsawTest {
    static final float EPS=1e-3f;
    static ChainsawAnimation.Inputs input(boolean mine,boolean use,boolean jump,boolean upgrade,boolean powered){
        return new ChainsawAnimation.Inputs(true,0,mine,use,jump,upgrade,powered);
    }
    static ChainsawAnimation ready(){var a=new ChainsawAnimation();a.tick(input(false,false,false,false,true));return a;}
    @Test void baseStatsAndChopTiming(){
        assertEquals(4,ChainsawStats.EMPTY_DAMAGE,EPS);assertEquals(9,ChainsawStats.POWERED_DAMAGE,EPS);
        assertEquals(1.2f,ChainsawStats.ATTACK_SPEED,EPS);assertEquals(20/1.2f,ChainsawAnimation.ATTACK_TICKS,EPS);
        var a=ready();a.triggerAttack();var rest=a.sample(0);
        a.tick(input(false,false,false,false,true));assertTrue(a.sample(1).pitch()<rest.pitch());assertTrue(a.sample(1).pitch()>ChainsawAnimation.CHOP_END_PITCH);assertTrue(a.sample(1).y()<rest.y());assertTrue(a.sample(1).z()<rest.z());
        for(int i=0;i<3;i++)a.tick(input(false,false,false,false,true));
        assertEquals(ChainsawAnimation.CHOP_END_PITCH,a.sample(1).pitch(),EPS);assertTrue(a.sample(1).y()<rest.y()-2.3f);
        for(int i=0;i<14;i++)a.tick(input(false,false,false,false,true));
        assertFalse(a.attacking());assertEquals(rest.pitch(),a.sample(1).pitch(),EPS);
    }
    @Test void miningRollAndRightClickAreDistinct(){
        var m=ready();var c=ready();
        for(int i=0;i<12;i++){m.tick(input(true,false,false,false,true));c.tick(input(false,true,false,false,true));}
        var mine=m.sample(1);var charge=c.sample(1);
        assertEquals(-90,mine.roll(),.36f);assertEquals(ChainsawAnimation.BASE_ROLL,charge.roll(),EPS);
        assertTrue(mine.z()<ChainsawAnimation.BASE_Z&&charge.z()<ChainsawAnimation.BASE_Z);
        assertTrue(m.sample(1).chain()-m.sample(0).chain()>3);
        assertTrue(c.sample(1).chain()-c.sample(0).chain()>3);
    }
    @Test void emptyChainSlowUnderMiningAndStopsAtRest(){
        var a=ready();for(int i=0;i<8;i++)a.tick(input(true,false,false,false,false));
        assertEquals(.25f,a.sample(1).chain()-a.sample(0).chain(),EPS);
        for(int i=0;i<8;i++)a.tick(input(false,false,false,false,false));
        assertEquals(a.sample(0).chain(),a.sample(1).chain(),EPS);
    }
    @Test void chainLoopContinuousAndPeriodicallyRepeats(){
        float length=ChainsawGeometry.TRACK_LENGTH;
        for(int i=0;i<200;i++){
            float x=i*length/200;var p=ChainsawGeometry.link(x);var q=ChainsawGeometry.link(x+length);
            assertEquals(p.y(),q.y(),EPS);assertEquals(p.z(),q.z(),EPS);
            var n=ChainsawGeometry.link(x+length/200);
            assertEquals(length/200,Math.hypot(p.y()-n.y(),p.z()-n.z()),.002);
        }
    }
    @Test void upgradeUsesSameFullyStagedMechanismAndFixedRoots(){
        var a=ready();Vector3f rear=null,side=null;
        for(int i=0;i<40;i++){
            a.tick(input(false,false,false,i<20,true));
            for(int j=0;j<5;j++){
                var p=a.sample(j/4f);
                if(p.lift()>EPS)assertEquals(DrillAnimationState.HATCH_OPEN_DEG,p.hatch(),EPS);
                var r=ChainsawArms.build(p,true,true,false,false);var s=ChainsawArms.build(p,true,false,false,false);
                if(rear==null){rear=r.shoulder();side=s.shoulder();}
                assertEquals(rear,r.shoulder());assertEquals(side,s.shoulder());
            }
        }
        assertEquals(0,a.sample(1).lift(),EPS);assertEquals(0,a.sample(1).hatch(),EPS);
        assertEquals(7,ChainsawGeometry.CORE.size());assertEquals(2,ChainsawGeometry.CORE_BLUE.size());
    }
    @Test void raisedJumpCanAttackFromCurrentPose(){
        var a=ready();
        for(int i=0;i<5;i++)a.tick(input(false,false,true,false,true));
        float raised=a.sample(1).pitch();assertTrue(raised>ChainsawAnimation.BASE_PITCH);
        a.triggerAttack();assertEquals(raised,a.sample(1).pitch(),EPS);
        a.tick(input(false,false,true,false,true));assertTrue(a.sample(1).pitch()<raised);assertTrue(a.sample(1).pitch()>ChainsawAnimation.CHOP_END_PITCH);assertTrue(a.sample(1).y()<ChainsawAnimation.BASE_Y);
        for(int i=0;i<18;i++)a.tick(input(false,false,true,false,true));
        assertEquals(raised,a.sample(1).pitch(),EPS);
    }

    @Test void cutRotatesContinuouslyAndSwapsHandHeights(){
        for(boolean air:new boolean[]{false,true}){
            var a=ready();for(int i=0;i<6;i++)a.tick(input(false,false,air,false,true));
            var start=a.sample(1);a.triggerAttack();
            assertTrue(ChainsawArms.build(start,true,false,false,false).hand().y
                    > ChainsawArms.build(start,true,true,false,false).hand().y);
            float minY=start.y(),minZ=start.z(),lastPitch=start.pitch(),lastRoll=start.roll();
            for(int i=0;i<17;i++){
                a.tick(input(false,false,air,false,true));
                for(int j=0;j<=8;j++){
                    var p=a.sample(j/8f);
                    assertTrue(Math.abs(p.pitch()-lastPitch)<5);assertTrue(Math.abs(p.roll()-lastRoll)<5);
                    if(i<4){assertTrue(p.pitch()<=lastPitch+EPS);assertTrue(p.roll()>=lastRoll-EPS);}
                    lastPitch=p.pitch();lastRoll=p.roll();
                    minY=Math.min(minY,p.y());minZ=Math.min(minZ,p.z());
                }
                if(i==3){
                    var p=a.sample(1);
                    assertEquals(ChainsawAnimation.CHOP_END_PITCH,p.pitch(),EPS);
                    assertEquals(ChainsawAnimation.CHOP_END_ROLL,p.roll(),EPS);
                    assertTrue(ChainsawArms.build(p,true,false,false,false).hand().y
                            < ChainsawArms.build(p,true,true,false,false).hand().y);
                }
            }
            assertTrue(minY<start.y()-17);assertTrue(minZ<start.z()-3.4f);
            assertEquals(start.y(),a.sample(1).y(),EPS);assertEquals(start.z(),a.sample(1).z(),EPS);
            assertEquals(start.pitch(),a.sample(1).pitch(),EPS);assertEquals(start.roll(),a.sample(1).roll(),EPS);
        }
    }
    @Test void chopDescendsDuringRotationAndContinuesThroughImpact(){
        for(boolean air:new boolean[]{false,true}){
            var a=ready();for(int i=0;i<6;i++)a.tick(input(false,false,air,false,true));
            var start=a.sample(1);a.triggerAttack();
            float previous=start.y();
            for(int i=0;i<7;i++){
                a.tick(input(false,false,air,false,true));
                for(int j=1;j<=8;j++){
                    var pose=a.sample(j/8f);
                    assertTrue(pose.y()<previous,"downstroke must not pause");
                    previous=pose.y();
                }
                if(i==1)assertTrue(start.y()-previous>1.8f,"descent already underway halfway through rotation");
                if(i==3)assertTrue(start.y()-previous>8f,"body follows the rolling strike");
            }
        }
    }
    @Test void steppedHandlesUseConnectedNonIntersectingBlocks(){
        for(var parts:java.util.List.of(ChainsawGeometry.REAR_HANDLE,ChainsawGeometry.SIDE_HANDLE)){
            assertTrue(parts.size()>12);
            var reached=new java.util.HashSet<Integer>();reached.add(0);
            for(int pass=0;pass<parts.size();pass++){
                for(int i=0;i<parts.size();i++){
                    var a=parts.get(i);assertEquals(0,a.rx(),EPS);assertEquals(0,a.rz(),EPS);
                    for(int j=i+1;j<parts.size();j++){
                        var c=a.cube();var d=parts.get(j).cube();
                        float x=Math.min(c.x1(),d.x1())-Math.max(c.x0(),d.x0());
                        float y=Math.min(c.y1(),d.y1())-Math.max(c.y0(),d.y0());
                        float z=Math.min(c.z1(),d.z1())-Math.max(c.z0(),d.z0());
                        assertFalse(x>EPS&&y>EPS&&z>EPS,"blocks overlap");
                        boolean face=(Math.abs(x)<EPS&&y>EPS&&z>EPS)||(Math.abs(y)<EPS&&x>EPS&&z>EPS)||(Math.abs(z)<EPS&&x>EPS&&y>EPS);
                        if(face&&(reached.contains(i)||reached.contains(j))){reached.add(i);reached.add(j);}
                    }
                }
            }
            assertEquals(parts.size(),reached.size(),"disconnected grip blocks");
        }
    }
    @Test void poweredMiningHasLocalVibrationAndAdditionalReach(){
        var a=ready();for(int i=0;i<12;i++)a.tick(input(true,false,false,false,true));
        var p=a.sample(0);var q=a.sample(.5f);
        assertTrue(p.z()<ChainsawAnimation.BASE_Z-3);
        assertTrue(Math.abs(p.x()-q.x())+Math.abs(p.y()-q.y())>.02f);
        assertEquals(-90,p.roll(),.36f);
    }
    @Test void handsRetainFiniteConsistentSkinFrames(){
        var a=ready();Vector3f[][] previous=new Vector3f[2][];
        for(int i=0;i<110;i++){
            if(i==45||i==65)a.triggerAttack();
            a.tick(input(i>=10&&i<25,i>=25&&i<35,i>=55&&i<80,i>=85&&i<100,true));
            for(int j=0;j<=8;j++){
                var p=a.sample(j/8f);
                for(int side=0;side<2;side++){
                    var m=ChainsawArms.build(p,true,side==0,false,false);
                    var r=m.rings();
                    for(var ring:r)for(var v:ring)assertTrue(v.isFinite());
                    for(var ring:r){
                        assertEquals(3.4f,ring[0].distance(ring[1]),.001f);
                        assertEquals(3.4f,ring[0].distance(ring[3]),.001f);
                    }
                    var ax=new Vector3f(r[2][1]).sub(r[2][0]).normalize();
                    var elbow=new Vector3f(r[1][1]).sub(r[1][0]).normalize();
                    if(previous[side]!=null){
                        assertTrue(ax.dot(previous[side][0])>.8f,"hand frame snap");
                        assertTrue(elbow.dot(previous[side][1])>.5f,"elbow frame snap");
                    }
                    previous[side]=new Vector3f[]{ax,elbow};
                }
            }
        }
    }
    @Test void extendedChassisRetainsDrillSizedCartridgeAndClearance(){
        var core=com.aamoreadditions.client.drill.Drill3DGeometry.UPGRADE_CORE_BODY;
        var parts=ChainsawGeometry.CORE;
        assertEquals(core.size(),parts.size());
        for(int i=0;i<core.size();i++){
            var a=core.get(i);var b=parts.get(i).cube();
            assertEquals(a.x0(),b.x0(),EPS);assertEquals(a.x1(),b.x1(),EPS);
            assertEquals(a.z0(),b.z0(),EPS);assertEquals(a.z1(),b.z1(),EPS);
            assertEquals(a.y0()+ChainsawGeometry.HATCH_Y_SHIFT,b.y0(),EPS);
            assertEquals(a.y1()+ChainsawGeometry.HATCH_Y_SHIFT,b.y1(),EPS);
            for(var part:ChainsawGeometry.BODY){
                // Exact AABB for fixed axis-aligned body parts; all angled rear
                // parts are outside the 4x5 upgrade pocket.
                if(part.rx()!=0||part.rz()!=0)continue;
                var c=part.cube();
                for(int step=0;step<=50;step++){
                    float lift=DrillAnimationState.CORE_POP_PX*step/50;
                    boolean overlap=Math.min(b.x1(),c.x1())-Math.max(b.x0(),c.x0())>EPS
                         && Math.min(b.y1()+lift,c.y1())-Math.max(b.y0()+lift,c.y0())>EPS
                         && Math.min(b.z1(),c.z1())-Math.max(b.z0(),c.z0())>EPS;
                    assertFalse(overlap,"cartridge intersects extended chassis");
                }
            }
        }
    }
}
