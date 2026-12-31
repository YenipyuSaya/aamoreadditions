package com.aamoreadditions.drill;

import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import net.minecraft.world.item.ItemStack;

/** A drill has useful charge if it can pay its current upgraded mining cost. */
public final class DrillPower {
    private DrillPower() {}
    public static boolean isPowered(ItemStack stack) {
        return stack.getItem() instanceof DrillItem drill
                && drill.getEnergyStored(stack) >= drill.getEnergyUsePerBlock(stack);
    }
}
