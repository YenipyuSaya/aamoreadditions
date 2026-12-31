package com.aamoreadditions.combat;
import org.junit.jupiter.api.Test;
import static com.aamoreadditions.combat.ToolCombatProfile.*;
import static org.junit.jupiter.api.Assertions.*;

class ToolCombatTest {
    @Test void contactProfiles() {
        assertEquals(5,DRILL.damageForSpeed(0));assertEquals(11,DRILL.damageForSpeed(5));assertEquals(100,DRILL.damageForSpeed(100));
        assertEquals(3,CHAINSAW.damageForSpeed(0));assertEquals(4.5f,CHAINSAW.damageForSpeed(5),.0001f);assertEquals(20,CHAINSAW.damageForSpeed(100));
        assertEquals(3,CHAINSAW.damageForSpeed(-5));assertEquals(3,CHAINSAW.damageForSpeed(Double.NaN));
        assertFalse(DRILL.canContactAgain(119,100L));assertTrue(DRILL.canContactAgain(120,100L));
        assertFalse(CHAINSAW.canContactAgain(107,100L));assertTrue(CHAINSAW.canContactAgain(108,100L));
    }
    @Test void allSpeedTiersHaveExactContactBoundaries() {
        int[][] intervals={{20,16,12,10},{8,6,4,2}};
        for(var tool:values()) for(int tier=0;tier<4;tier++) {
            int interval=intervals[tool.ordinal()][tier];
            assertEquals(interval,tool.contactInterval(tier));
            assertTrue(tool.canContactAgain(100,null,tier));
            assertFalse(tool.canContactAgain(100L+interval-1,100L,tier));
            assertTrue(tool.canContactAgain(100L+interval,100L,tier));
        }
        // Tier switches use the existing last hit rather than resetting cadence.
        assertTrue(CHAINSAW.canContactAgain(102,100L,3));
        assertFalse(CHAINSAW.canContactAgain(102,100L,0));
    }
    @Test void defaultContactsStillRefreshAndProcLaceration() {
        for(var tool:values()){
            var marks=new LacerationMarks();
            Long last=null; int proc=0, hits=0;
            for(long tick=0;tick<tool.contactInterval*tool.threshold;tick++){
                if(tool.canContactAgain(tick,last)){
                    last=tick;hits++;
                    if(marks.hit(tool,tick))proc++;
                }
            }
            assertEquals(tool.threshold,hits);
            assertEquals(1,proc);
            assertTrue(marks.isEmpty());
        }
    }
    @Test void separateWindowsAndThresholds() {
        var marks=new LacerationMarks();
        assertFalse(marks.hit(DRILL,0));assertFalse(marks.hit(CHAINSAW,1));assertFalse(marks.hit(DRILL,2));
        assertTrue(marks.hit(CHAINSAW,3));assertEquals(0,marks.count(CHAINSAW,3));assertEquals(2,marks.count(DRILL,3));
        assertTrue(marks.hit(DRILL,4));assertTrue(marks.isEmpty());
        assertEquals(5,DRILL.lacerationDamage);assertEquals(3,CHAINSAW.lacerationDamage);
    }
    @Test void drillExpiryRefreshesAllMarks() {
        var marks=new LacerationMarks();assertFalse(marks.hit(DRILL,100));assertFalse(marks.hit(DRILL,139));
        assertEquals(2,marks.count(DRILL,140));assertEquals(2,marks.count(DRILL,178));
        assertEquals(0,marks.count(DRILL,179));
        assertFalse(marks.hit(DRILL,179));assertEquals(1,marks.count(DRILL,179));
    }
    @Test void refreshedDrillCanProcAfterOriginalExpiryWithoutRefreshingSaw() {
        var marks=new LacerationMarks();
        assertFalse(marks.hit(DRILL,0));assertFalse(marks.hit(CHAINSAW,0));
        assertFalse(marks.hit(DRILL,39));
        assertEquals(2,marks.count(DRILL,60));assertEquals(0,marks.count(CHAINSAW,60));
        assertTrue(marks.hit(DRILL,78));assertTrue(marks.isEmpty());
    }
    @Test void sawExpiryAndImmediateReuse() {
        var marks=new LacerationMarks();assertFalse(marks.hit(CHAINSAW,100));assertEquals(1,marks.count(CHAINSAW,159));
        marks.expire(160);assertTrue(marks.isEmpty());assertFalse(marks.hit(CHAINSAW,160));assertTrue(marks.hit(CHAINSAW,162));
        assertFalse(marks.hit(CHAINSAW,164));assertTrue(marks.hit(CHAINSAW,166));
    }
    @Test void blockedOrdinaryContactStillProcsIfAcceptedByCadence() {
        var marks=new LacerationMarks();Long last=null;int accepted=0,procs=0;
        for(long now=0;now<10;now++) if(CHAINSAW.canContactAgain(now,last,3)) {
            last=now;accepted++;
            if(marks.hit(CHAINSAW,now))procs++;
        }
        assertEquals(5,accepted);assertEquals(2,procs);assertEquals(1,marks.count(CHAINSAW,9));
    }
    @Test void fullStrengthAndOffhandSelection() {
        assertFalse(Laceration.fullyCharged(.999f));assertTrue(Laceration.fullyCharged(1f));
        assertTrue(LacerationLootScope.preferOffhand(1,3));assertFalse(LacerationLootScope.preferOffhand(3,3));
        assertFalse(LacerationLootScope.preferOffhand(3,1));
    }
}
