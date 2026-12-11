package com.aamoreadditions.menu;

import com.aamoreadditions.p2p.ItemRelayP2P;
import de.ellpeck.actuallyadditions.mod.inventory.slot.SlotFilter;
import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * GUI for the regular (non-advanced) item laser relay. Filter slots are only active in P2P mode.
 * Coordinates are relative to the 176-wide inventory; the 88-wide head is centred at x=44.
 */
public class ItemLaserRelayMenu extends AbstractContainerMenu {
    public static final int FILTER_SLOTS = 12;
    public static final int HEAD_X = ItemRelayP2P.REGULAR_HEAD_X;

    public final TileEntityLaserRelayItem tile;

    public ItemLaserRelayMenu(int windowId, Inventory inventory, TileEntityLaserRelayItem tile) {
        super(ModMenus.ITEM_LASER_RELAY.get(), windowId);
        this.tile = tile;
        FilterSettings filter = ItemRelayP2P.p2pFilter(tile);
        // 3x4 at (20, 6) relative to the 88 panel
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 4; y++) {
                this.addSlot(new P2PFilterSlot(filter, y + x * 4,
                        HEAD_X + 20 + x * 18, 6 + y * 18, tile));
            }
        }
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 9; j++) {
                this.addSlot(new Slot(inventory, j + i * 9 + 9, 8 + j * 18, 97 + i * 18));
            }
        }
        for (int i = 0; i < 9; i++) {
            this.addSlot(new Slot(inventory, i, 8 + i * 18, 155));
        }
    }

    public static ItemLaserRelayMenu fromNetwork(int windowId, Inventory inv, FriendlyByteBuf data) {
        return new ItemLaserRelayMenu(windowId, inv,
                (TileEntityLaserRelayItem) Objects.requireNonNull(inv.player.level().getBlockEntity(data.readBlockPos())));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        int inventoryStart = FILTER_SLOTS;
        int inventoryEnd = inventoryStart + 26;
        int hotbarStart = inventoryEnd + 1;
        int hotbarEnd = hotbarStart + 8;

        Slot theSlot = this.slots.get(slot);
        if (theSlot != null && theSlot.hasItem()) {
            ItemStack newStack = theSlot.getItem();
            ItemStack currentStack = newStack.copy();
            if (slot >= inventoryStart) {
                // Inventory ↔ hotbar only. Filter ghost fill is handled in clicked (shift).
                if (slot >= inventoryStart && slot <= inventoryEnd) {
                    if (!this.moveItemStackTo(newStack, hotbarStart, hotbarEnd + 1, false)) return ItemStack.EMPTY;
                } else if (slot >= inventoryEnd + 1 && slot < hotbarEnd + 1
                        && !this.moveItemStackTo(newStack, inventoryStart, inventoryEnd + 1, false)) {
                    return ItemStack.EMPTY;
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
        if (P2PFilterSlots.handle(this, slotId, clickTypeIn, FILTER_SLOTS)) return;
        super.clicked(slotId, dragType, clickTypeIn, player);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.tile.canPlayerUse(player);
    }

    /** Ghost filter slot that disappears when P2P is off. */
    static final class P2PFilterSlot extends SlotFilter {
        private final TileEntityLaserRelayItem tile;

        P2PFilterSlot(FilterSettings filter, int index, int x, int y, TileEntityLaserRelayItem tile) {
            super(filter, index, x, y);
            this.tile = tile;
        }

        @Override
        public boolean isActive() {
            return ItemRelayP2P.isEnabled(this.tile);
        }
    }
}
