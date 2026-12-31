package com.aamoreadditions.drill;

import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/**
 * Combat attribute rebalance for all 16 Actually Additions drills:
 * powered total Attack Damage = 12.0 (base 1.0 + 11.0),
 * Attack Speed = 0.8 (base 4.0 - 3.2).
 */
public final class DrillCombatStats {
    public static final double PLAYER_BASE_ATTACK_DAMAGE = 1.0D;
    public static final double PLAYER_BASE_ATTACK_SPEED = 4.0D;

    public static final double TARGET_POWERED_ATTACK_DAMAGE = 12.0D;
    public static final double TARGET_ATTACK_SPEED = 0.8D;

    public static final double POWERED_ATTACK_DAMAGE_MODIFIER =
            TARGET_POWERED_ATTACK_DAMAGE - PLAYER_BASE_ATTACK_DAMAGE; // +11.0
    public static final double TARGET_UNPOWERED_ATTACK_DAMAGE = 5.0D;
    public static final double UNPOWERED_ATTACK_DAMAGE_MODIFIER =
            TARGET_UNPOWERED_ATTACK_DAMAGE - PLAYER_BASE_ATTACK_DAMAGE;
    public static final double ATTACK_SPEED_MODIFIER =
            TARGET_ATTACK_SPEED - PLAYER_BASE_ATTACK_SPEED; // -3.2

    private DrillCombatStats() {}

    public static ItemAttributeModifiers buildPoweredModifiers() {
        return ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, POWERED_ATTACK_DAMAGE_MODIFIER, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, ATTACK_SPEED_MODIFIER, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    public static ItemAttributeModifiers buildUnpoweredModifiers() {
        return ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, UNPOWERED_ATTACK_DAMAGE_MODIFIER, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, ATTACK_SPEED_MODIFIER, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }
}
