package com.aamoreadditions.compat.jade;

import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.TooltipPosition;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade queries block energy with side {@code null}, so the three energy laser relays still expose
 * AA's always-empty cache. Hide that bar only; the energy capability itself stays for transfer.
 */
public enum LaserRelayEnergyJadeRemover implements IBlockComponentProvider {
    INSTANCE;

    public static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath("aamoreadditions", "hide_laser_relay_energy_cache");

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (accessor.getBlockEntity() instanceof TileEntityLaserRelayEnergy || accessor.getBlockEntity() instanceof com.aamoreadditions.block.UniversalLaserRelayBlockEntity) {
            tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE);
        }
    }

    @Override
    public int getDefaultPriority() {
        // After the provider that adds forge energy, so we can remove it.
        return TooltipPosition.TAIL;
    }
}
