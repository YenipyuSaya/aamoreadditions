package com.aamoreadditions.drill;

import com.aamoreadditions.client.drill.DrillChargeFovState;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DrillChargeFovTest {
    private static final double EPS=1e-6;
    private static DrillChargeFovState.Inputs input(boolean use,boolean keyUse,boolean forward,boolean sprint,boolean sprintKey,boolean eligible) {
        return new DrillChargeFovState.Inputs(true,use,false,keyUse,true,forward,sprint,sprintKey,eligible);
    }
    @Test void sprintFovConstantAcrossConflictingFlagsAndSpeedSnapshots() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var speed=new AttributeInstance(Holder.direct(new RangedAttribute("test",.1,0,10)),a->{});
        var sprint=new AttributeModifier(ResourceLocation.withDefaultNamespace("sprinting"),.3f,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        var effect=new AttributeModifier(ResourceLocation.withDefaultNamespace("test_speed_effect"),.2,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        var state=new DrillChargeFovState();
        double vanillaPrevious=0,newMin=2,newMax=0;
        boolean sawOscillation=false;
        for(int t=0;t<100;t++) {
            // Model repeated charge/sprint snapshots and brief use-flag
            // interruptions while the user continues holding forward/right-click.
            speed.removeModifiers();
            speed.addTransientModifier(effect);
            if((t&1)==0) speed.addTransientModifier(sprint);
            DrillCharge.applyMovementModifier(speed,(t&2)==0);
            double before=speed.getValue();
            int oldCount=speed.getModifiers().size();
            var result=state.update(t,input(t%3!=2,true,true,(t&1)==0,true,true));
            assertTrue(result.controlling());
            assertTrue(result.visualSprint());
            double camera=DrillCharge.cameraMovementSpeed(speed,result.visualSprint());
            float target=DrillChargeFovState.target(camera,.1f,false,1);
            assertEquals(1.28,target,EPS);
            assertEquals(before,speed.getValue(),EPS,"camera calculation can't change physics");
            assertEquals(oldCount,speed.getModifiers().size());
            assertTrue(speed.hasModifier(effect.id()));
            newMin=Math.min(newMin,target);newMax=Math.max(newMax,target);
            double raw=DrillChargeFovState.target(before,.1f,false,1);
            if(t>0 && Math.abs(raw-vanillaPrevious)>.05) sawOscillation=true;
            vanillaPrevious=raw;
        }
        assertTrue(sawOscillation,"unstable raw speed would produce differing FOV targets");
        assertEquals(newMin,newMax,EPS);
    }
    @Test void ordinarySprintWithoutHeldSprintKeySurvivesShortFlagGaps() {
        var state=new DrillChargeFovState();
        assertTrue(state.update(0,input(true,true,true,true,false,true)).visualSprint());
        for(int i=1;i<=3;i++)assertTrue(state.update(i,input(true,true,true,false,false,true)).visualSprint());
        assertTrue(state.update(4,input(true,true,true,true,false,true)).visualSprint());
        assertFalse(state.update(5,input(true,true,false,false,false,true)).visualSprint());
        assertFalse(state.update(6,input(true,true,true,true,true,false)).visualSprint());
    }
    @Test void releaseSwitchOrEmptyChargeImmediatelyReturnsControlToVanilla() {
        var state=new DrillChargeFovState();
        assertFalse(state.update(0,input(false,true,true,true,true,true)).controlling(),"don't intercept unrelated initial use");
        assertTrue(state.update(1,input(true,true,true,true,true,true)).controlling());
        assertFalse(state.update(2,input(false,false,true,true,true,true)).controlling());
        assertTrue(state.update(3,input(true,true,true,true,true,true)).controlling());
        var empty=new DrillChargeFovState.Inputs(true,false,false,true,false,true,true,true,true);
        assertFalse(state.update(4,empty).controlling());
        assertTrue(state.update(5,input(true,true,true,true,true,true)).controlling());
        var other=new DrillChargeFovState.Inputs(true,false,true,true,true,true,true,true,true);
        assertFalse(state.update(6,other).controlling());
        assertTrue(state.update(7,input(true,true,true,true,true,true)).controlling());
        var switched=new DrillChargeFovState.Inputs(false,false,false,true,true,true,true,true,true);
        assertFalse(state.update(8,switched).controlling());
    }
    @Test void graceCountsGameTicksNotRenderCallsAndExpires() {
        var state=new DrillChargeFovState();
        assertTrue(state.update(0,input(true,true,true,true,true,true)).controlling());
        for(int t=1;t<=DrillChargeFovState.USE_GRACE_TICKS;t++) {
            for(int i=0;i<20;i++) assertTrue(state.update(t,input(false,true,true,true,true,true)).controlling());
        }
        assertFalse(state.update(DrillChargeFovState.USE_GRACE_TICKS+1,input(false,true,true,true,true,true)).controlling());
    }
    @Test void preservesFovEffectsSliderAndNormalWalkSprintFlyTargets() {
        assertEquals(1,DrillChargeFovState.target(.1,.1f,false,1),EPS);
        assertEquals(1.15,DrillChargeFovState.target(.13,.1f,false,1),EPS);
        assertEquals(1.075,DrillChargeFovState.target(.13,.1f,false,.5),EPS);
        assertEquals(1,DrillChargeFovState.target(.13,.1f,false,0),EPS);
        assertEquals(1.265,DrillChargeFovState.target(.13,.1f,true,1),EPS);
    }
}
