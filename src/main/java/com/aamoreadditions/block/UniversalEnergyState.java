package com.aamoreadditions.block;

import com.aamoreadditions.laser.EnergyRelayState;
import com.aamoreadditions.laser.LaserRelayCommon;
import com.aamoreadditions.p2p.P2PRedstoneMode;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityBase;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/** Independent energy-channel state of a {@link UniversalLaserRelayBlockEntity}. */
public final class UniversalEnergyState implements EnergyRelayState {
    private final UniversalLaserRelayBlockEntity owner;

    private Mode mode = Mode.BOTH;
    private int redstoneMode;
    private int extractAmount;
    private int extractRate = LaserRelayCommon.DEFAULT_ENERGY_EXTRACT_RATE;
    private String channel = LaserRelayCommon.DEFAULT_CHANNEL;
    private boolean syncedPowered;
    private Object transferState;
    private long lastPushTick = Long.MIN_VALUE;
    private int lastPushAmount;
    private long pushWindowTick = Long.MIN_VALUE;
    private int pushWindowUsed;

    public UniversalEnergyState(UniversalLaserRelayBlockEntity owner) {
        this.owner = owner;
    }

    @Override public int aamoreadditions$redstoneMode() { return redstoneMode; }
    @Override public void aamoreadditions$setRedstoneMode(int mode) { redstoneMode = mode; }
    @Override public int aamoreadditions$extractAmount() { return extractAmount; }
    @Override public void aamoreadditions$setExtractAmount(int amount) { extractAmount = Math.max(0, amount); }
    @Override public int aamoreadditions$extractRate() { return extractRate; }
    @Override public void aamoreadditions$setExtractRate(int ticks) { extractRate = Math.max(1, ticks); }
    @Override public String aamoreadditions$channel() { return channel == null ? LaserRelayCommon.DEFAULT_CHANNEL : channel; }
    @Override public void aamoreadditions$setChannel(String channel) { this.channel = channel; }
    @Override public Mode aamoreadditions$getMode() { return mode; }
    @Override public void aamoreadditions$setMode(Mode mode) { if (mode != null) this.mode = mode; }
    @Override public Object aamoreadditions$transferState() { return transferState; }
    @Override public void aamoreadditions$setTransferState(Object state) { transferState = state; }
    @Override public long aamoreadditions$lastPushTick() { return lastPushTick; }
    @Override public void aamoreadditions$setLastSeenPushTick(long tick) { lastPushTick = tick; }
    @Override public int aamoreadditions$lastPushAmount() { return lastPushAmount; }
    @Override public void aamoreadditions$setLastPushAmount(int amount) { lastPushAmount = Math.max(0, amount); }
    @Override public long aamoreadditions$pushWindowTick() { return pushWindowTick; }
    @Override public void aamoreadditions$setPushWindowTick(long tick) { pushWindowTick = tick; }
    @Override public int aamoreadditions$pushWindowUsed() { return pushWindowUsed; }
    @Override public void aamoreadditions$setPushWindowUsed(int used) { pushWindowUsed = Math.max(0, used); }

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
        tag.putInt(LaserRelayCommon.KEY_EXTRACT_AMOUNT, extractAmount);
        tag.putInt(LaserRelayCommon.KEY_EXTRACT_RATE, extractRate);
        tag.putString(LaserRelayCommon.KEY_CHANNEL, aamoreadditions$channel());
        if (type == TileEntityBase.NBTType.SYNC) {
            tag.putBoolean(LaserRelayCommon.KEY_POWERED, owner.isRedstonePowered);
        }
        if (type == TileEntityBase.NBTType.SAVE_TILE) {
            if (lastPushTick != Long.MIN_VALUE) {
                tag.putLong(LaserRelayCommon.KEY_LAST_PUSH_TICK, lastPushTick);
                tag.putInt(LaserRelayCommon.KEY_LAST_PUSH_AMOUNT, lastPushAmount);
            }
            if (pushWindowTick != Long.MIN_VALUE) {
                tag.putLong(LaserRelayCommon.KEY_PUSH_WINDOW_TICK, pushWindowTick);
                tag.putInt(LaserRelayCommon.KEY_PUSH_WINDOW_USED, pushWindowUsed);
            }
        }
    }

    public void read(CompoundTag tag, TileEntityBase.NBTType type) {
        mode = Mode.BOTH;
        if (tag.contains("Mode")) {
            try { mode = Mode.valueOf(tag.getString("Mode")); } catch (IllegalArgumentException ignored) {}
        }
        redstoneMode = tag.contains(LaserRelayCommon.KEY_REDSTONE)
                ? P2PRedstoneMode.of(tag.getInt(LaserRelayCommon.KEY_REDSTONE)).ordinal() : 0;
        extractAmount = tag.contains(LaserRelayCommon.KEY_EXTRACT_AMOUNT)
                ? Math.max(0, tag.getInt(LaserRelayCommon.KEY_EXTRACT_AMOUNT)) : 0;
        int rate = tag.contains(LaserRelayCommon.KEY_EXTRACT_RATE)
                ? tag.getInt(LaserRelayCommon.KEY_EXTRACT_RATE) : LaserRelayCommon.DEFAULT_ENERGY_EXTRACT_RATE;
        extractRate = Math.max(1, rate);
        channel = tag.contains(LaserRelayCommon.KEY_CHANNEL)
                ? tag.getString(LaserRelayCommon.KEY_CHANNEL) : LaserRelayCommon.DEFAULT_CHANNEL;
        if (type == TileEntityBase.NBTType.SYNC && tag.contains(LaserRelayCommon.KEY_POWERED)) {
            syncedPowered = tag.getBoolean(LaserRelayCommon.KEY_POWERED);
        }
        if (type == TileEntityBase.NBTType.SAVE_TILE) {
            if (tag.contains(LaserRelayCommon.KEY_LAST_PUSH_TICK)) {
                lastPushTick = tag.getLong(LaserRelayCommon.KEY_LAST_PUSH_TICK);
                lastPushAmount = Math.max(0, tag.getInt(LaserRelayCommon.KEY_LAST_PUSH_AMOUNT));
            } else {
                lastPushTick = Long.MIN_VALUE;
                lastPushAmount = 0;
            }
            if (tag.contains(LaserRelayCommon.KEY_PUSH_WINDOW_TICK)) {
                pushWindowTick = tag.getLong(LaserRelayCommon.KEY_PUSH_WINDOW_TICK);
                pushWindowUsed = Math.max(0, tag.getInt(LaserRelayCommon.KEY_PUSH_WINDOW_USED));
            } else {
                pushWindowTick = Long.MIN_VALUE;
                pushWindowUsed = 0;
            }
        }
    }
}
