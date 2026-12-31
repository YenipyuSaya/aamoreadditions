package com.aamoreadditions.menu;

import com.aamoreadditions.laser.FluidFilter;
import com.aamoreadditions.laser.FluidRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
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
 * Fluid laser-relay GUI: 3×4 fluid filter ghosts + player inventory.
 * Window size matches the item relay (176×179, inventory at y 97/155).
 */
public class FluidLaserRelayMenu extends AbstractContainerMenu {
    public static final int FILTER_SLOTS = FluidFilter.SLOTS;
    /** Panel content starts at x=44 (same as item-relay head); slots inset like the preview. */
    /** Texture wells start at panel-relative (20,6); slot icons sit 1px inside → window (65,7). */
    public static final int SLOT_ORIGIN_X = 65;
    public static final int SLOT_ORIGIN_Y = 7;

    public final TileEntityLaserRelayFluids tile;
    public final ItemStackHandler filterGhosts;

    public FluidLaserRelayMenu(int windowId, Inventory inventory, TileEntityLaserRelayFluids tile) {
        super(ModMenus.FLUID_LASER_RELAY.get(), windowId);
        this.tile = tile;
        this.filterGhosts = FluidFilterSlots.ghostsFrom(FluidRelay.fluidFilter(tile));
        for (int col = 0; col < 3; col++) {
            for (int row = 0; row < 4; row++) {
                int index = col * 4 + row;
                this.addSlot(FluidFilterSlots.ghostSlot(this.filterGhosts, index,
                        SLOT_ORIGIN_X + col * 18, SLOT_ORIGIN_Y + row * 18));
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

    public static FluidLaserRelayMenu fromNetwork(int windowId, Inventory inv, FriendlyByteBuf data) {
        return new FluidLaserRelayMenu(windowId, inv,
                (TileEntityLaserRelayFluids) Objects.requireNonNull(inv.player.level().getBlockEntity(data.readBlockPos())));
    }

    @Override
    public void clicked(int slotId, int dragType, ClickType clickType, Player player) {
        if (FluidFilterSlots.handle(this, this.tile, this.filterGhosts, slotId, clickType, FILTER_SLOTS)) return;
        super.clicked(slotId, dragType, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // Shift-fill into filter is handled in clicked; inventory↔hotbar only here.
        int inventoryStart = FILTER_SLOTS;
        int inventoryEnd = inventoryStart + 26;
        int hotbarStart = inventoryEnd + 1;
        int hotbarEnd = hotbarStart + 8;
        Slot theSlot = this.slots.get(index);
        if (theSlot != null && theSlot.hasItem()) {
            ItemStack newStack = theSlot.getItem();
            ItemStack currentStack = newStack.copy();
            if (index >= inventoryStart) {
                if (index <= inventoryEnd) {
                    if (!this.moveItemStackTo(newStack, hotbarStart, hotbarEnd + 1, false)) return ItemStack.EMPTY;
                } else if (index >= hotbarStart && index <= hotbarEnd
                        && !this.moveItemStackTo(newStack, inventoryStart, inventoryEnd + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
            if (newStack.isEmpty()) theSlot.set(ItemStack.EMPTY);
            else theSlot.setChanged();
            if (newStack.getCount() == currentStack.getCount()) return ItemStack.EMPTY;
            theSlot.onTake(player, newStack);
            return currentStack;
        }
        return ItemStack.EMPTY;
    }

    /** Refresh ghost ItemStacks from the tile filter (after smart fill / JEI / sync). */
    public void refreshGhosts() {
        var filter = FluidRelay.fluidFilter(this.tile);
        for (int i = 0; i < FILTER_SLOTS; i++) {
            this.filterGhosts.setStackInSlot(i, filter.displayStack(i));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return this.tile.canPlayerUse(player);
    }
}
