package com.aamoreadditions.mixin;

import com.aamoreadditions.laser.EnergyRelay;
import com.aamoreadditions.laser.EnergyRelayState;
import com.aamoreadditions.laser.EnergyTransfer;
import com.aamoreadditions.laser.LaserRelayCommon;
import com.aamoreadditions.laser.LaserRelayConfig;
import com.aamoreadditions.laser.LaserRelayKind;
import com.aamoreadditions.p2p.P2PRedstoneMode;
import de.ellpeck.actuallyadditions.api.laser.Network;
import de.ellpeck.actuallyadditions.mod.network.gui.IButtonReactor;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityBase;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mixin(value = TileEntityLaserRelayEnergy.class, remap = false)
public abstract class TileEntityLaserRelayEnergyMixin implements EnergyRelayState, IButtonReactor {
    @Shadow public ConcurrentHashMap<Direction, BlockEntity> receiversAround;
    @Shadow private Mode mode;

    @Unique private int aamoreadditions$redstoneMode;
    @Unique private int aamoreadditions$extractAmount;
    @Unique private int aamoreadditions$extractRate = LaserRelayCommon.DEFAULT_ENERGY_EXTRACT_RATE;
    @Unique private String aamoreadditions$channel = LaserRelayCommon.DEFAULT_CHANNEL;
    @Unique private boolean aamoreadditions$syncedPowered;
    @Unique private Object aamoreadditions$transferState;
    @Unique private long aamoreadditions$lastPushTick = Long.MIN_VALUE;
    @Unique private int aamoreadditions$lastPushAmount;
    @Unique private long aamoreadditions$pushWindowTick = Long.MIN_VALUE;
    @Unique private int aamoreadditions$pushWindowUsed;

    @Override public long aamoreadditions$lastPushTick() { return this.aamoreadditions$lastPushTick; }
    @Override public void aamoreadditions$setLastSeenPushTick(long tick) { this.aamoreadditions$lastPushTick = tick; }
    @Override public int aamoreadditions$lastPushAmount() { return this.aamoreadditions$lastPushAmount; }
    @Override public void aamoreadditions$setLastPushAmount(int amount) { this.aamoreadditions$lastPushAmount = Math.max(0, amount); }
    @Override public long aamoreadditions$pushWindowTick() { return this.aamoreadditions$pushWindowTick; }
    @Override public void aamoreadditions$setPushWindowTick(long tick) { this.aamoreadditions$pushWindowTick = tick; }
    @Override public int aamoreadditions$pushWindowUsed() { return this.aamoreadditions$pushWindowUsed; }
    @Override public void aamoreadditions$setPushWindowUsed(int used) { this.aamoreadditions$pushWindowUsed = Math.max(0, used); }

    @Override public int aamoreadditions$redstoneMode() { return this.aamoreadditions$redstoneMode; }
    @Override public void aamoreadditions$setRedstoneMode(int mode) { this.aamoreadditions$redstoneMode = mode; }
    @Override public int aamoreadditions$extractAmount() { return this.aamoreadditions$extractAmount; }
    @Override public void aamoreadditions$setExtractAmount(int amount) { this.aamoreadditions$extractAmount = Math.max(0, amount); }
    @Override public int aamoreadditions$extractRate() { return this.aamoreadditions$extractRate; }
    @Override public void aamoreadditions$setExtractRate(int ticks) { this.aamoreadditions$extractRate = Math.max(1, ticks); }
    @Override public String aamoreadditions$channel() {
        return this.aamoreadditions$channel == null ? LaserRelayCommon.DEFAULT_CHANNEL : this.aamoreadditions$channel;
    }
    @Override public void aamoreadditions$setChannel(String channel) { this.aamoreadditions$channel = channel; }
    @Override public Object aamoreadditions$transferState() { return this.aamoreadditions$transferState; }
    @Override public void aamoreadditions$setTransferState(Object state) { this.aamoreadditions$transferState = state; }
    @Override public Mode aamoreadditions$getMode() { return this.mode; }
    @Override public void aamoreadditions$setMode(Mode mode) { this.mode = mode; }

    @Override
    public boolean aamoreadditions$isPowered() {
        TileEntityLaserRelayEnergy tile = (TileEntityLaserRelayEnergy) (Object) this;
        Level level = tile.getLevel();
        return level != null && level.isClientSide ? this.aamoreadditions$syncedPowered : tile.isRedstonePowered;
    }

