package com.aamoreadditions.mixin;

import com.aamoreadditions.drill.DrillCharge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Use the server-synced 80% movement attribute instead of vanilla's 20% input
 * slowdown. All vanilla sprint restrictions other than generic item use remain. */
@Mixin(LocalPlayer.class)
public class LocalPlayerDrillChargeMixin {
    @Inject(method = "stopUsingItem", at = @At("RETURN"))
    private void aama$restoreMovementOnStop(CallbackInfo ci) {
        DrillCharge.refreshLocalMovement((LocalPlayer) (Object) this);
    }

    @WrapOperation(method = {"aiStep", "canStartSprinting"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean aama$allowNormalMovement(LocalPlayer player, Operation<Boolean> original) {
        return original.call(player) && !DrillCharge.isActive(player);
    }
}
