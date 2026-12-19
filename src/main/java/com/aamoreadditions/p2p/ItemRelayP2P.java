package com.aamoreadditions.p2p;

import com.aamoreadditions.menu.AdvancedItemLaserRelayMenu;
import com.aamoreadditions.menu.ItemLaserRelayMenu;
import de.ellpeck.actuallyadditions.api.laser.IConnectionPair;
import de.ellpeck.actuallyadditions.api.laser.Network;
import de.ellpeck.actuallyadditions.mod.inventory.ContainerFilter;
import de.ellpeck.actuallyadditions.mod.inventory.ContainerLaserRelayItemWhitelist;
import de.ellpeck.actuallyadditions.mod.inventory.slot.SlotFilter;
import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityItemInterface;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItemAdvanced;
import de.ellpeck.actuallyadditions.mod.util.ItemStackHandlerAA;
import de.ellpeck.actuallyadditions.mod.util.compat.SlotlessableItemHandlerWrapper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * P2P mode for item laser relays: an optional flag, a dedicated filter, and (for the advanced
 * relay) a separate AAMA GUI that replaces AA's inbound/outbound GUI while P2P is on.
 *
 * <p>The P2P filter is its own store. Toggling P2P on or off clears AA's inbound and outbound
 * lists (and resets their WH/MO/DM/DA flags to the AA defaults) and also clears the P2P
 * filter itself (24 slots on advanced, 12 on regular) and resets its flags to the same
 * defaults. Leaving P2P and turning it back on therefore starts with an empty P2P filter.
 *
 * <p>Item transfer between P2P relays lives in {@link ItemRelayP2PTransfer} (routing model in
 * {@link P2PRouting}, extraction loop in {@link P2PExtraction}). A P2P-on relay never interacts
 * with item interfaces or non-P2P relays; mixed-mode connections stay in place but are inert.
 */
public final class ItemRelayP2P {
    public static final String KEY_FLAG = "aamoreadditions_p2p";
    public static final String KEY_FILTER = "aamoreadditions_p2p_filter";
    public static final String KEY_REDSTONE = "aamoreadditions_p2p_redstone";
    public static final String KEY_DIST_MODE = "aamoreadditions_p2p_dist_mode";
    /** SYNC only: AA does not sync {@code isRedstonePowered}, so the client gets this copy. */
    public static final String KEY_POWERED = "aamoreadditions_p2p_powered";
    /** SYNC only: whether this relay's filter/channel are in effect (see {@link #isGoverning}). */
    public static final String KEY_GOVERNING = "aamoreadditions_p2p_governing";
    /** SYNC only: distribution-mode in-effect flags (bit 0 polling/split, bit 1 sync). */
    public static final String KEY_DIST_FLAGS = "aamoreadditions_p2p_dist_flags";
    public static final int DIST_FLAG_POLLING_SPLIT = 1;
    public static final int DIST_FLAG_SYNC = 2;
    /** SAVE_TILE only: polling pointer of this relay when it governs a polling line. Missing → 0. */
    public static final String KEY_POLL_POINTER = "aamoreadditions_p2p_poll_pointer";
    public static final String KEY_EXTRACT_RATE = "aamoreadditions_p2p_extract_rate";
    public static final String KEY_CHANNEL = "aamoreadditions_p2p_channel";
    public static final int DEFAULT_EXTRACT_RATE = 20;
    public static final String KEY_EXTRACT_AMOUNT = "aamoreadditions_p2p_extract_amount";
    /** Max items in one transfer to one Export relay on one line, all item types together; 0 = unlimited. Defaults: regular 32, advanced 64. */
    public static final int DEFAULT_EXTRACT_AMOUNT_REGULAR = 32;
    public static final int DEFAULT_EXTRACT_AMOUNT_ADVANCED = 64;
    public static final int TEXT_EXTRACT_AMOUNT = 2;
    public static final String DEFAULT_CHANNEL = "";
    public static final int CHANNEL_MAX_LENGTH = 16;
    public static final int TEXT_EXTRACT_RATE = 0;
    public static final int TEXT_CHANNEL = 1;
    public static final int SETTING_REDSTONE = 0;
    public static final int SETTING_DIST_MODE = 1;
    public static final int SETTING_IO_MODE = 2;
    public static final String KEY_IO_MODE = "aamoreadditions_p2p_io_mode";