    @Override
    public boolean aamoreadditions$updatePoweredSync() {
        boolean powered = ((TileEntityLaserRelayEnergy) (Object) this).isRedstonePowered;
        if (powered == this.aamoreadditions$syncedPowered) return false;
        this.aamoreadditions$syncedPowered = powered;
        return true;
    }

    @Inject(method = "writeSyncableNBT", at = @At("TAIL"))
    private void aamoreadditions$write(CompoundTag tag, HolderLookup.Provider provider,
                                       TileEntityBase.NBTType type, CallbackInfo ci) {
        if (type != TileEntityBase.NBTType.SAVE_TILE && type != TileEntityBase.NBTType.SYNC) return;
        tag.putInt(LaserRelayCommon.KEY_REDSTONE, this.aamoreadditions$redstoneMode);
        tag.putInt(LaserRelayCommon.KEY_EXTRACT_AMOUNT, this.aamoreadditions$extractAmount);
        tag.putInt(LaserRelayCommon.KEY_EXTRACT_RATE, this.aamoreadditions$extractRate);
        tag.putString(LaserRelayCommon.KEY_CHANNEL, this.aamoreadditions$channel());
        if (type == TileEntityBase.NBTType.SYNC) {
            tag.putBoolean(LaserRelayCommon.KEY_POWERED,
                    ((TileEntityLaserRelayEnergy) (Object) this).isRedstonePowered);
        }
        if (type == TileEntityBase.NBTType.SAVE_TILE) {
            if (this.aamoreadditions$lastPushTick != Long.MIN_VALUE) {
                tag.putLong(LaserRelayCommon.KEY_LAST_PUSH_TICK, this.aamoreadditions$lastPushTick);
                tag.putInt(LaserRelayCommon.KEY_LAST_PUSH_AMOUNT, this.aamoreadditions$lastPushAmount);
            }
            if (this.aamoreadditions$pushWindowTick != Long.MIN_VALUE) {
                tag.putLong(LaserRelayCommon.KEY_PUSH_WINDOW_TICK, this.aamoreadditions$pushWindowTick);
                tag.putInt(LaserRelayCommon.KEY_PUSH_WINDOW_USED, this.aamoreadditions$pushWindowUsed);
            }
        }
    }

    @Inject(method = "readSyncableNBT", at = @At("TAIL"))
    private void aamoreadditions$read(CompoundTag tag, HolderLookup.Provider provider,
                                      TileEntityBase.NBTType type, CallbackInfo ci) {
        if (type != TileEntityBase.NBTType.SAVE_TILE && type != TileEntityBase.NBTType.SYNC) return;
        this.aamoreadditions$redstoneMode = tag.contains(LaserRelayCommon.KEY_REDSTONE)
                ? P2PRedstoneMode.of(tag.getInt(LaserRelayCommon.KEY_REDSTONE)).ordinal() : 0;
        this.aamoreadditions$extractAmount = tag.contains(LaserRelayCommon.KEY_EXTRACT_AMOUNT)
                ? Math.max(0, tag.getInt(LaserRelayCommon.KEY_EXTRACT_AMOUNT)) : 0;
        int rate = tag.contains(LaserRelayCommon.KEY_EXTRACT_RATE)
                ? tag.getInt(LaserRelayCommon.KEY_EXTRACT_RATE)
                : LaserRelayCommon.DEFAULT_ENERGY_EXTRACT_RATE;
        this.aamoreadditions$extractRate = Math.max(1, rate);
        this.aamoreadditions$channel = tag.contains(LaserRelayCommon.KEY_CHANNEL)
                ? tag.getString(LaserRelayCommon.KEY_CHANNEL) : LaserRelayCommon.DEFAULT_CHANNEL;
        if (type == TileEntityBase.NBTType.SYNC && tag.contains(LaserRelayCommon.KEY_POWERED)) {
            this.aamoreadditions$syncedPowered = tag.getBoolean(LaserRelayCommon.KEY_POWERED);
        }
        if (type == TileEntityBase.NBTType.SAVE_TILE) {
            if (tag.contains(LaserRelayCommon.KEY_LAST_PUSH_TICK)) {
                this.aamoreadditions$lastPushTick = tag.getLong(LaserRelayCommon.KEY_LAST_PUSH_TICK);
                this.aamoreadditions$lastPushAmount = Math.max(0, tag.getInt(LaserRelayCommon.KEY_LAST_PUSH_AMOUNT));
            } else {
                this.aamoreadditions$lastPushTick = Long.MIN_VALUE;
                this.aamoreadditions$lastPushAmount = 0;
            }
            if (tag.contains(LaserRelayCommon.KEY_PUSH_WINDOW_TICK)) {
                this.aamoreadditions$pushWindowTick = tag.getLong(LaserRelayCommon.KEY_PUSH_WINDOW_TICK);
                this.aamoreadditions$pushWindowUsed = Math.max(0, tag.getInt(LaserRelayCommon.KEY_PUSH_WINDOW_USED));
            } else {
                this.aamoreadditions$pushWindowTick = Long.MIN_VALUE;
                this.aamoreadditions$pushWindowUsed = 0;
            }
        }
    }

    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void aamoreadditions$tick(Level level, BlockPos pos, BlockState state, BlockEntity t, CallbackInfo ci) {
        if (t instanceof TileEntityLaserRelayEnergy tile) EnergyRelay.serverTickSync(tile);
    }

