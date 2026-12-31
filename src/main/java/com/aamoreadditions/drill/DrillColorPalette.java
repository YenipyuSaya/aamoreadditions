package com.aamoreadditions.drill;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Maps all 16 Actually Additions drill color variants to their RGB tint color.
 * Only the right-side body panel ("screen") and the outer end cap of the left side handle are tinted.
 */
public final class DrillColorPalette {
    public static final int DEFAULT_LIGHT_BLUE = 0x5BC4F5;

    private static final Map<String, Integer> COLORS;

    static {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("drill_white", 0xEAECEF);
        m.put("drill_orange", 0xF58A2C);
        m.put("drill_magenta", 0xD14FD1);
        m.put("drill_light_blue", DEFAULT_LIGHT_BLUE);
        m.put("drill_yellow", 0xF2D43D);
        m.put("drill_lime", 0x7ED321);
        m.put("drill_pink", 0xF28DB2);
        m.put("drill_gray", 0x585E66);
        m.put("drill_light_gray", 0xA6ADB5);
        m.put("drill_cyan", 0x22B8B8);
        m.put("drill_purple", 0x8F49C8);
        m.put("drill_blue", 0x3D6BE5);
        m.put("drill_brown", 0x8A5A36);
        m.put("drill_green", 0x4E8E38);
        m.put("drill_red", 0xDF3B3B);
        m.put("drill_black", 0x24282E);
        COLORS = Collections.unmodifiableMap(m);
    }

    private DrillColorPalette() {}

    public static Map<String, Integer> allColors() {
        return COLORS;
    }

    public static int colorForPath(String registryPath) {
        if (registryPath == null) return DEFAULT_LIGHT_BLUE;
        return COLORS.getOrDefault(registryPath, DEFAULT_LIGHT_BLUE);
    }

    public static int colorFor(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return DEFAULT_LIGHT_BLUE;
        return colorFor(stack.getItem());
    }

    public static int colorFor(Item item) {
        if (item == null) return DEFAULT_LIGHT_BLUE;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        return colorForPath(key.getPath());
    }
}
