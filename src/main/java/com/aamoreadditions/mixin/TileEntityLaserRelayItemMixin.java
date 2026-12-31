package com.aamoreadditions.mixin;

import com.aamoreadditions.p2p.ItemRelayP2P;
import com.aamoreadditions.p2p.ItemRelayP2PState;
import com.aamoreadditions.p2p.P2PDistributionMode;
import com.aamoreadditions.p2p.P2PRedstoneMode;
import de.ellpeck.actuallyadditions.api.laser.IConnectionPair;
import de.ellpeck.actuallyadditions.api.laser.Network;
import de.ellpeck.actuallyadditions.mod.network.gui.IButtonReactor;
import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityBase;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityItemInterface.GenericItemHandlerInfo;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItemAdvanced;
import de.ellpeck.actuallyadditions.mod.util.compat.SlotlessableItemHandlerWrapper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Persists the P2P flag and the independent P2P filter on every item laser relay.
 * Regular relays get 12 slots; advanced relays get 24. Also keeps P2P relays out of
 * the item-interface handler list (hopping interfaces included) and stops mixed-mode
 * connections from joining normal relays into one item network.
 */
@Mixin(value = TileEntityLaserRelayItem.class, remap = false)
public abstract class TileEntityLaserRelayItemMixin implements ItemRelayP2PState, IButtonReactor {
    @Unique private boolean aamoreadditions$p2p;
    @Unique private FilterSettings aamoreadditions$p2pFilter;
    @Unique private int aamoreadditions$redstoneMode;
    @Unique private int aamoreadditions$distMode;
    @Unique private int aamoreadditions$ioMode;
    @Unique private Object aamoreadditions$transferState;
    @Unique private boolean aamoreadditions$governing;
    @Override public boolean aamoreadditions$governing() { return this.aamoreadditions$governing; }
    @Override public void aamoreadditions$setGoverning(boolean governing) { this.aamoreadditions$governing = governing; }
    @Override public Object aamoreadditions$transferState() { return this.aamoreadditions$transferState; }
    @Override public void aamoreadditions$setTransferState(Object state) { this.aamoreadditions$transferState = state; }

    /** Compass priority changes reorder P2P exporters. */
    @Inject(method = "onCompassAction", at = @At("TAIL"))
    private void aamoreadditions$priorityChanged(Player player, CallbackInfo ci) {
        com.aamoreadditions.p2p.ItemRelayP2PTransfer.invalidate();
    }
    @Override public int aamoreadditions$ioMode() { return this.aamoreadditions$ioMode; }
    @Override public void aamoreadditions$setIoMode(int mode) { this.aamoreadditions$ioMode = mode; }
    @Unique private boolean aamoreadditions$syncedPowered;
    /** -1 = never set (use the type default: 32 regular / 64 advanced). */
    @Unique private int aamoreadditions$extractAmount = -1;
    @Unique private int aamoreadditions$distFlags;
    @Override public int aamoreadditions$extractAmount() {
        return this.aamoreadditions$extractAmount >= 0 ? this.aamoreadditions$extractAmount
                : ItemRelayP2P.defaultExtractAmount((TileEntityLaserRelayItem) (Object) this);
    }
    @Override public int aamoreadditions$distFlags() { return this.aamoreadditions$distFlags; }
    @Override public void aamoreadditions$setDistFlags(int flags) { this.aamoreadditions$distFlags = flags; }
    @Override public void aamoreadditions$setExtractAmount(int amount) { this.aamoreadditions$extractAmount = amount; }
    @Unique private int aamoreadditions$pollPointer;
    @Override public int aamoreadditions$pollPointer() { return this.aamoreadditions$pollPointer; }
    @Override public void aamoreadditions$setPollPointer(int pointer) { this.aamoreadditions$pollPointer = pointer; }
    @Unique private int aamoreadditions$extractRate = ItemRelayP2P.DEFAULT_EXTRACT_RATE;
    @Unique private String aamoreadditions$channel = ItemRelayP2P.DEFAULT_CHANNEL;

