package com.aamoreadditions.block;

import com.aamoreadditions.laser.FluidDistMode;
import com.aamoreadditions.laser.FluidFilter;
import com.aamoreadditions.laser.FluidRelayState;
import com.aamoreadditions.laser.LaserRelayCommon;
import com.aamoreadditions.p2p.P2PRedstoneMode;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityBase;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/** Independent fluid-channel state of a {@link UniversalLaserRelayBlockEntity}. */
public final class UniversalFluidState implements FluidRelayState {
    private final UniversalLaserRelayBlockEntity owner;

    private Mode mode = Mode.BOTH;
    private int redstoneMode;
    private int distMode;
    private int distFlags;
    private int extractAmount;
    private int extractRate = LaserRelayCommon.DEFAULT_FLUID_EXTRACT_RATE;
    private String channel = LaserRelayCommon.DEFAULT_CHANNEL;
    private int pollPointer;
    private boolean syncedPowered;
    private Object transferState;
    private final FluidFilter fluidFilter = new FluidFilter();

    public UniversalFluidState(UniversalLaserRelayBlockEntity owner) {
        this.owner = owner;
    }

    @Override public int aamoreadditions$redstoneMode() { return redstoneMode; }
    @Override public void aamoreadditions$setRedstoneMode(int mode) { redstoneMode = mode; }
    @Override public int aamoreadditions$distMode() { return distMode; }
    @Override public void aamoreadditions$setDistMode(int mode) { distMode = mode; }
    @Override public int aamoreadditions$distFlags() { return distFlags; }
    @Override public void aamoreadditions$setDistFlags(int flags) { distFlags = flags; }
    @Override public int aamoreadditions$extractAmount() { return extractAmount; }
    @Override public void aamoreadditions$setExtractAmount(int amount) { extractAmount = Math.max(0, amount); }
    @Override public int aamoreadditions$extractRate() { return extractRate; }
    @Override public void aamoreadditions$setExtractRate(int ticks) { extractRate = Math.max(1, ticks); }
    @Override public String aamoreadditions$channel() { return channel == null ? LaserRelayCommon.DEFAULT_CHANNEL : channel; }
    @Override public void aamoreadditions$setChannel(String channel) { this.channel = channel; }
    @Override public int aamoreadditions$pollPointer() { return pollPointer; }
    @Override public void aamoreadditions$setPollPointer(int pointer) { pollPointer = Math.max(0, pointer); }
    @Override public Mode aamoreadditions$getMode() { return mode; }
    @Override public void aamoreadditions$setMode(Mode mode) { if (mode != null) this.mode = mode; }
    @Override public Object aamoreadditions$transferState() { return transferState; }
    @Override public void aamoreadditions$setTransferState(Object state) { transferState = state; }
    @Override public FluidFilter aamoreadditions$fluidFilter() { return fluidFilter; }

    @Override
    public boolean aamoreadditions$isPowered() {
        Level level = owner.getLevel();
        return level != null && level.isClientSide ? syncedPowered : owner.isRedstonePowered;
    }

    @Override
    public boolean aamoreadditions$updatePoweredSync() {
        boolean powered = owner.isRedstonePowered;
        if (powered == syncedPowered) return false;
        syncedPowered = powered;
        return true;
    }

    public void write(CompoundTag tag, TileEntityBase.NBTType type) {
        tag.putString("Mode", mode.name());
        tag.putInt(LaserRelayCommon.KEY_REDSTONE, redstoneMode);
        tag.putInt(LaserRelayCommon.KEY_DIST_MODE, distMode);
        tag.putInt(LaserRelayCommon.KEY_EXTRACT_AMOUNT, extractAmount);
        tag.putInt(LaserRelayCommon.KEY_EXTRACT_RATE, extractRate);
        tag.putString(LaserRelayCommon.KEY_CHANNEL, aamoreadditions$channel());
        CompoundTag filterTag = new CompoundTag();
        fluidFilter.write(filterTag);
        tag.put("FluidFilter", filterTag);
        if (type == TileEntityBase.NBTType.SAVE_TILE) {
            tag.putInt(LaserRelayCommon.KEY_POLL_POINTER, pollPointer);
        }
        if (type == TileEntityBase.NBTType.SYNC) {
            tag.putInt(LaserRelayCommon.KEY_DIST_FLAGS, distFlags);
            tag.putBoolean(LaserRelayCommon.KEY_POWERED, owner.isRedstonePowered);
        }
    }

    public void read(CompoundTag tag, TileEntityBase.NBTType type) {
        mode = Mode.BOTH;
        if (tag.contains("Mode")) {
            try { mode = Mode.valueOf(tag.getString("Mode")); } catch (IllegalArgumentException ignored) {}
        }
        redstoneMode = tag.contains(LaserRelayCommon.KEY_REDSTONE)
                ? P2PRedstoneMode.of(tag.getInt(LaserRelayCommon.KEY_REDSTONE)).ordinal() : 0;
        distMode = tag.contains(LaserRelayCommon.KEY_DIST_MODE)
                ? FluidDistMode.of(tag.getInt(LaserRelayCommon.KEY_DIST_MODE)).ordinal() : 0;
        extractAmount = tag.contains(LaserRelayCommon.KEY_EXTRACT_AMOUNT)
                ? Math.max(0, tag.getInt(LaserRelayCommon.KEY_EXTRACT_AMOUNT)) : 0;
        int rate = tag.contains(LaserRelayCommon.KEY_EXTRACT_RATE)
                ? tag.getInt(LaserRelayCommon.KEY_EXTRACT_RATE) : LaserRelayCommon.DEFAULT_FLUID_EXTRACT_RATE;
        extractRate = Math.max(1, rate);
        channel = tag.contains(LaserRelayCommon.KEY_CHANNEL)
                ? tag.getString(LaserRelayCommon.KEY_CHANNEL) : LaserRelayCommon.DEFAULT_CHANNEL;
        if (tag.contains("FluidFilter")) {
            fluidFilter.read(tag.getCompound("FluidFilter"));
        }
        if (type == TileEntityBase.NBTType.SAVE_TILE) {
            pollPointer = tag.contains(LaserRelayCommon.KEY_POLL_POINTER)
                    ? Math.max(0, tag.getInt(LaserRelayCommon.KEY_POLL_POINTER)) : 0;
        }
        if (type == TileEntityBase.NBTType.SYNC) {
            if (tag.contains(LaserRelayCommon.KEY_DIST_FLAGS)) distFlags = tag.getInt(LaserRelayCommon.KEY_DIST_FLAGS);
            if (tag.contains(LaserRelayCommon.KEY_POWERED)) syncedPowered = tag.getBoolean(LaserRelayCommon.KEY_POWERED);
        }
    }
}
