package com.aamoreadditions.item;

import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntFunction;

/** Advanced Wrench operating mode. Absent component means {@link #RELAY} (default). */
public enum WrenchMode implements StringRepresentable {
    RELAY(0, "relay", 0x00AA00),
    SETTINGS(1, "settings", 0x00AAAA),
    UPGRADES(2, "upgrades", 0xFFAA00),
    DISMANTLE(3, "dismantle", 0xFFFFFF);

    public static final Codec<WrenchMode> CODEC = StringRepresentable.fromEnum(WrenchMode::values);
    public static final IntFunction<WrenchMode> BY_ID = ByIdMap.continuous(WrenchMode::id, values(), ByIdMap.OutOfBoundsStrategy.WRAP);
    public static final StreamCodec<io.netty.buffer.ByteBuf, WrenchMode> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, WrenchMode::id);

    private final int id;
    private final String key;
    private final int color;

    WrenchMode(int id, String key, int color) {
        this.id = id;
        this.key = key;
        this.color = color;
    }

    public int id() { return id; }
    public int color() { return color; }
    public String langKey() { return "tooltip.aamoreadditions.upgrade_wrench.mode." + key; }

    @Override public String getSerializedName() { return key; }

    public WrenchMode next() { return BY_ID.apply(id + 1); }
    public WrenchMode previous() { return BY_ID.apply(id - 1); }

    public static WrenchMode of(ItemStack stack) {
        WrenchMode mode = stack.get(WrenchComponents.MODE.get());
        return mode == null ? RELAY : mode;
    }

    public static void set(ItemStack stack, WrenchMode mode) {
        if (mode == RELAY) stack.remove(WrenchComponents.MODE.get());
        else stack.set(WrenchComponents.MODE.get(), mode);
    }
}
