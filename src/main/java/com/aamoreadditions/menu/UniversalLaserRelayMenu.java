package com.aamoreadditions.menu;

import com.aamoreadditions.block.UniversalLaserRelayBlockEntity;
import com.aamoreadditions.laser.FluidFilter;
import com.aamoreadditions.laser.FluidRelay;
import com.aamoreadditions.p2p.ItemRelayP2P;
import de.ellpeck.actuallyadditions.mod.inventory.slot.SlotFilter;
import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.Objects;

/**
 * Menu for the Universal Laser Relay (ULR) with three top tabs:
 * <ul>
 *   <li>Tab 0 (Energy): no filter slots active.</li>
 *   <li>Tab 1 (Fluid): 12 ghost fluid-filter slots (3x4, centred at x=61, y=6), indices {@code 0..11}.</li>
 *   <li>Tab 2 (Item, P2P ON): 24 P2P item-filter slots (6x4, at x=34, y=6), indices {@code 12..35}.</li>
 *   <li>Tab 2 (Item, P2P OFF): 12 inbound (x=20, y=6) + 12 outbound (x=104, y=6) vanilla filter slots, indices {@code 36..59}.</li>
 * </ul>
 * Each filter group uses its own backing storage, disjoint slot index range, and strict {@link Slot#isActive()}
 * predicate so inactive filter slots can never be clicked, shift-filled, or cross-contaminated.
 */
public class UniversalLaserRelayMenu extends AbstractContainerMenu {
    public static final int TAB_ENERGY = 0;
    public static final int TAB_FLUID = 1;
    public static final int TAB_ITEM = 2;

    public static final int FLUID_START = 0;
    public static final int FLUID_COUNT = FluidFilter.SLOTS; // 12
    public static final int FLUID_ORIGIN_X = 61;
    public static final int FLUID_ORIGIN_Y = 6;

    public static final int ITEM_P2P_START = FLUID_START + FLUID_COUNT; // 12
    public static final int ITEM_P2P_COUNT = 24;
    public static final int ITEM_P2P_ORIGIN_X = 34;
    public static final int ITEM_P2P_ORIGIN_Y = 6;

    public static final int ITEM_LEFT_START = ITEM_P2P_START + ITEM_P2P_COUNT; // 36
    public static final int ITEM_LEFT_COUNT = 12;
    public static final int ITEM_LEFT_ORIGIN_X = 20;
    public static final int ITEM_LEFT_ORIGIN_Y = 6;

    public static final int ITEM_RIGHT_START = ITEM_LEFT_START + ITEM_LEFT_COUNT; // 48
    public static final int ITEM_RIGHT_COUNT = 12;
    public static final int ITEM_RIGHT_ORIGIN_X = 104;
    public static final int ITEM_RIGHT_ORIGIN_Y = 6;

    public static final int INV_START = ITEM_RIGHT_START + ITEM_RIGHT_COUNT; // 60

    public final UniversalLaserRelayBlockEntity tile;
    public final ItemStackHandler fluidGhosts;
    private int activeTab = TAB_ENERGY;

