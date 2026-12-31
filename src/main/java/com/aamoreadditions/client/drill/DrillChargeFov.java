package com.aamoreadditions.client.drill;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.drill.DrillCharge;
import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;

/** Isolate the drill's held-right-click camera FOV from physical movement
 * attribute/sprint updates, leaving the ordinary game camera unchanged. */
@EventBusSubscriber(modid=AAMoreAdditions.MODID,value=Dist.CLIENT)
public final class DrillChargeFov {
    private static WeakReference<LocalPlayer> owner = new WeakReference<>(null);
    private static final DrillChargeFovState STATE = new DrillChargeFovState();

    private DrillChargeFov() {}

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onFov(ComputeFovModifierEvent event) {
        var mc=Minecraft.getInstance();
        LocalPlayer player=mc.player;
        if(player==null || event.getPlayer()!=player || mc.getCameraEntity()!=player) return;
        if(owner.get()!=player) {
            owner=new WeakReference<>(player);
            STATE.clear();
        }
        var stack=player.getMainHandItem();
        boolean holding=DrillCharge.isChargeTool(stack) && player.isAlive() && !player.isSpectator();
        boolean using=holding && DrillCharge.isActive(player);
        boolean otherUse=player.isUsingItem() && !using;
        boolean forward=mc.options.keyUp.isDown() || player.input.hasForwardImpulse();
        boolean canSprint=!player.isShiftKeyDown() && !player.isPassenger() && !player.isFallFlying()
                && (player.getAbilities().mayfly || player.getFoodData().getFoodLevel()>6)
                && !player.hasEffect(MobEffects.BLINDNESS)
                && (!player.horizontalCollision || player.minorHorizontalCollision);
        var result=STATE.update(player.tickCount,new DrillChargeFovState.Inputs(
                holding,using,otherUse,mc.options.keyUse.isDown(),holding && DrillCharge.hasCharge(stack),
                forward,player.isSprinting(),mc.options.keySprint.isDown(),canSprint));
        if(!result.controlling()) return; // Respect every other item's normal FOV.
        var speed=player.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed==null) return;

        // Unlike the repeated, server-synchronised movement-speed snapshots,
        // this target is constant for a held sprint. The vanilla GameRenderer
        // already interpolates it over time; do not mutate global FOV options
        // or apply another layer of per-frame smoothing.
        double cameraSpeed=DrillCharge.cameraMovementSpeed(speed,result.visualSprint());
        event.setNewFovModifier(DrillChargeFovState.target(cameraSpeed,
                player.getAbilities().getWalkingSpeed(), player.getAbilities().flying,
                mc.options.fovEffectScale().get()));
    }
}
