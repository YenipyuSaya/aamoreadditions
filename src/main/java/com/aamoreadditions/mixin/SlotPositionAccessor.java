package com.aamoreadditions.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Slot.class)
public interface SlotPositionAccessor {
    @Accessor("x") @Mutable
    void aama$setX(int x);

    @Accessor("y") @Mutable
    void aama$setY(int y);
}
