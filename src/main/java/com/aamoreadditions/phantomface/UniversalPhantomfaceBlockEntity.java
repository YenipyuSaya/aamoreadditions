package com.aamoreadditions.phantomface;

import com.aamoreadditions.block.ModBlocks;
import com.aamoreadditions.booster.BoundTargets;
import com.aamoreadditions.menu.UniversalPhantomfaceMenu;
import de.ellpeck.actuallyadditions.mod.blocks.BlockPhantom;
import de.ellpeck.actuallyadditions.mod.tile.ISharingEnergyProvider;
import de.ellpeck.actuallyadditions.mod.tile.ISharingFluidHandler;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityPhantomface;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

/**
 * Universal Phantomface: proxies the item, fluid and energy capabilities of its bound block and relays its
 * redstone signals, each channel behind its own GUI toggle.
 *
 * <p>The bound target is probed only when the snapshot is refreshed: when the connection is created or restored,
 * when a GUI toggle changes, when the target's capabilities are invalidated (AA's capability listener calls
 * {@link #invalidateCapabilities()}), and when the target or one of its neighbours fires a neighbour notification
 * ({@link PhantomfaceWatchRegistry}). Capability getters and ticks never probe.
 */
public class UniversalPhantomfaceBlockEntity extends TileEntityPhantomface
        implements MenuProvider, ISharingEnergyProvider, ISharingFluidHandler {

    public static final int CHANNEL_ITEM = 0;
    public static final int CHANNEL_FLUID = 1;
    public static final int CHANNEL_ENERGY = 2;
    public static final int CHANNEL_REDSTONE = 3;
    public static final int CHANNELS = 4;

    static final PhantomfaceWatchRegistry<UniversalPhantomfaceBlockEntity> WATCHERS = new PhantomfaceWatchRegistry<>();

    private boolean itemEnabled = true;
    private boolean fluidEnabled = true;
    private boolean energyEnabled = true;
    private boolean redstoneEnabled = false;

    // Snapshot of the bound target, filled only by refreshSnapshot().
    private boolean itemPresent;
    private boolean fluidPresent;
    private boolean energyPresent;
    private @Nullable ISharingEnergyProvider sharingEnergy;
    private @Nullable ISharingFluidHandler sharingFluid;
    private @Nullable ResourceKey<Level> snapshotDim;
    private @Nullable BlockPos snapshotPos;

    public final int[] providesWeak = new int[6];
    public final int[] providesStrong = new int[6];

    public UniversalPhantomfaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PHANTOMFACE_UNIVERSAL_BE.get(), pos, state);
        this.type = BlockPhantom.Type.ITEMFACE;
    }

    public static <T extends BlockEntity> void clientTick(Level level, BlockPos pos, BlockState state, T t) {
        if (t instanceof UniversalPhantomfaceBlockEntity tile) tile.clientTick();
    }

    public static <T extends BlockEntity> void serverTick(Level level, BlockPos pos, BlockState state, T t) {
        if (t instanceof UniversalPhantomfaceBlockEntity tile) tile.serverTick();
    }

    // ---------------------------------------------------------------- toggles

    public boolean isChannelEnabled(int channel) {
        return switch (channel) {
            case CHANNEL_ITEM -> itemEnabled;
            case CHANNEL_FLUID -> fluidEnabled;
            case CHANNEL_ENERGY -> energyEnabled;
            case CHANNEL_REDSTONE -> redstoneEnabled;
            default -> false;
        };
    }

    /** Server: flip one channel, then re-evaluate the snapshot (a GUI toggle is one of the refresh triggers). */
    public void toggleChannel(int channel) {
        if (channel < 0 || channel >= CHANNELS || this.level == null || this.level.isClientSide) return;
        switch (channel) {
            case CHANNEL_ITEM -> itemEnabled = !itemEnabled;
            case CHANNEL_FLUID -> fluidEnabled = !fluidEnabled;
            case CHANNEL_ENERGY -> energyEnabled = !energyEnabled;
            default -> redstoneEnabled = !redstoneEnabled;
        }
        this.setChanged();
        refreshSnapshot();
        this.invalidateCapabilities();
        this.sendUpdate();
    }

    // ---------------------------------------------------------------- snapshot

    /** Re-reads the bound target (capabilities, AA sharing providers, redstone) and updates the watch entry. */
    public void refreshSnapshot() {
        if (this.level == null || this.level.isClientSide) return;
        boolean item = false, fluid = false, energy = false;
        ISharingEnergyProvider shareE = null;
        ISharingFluidHandler shareF = null;
        int[] weak = new int[6];
        int[] strong = new int[6];

        BlockPos bound = this.boundPosition;
        ResourceKey<Level> dim = bound == null ? null : BoundTargets.dimension(this);
        if (bound != null && dim != null && this.hasBoundPosition()) {
            WATCHERS.watch(this, dim, bound);
            Optional<BoundTargets.Target> loaded = BoundTargets.resolveIfLoaded(this);
            if (loaded.isPresent()) {
                BoundTargets.Target t = loaded.get();
                BlockEntity be = t.blockEntity();
                for (Direction side : Direction.values()) {
                    if (!item && t.capability(Capabilities.ItemHandler.BLOCK, side) != null) item = true;
                    if (!fluid && !(be instanceof TileEntityLaserRelayFluids)
                            && t.capability(Capabilities.FluidHandler.BLOCK, side) != null) fluid = true;
                    if (!energy && !(be instanceof TileEntityLaserRelayEnergy)
                            && t.capability(Capabilities.EnergyStorage.BLOCK, side) != null) energy = true;
                }
                if (energy && be instanceof ISharingEnergyProvider p) shareE = p;
                if (fluid && be instanceof ISharingFluidHandler h) shareF = h;
                if (redstoneEnabled && BoundTargets.resolve(this).isPresent()) {
                    BlockState s = t.state();
                    for (int i = 0; i < 6; i++) {
                        Direction side = Direction.values()[i];
                        weak[i] = s.getSignal(t.level(), t.pos(), side);
                        strong[i] = s.getDirectSignal(t.level(), t.pos(), side);
                    }
                }
                snapshotDim = t.level().dimension();
                snapshotPos = t.pos().immutable();
            } else if (Objects.equals(snapshotDim, dim) && bound.equals(snapshotPos)) {
                // Same target, chunk currently unloaded: keep the last snapshot; getters re-check loading and range.
                return;
            } else {
                snapshotDim = dim;
                snapshotPos = bound.immutable();
            }
        } else {
            WATCHERS.unwatch(this);
            snapshotDim = null;
            snapshotPos = null;
        }

        itemPresent = item;
        fluidPresent = fluid;
        energyPresent = energy;
        sharingEnergy = shareE;
        sharingFluid = shareF;
        boolean redstoneChanged = !Arrays.equals(weak, providesWeak) || !Arrays.equals(strong, providesStrong);
        System.arraycopy(weak, 0, providesWeak, 0, 6);
        System.arraycopy(strong, 0, providesStrong, 0, 6);
        if (redstoneChanged) {
            this.level.updateNeighborsAt(this.worldPosition, this.getBlockState().getBlock());
            this.sendUpdate();
        }
        this.setChanged();
    }

    /** AA registers its capability listener here when the bind, range or target block changes, and on first tick. */
    @Override
    public void invalidateCapabilities() {
        super.invalidateCapabilities();
        refreshSnapshot();
    }

    @Override
    public void setRemoved() {
        WATCHERS.unwatch(this);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        WATCHERS.unwatch(this);
        super.onChunkUnloaded();
    }

    // ---------------------------------------------------------------- proxies

    private boolean inRange() {
        return BoundTargets.resolve(this).isPresent();
    }

    @Override
    public @Nullable IItemHandler getItemHandler(Direction facing) {
        if (!itemEnabled || !itemPresent || !inRange()) return null;
        return BoundTargets.capability(this, Capabilities.ItemHandler.BLOCK, facing);
    }

    @Override
    public @Nullable IFluidHandler getFluidHandler(Direction facing) {
        if (!fluidEnabled || !fluidPresent || !inRange()) return null;
        return BoundTargets.capability(this, Capabilities.FluidHandler.BLOCK, facing);
    }

    @Override
    public @Nullable IEnergyStorage getEnergyStorage(Direction facing) {
        if (!energyEnabled || !energyPresent || !inRange()) return null;
        return BoundTargets.capability(this, Capabilities.EnergyStorage.BLOCK, facing);
    }

    // Plan A: active push only mirrors an AA sharing provider on the bound block; other mods are passive proxies.

    private @Nullable ISharingEnergyProvider energySharer() {
        return energyEnabled && energyPresent && sharingEnergy != null && inRange() ? sharingEnergy : null;
    }

    private @Nullable ISharingFluidHandler fluidSharer() {
        return fluidEnabled && fluidPresent && sharingFluid != null && inRange() ? sharingFluid : null;
    }

    @Override
    public boolean doesShareEnergy() {
        ISharingEnergyProvider p = energySharer();
        return p != null && p.doesShareEnergy() && shareSides(p.getEnergyShareSides());
    }

    @Override
    public int getEnergyToSplitShare() {
        ISharingEnergyProvider p = energySharer();
        return p == null ? 0 : p.getEnergyToSplitShare();
    }

    @Override
    public Direction[] getEnergyShareSides() {
        ISharingEnergyProvider p = energySharer();
        Direction[] sides = p == null ? null : p.getEnergyShareSides();
        return sides == null || sides.length == 0 ? Direction.values() : sides;
    }

    @Override
    public boolean canShareTo(BlockEntity tile) {
        ISharingEnergyProvider p = energySharer();
        return p != null && p.canShareTo(tile);
    }

    @Override
    public boolean doesShareFluid() {
        ISharingFluidHandler h = fluidSharer();
        return h != null && h.doesShareFluid() && shareSides(h.getFluidShareSides());
    }

    @Override
    public int getMaxFluidAmountToSplitShare() {
        ISharingFluidHandler h = fluidSharer();
        return h == null ? 0 : h.getMaxFluidAmountToSplitShare();
    }

    @Override
    public Direction[] getFluidShareSides() {
        ISharingFluidHandler h = fluidSharer();
        Direction[] sides = h == null ? null : h.getFluidShareSides();
        return sides == null || sides.length == 0 ? Direction.values() : sides;
    }

    private static boolean shareSides(@Nullable Direction[] sides) {
        return sides != null && sides.length > 0;
    }

    // ---------------------------------------------------------------- redstone

    public int weakSignal(Direction side) {
        if (!redstoneEnabled || !isBoundThingInRange()) return 0;
        return providesWeak[side.ordinal()];
    }

    public int strongSignal(Direction side) {
        if (!redstoneEnabled || !isBoundThingInRange()) return 0;
        return providesStrong[side.ordinal()];
    }

    // ---------------------------------------------------------------- persistence / menu

    @Override
    public void writeSyncableNBT(CompoundTag compound, HolderLookup.Provider lookupProvider, NBTType type) {
        super.writeSyncableNBT(compound, lookupProvider, type);
        if (type != NBTType.SAVE_BLOCK) {
            compound.putBoolean("UPFItem", itemEnabled);
            compound.putBoolean("UPFFluid", fluidEnabled);
            compound.putBoolean("UPFEnergy", energyEnabled);
            compound.putBoolean("UPFRedstone", redstoneEnabled);
            compound.putIntArray("UPFWeak", providesWeak);
            compound.putIntArray("UPFStrong", providesStrong);
        }
    }

    @Override
    public void readSyncableNBT(CompoundTag compound, HolderLookup.Provider lookupProvider, NBTType type) {
        super.readSyncableNBT(compound, lookupProvider, type);
        if (type != NBTType.SAVE_BLOCK) {
            itemEnabled = !compound.contains("UPFItem") || compound.getBoolean("UPFItem");
            fluidEnabled = !compound.contains("UPFFluid") || compound.getBoolean("UPFFluid");
            energyEnabled = !compound.contains("UPFEnergy") || compound.getBoolean("UPFEnergy");
            redstoneEnabled = compound.getBoolean("UPFRedstone");
            readSignals(compound, "UPFWeak", providesWeak);
            readSignals(compound, "UPFStrong", providesStrong);
        }
    }

    private static void readSignals(CompoundTag compound, String key, int[] into) {
        int[] a = compound.getIntArray(key);
        if (a.length == into.length) System.arraycopy(a, 0, into, 0, into.length);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aamoreadditions.phantomface_universal");
    }

    @Override
    public AbstractContainerMenu createMenu(int windowId, Inventory playerInventory, Player player) {
        return new UniversalPhantomfaceMenu(windowId, playerInventory, this);
    }
}
