package com.aamoreadditions.mixin;

import com.aamoreadditions.laser.FluidDistMode;
import com.aamoreadditions.laser.FluidFilter;
import com.aamoreadditions.laser.FluidRelay;
import com.aamoreadditions.laser.FluidRelayState;
import com.aamoreadditions.laser.FluidTransfer;
import com.aamoreadditions.laser.LaserRelayCommon;
import com.aamoreadditions.p2p.P2PRedstoneMode;
import de.ellpeck.actuallyadditions.api.laser.Network;
import de.ellpeck.actuallyadditions.mod.network.gui.IButtonReactor;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityBase;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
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

@Mixin(value = TileEntityLaserRelayFluids.class, remap = false)
public abstract class TileEntityLaserRelayFluidsMixin implements FluidRelayState, IButtonReactor {
    @Shadow public ConcurrentHashMap<Direction, BlockEntity> handlersAround;
    @Shadow private Mode mode;

    @Unique private int aamoreadditions$redstoneMode;
    @Unique private int aamoreadditions$distMode;
    @Unique private int aamoreadditions$distFlags;
    @Unique private int aamoreadditions$extractAmount;
    @Unique private int aamoreadditions$extractRate = LaserRelayCommon.DEFAULT_FLUID_EXTRACT_RATE;
    @Unique private String aamoreadditions$channel = LaserRelayCommon.DEFAULT_CHANNEL;
    @Unique private int aamoreadditions$pollPointer;
    @Unique private boolean aamoreadditions$syncedPowered;
    @Unique private Object aamoreadditions$transferState;
    @Unique private final FluidFilter aamoreadditions$fluidFilter = new FluidFilter();

    @Override public int aamoreadditions$redstoneMode() { return this.aamoreadditions$redstoneMode; }
    @Override public void aamoreadditions$setRedstoneMode(int mode) { this.aamoreadditions$redstoneMode = mode; }
    @Override public int aamoreadditions$distMode() { return this.aamoreadditions$distMode; }
    @Override public void aamoreadditions$setDistMode(int mode) { this.aamoreadditions$distMode = mode; }
    @Override public int aamoreadditions$distFlags() { return this.aamoreadditions$distFlags; }
    @Override public void aamoreadditions$setDistFlags(int flags) { this.aamoreadditions$distFlags = flags; }
    @Override public int aamoreadditions$extractAmount() { return this.aamoreadditions$extractAmount; }
    @Override public void aamoreadditions$setExtractAmount(int amount) { this.aamoreadditions$extractAmount = Math.max(0, amount); }
    @Override public int aamoreadditions$extractRate() { return this.aamoreadditions$extractRate; }
    @Override public void aamoreadditions$setExtractRate(int ticks) { this.aamoreadditions$extractRate = Math.max(1, ticks); }
    @Override public String aamoreadditions$channel() {
        return this.aamoreadditions$channel == null ? LaserRelayCommon.DEFAULT_CHANNEL : this.aamoreadditions$channel;
    }
    @Override public void aamoreadditions$setChannel(String channel) { this.aamoreadditions$channel = channel; }
    @Override public int aamoreadditions$pollPointer() { return this.aamoreadditions$pollPointer; }
    @Override public void aamoreadditions$setPollPointer(int pointer) { this.aamoreadditions$pollPointer = Math.max(0, pointer); }
    @Override public Object aamoreadditions$transferState() { return this.aamoreadditions$transferState; }
    @Override public void aamoreadditions$setTransferState(Object state) { this.aamoreadditions$transferState = state; }
    @Override public FluidFilter aamoreadditions$fluidFilter() { return this.aamoreadditions$fluidFilter; }
    @Override public Mode aamoreadditions$getMode() { return this.mode; }
    @Override public void aamoreadditions$setMode(Mode mode) { this.mode = mode; }

    @Override
    public boolean aamoreadditions$isPowered() {
        TileEntityLaserRelayFluids tile = (TileEntityLaserRelayFluids) (Object) this;
        Level level = tile.getLevel();
        return level != null && level.isClientSide ? this.aamoreadditions$syncedPowered : tile.isRedstonePowered;
    }

    @Override
    public boolean aamoreadditions$updatePoweredSync() {
        boolean powered = ((TileEntityLaserRelayFluids) (Object) this).isRedstonePowered;
        if (powered == this.aamoreadditions$syncedPowered) return false;
        this.aamoreadditions$syncedPowered = powered;
        return true;
    }

