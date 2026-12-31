package com.aamoreadditions.drill;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DrillChargeTest {
    private static final Vec3 FORWARD = new Vec3(0,0,1);
    @Test void closingSpeed() {
        Vec3 attacker = new Vec3(0,0,.25);
        assertEquals(5, DrillCharge.closingSpeed(FORWARD, attacker, Vec3.ZERO), 1e-6);
        assertEquals(10, DrillCharge.closingSpeed(FORWARD, attacker, new Vec3(0,0,-.25)), 1e-6);
        assertEquals(0, DrillCharge.closingSpeed(FORWARD, attacker, attacker), 1e-6);
        assertEquals(0, DrillCharge.closingSpeed(FORWARD, attacker, new Vec3(0,0,.5)), 1e-6);
        assertEquals(0, DrillCharge.closingSpeed(FORWARD, new Vec3(1,0,0), Vec3.ZERO), 1e-6);
        assertEquals(10, DrillCharge.closingSpeed(new Vec3(0,-1,0), new Vec3(0,-.5,0), Vec3.ZERO), 1e-6);
    }
    @Test void damageCap() {
        assertEquals(5, DrillCharge.damageForSpeed(0));
        assertEquals(11, DrillCharge.damageForSpeed(5));
        assertEquals(29, DrillCharge.damageForSpeed(20));
        assertEquals(62, DrillCharge.damageForSpeed(47.5));
        assertEquals(100, DrillCharge.damageForSpeed(80));
        assertEquals(100, DrillCharge.damageForSpeed(100));
        assertEquals(5, DrillCharge.damageForSpeed(-10));
    }
    @Test void stationaryTargetReceivesFiveDamageEveryTwentyTicks() {
        double speed = DrillCharge.closingSpeed(FORWARD, Vec3.ZERO, Vec3.ZERO);
        assertEquals(0,speed);
        Long previous = null;
        int total = 0, hits = 0;
        for (long tick=0;tick<40;tick++) {
            if (DrillCharge.canContactAgain(tick,previous)) {
                total += DrillCharge.damageForSpeed(speed);
                hits++;
                previous = tick;
            }
        }
        assertEquals(2,hits);
        assertEquals(10,total);
    }
    @Test void forwardContactRayRespectsRuntimeRangeAndOcclusion() {
        Vec3 eye = Vec3.ZERO;
        AABB target = new AABB(-.3,-.3,4.5,.3,.3,5.1);
        assertFalse(DrillCharge.withinContact(eye,eye.add(FORWARD.scale(3)),target));
        assertTrue(DrillCharge.withinContact(eye,eye.add(FORWARD.scale(5)),target));
        assertFalse(DrillCharge.withinContact(eye,eye.add(FORWARD.scale(4)),target));
    }
    @Test void exactFePayment() {
        AtomicInteger energy = new AtomicInteger(149);
        AtomicInteger calls = new AtomicInteger();
        for(int i=0;i<2;i++) assertTrue(DrillCharge.payTick(energy.get(),
                n -> Math.min(n, energy.get()), n -> {calls.incrementAndGet();energy.addAndGet(-n);return n;}));
        assertEquals(49, energy.get());
        assertFalse(DrillCharge.payTick(energy.get(), n->fail("no simulate below 50"), n->fail("no partial drain")));
        assertEquals(2, calls.get());
        assertFalse(DrillCharge.payTick(100, n->25, n->fail("no partial drain")));
    }
    @Test void hitInterval() {
        assertTrue(DrillCharge.canContactAgain(100, null));
        assertFalse(DrillCharge.canContactAgain(119, 100L));
        assertTrue(DrillCharge.canContactAgain(120, 100L));
    }
    @Test void walkingAndSprintingBothRetainEightyPercentAndRestoreOnRelease() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var speed = new AttributeInstance(Holder.direct(new RangedAttribute("test", .1, 0, 10)), a -> {});
        DrillCharge.applyMovementModifier(speed,true);
        assertEquals(.08,speed.getValue(),1e-7);
        DrillCharge.applyMovementModifier(speed,true);
        assertEquals(.08,speed.getValue(),1e-7);
        var sprint = new AttributeModifier(ResourceLocation.fromNamespaceAndPath("minecraft","sprinting"),
                .3,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        speed.addTransientModifier(sprint);
        assertEquals(.104,speed.getValue(),1e-7);
        DrillCharge.applyMovementModifier(speed,false);
        assertEquals(.13,speed.getValue(),1e-7);
    }
    @Test void delayedAttributeSnapshotsCannotOscillateLocalSprintSpeed() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var speed = new AttributeInstance(Holder.direct(new RangedAttribute("test", .1, 0, 10)), a -> {});
        var sprint = new AttributeModifier(ResourceLocation.withDefaultNamespace("sprinting"),
                .3f, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        var other = new AttributeModifier(ResourceLocation.withDefaultNamespace("test_effect"),
                .2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        for (int tick=0;tick<60;tick++) {
            // Reproduce snapshots alternately missing or containing the sprint
            // and custom charge modifiers. Preserve unrelated speed effects.
            speed.removeModifiers();
            speed.addTransientModifier(other);
            if ((tick & 1) == 0) speed.addTransientModifier(sprint);
            if ((tick & 2) == 0) DrillCharge.applyMovementModifier(speed,true);
            DrillCharge.reconcilePredictedMovement(speed,true,true);
            assertEquals(.1248,speed.getValue(),1e-7);
            assertTrue(speed.hasModifier(other.id()));
        }
        DrillCharge.reconcilePredictedMovement(speed,true,false);
        assertEquals(.096,speed.getValue(),1e-7);
        DrillCharge.reconcilePredictedMovement(speed,false,false);
        assertEquals(.12,speed.getValue(),1e-7);
    }
}
