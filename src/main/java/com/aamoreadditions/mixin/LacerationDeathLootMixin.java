package com.aamoreadditions.mixin;

import com.aamoreadditions.combat.LacerationLootScope;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntity.class)
public abstract class LacerationDeathLootMixin {
    @WrapMethod(method="dropAllDeathLoot")
    private void aama$withAttributedLoot(ServerLevel level,DamageSource source,Operation<Void> original) {
        var old=LacerationLootScope.enter(source);
        try { original.call(level,source); }
        finally { LacerationLootScope.exit(old); }
    }
}