    @Override public int aamoreadditions$extractRate() { return this.aamoreadditions$extractRate; }
    @Override public void aamoreadditions$setExtractRate(int ticks) { this.aamoreadditions$extractRate = ticks; }
    @Override public String aamoreadditions$channel() {
        return this.aamoreadditions$channel == null ? ItemRelayP2P.DEFAULT_CHANNEL : this.aamoreadditions$channel;
    }
    @Override public void aamoreadditions$setChannel(String channel) { this.aamoreadditions$channel = channel; }

    @Override public int aamoreadditions$redstoneMode() { return this.aamoreadditions$redstoneMode; }
    @Override public void aamoreadditions$setRedstoneMode(int mode) { this.aamoreadditions$redstoneMode = mode; }
    @Override public int aamoreadditions$distMode() { return this.aamoreadditions$distMode; }
    @Override public void aamoreadditions$setDistMode(int mode) { this.aamoreadditions$distMode = mode; }

    @Override
    public boolean aamoreadditions$isPowered() {
        TileEntityLaserRelayItem tile = (TileEntityLaserRelayItem) (Object) this;
        Level level = tile.getLevel();
        return level != null && level.isClientSide ? this.aamoreadditions$syncedPowered : tile.isRedstonePowered;
    }

    @Override
    public boolean aamoreadditions$updatePoweredSync() {
        boolean powered = ((TileEntityLaserRelayItem) (Object) this).isRedstonePowered;
        if (powered == this.aamoreadditions$syncedPowered) return false;
        this.aamoreadditions$syncedPowered = powered;
        return true;
    }

    @Override
    public boolean aamoreadditions$isP2P() {
        return this.aamoreadditions$p2p;
    }

    @Override
    public void aamoreadditions$setP2P(boolean enabled) {
        this.aamoreadditions$p2p = enabled;
    }

    @Override
    public FilterSettings aamoreadditions$p2pFilter() {
        if (this.aamoreadditions$p2pFilter == null) {
            TileEntityLaserRelayItem tile = (TileEntityLaserRelayItem) (Object) this;
            int slots = (tile instanceof TileEntityLaserRelayItemAdvanced || tile instanceof com.aamoreadditions.block.UniversalLaserRelayBlockEntity) ? 24 : 12;
            this.aamoreadditions$p2pFilter = new FilterSettings(slots, true, false, false, false) {
                @Override
                public void onContentsChanged() {
                    tile.setChanged();
                    com.aamoreadditions.p2p.ItemRelayP2PTransfer.invalidate();
                }
            };
        }
        return this.aamoreadditions$p2pFilter;
    }

    @Inject(method = "writeSyncableNBT", at = @At("TAIL"))
    private void aamoreadditions$writeP2P(CompoundTag tag, HolderLookup.Provider provider,
                                          TileEntityBase.NBTType type, CallbackInfo ci) {
        if (type != TileEntityBase.NBTType.SAVE_TILE && type != TileEntityBase.NBTType.SYNC) return;
        tag.putBoolean(ItemRelayP2P.KEY_FLAG, this.aamoreadditions$p2p);
        this.aamoreadditions$p2pFilter().writeToNBT(provider, tag, ItemRelayP2P.KEY_FILTER);
        tag.putInt(ItemRelayP2P.KEY_REDSTONE, this.aamoreadditions$redstoneMode);
        tag.putInt(ItemRelayP2P.KEY_DIST_MODE, this.aamoreadditions$distMode);
        tag.putInt(ItemRelayP2P.KEY_IO_MODE, this.aamoreadditions$ioMode);
        tag.putInt(ItemRelayP2P.KEY_EXTRACT_AMOUNT, this.aamoreadditions$extractAmount());
        if (type == TileEntityBase.NBTType.SYNC) {
            tag.putInt(ItemRelayP2P.KEY_DIST_FLAGS, this.aamoreadditions$distFlags);
        }
        if (type == TileEntityBase.NBTType.SAVE_TILE)
            tag.putInt(ItemRelayP2P.KEY_POLL_POINTER, this.aamoreadditions$pollPointer);
        tag.putInt(ItemRelayP2P.KEY_EXTRACT_RATE, this.aamoreadditions$extractRate);
        tag.putString(ItemRelayP2P.KEY_CHANNEL, this.aamoreadditions$channel());
        if (type == TileEntityBase.NBTType.SYNC)
            tag.putBoolean(ItemRelayP2P.KEY_GOVERNING, this.aamoreadditions$governing);
        if (type == TileEntityBase.NBTType.SYNC)
            tag.putBoolean(ItemRelayP2P.KEY_POWERED, ((TileEntityLaserRelayItem) (Object) this).isRedstonePowered);
    }