    /** Only track the base-face energy neighbour. */
    @Inject(method = "saveDataOnChangeOrWorldStart", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$baseOnlyReceivers(CallbackInfo ci) {
        ci.cancel();
        TileEntityLaserRelayEnergy self = (TileEntityLaserRelayEnergy) (Object) this;
        Map<Direction, BlockEntity> old = new HashMap<>(this.receiversAround);
        boolean change = false;
        this.receiversAround.clear();
        Level level = self.getLevel();
        if (level == null) return;
        Direction baseSide = LaserRelayCommon.facing(self).getOpposite();
        BlockPos base = LaserRelayCommon.basePos(self);
        if (level.hasChunkAt(base)) {
            BlockEntity tile = level.getBlockEntity(base);
            if (tile != null && !(tile instanceof TileEntityLaserRelay)) {
                if (level.getCapability(Capabilities.EnergyStorage.BLOCK, base, LaserRelayCommon.baseTouchFace(self)) != null) {
                    this.receiversAround.put(baseSide, tile);
                    BlockEntity oldTile = old.get(baseSide);
                    if (oldTile == null || !tile.equals(oldTile)) change = true;
                }
            }
        }
        if (change || old.size() != this.receiversAround.size()) {
            Network network = self.getNetwork();
            if (network != null) network.changeAmount++;
            EnergyTransfer.invalidate();
        }
    }

    @Inject(method = "transferEnergyToReceiverInNeed", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$transmit(Direction from, Network network, int maxTransfer, boolean simulate,
                                          CallbackInfoReturnable<Integer> cir) {
        TileEntityLaserRelayEnergy self = (TileEntityLaserRelayEnergy) (Object) this;
        cir.setReturnValue(EnergyTransfer.transmit(self, from, maxTransfer, simulate, false));
    }

    
    @Inject(method = "getEnergyStorage", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$baseOnlyCap(Direction facing, CallbackInfoReturnable<IEnergyStorage> cir) {
        TileEntityLaserRelayEnergy self = (TileEntityLaserRelayEnergy) (Object) this;
        Direction baseSide = LaserRelayCommon.facing(self).getOpposite();
        // NeoForge capability queries pass a non-null face; only that base face is interactive.
        if (facing != null && facing != baseSide) {
            cir.setReturnValue(null);
        }
    }

    /** AA compass still cycles mode; keep our GUI in sync (same field). */
    @Inject(method = "onCompassAction", at = @At("TAIL"))
    private void aamoreadditions$compass(Player player, CallbackInfo ci) {
        EnergyTransfer.invalidate();
        ((TileEntityLaserRelayEnergy) (Object) this).sendUpdate();
    }

    @Override
    public void onButtonPressed(int buttonId, Player player) {
        // Reserved for AA button packets if needed; AAMA uses its own network payloads.
    }

    /** Look-at overlay shows 双向/输出/抽取 instead of AA's 仅传入/仅传出 wording (AA sources untouched). */
    @Inject(method = "getExtraDisplayString", at = @At("RETURN"), cancellable = true)
    private void aamoreadditions$modeWording(CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(LaserRelayCommon.extraDisplay("info.actuallyadditions.laserRelay.energy.extra", this.mode));
    }
}
