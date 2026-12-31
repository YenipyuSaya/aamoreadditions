package com.aamoreadditions.mixin;

import com.aamoreadditions.drill.DrillUpgradeSlots;
import de.ellpeck.actuallyadditions.mod.inventory.ContainerDrill;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Expand the real AA handler and slot loop, not just the client visuals.
 * AA's own load/write and upgrade lookups already iterate the handler size. */
@Mixin(ContainerDrill.class)
public class ContainerDrillMixin {
    @Redirect(method = {"<init>", "removed"}, at = @At(value = "CONSTANT", args = "classValue=de.ellpeck.actuallyadditions.mod.items.DrillItem"), require = 2)
    private boolean aama$acceptChainsawForStorage(Object item, Class<?> drillType) {
        return drillType.isInstance(item) || item instanceof com.aamoreadditions.chainsaw.ChainsawItem;
    }

    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 5), require = 2, allow = 2)
    private int aama$expandDrillInventory(int original) {
        return DrillUpgradeSlots.COUNT;
    }

    @ModifyConstant(method = "quickMoveStack", constant = @Constant(intValue = 5), require = 2, allow = 2)
    private int aama$expandQuickMoveRanges(int original) {
        return DrillUpgradeSlots.COUNT;
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void aama$checkQuickMovePickup(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        var slots = ((ContainerDrill)(Object)this).slots;
        // Respect locked drill and AA upgrade dependency rules during shift-click too.
        if (index < 0 || index >= slots.size() || !slots.get(index).mayPickup(player))
            cir.setReturnValue(ItemStack.EMPTY);
    }
}
