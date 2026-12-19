package com.aamoreadditions.laser;

import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergyAdvanced;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergyExtreme;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItemAdvanced;

/** Identifies a laser-relay variant for config lookups (connections, distance, extract caps). */
public enum LaserRelayKind {
    ENERGY_BASIC,
    ENERGY_ADVANCED,
    ENERGY_EXTREME,
    FLUID,
    ITEM_BASIC,
    ITEM_ADVANCED,
    UNIVERSAL;

    public static LaserRelayKind of(TileEntityLaserRelay relay) {
        if (relay instanceof com.aamoreadditions.block.UniversalLaserRelayBlockEntity) return UNIVERSAL;
        if (relay instanceof TileEntityLaserRelayEnergyExtreme) return ENERGY_EXTREME;
        if (relay instanceof TileEntityLaserRelayEnergyAdvanced) return ENERGY_ADVANCED;
        if (relay instanceof TileEntityLaserRelayEnergy) return ENERGY_BASIC;
        if (relay instanceof TileEntityLaserRelayFluids) return FLUID;
        if (relay instanceof TileEntityLaserRelayItemAdvanced) return ITEM_ADVANCED;
        if (relay instanceof TileEntityLaserRelayItem) return ITEM_BASIC;
        return null;
    }

    public boolean isEnergy() {
        return this == ENERGY_BASIC || this == ENERGY_ADVANCED || this == ENERGY_EXTREME;
    }

    public boolean isItem() {
        return this == ITEM_BASIC || this == ITEM_ADVANCED;
    }

    public boolean isUniversal() {
        return this == UNIVERSAL;
    }

    public boolean hasExtractCap() {
        return this == ENERGY_BASIC || this == ENERGY_ADVANCED;
    }

    /**
     * Whether two relays may be linked at all (type rule, independent of distance and caps):
     * the Universal Laser Relay links to every relay; otherwise both ends need the same AA laser type,
     * so energy, fluid and item relays still cannot be linked across types.
     */
    public static boolean canLink(TileEntityLaserRelay a, TileEntityLaserRelay b) {
        if (a == null || b == null) return false;
        if (a instanceof com.aamoreadditions.block.UniversalLaserRelayBlockEntity
                || b instanceof com.aamoreadditions.block.UniversalLaserRelayBlockEntity) return true;
        return a.type == b.type;
    }
}