    public UniversalLaserRelayMenu(int windowId, Inventory inventory, UniversalLaserRelayBlockEntity tile) {
        super(ModMenus.UNIVERSAL_LASER_RELAY.get(), windowId);
        this.tile = tile;
        this.fluidGhosts = FluidFilterSlots.ghostsFrom(FluidRelay.fluidFilter(tile));

        // 0..11: Fluid 3x4 centred at (61, 6)
        for (int col = 0; col < 3; col++) {
            for (int row = 0; row < 4; row++) {
                this.addSlot(FluidFilterSlots.ghostSlot(this.fluidGhosts, row + col * 4,
                        FLUID_ORIGIN_X + col * 18, FLUID_ORIGIN_Y + row * 18,
                        () -> isFilterSlotActive(FLUID_START, this.activeTab, ItemRelayP2P.isEnabled(this.tile))));
            }
        }

        // 12..35: Item P2P 6x4 at (34, 6)
        FilterSettings p2pFilter = ItemRelayP2P.p2pFilter(tile);
        for (int col = 0; col < 6; col++) {
            for (int row = 0; row < 4; row++) {
                this.addSlot(new ActiveSlotFilter(p2pFilter, row + col * 4,
                        ITEM_P2P_ORIGIN_X + col * 18, ITEM_P2P_ORIGIN_Y + row * 18,
                        () -> isFilterSlotActive(ITEM_P2P_START, this.activeTab, ItemRelayP2P.isEnabled(this.tile))));
            }
        }

        // 36..47: Vanilla Advanced ILR left (inbound) 3x4 at (20, 6)
        for (int col = 0; col < 3; col++) {
            for (int row = 0; row < 4; row++) {
                this.addSlot(new ActiveSlotFilter(tile.leftFilter, row + col * 4,
                        ITEM_LEFT_ORIGIN_X + col * 18, ITEM_LEFT_ORIGIN_Y + row * 18,
                        () -> isFilterSlotActive(ITEM_LEFT_START, this.activeTab, ItemRelayP2P.isEnabled(this.tile))));
            }
        }

        // 48..59: Vanilla Advanced ILR right (outbound) 3x4 at (104, 6)
        for (int col = 0; col < 3; col++) {
            for (int row = 0; row < 4; row++) {
                this.addSlot(new ActiveSlotFilter(tile.rightFilter, row + col * 4,
                        ITEM_RIGHT_ORIGIN_X + col * 18, ITEM_RIGHT_ORIGIN_Y + row * 18,
                        () -> isFilterSlotActive(ITEM_RIGHT_START, this.activeTab, ItemRelayP2P.isEnabled(this.tile))));
            }
        }

        // 60..86: Player inventory
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 9; j++) {
                this.addSlot(new Slot(inventory, j + i * 9 + 9, 8 + j * 18, 97 + i * 18));
            }
        }
        // 87..95: Player hotbar
        for (int i = 0; i < 9; i++) {
            this.addSlot(new Slot(inventory, i, 8 + i * 18, 155));
        }
    }

    public static UniversalLaserRelayMenu fromNetwork(int windowId, Inventory inv, FriendlyByteBuf data) {
        return new UniversalLaserRelayMenu(windowId, inv,
                (UniversalLaserRelayBlockEntity) Objects.requireNonNull(inv.player.level().getBlockEntity(data.readBlockPos())));
    }

    /**
     * Authoritative active-state predicate for filter slot indices {@code 0..INV_START-1}.
     * Guarantees strict isolation between Fluid (0..11), Item P2P (12..35), and Item Vanilla (36..59).
     */
    public static boolean isFilterSlotActive(int slotIndex, int activeTab, boolean p2p) {
        if (slotIndex < 0 || slotIndex >= INV_START) return false;
        if (slotIndex < FLUID_COUNT) {
            return activeTab == TAB_FLUID;
        }
        if (slotIndex < ITEM_P2P_START + ITEM_P2P_COUNT) {
            return activeTab == TAB_ITEM && p2p;
        }
        return activeTab == TAB_ITEM && !p2p;
    }

    public int getActiveTab() {
        return this.activeTab;
    }

    public void setActiveTab(int tab) {
        if (tab >= TAB_ENERGY && tab <= TAB_ITEM) {
            this.activeTab = tab;
        }
    }

    public void refreshFluidGhosts() {
        FluidFilter f = FluidRelay.fluidFilter(this.tile);
        for (int i = 0; i < FLUID_COUNT; i++) {
            this.fluidGhosts.setStackInSlot(i, f.displayStack(i));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        int inventoryStart = INV_START;
        int inventoryEnd = inventoryStart + 26;
        int hotbarStart = inventoryEnd + 1;
        int hotbarEnd = hotbarStart + 8;

        Slot theSlot = this.slots.get(slot);
        if (theSlot != null && theSlot.hasItem()) {
            ItemStack newStack = theSlot.getItem();
            ItemStack currentStack = newStack.copy();
            if (slot >= inventoryStart) {
                if (slot <= inventoryEnd) {
                    if (!this.moveItemStackTo(newStack, hotbarStart, hotbarEnd + 1, false)) return ItemStack.EMPTY;
                } else if (slot <= hotbarEnd) {
                    if (!this.moveItemStackTo(newStack, inventoryStart, inventoryEnd + 1, false)) return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY; // filter slots are ghosts; no quick-move out
            }
            if (newStack.isEmpty()) theSlot.set(ItemStack.EMPTY);
            else theSlot.setChanged();
            if (newStack.getCount() == currentStack.getCount()) return ItemStack.EMPTY;
            theSlot.onTake(player, newStack);
            return currentStack;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void clicked(int slotId, int dragType, ClickType clickTypeIn, Player player) {
        // Guard: never allow clicking any inactive filter slot!
        if (slotId >= 0 && slotId < INV_START && !this.slots.get(slotId).isActive()) {
            return;
        }

        if (this.activeTab == TAB_FLUID) {
            if (slotId >= FLUID_START && slotId < FLUID_START + FLUID_COUNT) {
                if (FluidFilterSlots.handle(this, this.tile, this.fluidGhosts, slotId, clickTypeIn, FLUID_COUNT)) {
                    return;
                }
            } else if (slotId >= INV_START && clickTypeIn == ClickType.QUICK_MOVE) {
                if (FluidFilterSlots.handle(this, this.tile, this.fluidGhosts, slotId, clickTypeIn, FLUID_COUNT)) {
                    return;
                }
            }
        } else if (this.activeTab == TAB_ITEM) {
            if (ItemRelayP2P.isEnabled(this.tile)) {
                if (handleItemRange(slotId, clickTypeIn, ITEM_P2P_START, ITEM_P2P_COUNT, true)) return;
            } else {
                if (slotId >= ITEM_LEFT_START && slotId < ITEM_RIGHT_START + ITEM_RIGHT_COUNT) {
                    if (SlotFilter.checkFilter(this, slotId, player)) return;
                }
            }
        }
        super.clicked(slotId, dragType, clickTypeIn, player);
    }

    /** Ghost click / shift-fill scoped strictly to {@code [rangeStart, rangeStart + rangeCount)}. */
    private boolean handleItemRange(int slotId, ClickType clickTypeIn, int rangeStart, int rangeCount, boolean allowShiftFill) {
        int rangeEnd = rangeStart + rangeCount;
        if (slotId >= rangeStart && slotId < rangeEnd) {
            if (clickTypeIn == ClickType.QUICK_MOVE) return true;
            if (clickTypeIn != ClickType.PICKUP && clickTypeIn != ClickType.PICKUP_ALL) return true;
            Slot target = this.slots.get(slotId);
            ItemStack carried = this.getCarried();
            if (carried.isEmpty()) {
                target.set(ItemStack.EMPTY);
            } else {
                target.set(carried.copyWithCount(1));
            }
            return true;
        }
        if (allowShiftFill && clickTypeIn == ClickType.QUICK_MOVE && slotId >= INV_START && slotId < this.slots.size()) {
            ItemStack source = this.slots.get(slotId).getItem();
            if (source.isEmpty()) return false;
            ItemStack one = source.copyWithCount(1);
            int empty = -1;
            for (int i = rangeStart; i < rangeEnd; i++) {
                ItemStack existing = this.slots.get(i).getItem();
                if (existing.isEmpty()) {
                    if (empty < 0) empty = i;
                } else if (ItemStack.isSameItemSameComponents(existing, one)) {
                    return true; // already in filter
                }
            }
            if (empty >= 0) {
                this.slots.get(empty).set(one);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.tile.canPlayerUse(player);
    }

    private static final class ActiveSlotFilter extends SlotFilter {
        private final java.util.function.BooleanSupplier active;

        ActiveSlotFilter(FilterSettings filter, int slot, int x, int y, java.util.function.BooleanSupplier active) {
            super(filter, slot, x, y);
            this.active = active;
        }

        @Override
        public boolean isActive() {
            return this.active.getAsBoolean();
        }
    }
}
