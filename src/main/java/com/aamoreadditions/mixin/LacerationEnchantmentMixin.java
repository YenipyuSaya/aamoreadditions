package com.aamoreadditions.mixin;

import com.aamoreadditions.combat.LacerationLootScope;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentHelper.class)
public abstract class LacerationEnchantmentMixin {
    // Vanilla enchantment-count and enchanted-bonus loot functions use this
    // query. Allow offhand weapon enchants only for the attributed laceration killer.
    @Inject(method="getEnchantmentLevel",at=@At("RETURN"),cancellable=true)
    private static void aama$lootEnchantment(Holder<Enchantment> enchant,LivingEntity wearer,CallbackInfoReturnable<Integer> cir) {
        if (LacerationLootScope.appliesTo(wearer) && enchant.value().matchingSlot(EquipmentSlot.MAINHAND)) {
            cir.setReturnValue(Math.max(cir.getReturnValueI(),EnchantmentHelper.getItemEnchantmentLevel(enchant,wearer.getOffhandItem())));
        }
    }
    // Equipment-drop EnchantmentEffectComponents iterate equipment instead of
    // querying the level. For a MAINHAND-only weapon enchantment select the
    // stronger hand once, allowing vanilla data-driven effects and conditions.
    @WrapOperation(method="runIterationOnItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/item/enchantment/Enchantment;matchingSlot(Lnet/minecraft/world/entity/EquipmentSlot;)Z"))
    private static boolean aama$lootEquipment(Enchantment enchant,EquipmentSlot slot,Operation<Boolean> original,
            @Local(argsOnly=true) LivingEntity wearer,@Local Holder<Enchantment> holder) {
        boolean vanilla=original.call(enchant,slot);
        if (!LacerationLootScope.appliesTo(wearer) || (slot!=EquipmentSlot.MAINHAND && slot!=EquipmentSlot.OFFHAND)
                || !enchant.matchingSlot(EquipmentSlot.MAINHAND) || enchant.matchingSlot(EquipmentSlot.OFFHAND)) return vanilla;
        int main=EnchantmentHelper.getItemEnchantmentLevel(holder,wearer.getMainHandItem());
        int off=EnchantmentHelper.getItemEnchantmentLevel(holder,wearer.getOffhandItem());
        boolean useOff=LacerationLootScope.preferOffhand(main,off);
        return slot==EquipmentSlot.OFFHAND?useOff:!useOff;
    }
}