    @Inject(method = "writeSyncableNBT", at = @At("TAIL"))
    private void aamoreadditions$write(CompoundTag tag, HolderLookup.Provider provider,
                                       TileEntityBase.NBTType type, CallbackInfo ci) {
        if (type != TileEntityBase.NBTType.SAVE_TILE && type != TileEntityBase.NBTType.SYNC) return;
        tag.putInt(LaserRelayCommon.KEY_REDSTONE, this.aamoreadditions$redstoneMode);
        tag.putInt(LaserRelayCommon.KEY_DIST_MODE, this.aamoreadditions$distMode);
        tag.putInt(LaserRelayCommon.KEY_EXTRACT_AMOUNT, this.aamoreadditions$extractAmount);
        tag.putInt(LaserRelayCommon.KEY_EXTRACT_RATE, this.aamoreadditions$extractRate);
        tag.putString(LaserRelayCommon.KEY_CHANNEL, this.aamoreadditions$channel());
        CompoundTag filterTag = new CompoundTag();
        this.aamoreadditions$fluidFilter.write(filterTag);
        tag.put("FluidFilter", filterTag);
        if (type == TileEntityBase.NBTType.SAVE_TILE) {
            tag.putInt(LaserRelayCommon.KEY_POLL_POINTER, this.aamoreadditions$pollPointer);
        }
        if (type == TileEntityBase.NBTType.SYNC) {
            tag.putInt(LaserRelayCommon.KEY_DIST_FLAGS, this.aamoreadditions$distFlags);
            tag.putBoolean(LaserRelayCommon.KEY_POWERED,
                    ((TileEntityLaserRelayFluids) (Object) this).isRedstonePowered);
        }
    }

    @Inject(method = "readSyncableNBT", at = @At("TAIL"))
    private void aamoreadditions$read(CompoundTag tag, HolderLookup.Provider provider,
                                      TileEntityBase.NBTType type, CallbackInfo ci) {
        if (type != TileEntityBase.NBTType.SAVE_TILE && type != TileEntityBase.NBTType.SYNC) return;
        this.aamoreadditions$redstoneMode = tag.contains(LaserRelayCommon.KEY_REDSTONE)
                ? P2PRedstoneMode.of(tag.getInt(LaserRelayCommon.KEY_REDSTONE)).ordinal() : 0;
        this.aamoreadditions$distMode = tag.contains(LaserRelayCommon.KEY_DIST_MODE)
                ? FluidDistMode.of(tag.getInt(LaserRelayCommon.KEY_DIST_MODE)).ordinal() : 0;
        this.aamoreadditions$extractAmount = tag.contains(LaserRelayCommon.KEY_EXTRACT_AMOUNT)
                ? Math.max(0, tag.getInt(LaserRelayCommon.KEY_EXTRACT_AMOUNT)) : 0;
        int rate = tag.contains(LaserRelayCommon.KEY_EXTRACT_RATE)
                ? tag.getInt(LaserRelayCommon.KEY_EXTRACT_RATE)
                : LaserRelayCommon.DEFAULT_FLUID_EXTRACT_RATE;
        this.aamoreadditions$extractRate = Math.max(1, rate);
        this.aamoreadditions$channel = tag.contains(LaserRelayCommon.KEY_CHANNEL)
                ? tag.getString(LaserRelayCommon.KEY_CHANNEL) : LaserRelayCommon.DEFAULT_CHANNEL;
        if (tag.contains("FluidFilter")) {
            this.aamoreadditions$fluidFilter.read(tag.getCompound("FluidFilter"));
        }
        if (type == TileEntityBase.NBTType.SAVE_TILE) {
            this.aamoreadditions$pollPointer = tag.contains(LaserRelayCommon.KEY_POLL_POINTER)
                    ? Math.max(0, tag.getInt(LaserRelayCommon.KEY_POLL_POINTER)) : 0;
        }
        if (type == TileEntityBase.NBTType.SYNC) {
            if (tag.contains(LaserRelayCommon.KEY_DIST_FLAGS))
                this.aamoreadditions$distFlags = tag.getInt(LaserRelayCommon.KEY_DIST_FLAGS);
            if (tag.contains(LaserRelayCommon.KEY_POWERED))
                this.aamoreadditions$syncedPowered = tag.getBoolean(LaserRelayCommon.KEY_POWERED);
        }
    }

