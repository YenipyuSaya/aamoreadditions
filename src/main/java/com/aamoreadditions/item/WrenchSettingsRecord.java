package com.aamoreadditions.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** One recorded machine-settings snapshot for Settings Replicator mode. New saves replace entirely. */
public record WrenchSettingsRecord(ResourceLocation blockId, CompoundTag data) {
    public static final Codec<WrenchSettingsRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("block").forGetter(WrenchSettingsRecord::blockId),
            CompoundTag.CODEC.fieldOf("data").forGetter(WrenchSettingsRecord::data)
    ).apply(instance, WrenchSettingsRecord::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, WrenchSettingsRecord> STREAM_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC, WrenchSettingsRecord::blockId,
                    ByteBufCodecs.COMPOUND_TAG, WrenchSettingsRecord::data,
                    WrenchSettingsRecord::new);
}