    /** Top-panel offset so the 88-wide regular head is centred on the 176-wide inventory. */
    public static final int REGULAR_HEAD_X = 44;
    public static final int REGULAR_HEAD_WIDTH = 88;
    public static final int BUTTON_WIDTH = 46;
    public static final int BUTTON_HEIGHT = 22;
    /** Button position relative to the machine top panel (advanced 176 or regular 88). */
    public static final int BUTTON_X = -45;
    public static final int BUTTON_Y = 0;

    private ItemRelayP2P() {}

    public static ItemRelayP2PState of(TileEntityLaserRelayItem tile) {
        return (ItemRelayP2PState) tile;
    }

    public static boolean isEnabled(TileEntityLaserRelayItem tile) {
        return of(tile).aamoreadditions$isP2P();
    }

    public static FilterSettings p2pFilter(TileEntityLaserRelayItem tile) {
        return of(tile).aamoreadditions$p2pFilter();
    }

    public static P2PRedstoneMode redstoneMode(TileEntityLaserRelayItem tile) {
        return P2PRedstoneMode.of(of(tile).aamoreadditions$redstoneMode());
    }

    public static P2PIoMode ioMode(TileEntityLaserRelayItem tile) {
        return P2PIoMode.of(of(tile).aamoreadditions$ioMode());
    }

    public static P2PDistributionMode distMode(TileEntityLaserRelayItem tile) {
        return P2PDistributionMode.of(of(tile).aamoreadditions$distMode());
    }

    /**
     * True when the relay is not in P2P mode, or its redstone setting currently allows it to work.
     * Works on server (AA's {@code isRedstonePowered}) and client (synced copy).
     */
    public static boolean isRedstoneActive(TileEntityLaserRelayItem tile) {
        if (!isEnabled(tile)) return true;
        return redstoneMode(tile).isActive(of(tile).aamoreadditions$isPowered());
    }

    /**
     * Grey pulsing laser (same colour cycle in every case; the connection is never removed):
     * a mixed P2P/normal pair; two P2P relays where at least one is switched off by redstone;
     * or two P2P relays whose channels are both in effect and differ (exact, case-sensitive).
     * A Relay-mode relay whose channel is not in effect does not take part in the channel check.
     */
    public static boolean shouldGreyLaser(BlockEntity a, BlockEntity b) {
        if (!(a instanceof TileEntityLaserRelayItem ra) || !(b instanceof TileEntityLaserRelayItem rb)) return false;
        if (isEnabled(ra) != isEnabled(rb)) return true;
        if (!isEnabled(ra)) return false;
        if (!isRedstoneActive(ra) || !isRedstoneActive(rb)) return true;
        return P2PRouting.channelMismatch(isGoverning(ra), channel(ra), isGoverning(rb), channel(rb));
    }

    /**
     * Server tick (both relay types): push P2P filter flag changes, and push redstone power
     * changes for P2P relays so the client can draw the grey "inactive" laser.
     */
    public static void serverTickSync(TileEntityLaserRelayItem tile) {
        boolean send = false;
        FilterSettings filter = p2pFilter(tile);
        if (filter != null && filter.needsUpdateSend()) {
            filter.updateLasts();
            send = true;
            ItemRelayP2PTransfer.invalidate();
        }
        if (of(tile).aamoreadditions$updatePoweredSync() && isEnabled(tile)) {
            send = true;
            ItemRelayP2PTransfer.invalidate();
        }
        if (ItemRelayP2PTransfer.updateGoverning(tile)) send = true;
        if (ItemRelayP2PTransfer.updateDistFlags(tile)) send = true;
        if (send) tile.sendUpdate();
        ItemRelayP2PTransfer.tick(tile);
    }

