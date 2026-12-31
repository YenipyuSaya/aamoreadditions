package com.aamoreadditions.chainsaw;

import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;

public final class ChainsawStats {
    public static final float EMPTY_DAMAGE=4,POWERED_DAMAGE=9,ATTACK_SPEED=1.2f;
    public static final int CAPACITY=250000,TRANSFER=1000,ENERGY_PER_ACTION=100;
    public static ItemAttributeModifiers modifiers(boolean powered) {
        return ItemAttributeModifiers.builder()
            .add(Attributes.ATTACK_DAMAGE,new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID,(powered?POWERED_DAMAGE:EMPTY_DAMAGE)-1,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ATTACK_SPEED,new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,ATTACK_SPEED-4,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND).build();
    }
    private ChainsawStats(){}
}
