package com.aamoreadditions.block;

import com.aamoreadditions.laser.EnergyRelay;
import com.aamoreadditions.laser.EnergyRelayState;
import com.aamoreadditions.laser.EnergyTransfer;
import com.aamoreadditions.laser.FluidFilter;
import com.aamoreadditions.laser.FluidRelay;
import com.aamoreadditions.laser.FluidRelayState;
import com.aamoreadditions.laser.FluidTransfer;
import com.aamoreadditions.laser.LaserRelayCommon;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.aamoreadditions.p2p.ItemRelayP2PState;
import com.aamoreadditions.p2p.ItemRelayP2PTransfer;
import de.ellpeck.actuallyadditions.mod.network.gui.IButtonReactor;
import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergyExtreme;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import javax.annotation.Nonnull;

/**
 * Block entity of the Universal Laser Relay (ULR).
 *
 * <p>Extends {@link TileEntityLaserRelayItem} so the item channel natively participates in both AAMA P2P
 * routing (default ON, 24-slot filter) and vanilla AA item-network / {@code TileEntityItemInterface}
 * bridging (when P2P is OFF, using {@link #leftFilter} and {@link #rightFilter}).
 * Energy and fluid channels live in completely independent {@link UniversalEnergyState} and
 * {@link UniversalFluidState} instances and expose base-face capabilities for external pushes.
 * External compass clicks adjust only the item-channel priority (default {@value #DEFAULT_ITEM_PRIORITY});
 * energy and fluid modes are changed solely inside the ULR GUI.
 */
public class UniversalLaserRelayBlockEntity extends TileEntityLaserRelayItem implements IButtonReactor {
    public static final int DEFAULT_ITEM_PRIORITY = 20;

    private static final String KEY_ENERGY = "AAMAUniversalEnergy";
    private static final String KEY_FLUID = "AAMAUniversalFluid";
    private static final String KEY_LEFT_FILTER = "AAMAUniversalLeftFilter";
    private static final String KEY_RIGHT_FILTER = "AAMAUniversalRightFilter";

    public static final int BTN_FLUID_WHITELIST = 10;
    public static final int BTN_FLUID_STRICT = 11;
    public static final int BTN_FLUID_MOD = 12;
    public static final int BTN_FLUID_SMART = 13;

    private final UniversalEnergyState energyState = new UniversalEnergyState(this);
    private final UniversalFluidState fluidState = new UniversalFluidState(this);

    /** Vanilla Advanced ILR filters used while the item channel's P2P mode is OFF. */
    public final FilterSettings leftFilter = new FilterSettings(12, true, false, false, false);
    public final FilterSettings rightFilter = new FilterSettings(12, true, false, false, false);

    private final IEnergyStorage[] energyStorages = new IEnergyStorage[6];
    private final IFluidHandler[] fluidHandlers = new IFluidHandler[6];

