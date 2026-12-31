package com.aamoreadditions.item;

import com.aamoreadditions.AAMoreAdditions;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Data components for the Advanced Wrench, registered together. */
public final class WrenchComponents {
    private WrenchComponents() {}

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, AAMoreAdditions.MODID);

    public static final Supplier<DataComponentType<WrenchMode>> MODE = COMPONENTS.registerComponentType(
            "upgrade_wrench_mode",
            builder -> builder.persistent(WrenchMode.CODEC).networkSynchronized(WrenchMode.STREAM_CODEC));

    public static final Supplier<DataComponentType<WrenchSettingsRecord>> SETTINGS = COMPONENTS.registerComponentType(
            "upgrade_wrench_settings",
            builder -> builder.persistent(WrenchSettingsRecord.CODEC).networkSynchronized(WrenchSettingsRecord.STREAM_CODEC));

    public static final Supplier<DataComponentType<Boolean>> RELAY_P2P = COMPONENTS.registerComponentType(
            "upgrade_wrench_relay_p2p",
            builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
}
