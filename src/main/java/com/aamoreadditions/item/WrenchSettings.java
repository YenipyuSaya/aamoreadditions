package com.aamoreadditions.item;

import com.aamoreadditions.farmer.FarmerRingInventory;
import com.aamoreadditions.laser.EnergyTransfer;
import com.aamoreadditions.laser.FluidTransfer;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.aamoreadditions.p2p.ItemRelayP2PTransfer;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
import com.aamoreadditions.structure.CasingCrossData;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityBase;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/**
 * Settings Replicator: copy filtered block-entity SAVE_TILE data between same-id blocks.
 * Exclusions match the 1.4.1 wrench decisions (items, progress, energy/fluids/XP/coffee,
 * StopDrop, redstone/timers, farmer memory coordinates, upgrade attachment, fillers, etc.).
 */
public final class WrenchSettings {
    private WrenchSettings() {}

    /** Top-level SAVE_TILE keys that must never be copied onto another machine. */
    static final Set<String> EXCLUDED = Set.of(
            // inventories / resources
            "Items", "Energy", "Fluid", "tanks", "Cache", "Amount", "SinglePointAmount",
            "AAMAExtra",
            FarmerRingInventory.KEY,
            "aamoreadditions_digger_fillers",
            // runtime / progress / timers
            "Redstone", "TicksElapsed", "StopDrop",
            "CurrentTime", "BurnTime", "MaxBurnTime", "ProcessTime", "WorkTime",
            "FirstCrushTime", "SecondCrushTime", "FirstSmeltTime", "SecondSmeltTime",
            "WaitTime", "CheckX", "CheckY", "CheckZ", "Time", "DisappearTime", "Counter",
            "FuelUsage", "CurrentEnergy", "ProducePerTick", "Timer", "Animals",
            "currentRecipe",
            ItemRelayP2P.KEY_POLL_POINTER,
            com.aamoreadditions.laser.LaserRelayCommon.KEY_POLL_POINTER,
            ItemRelayP2P.KEY_POWERED,
            ItemRelayP2P.KEY_GOVERNING,
            ItemRelayP2P.KEY_DIST_FLAGS,
            // farmer memory coordinates (mode flag aamoreadditions_farmer_memory_mode is kept)
            "aamoreadditions_farmer_memory",
            // digger in-progress scan snapshot
            "aamoreadditions_digger_scan_range",
            "aamoreadditions_digger_scan_strict_chunk",
            "aamoreadditions_digger_scan_y_span",
            "aamoreadditions_farmer_sleeping",
            // upgrade-slot attachment (and any other block-entity attachments)
            "neoforge:attachments"
    );

    public static boolean isCasingCross(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return false;
        return CasingCrossData.get(server).anchorOf(pos) != null;
    }

    public static boolean isExcludedKey(String key) {
        return EXCLUDED.contains(key);
    }

    /** Strip excluded keys from a SAVE_TILE tag. Returns a new tag. */
    public static CompoundTag strip(CompoundTag source) {
        CompoundTag out = new CompoundTag();
        for (String key : source.getAllKeys()) {
            if (isExcludedKey(key)) continue;
            Tag value = source.get(key);
            if (value != null) out.put(key, value.copy());
        }
        return out;
    }

    public static WrenchSettingsRecord capture(BlockEntity be, HolderLookup.Provider provider) {
        if (!(be instanceof TileEntityBase tile)) return null;
        CompoundTag full = new CompoundTag();
        tile.writeSyncableNBT(full, provider, TileEntityBase.NBTType.SAVE_TILE);
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
        return new WrenchSettingsRecord(id, strip(full));
    }

    /**
     * Apply recorded settings onto {@code be}. Preserves every excluded field already on the target.
     * @return false if the block id mismatches or {@code be} is not an AA tile
     */
    public static boolean apply(BlockEntity be, WrenchSettingsRecord record, HolderLookup.Provider provider) {
        if (!(be instanceof TileEntityBase tile) || record == null) return false;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
        if (!id.equals(record.blockId())) return false;

        CompoundTag target = new CompoundTag();
        tile.writeSyncableNBT(target, provider, TileEntityBase.NBTType.SAVE_TILE);

        CompoundTag merged = target.copy();
        for (String key : record.data().getAllKeys()) {
            if (isExcludedKey(key)) continue;
            Tag value = record.data().get(key);
            if (value != null) merged.put(key, value.copy());
        }
        // Force excluded fields back to the target's pre-apply values (or absent).
        for (String key : EXCLUDED) {
            if (target.contains(key)) merged.put(key, target.get(key).copy());
            else merged.remove(key);
        }

        tile.readSyncableNBT(merged, provider, TileEntityBase.NBTType.SAVE_TILE);
        tile.setChanged();
        tile.sendUpdate();
        // SAVE_TILE read loads P2P fields but does not refresh transfer/interface caches.
        if (be instanceof TileEntityLaserRelayItem itemRelay) {
            ItemRelayP2P.notifyInterfaces(itemRelay);
            ItemRelayP2PTransfer.invalidate();
        }
        if (be instanceof TileEntityLaserRelayEnergy) EnergyTransfer.invalidate();
        if (be instanceof TileEntityLaserRelayFluids) FluidTransfer.invalidate();
        return true;
    }

    public static ResourceLocation blockId(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock());
    }
}
