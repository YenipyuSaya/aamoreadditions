package com.aamoreadditions.mixin;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LacerationCooldownAccessor {
    @Accessor("lastHurt") float aama$getLastHurt();
    @Accessor("lastHurt") void aama$setLastHurt(float amount);
}
