package com.aamoreadditions.combat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Scope is entered only while a laceration death's actual vanilla drops are generated. */
public final class LacerationLootScope {
    private static final ThreadLocal<Player> ATTACKER=new ThreadLocal<>();
    private LacerationLootScope() {}
    public static Player enter(DamageSource source) {
        Player old=ATTACKER.get();
        if (source.is(Laceration.TYPE) && source.getEntity() instanceof Player player) ATTACKER.set(player);
        else ATTACKER.remove();
        return old;
    }
    public static void exit(Player previous){if(previous==null) ATTACKER.remove(); else ATTACKER.set(previous);}
    public static boolean appliesTo(LivingEntity wearer){return wearer!=null&&ATTACKER.get()==wearer;}
    public static boolean preferOffhand(int mainLevel,int offLevel){return offLevel>mainLevel;}
}