    /**
     * Filter slots and channel are in effect: P2P on and Extract/Export mode, or Relay mode
     * with at least one redstone-active Extract/Export relay connected directly or through a
     * consecutive chain of redstone-active Extract/Export relays (a redstone-off Extract/Export
     * breaks the chain). Server-computed, synced to the client.
     */
    public static boolean isGoverning(TileEntityLaserRelayItem tile) {
        return isEnabled(tile) && (ioMode(tile) != P2PIoMode.RELAY || of(tile).aamoreadditions$governing());
    }

    /** Is the relay's selected distribution mode in effect (Priority always is)? Server-computed, synced. */
    public static boolean isDistModeInEffect(TileEntityLaserRelayItem tile) {
        P2PDistributionMode m = distMode(tile);
        if (m == P2PDistributionMode.PRIORITY) return true;
        if (!isEnabled(tile)) return false;
        int flags = of(tile).aamoreadditions$distFlags();
        if (m == P2PDistributionMode.SYNC_FORCE) return (flags & DIST_FLAG_SYNC) != 0;
        return (flags & DIST_FLAG_POLLING_SPLIT) != 0;
    }

    public static int extractRate(TileEntityLaserRelayItem tile) { return of(tile).aamoreadditions$extractRate(); }
    public static String channel(TileEntityLaserRelayItem tile) { return of(tile).aamoreadditions$channel(); }

    /** Default extract amount for this relay type: 32 regular, 64 advanced. */
    public static int defaultExtractAmount(TileEntityLaserRelayItem tile) {
        return (tile instanceof TileEntityLaserRelayItemAdvanced || tile instanceof com.aamoreadditions.block.UniversalLaserRelayBlockEntity) ? DEFAULT_EXTRACT_AMOUNT_ADVANCED : DEFAULT_EXTRACT_AMOUNT_REGULAR;
    }

    public static int extractAmount(TileEntityLaserRelayItem tile) { return of(tile).aamoreadditions$extractAmount(); }

