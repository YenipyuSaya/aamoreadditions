package com.aamoreadditions.mixin;

import com.aamoreadditions.combat.Laceration;
import com.aamoreadditions.combat.ToolCombatProfile;
import com.aamoreadditions.drill.DrillCharge;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerLacerationMixin {
    // This point is reached after vanilla/NeoForge attack permission checks but
    // BEFORE attack-strength reset. Record even if subsequent hurt() returns false.
    @Inject(method="attack",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/player/Player;resetAttackStrengthTicker()V"))
    private void aama$readCharge(Entity target, CallbackInfo ci,
                                 @Share("aama$lacerationTool") LocalRef<ToolCombatProfile> tool) {
        Player player=(Player)(Object)this;
        if (!(player.level() instanceof ServerLevel) || !(target instanceof LivingEntity living)
                || player.isSpectator() || !DrillCharge.legalTarget(player,living)
                || !Laceration.fullyCharged(player.getAttackStrengthScale(.5f))) return;
        tool.set(ToolCombatProfile.of(player.getMainHandItem()));
    }
    @Inject(method="attack",at=@At("RETURN"))
    private void aama$applyMark(Entity target,CallbackInfo ci,
                               @Share("aama$lacerationTool") LocalRef<ToolCombatProfile> tool) {
        if (tool.get()!=null && target instanceof LivingEntity living)
            Laceration.contact((Player)(Object)this,living,tool.get());
    }
}
