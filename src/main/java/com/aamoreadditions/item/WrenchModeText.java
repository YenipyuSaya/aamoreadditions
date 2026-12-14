package com.aamoreadditions.item;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.ItemStack;

/** Shared “Current Mode: xxx” line for the action-bar overlay and the item tooltip. */
public final class WrenchModeText {
    private WrenchModeText() {}

    public static MutableComponent line(WrenchMode mode) {
        MutableComponent name = Component.translatable(mode.langKey())
                .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(mode.color())));
        return Component.translatable("tooltip.aamoreadditions.upgrade_wrench.mode.current", name)
                .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFFFFFF)));
    }

    public static MutableComponent line(ItemStack stack) {
        return line(WrenchMode.of(stack));
    }
}
