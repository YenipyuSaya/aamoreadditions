package com.aamoreadditions.mixin;

import com.aamoreadditions.drill.DrillCharge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reconcile local prediction after vanilla replaces the speed modifier set.
 * This affects only the local player's drill movement modifier, and the
 * vanilla sprint modifier while charging; all other attributes are untouched. */
@Mixin(ClientPacketListener.class)
public class ClientPacketListenerDrillChargeMixin {
    @Inject(method = "handleUpdateAttributes", at = @At("RETURN"))
    private void aama$reconcileDrillMovement(ClientboundUpdateAttributesPacket packet, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.getId() == packet.getEntityId())
            DrillCharge.refreshLocalMovement(player);
    }
}
