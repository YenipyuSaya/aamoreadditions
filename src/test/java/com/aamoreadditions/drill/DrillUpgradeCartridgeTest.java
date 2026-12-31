package com.aamoreadditions.drill;

import com.aamoreadditions.client.drill.Drill3DGeometry;
import com.aamoreadditions.client.drill.Drill3DGeometry.Cube;
import com.aamoreadditions.client.drill.DrillAnimationState;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class DrillUpgradeCartridgeTest {
    private static final float EPS = 1e-4f;
    private static boolean overlap(float a0, float a1, float b0, float b1) {
        return Math.min(a1,b1)-Math.max(a0,b0) > EPS;
    }
    private static boolean overlaps(Cube a, Cube b, float lift) {
        return overlap(a.x0(),a.x1(),b.x0(),b.x1())
                && overlap(a.y0()+lift,a.y1()+lift,b.y0(),b.y1())
                && overlap(a.z0(),a.z1(),b.z0(),b.z1());
    }
    @Test void cartridgeClearsTrueStaticPocketAtEveryLift() {
        var moving = new ArrayList<>(Drill3DGeometry.UPGRADE_CORE_BODY);
        moving.addAll(Drill3DGeometry.UPGRADE_CORE_GLOW);
        var stationary = new ArrayList<>(Drill3DGeometry.STATIC_BODY);
        stationary.addAll(Drill3DGeometry.TINTED_PARTS);
        stationary.addAll(Drill3DGeometry.ENERGY_GLOW);
        for (int i=0;i<=200;i++) {
            float lift=DrillAnimationState.CORE_POP_PX*i/200f;
            for (Cube a:moving) for (Cube b:stationary)
                assertFalse(overlaps(a,b,lift), () -> "Cartridge clips fixed geometry at lift "+lift+": "+a+" vs "+b);
        }
    }
    @Test void platesFitMouthAndWebIsNarrowOnlyAcrossWidth() {
        var body = Drill3DGeometry.UPGRADE_CORE_BODY;
        Cube lower=body.get(0), upper=body.get(1);
        for (Cube c:new Cube[]{lower,upper}) {
            assertEquals(Drill3DGeometry.UPGRADE_POCKET_X0+.08f,c.x0(),EPS);
            assertEquals(Drill3DGeometry.UPGRADE_POCKET_X1-.08f,c.x1(),EPS);
            assertEquals(Drill3DGeometry.UPGRADE_POCKET_Z0+.08f,c.z0(),EPS);
            assertEquals(Drill3DGeometry.UPGRADE_POCKET_Z1-.08f,c.z1(),EPS);
        }
        for(Cube c:body.subList(2,body.size())) {
            assertTrue(c.x0()>lower.x0() && c.x1()<lower.x1());
        }
        assertEquals(lower.z0(),body.get(2).z0(),EPS);
        assertEquals(lower.z1(),body.get(3).z1(),EPS);
        assertTrue(lower.y0()+DrillAnimationState.CORE_POP_PX<Drill3DGeometry.UPGRADE_POCKET_TOP);
        assertTrue(lower.y1()+DrillAnimationState.CORE_POP_PX>Drill3DGeometry.UPGRADE_POCKET_TOP);
        assertTrue(upper.y1()<Drill3DGeometry.UPGRADE_POCKET_TOP);
        var blue=Drill3DGeometry.UPGRADE_CORE_GLOW;
        assertEquals(2,blue.size());
        assertTrue(blue.get(0).y1()<blue.get(1).y0());
        for(Cube c:blue) {
            assertTrue(c.x0()>body.get(2).x0() && c.x1()<body.get(2).x1());
            for(Cube metal:body) assertFalse(overlaps(c,metal,0));
        }
    }
    private static DrillAnimationState.Inputs input(boolean open) {
        return new DrillAnimationState.Inputs(true,0,"actuallyadditions:drill_light_blue",false,false,open,false,0,false,0);
    }
    @Test void hatchFullyOpenWheneverCoreMovesIncludingRapidReversals() {
        for(int openTicks=1;openTicks<=16;openTicks++) {
            for(int closeTicks=1;closeTicks<=16;closeTicks++) {
                var a=new DrillAnimationState();
                a.tick(input(false));
                for(int t=0;t<openTicks+closeTicks+40;t++) {
                    a.tick(input(t<openTicks || (t>=openTicks+closeTicks && t<openTicks+closeTicks+20)));
                    for(int j=0;j<=10;j++) {
                        var p=a.sample(j/10f);
                        if(p.coreLiftPx()>EPS) assertEquals(DrillAnimationState.HATCH_OPEN_DEG,p.hatchDeg(),EPS);
                        assertTrue(p.coreLiftPx()>=-EPS && p.coreLiftPx()<=DrillAnimationState.CORE_POP_PX+EPS);
                    }
                }
                assertEquals(0,a.sample(1).coreLiftPx(),EPS);
                assertEquals(0,a.sample(1).hatchDeg(),EPS);
            }
        }
    }
}