    /** Disable AA's INPUT_ONLY WorldUtil pull; AAMA {@link FluidTransfer#tick} handles extraction. */
    @org.spongepowered.asm.mixin.injection.Redirect(
            method = "serverTick()V",
            at = @At(value = "INVOKE",
                    target = "Lde/ellpeck/actuallyadditions/mod/util/WorldUtil;doFluidInteraction(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;I)V"))
    private void aamoreadditions$skipAaPull(Level level, BlockPos handlerPos, BlockPos relayPos, Direction side, int amount) {
        // no-op
    }

    @Inject(method = "serverTick()V", at = @At("TAIL"))
    private void aamoreadditions$tick(CallbackInfo ci) {
        FluidRelay.serverTickSync((TileEntityLaserRelayFluids) (Object) this);
    }

    @Inject(method = "saveDataOnChangeOrWorldStart", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$baseOnlyHandlers(CallbackInfo ci) {
        ci.cancel();
        TileEntityLaserRelayFluids self = (TileEntityLaserRelayFluids) (Object) this;
        Map<Direction, BlockEntity> old = new HashMap<>(this.handlersAround);
        boolean change = false;
        this.handlersAround.clear();
        Level level = self.getLevel();
        if (level == null) return;
        Direction baseSide = LaserRelayCommon.facing(self).getOpposite();
        BlockPos base = LaserRelayCommon.basePos(self);
        if (level.hasChunkAt(base)) {
            BlockEntity tile = level.getBlockEntity(base);
            if (tile != null && !(tile instanceof TileEntityLaserRelay)) {
                if (level.getCapability(Capabilities.FluidHandler.BLOCK, base, LaserRelayCommon.baseTouchFace(self)) != null) {
                    this.handlersAround.put(baseSide, tile);
                    BlockEntity oldTile = old.get(baseSide);
                    if (oldTile == null || !tile.equals(oldTile)) change = true;
                }
            }
        }
        if (change || old.size() != this.handlersAround.size()) {
            Network network = self.getNetwork();
            if (network != null) network.changeAmount++;
            FluidTransfer.invalidate();
        }
    }

    @Inject(method = "getFluidHandler", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$baseOnlyFluidCap(Direction facing, CallbackInfoReturnable<IFluidHandler> cir) {
        TileEntityLaserRelayFluids self = (TileEntityLaserRelayFluids) (Object) this;
        Direction baseSide = LaserRelayCommon.facing(self).getOpposite();
        if (facing != null && facing != baseSide) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "transmitFluid", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$transmit(Direction from, FluidStack stack, IFluidHandler.FluidAction action,
                                          CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(FluidTransfer.transmitFill(
                (TileEntityLaserRelayFluids) (Object) this, from, stack, action));
    }

    @Inject(method = "onCompassAction", at = @At("TAIL"))
    private void aamoreadditions$compass(Player player, CallbackInfo ci) {
        FluidTransfer.invalidate();
        ((TileEntityLaserRelayFluids) (Object) this).sendUpdate();
    }

    @Override
    public void onButtonPressed(int buttonId, Player player) {
        TileEntityLaserRelayFluids self = (TileEntityLaserRelayFluids) (Object) this;
        FluidFilter filter = this.aamoreadditions$fluidFilter;
        if (buttonId == 0) {
            filter.whitelist = !filter.whitelist;
        } else if (buttonId == 1) {
            filter.strictTags = !filter.strictTags;
        } else if (buttonId == 2) {
            filter.respectMod = !filter.respectMod;
        } else if (buttonId == 3) {
            FluidTransfer.smartFillFilter(self);
        } else {
            return;
        }
        FluidTransfer.invalidate();
        self.setChanged();
        self.sendUpdate();
    }

    /** Look-at overlay shows 双向/输出/抽取 instead of AA's 仅传入/仅传出 wording (AA sources untouched). */
    @Inject(method = "getExtraDisplayString", at = @At("RETURN"), cancellable = true)
    private void aamoreadditions$modeWording(CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(LaserRelayCommon.extraDisplay("info.actuallyadditions.laserRelay.fluid.extra", this.mode));
    }
}