    public UniversalLaserRelayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.LASER_RELAY_UNIVERSAL_BE.get(), pos, state);
        this.priority = DEFAULT_ITEM_PRIORITY;
        ((ItemRelayP2PState) this).aamoreadditions$setP2P(true);

        for (Direction dir : Direction.values()) {
            this.energyStorages[dir.ordinal()] = new IEnergyStorage() {
                @Override
                public int receiveEnergy(int maxReceive, boolean simulate) {
                    return EnergyTransfer.transmit(UniversalLaserRelayBlockEntity.this, dir, maxReceive, simulate, false);
                }

                @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
                @Override public int getEnergyStored() { return 0; }
                @Override public int getMaxEnergyStored() { return TileEntityLaserRelayEnergyExtreme.CAP; }
                @Override public boolean canExtract() { return false; }
                @Override public boolean canReceive() { return true; }
            };

            this.fluidHandlers[dir.ordinal()] = new IFluidHandler() {
                @Override public int getTanks() { return 0; }
                @Nonnull @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
                @Override public int getTankCapacity(int tank) { return 0; }
                @Override public boolean isFluidValid(int tank, @Nonnull FluidStack stack) { return false; }
                @Override
                public int fill(FluidStack resource, FluidAction action) {
                    return FluidTransfer.transmitFill(UniversalLaserRelayBlockEntity.this, dir, resource, action);
                }
                @Nonnull @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
                @Nonnull @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
            };
        }
    }

    public EnergyRelayState energyState() { return energyState; }
    public FluidRelayState fluidState() { return fluidState; }

    @Override
    public IEnergyStorage getEnergyStorage(Direction facing) {
        if (facing == null) return null;
        Direction baseSide = LaserRelayCommon.facing(this).getOpposite();
        return facing == baseSide ? this.energyStorages[facing.ordinal()] : null;
    }

    @Override
    public IFluidHandler getFluidHandler(Direction facing) {
        if (facing == null) return null;
        Direction baseSide = LaserRelayCommon.facing(this).getOpposite();
        return facing == baseSide ? this.fluidHandlers[facing.ordinal()] : null;
    }

    @Override
    public boolean isWhitelisted(ItemStack stack, boolean output) {
        if (ItemRelayP2P.isEnabled(this)) return false;
        return output ? this.rightFilter.check(stack) : this.leftFilter.check(stack);
    }

    /** External configure item (compass) adjusts ONLY the item-channel priority, never energy/fluid modes. */
    @Override
    public void onCompassAction(Player player) {
        super.onCompassAction(player);
        ItemRelayP2PTransfer.invalidate();
    }

    @Override
    public void saveDataOnChangeOrWorldStart() {
        super.saveDataOnChangeOrWorldStart();
        EnergyTransfer.invalidate();
        FluidTransfer.invalidate();
        ItemRelayP2PTransfer.invalidate();
    }

    public static <T extends BlockEntity> void clientTick(Level level, BlockPos pos, BlockState state, T t) {
        if (t instanceof UniversalLaserRelayBlockEntity tile) {
            tile.clientTick();
        }
    }

    public static <T extends BlockEntity> void serverTick(Level level, BlockPos pos, BlockState state, T t) {
        if (t instanceof UniversalLaserRelayBlockEntity tile) {
            tile.serverTick();
            EnergyRelay.serverTickSync(tile);
            FluidRelay.serverTickSync(tile);
            ItemRelayP2P.serverTickSync(tile);
            ItemRelayP2PTransfer.tick(tile);
            if ((tile.leftFilter.needsUpdateSend() || tile.rightFilter.needsUpdateSend()) && tile.sendUpdateWithInterval()) {
                tile.leftFilter.updateLasts();
                tile.rightFilter.updateLasts();
            }
        }
    }

    @Override
    public void onButtonPressed(int buttonId, Player player) {
        switch (buttonId) {
            case 0, 1, 2, 3 -> {
                if (ItemRelayP2P.isEnabled(this)) {
                    ItemRelayP2P.p2pFilter(this).onButtonPressed(buttonId);
                } else {
                    this.leftFilter.onButtonPressed(buttonId);
                }
                ItemRelayP2PTransfer.invalidate();
            }
            case 4, 5, 6, 7 -> {
                if (!ItemRelayP2P.isEnabled(this)) {
                    this.rightFilter.onButtonPressed(buttonId - 4);
                    ItemRelayP2PTransfer.invalidate();
                }
            }
            case 8 -> {
                FilterSettings target = ItemRelayP2P.isEnabled(this) ? ItemRelayP2P.p2pFilter(this) : this.leftFilter;
                ItemRelayP2P.smartFill(this, target);
                ItemRelayP2PTransfer.invalidate();
            }
            case 9 -> {
                if (!ItemRelayP2P.isEnabled(this)) {
                    ItemRelayP2P.smartFill(this, this.rightFilter);
                    ItemRelayP2PTransfer.invalidate();
                }
            }
            case BTN_FLUID_WHITELIST -> {
                FluidFilter f = fluidState.aamoreadditions$fluidFilter();
                f.whitelist = !f.whitelist;
                FluidTransfer.invalidate();
            }
            case BTN_FLUID_STRICT -> {
                FluidFilter f = fluidState.aamoreadditions$fluidFilter();
                f.strictTags = !f.strictTags;
                FluidTransfer.invalidate();
            }
            case BTN_FLUID_MOD -> {
                FluidFilter f = fluidState.aamoreadditions$fluidFilter();
                f.respectMod = !f.respectMod;
                FluidTransfer.invalidate();
            }
            case BTN_FLUID_SMART -> {
                FluidTransfer.smartFillFilter(this);
                FluidTransfer.invalidate();
            }
            default -> { return; }
        }
        this.setChanged();
        this.sendUpdate();
    }

    @Override
    public void writeSyncableNBT(CompoundTag compound, HolderLookup.Provider lookupProvider, NBTType type) {
        super.writeSyncableNBT(compound, lookupProvider, type);
        if (type != NBTType.SAVE_TILE && type != NBTType.SYNC) return;
        CompoundTag e = new CompoundTag();
        energyState.write(e, type);
        compound.put(KEY_ENERGY, e);
        CompoundTag f = new CompoundTag();
        fluidState.write(f, type);
        compound.put(KEY_FLUID, f);
        this.leftFilter.writeToNBT(lookupProvider, compound, KEY_LEFT_FILTER);
        this.rightFilter.writeToNBT(lookupProvider, compound, KEY_RIGHT_FILTER);
    }

    @Override
    public void readSyncableNBT(CompoundTag compound, HolderLookup.Provider lookupProvider, NBTType type) {
        boolean hadPriority = compound.contains("Priority");
        super.readSyncableNBT(compound, lookupProvider, type);
        if (type != NBTType.SAVE_BLOCK && !hadPriority) {
            this.priority = DEFAULT_ITEM_PRIORITY;
        }
        if (type != NBTType.SAVE_TILE && type != NBTType.SYNC) return;
        if (compound.contains(KEY_ENERGY)) energyState.read(compound.getCompound(KEY_ENERGY), type);
        if (compound.contains(KEY_FLUID)) fluidState.read(compound.getCompound(KEY_FLUID), type);
        this.leftFilter.readFromNBT(lookupProvider, compound, KEY_LEFT_FILTER);
        this.rightFilter.readFromNBT(lookupProvider, compound, KEY_RIGHT_FILTER);
    }
}
