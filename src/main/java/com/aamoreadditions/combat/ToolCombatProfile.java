package com.aamoreadditions.combat;

import com.aamoreadditions.chainsaw.ChainsawItem;
import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import net.minecraft.world.item.ItemStack;

/** Two independent contact/mark profiles, shared by charged left/right attacks. */
public enum ToolCombatProfile {
    DRILL(5, 1.2, 100, 20, 16, 12, 10, 40, 3, 5),
    CHAINSAW(3, 0.3, 20, 8, 6, 4, 2, 60, 2, 3);
    public final float baseDamage, damageCap, lacerationDamage;
    public final double speedFactor;
    public final int contactInterval, markDuration, threshold;
    private final int speedIInterval, speedIIInterval, speedIIIInterval;
    ToolCombatProfile(float base, double factor, float cap, int interval, int i, int ii, int iii, int duration, int threshold, float bonus) {
        baseDamage=base; speedFactor=factor; damageCap=cap; contactInterval=interval;
        speedIInterval=i; speedIIInterval=ii; speedIIIInterval=iii;
        markDuration=duration; this.threshold=threshold; lacerationDamage=bonus;
    }
    public float damageForSpeed(double speed) {
        if (!Double.isFinite(speed)) return baseDamage;
        return (float)Math.min(damageCap, baseDamage + speedFactor*Math.max(0, speed));
    }
    public boolean canContactAgain(long now, Long previous) {
        return canContactAgain(now, previous, 0);
    }
    public int contactInterval(int speedTier) {
        return switch (speedTier) {
            case 1 -> speedIInterval;
            case 2 -> speedIIInterval;
            case 3 -> speedIIIInterval;
            default -> contactInterval;
        };
    }
    public boolean canContactAgain(long now, Long previous, int speedTier) {
        return previous==null || now<previous || now-previous>=contactInterval(speedTier);
    }
    public static ToolCombatProfile of(ItemStack stack) {
        if (stack.getItem() instanceof ChainsawItem) return CHAINSAW;
        if (stack.getItem() instanceof DrillItem) return DRILL;
        return null;
    }
}