    /** Parsed extract amount, or -1 if {@code s} is not a plain integer >= 0 that fits in an int. */
    public static int parseExtractAmount(String s) {
        if (s == null || s.isEmpty() || s.length() > 10) return -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return -1;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Parsed extract rate, or -1 if {@code s} is not a plain integer >= 1 that fits in an int. */
    public static int parseExtractRate(String s) {
        if (s == null || s.isEmpty() || s.length() > 10) return -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return -1;
        }
        try {
            int v = Integer.parseInt(s);
            return v >= 1 ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** At most 16 characters, every one a legal Minecraft chat character. Empty is valid. */
    public static boolean isValidChannel(String s) {
        if (s == null || s.length() > CHANNEL_MAX_LENGTH) return false;
        for (int i = 0; i < s.length(); i++) {
            if (!net.minecraft.util.StringUtil.isAllowedChatCharacter(s.charAt(i))) return false;
        }
        return true;
    }

    /** Server: set a text setting after re-validating it. Invalid values are ignored. */
    public static void setTextSetting(TileEntityLaserRelayItem tile, int field, String value) {
        if (!isEnabled(tile) || value == null) return;
        ItemRelayP2PState s = of(tile);
        if (field == TEXT_EXTRACT_RATE) {
            int v = parseExtractRate(value);
            if (v < 1 || v == s.aamoreadditions$extractRate()) return;
            s.aamoreadditions$setExtractRate(v);
        } else if (field == TEXT_EXTRACT_AMOUNT) {
            int v = parseExtractAmount(value);
            if (v < 0 || v == s.aamoreadditions$extractAmount()) return;
            s.aamoreadditions$setExtractAmount(v);
        } else if (field == TEXT_CHANNEL) {
            if (!isValidChannel(value) || value.equals(s.aamoreadditions$channel())) return;
            s.aamoreadditions$setChannel(value);
        } else {
            return;
        }
        tile.setChanged();
        ItemRelayP2PTransfer.invalidate();
        tile.sendUpdate();
    }

    /** Server: step a P2P setting forward ({@code step = 1}) or backward ({@code -1}). */
    public static void cycleSetting(TileEntityLaserRelayItem tile, int setting, int step) {
        if (!isEnabled(tile)) return;
        ItemRelayP2PState s = of(tile);
        int dir = step < 0 ? -1 : 1;
        if (setting == SETTING_REDSTONE) {
            int n = P2PRedstoneMode.values().length;
            s.aamoreadditions$setRedstoneMode(Math.floorMod(s.aamoreadditions$redstoneMode() + dir, n));
        } else if (setting == SETTING_DIST_MODE) {
            s.aamoreadditions$setDistMode(P2PDistributionMode.cycle(s.aamoreadditions$distMode(), dir));
        } else if (setting == SETTING_IO_MODE) {
            int n = P2PIoMode.values().length;
            s.aamoreadditions$setIoMode(Math.floorMod(s.aamoreadditions$ioMode() + dir, n));
        } else {
            return;
        }
        tile.setChanged();
        ItemRelayP2PTransfer.invalidate();
        tile.sendUpdate();
    }

    // ---------------------------------------------------------------------------------------
    // Mixed-mode isolation. A P2P relay and a normal relay may stay connected by the laser
    // wrench, but that connection is inert: it neither lets the two relays interact nor lets
    // either side's network continue through the other relay.
    // ---------------------------------------------------------------------------------------

    /** The loaded item relay at {@code pos}, or {@code null} if unloaded / not an item relay. */
    public static TileEntityLaserRelayItem loadedItemRelay(Level level, BlockPos pos) {
        if (level == null || pos == null || !level.hasChunkAt(pos)) return null;
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof TileEntityLaserRelayItem relay ? relay : null;
    }

    /** True if any loaded item relay in this network has P2P on. */
    public static boolean networkHasLoadedP2P(Level level, Network network) {
        for (IConnectionPair pair : network.connections) {
            for (BlockPos pos : pair.getPositions()) {
                TileEntityLaserRelayItem relay = loadedItemRelay(level, pos);
                if (relay != null && isEnabled(relay)) return true;
            }
        }
        return false;
    }

    /**
     * Relays reachable from {@code start} using only connections whose BOTH ends are loaded
     * item relays in the same mode as {@code start} (normal–normal, or P2P–P2P). A relay in
     * the other mode is never entered, so it cannot bridge two same-mode groups:
     * Normal A – P2P B – Normal C gives {A} from A and {C} from C; P2P A – Normal B – P2P C
     * gives {A} from A and {C} from C. Unloaded relays are not entered either, because their
     * mode cannot be read.
     */
    public static Set<BlockPos> reachableSameMode(TileEntityLaserRelayItem start, Network network) {
        Level level = start.getLevel();
        boolean mode = isEnabled(start);
        Map<BlockPos, List<BlockPos>> adjacency = new HashMap<>();
        for (IConnectionPair pair : network.connections) {
            BlockPos[] ends = pair.getPositions();
            if (ends[0] == null || ends[1] == null) continue;
            adjacency.computeIfAbsent(ends[0], k -> new ArrayList<>()).add(ends[1]);
            adjacency.computeIfAbsent(ends[1], k -> new ArrayList<>()).add(ends[0]);
        }
        Set<BlockPos> reached = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        reached.add(start.getBlockPos());
        queue.add(start.getBlockPos());
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            for (BlockPos next : adjacency.getOrDefault(current, List.of())) {
                if (reached.contains(next)) continue;
                TileEntityLaserRelayItem relay = loadedItemRelay(level, next);
                if (relay == null || isEnabled(relay) != mode) continue;
                reached.add(next);
                queue.add(next);
            }
        }
        return reached;
    }

    /** Open the regular item relay menu (including when P2P is still off). */
    public static void openRegular(Level world, Player player, TileEntityLaserRelayItem tile) {
        if (world.isClientSide || !(player instanceof ServerPlayer server)) return;
        openSeamless(server, (id, inv, p) -> new ItemLaserRelayMenu(id, inv, tile),
                Component.translatable("container.actuallyadditions.laserRelayItem"), tile);
    }

    /**
     * Open the advanced relay on the correct menu for the current P2P flag.
     * First-time right-click and P2P toggles both go through here.
     */
    public static void openAdvanced(Level world, Player player, TileEntityLaserRelayItemAdvanced tile) {
        if (world.isClientSide || !(player instanceof ServerPlayer server)) return;
        openAdvanced(server, tile);
    }

    public static void openAdvanced(ServerPlayer player, TileEntityLaserRelayItemAdvanced tile) {
        Component title = tile.getDisplayName();
        MenuConstructor ctor = isEnabled(tile)
                ? (id, inv, p) -> new AdvancedItemLaserRelayMenu(id, inv, tile)
                : (id, inv, p) -> new ContainerLaserRelayItemWhitelist(id, inv, tile);
        openSeamless(player, ctor, title, tile);
    }

    /**
     * Swap the player's open menu without a visible close: no client close packet (so the
     * screen is not set to {@code null} and the mouse is not recentred), identical 176×179
     * window and inventory origin, and the carried stack is moved onto the new menu.
     */
    public static void openSeamless(ServerPlayer player, MenuConstructor constructor, Component title,
                                    TileEntityLaserRelayItem tile) {
        ItemStack carried = player.containerMenu.getCarried();
        if (!carried.isEmpty()) player.containerMenu.setCarried(ItemStack.EMPTY);
        else carried = ItemStack.EMPTY;
        player.openMenu(new SeamlessMenuProvider(constructor, title), tile.getBlockPos());
        if (!carried.isEmpty() && player.containerMenu != player.inventoryMenu) {
            player.containerMenu.setCarried(carried);
            player.containerMenu.broadcastChanges();
        }
    }

    public static void toggle(Player player, TileEntityLaserRelayItem tile) {
        if (player == null || !tile.canPlayerUse(player)) return;
        of(tile).aamoreadditions$setP2P(!isEnabled(tile));
        if (tile instanceof TileEntityLaserRelayItemAdvanced advanced) clearAaFilters(advanced);
        if (tile instanceof com.aamoreadditions.block.UniversalLaserRelayBlockEntity universal) {
            clearFilter(universal.leftFilter);
            clearFilter(universal.rightFilter);
        }
        clearFilter(p2pFilter(tile));
        // Same "cleared on toggle" rule as the P2P filter: settings go back to defaults.
        of(tile).aamoreadditions$setRedstoneMode(P2PRedstoneMode.ALWAYS.ordinal());
        of(tile).aamoreadditions$setDistMode(P2PDistributionMode.PRIORITY.ordinal());
        of(tile).aamoreadditions$setIoMode(P2PIoMode.RELAY.ordinal());
        of(tile).aamoreadditions$setExtractAmount(defaultExtractAmount(tile));
        of(tile).aamoreadditions$setExtractRate(DEFAULT_EXTRACT_RATE);
        of(tile).aamoreadditions$setChannel(DEFAULT_CHANNEL);
        of(tile).aamoreadditions$setPollPointer(0);
        notifyInterfaces(tile);
        tile.setChanged();
        ItemRelayP2PTransfer.invalidate();
        tile.sendUpdate();
        if (player instanceof ServerPlayer server) {
            if (tile instanceof TileEntityLaserRelayItemAdvanced advanced) openAdvanced(server, advanced);
            // Regular: same menu and screen, so we do not reopen. The client rebuilds widgets
            // when the synced flag arrives; slots already hide/show via isActive().
        }
    }

    /**
     * Wipe AA's inbound and outbound item lists and reset WH/MO/DM/DA to the AA defaults
     * (whitelist on, the rest off).
     */
    public static void clearAaFilters(TileEntityLaserRelayItemAdvanced tile) {
        clearFilter(tile.leftFilter);
        clearFilter(tile.rightFilter);
    }

    public static void clearFilter(FilterSettings filter) {
        if (filter == null) return;
        for (int i = 0; i < filter.filterInventory.getSlots(); i++) {
            filter.filterInventory.setStackInSlot(i, ItemStack.EMPTY);
        }
        filter.isWhitelist = true;
        filter.respectMod = false;
        filter.matchDamage = false;
        filter.matchNBT = false;
    }

    /**
     * After a P2P toggle: bump the laser network so item interfaces rebuild their handler
     * cache, and ask neighbouring interfaces to drop this relay as their connected entry.
     */
    public static void notifyInterfaces(TileEntityLaserRelayItem tile) {
        Network network = tile.getNetwork();
        if (network != null) network.changeAmount++;
        Level level = tile.getLevel();
        if (level == null) return;
        for (Direction side : Direction.values()) {
            BlockEntity be = level.getBlockEntity(tile.getBlockPos().relative(side));
            if (be instanceof TileEntityItemInterface iface) iface.saveDataOnChangeOrWorldStart();
        }
    }

    /** True when this player's open menu belongs to this relay (used by the toggle packet). */
    public static boolean isMenuFor(Player player, TileEntityLaserRelayItem tile) {
        if (player.containerMenu instanceof ItemLaserRelayMenu menu) return menu.tile == tile;
        if (player.containerMenu instanceof AdvancedItemLaserRelayMenu menu) return menu.tile == tile;
        if (player.containerMenu instanceof ContainerLaserRelayItemWhitelist menu) return menu.tile == tile;
        if (player.containerMenu instanceof com.aamoreadditions.menu.UniversalLaserRelayMenu menu) return menu.tile == tile;
        return false;
    }

    /** S button: copy neighbouring inventory items into {@code dest}, using dest's own match flags. */
    public static void smartFill(TileEntityLaserRelayItem tile, FilterSettings dest) {
        if (dest == null) return;
        fillFromNeighbours(tile, dest, dest);
    }

    private static void fillFromNeighbours(TileEntityLaserRelayItem tile, FilterSettings dest, FilterSettings flags) {
        for (SlotlessableItemHandlerWrapper handler : tile.handlersAround.values()) {
            Optional.ofNullable(handler.getNormalHandler()).ifPresent(itemHandler -> {
                for (int i = 0; i < itemHandler.getSlots(); i++) {
                    ItemStack stack = itemHandler.getStackInSlot(i);
                    if (!stack.isEmpty()) addToFilter(dest, flags, stack);
                }
            });
        }
    }

    private static void addToFilter(FilterSettings dest, FilterSettings flags, ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.setCount(1);
        if (FilterSettings.check(copy, dest.filterInventory, true, flags.respectMod, flags.matchDamage, flags.matchNBT)) {
            return;
        }
        for (int k = 0; k < dest.filterInventory.getSlots(); k++) {
            ItemStack slot = dest.filterInventory.getStackInSlot(k);
            if (!slot.isEmpty()) {
                if (SlotFilter.isFilter(slot)) {
                    ItemStackHandlerAA inv = new ItemStackHandlerAA(ContainerFilter.SLOT_AMOUNT);
                    DrillItem.loadSlotsFromNBT(inv, slot);
                    boolean did = false;
                    for (int j = 0; j < inv.getSlots(); j++) {
                        if (inv.getStackInSlot(j).isEmpty()) {
                            inv.setStackInSlot(j, copy);
                            did = true;
                            break;
                        }
                    }
                    if (did) {
                        DrillItem.writeSlotsToNBT(inv, slot);
                        break;
                    }
                }
            } else {
                dest.filterInventory.setStackInSlot(k, copy);
                break;
            }
        }
    }
}
