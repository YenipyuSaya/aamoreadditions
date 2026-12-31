package com.aamoreadditions.combat;

import com.aamoreadditions.drill.DrillCharge;
import com.aamoreadditions.mixin.LacerationCooldownAccessor;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import java.util.WeakHashMap;
import java.util.Map;

/** Server-only, non-persistent marks. No mob NBT, status effects or client state. */
@EventBusSubscriber(modid="aamoreadditions")
public final class Laceration {
    public static final ResourceKey<DamageType> TYPE=ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath("aamoreadditions","laceration"));
    private static final Map<LivingEntity,LacerationMarks> MARKS=new WeakHashMap<>();
    private Laceration() {}

    /** Ordinary source attribution is retained for kill credit, loot, PVP and aggro. */
    public static DamageSource source(ServerLevel level, Entity attacker) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(TYPE),attacker);
    }
    public static boolean fullyCharged(float attackStrength) {return attackStrength>=1.0f;}

    public static void contact(Player attacker,LivingEntity target,ToolCombatProfile profile) {
        if (!(attacker.level() instanceof ServerLevel level) || target.level()!=level || profile==null) return;
        if (!target.isAlive() || target.isRemoved()) {MARKS.remove(target);return;}
        if (!DrillCharge.legalTarget(attacker,target)) return;
        var marks=MARKS.computeIfAbsent(target,unused -> new LacerationMarks());
        boolean proc=marks.hit(profile,level.getGameTime());
        if (marks.isEmpty()) MARKS.remove(target);
        if (!proc) return;
        // BYPASSES_COOLDOWN accepts the additional hit even during hurt immunity,
        // but vanilla would ALSO overwrite ordinary-hit immunity. Restore those
        // two bookkeeping values afterwards so the bonus cannot suppress or
        // enable the next ordinary hit. Never clear invulnerability wholesale.
        int normalCooldown=target.invulnerableTime;
        var access=(LacerationCooldownAccessor)target;
        float normalLastHurt=access.aama$getLastHurt();
        try {
            if (target.hurt(source(level,attacker),profile.lacerationDamage)) attacker.setLastHurtMob(target);
        } finally {
            if (target.isAlive() && !target.isRemoved()) {
                target.invulnerableTime=normalCooldown;
                access.aama$setLastHurt(normalLastHurt);
            } else MARKS.remove(target);
        }
    }

    @SubscribeEvent public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        long now=level.getGameTime();
        MARKS.entrySet().removeIf(e -> {
            var entity=e.getKey();
            if (entity==null || entity.isRemoved() || !entity.isAlive()) return true;
            if (entity.level()!=level) return false;
            e.getValue().expire(now);
            return e.getValue().isEmpty();
        });
    }
    @SubscribeEvent public static void onLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof LivingEntity living) MARKS.remove(living);
    }
}