    @Inject(method = "readSyncableNBT", at = @At("TAIL"))
    private void aamoreadditions$readP2P(CompoundTag tag, HolderLookup.Provider provider,
                                         TileEntityBase.NBTType type, CallbackInfo ci) {
        if (type != TileEntityBase.NBTType.SAVE_TILE && type != TileEntityBase.NBTType.SYNC) return;
        if (tag.contains(ItemRelayP2P.KEY_FLAG)) this.aamoreadditions$p2p = tag.getBoolean(ItemRelayP2P.KEY_FLAG);
        this.aamoreadditions$redstoneMode = tag.contains(ItemRelayP2P.KEY_REDSTONE)
                ? P2PRedstoneMode.of(tag.getInt(ItemRelayP2P.KEY_REDSTONE)).ordinal() : 0;
        this.aamoreadditions$distMode = tag.contains(ItemRelayP2P.KEY_DIST_MODE)
                ? P2PDistributionMode.of(tag.getInt(ItemRelayP2P.KEY_DIST_MODE)).ordinal() : 0;
        this.aamoreadditions$ioMode = tag.contains(ItemRelayP2P.KEY_IO_MODE)
                ? com.aamoreadditions.p2p.P2PIoMode.of(tag.getInt(ItemRelayP2P.KEY_IO_MODE)).ordinal() : 0;
        // Missing key: keep "unset" (-1) so the type default applies. A saved 0 stays 0 (unlimited).
        if (tag.contains(ItemRelayP2P.KEY_EXTRACT_AMOUNT)) {
            int amount = tag.getInt(ItemRelayP2P.KEY_EXTRACT_AMOUNT);
            this.aamoreadditions$extractAmount = Math.max(0, amount);
        } else if (type == TileEntityBase.NBTType.SAVE_TILE) {
            this.aamoreadditions$extractAmount = -1;
        }
        if (type == TileEntityBase.NBTType.SYNC && tag.contains(ItemRelayP2P.KEY_DIST_FLAGS))
            this.aamoreadditions$distFlags = tag.getInt(ItemRelayP2P.KEY_DIST_FLAGS);
        if (type == TileEntityBase.NBTType.SAVE_TILE)
            this.aamoreadditions$pollPointer = tag.contains(ItemRelayP2P.KEY_POLL_POINTER)
                    ? Math.max(0, tag.getInt(ItemRelayP2P.KEY_POLL_POINTER)) : 0;
        int rate = tag.contains(ItemRelayP2P.KEY_EXTRACT_RATE) ? tag.getInt(ItemRelayP2P.KEY_EXTRACT_RATE) : 0;
        this.aamoreadditions$extractRate = rate >= 1 ? rate : ItemRelayP2P.DEFAULT_EXTRACT_RATE;
        String ch = tag.contains(ItemRelayP2P.KEY_CHANNEL) ? tag.getString(ItemRelayP2P.KEY_CHANNEL) : "";
        this.aamoreadditions$channel = ItemRelayP2P.isValidChannel(ch) ? ch : ItemRelayP2P.DEFAULT_CHANNEL;
        if (type == TileEntityBase.NBTType.SYNC && tag.contains(ItemRelayP2P.KEY_GOVERNING))
            this.aamoreadditions$governing = tag.getBoolean(ItemRelayP2P.KEY_GOVERNING);
        if (type == TileEntityBase.NBTType.SYNC && tag.contains(ItemRelayP2P.KEY_POWERED))
            this.aamoreadditions$syncedPowered = tag.getBoolean(ItemRelayP2P.KEY_POWERED);
        if (tag.contains(ItemRelayP2P.KEY_FILTER)) {
            this.aamoreadditions$p2pFilter().readFromNBT(provider, tag, ItemRelayP2P.KEY_FILTER);
        }
    }

    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void aamoreadditions$syncP2PFilter(Level level, BlockPos pos, BlockState state,
                                                      BlockEntity be, CallbackInfo ci) {
        // Advanced has its own static ticker + mixin; skip so a parent inject cannot double-run.
        if (!(be instanceof TileEntityLaserRelayItem tile) || be instanceof TileEntityLaserRelayItemAdvanced) return;
        ItemRelayP2P.serverTickSync(tile);
    }

    @Inject(method = "isWhitelisted", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$blockInterface(ItemStack stack, boolean output, CallbackInfoReturnable<Boolean> cir) {
        if (this.aamoreadditions$p2p) cir.setReturnValue(false);
    }

    /**
     * Item-interface handler collection, made mode-aware.
     * <ul>
     *   <li>Started from a P2P relay: collect nothing (P2P relays never serve item interfaces).</li>
     *   <li>No loaded P2P relay anywhere in this laser network: AA's original code runs
     *       unchanged.</li>
     *   <li>Otherwise: same loop as AA (same iteration order and de-duplication), but only for
     *       relays reachable from this one through normal–normal connections. Mixed-mode
     *       connections are inert, so a P2P relay can never bridge two normal groups.</li>
     * </ul>
     */
    @Inject(method = "getItemHandlersInNetwork", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$sameModeHandlers(Network network, List<GenericItemHandlerInfo> storeList,
                                                  CallbackInfo ci) {
        TileEntityLaserRelayItem self = (TileEntityLaserRelayItem) (Object) this;
        if (this.aamoreadditions$p2p) {
            ci.cancel();
            return;
        }
        Level level = self.getLevel();
        if (level == null || !ItemRelayP2P.networkHasLoadedP2P(level, network)) return;

        Set<BlockPos> reachable = ItemRelayP2P.reachableSameMode(self, network);
        Set<BlockPos> alreadyChecked = new HashSet<>();
        for (IConnectionPair pair : network.connections) {
            for (BlockPos relay : pair.getPositions()) {
                if (relay != null && reachable.contains(relay) && level.hasChunkAt(relay)
                        && !alreadyChecked.contains(relay)) {
                    alreadyChecked.add(relay);
                    if (level.getBlockEntity(relay) instanceof TileEntityLaserRelayItem relayTile) {
                        GenericItemHandlerInfo info = new GenericItemHandlerInfo(relayTile);
                        for (Map.Entry<BlockPos, SlotlessableItemHandlerWrapper> handler : relayTile.handlersAround.entrySet()) {
                            if (!alreadyChecked.contains(handler.getKey())) {
                                alreadyChecked.add(handler.getKey());
                                info.handlers.add(handler.getValue());
                            }
                        }
                        storeList.add(info);
                    }
                }
            }
        }
        ci.cancel();
    }

    /**
     * Only used on the regular relay. The advanced tile has its own {@code onButtonPressed}
     * and that override wins for those instances.
     */
    @Override
    public void onButtonPressed(int buttonID, Player player) {
        if ((Object) this instanceof TileEntityLaserRelayItemAdvanced || (Object) this instanceof com.aamoreadditions.block.UniversalLaserRelayBlockEntity) return;
        TileEntityLaserRelayItem tile = (TileEntityLaserRelayItem) (Object) this;
        FilterSettings filter = this.aamoreadditions$p2pFilter();
        switch (buttonID) {
            case 0, 1, 2, 3 -> filter.onButtonPressed(buttonID);
            case 8 -> ItemRelayP2P.smartFill(tile, filter);
        }
        tile.setChanged();
    }
}
