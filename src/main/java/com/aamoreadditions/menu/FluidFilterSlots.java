package com.aamoreadditions.menu;

import com.aamoreadditions.laser.FluidFilter;
import com.aamoreadditions.laser.FluidRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

import javax.annotation.Nonnull;

/** Ghost fluid-filter slots: record fluids from buckets / fluid block items; never consume the carried stack. */
public final class FluidFilterSlots {
    private FluidFilterSlots() {}

    public static ItemStackHandler ghostsFrom(FluidFilter filter) {
        ItemStackHandler h = new ItemStackHandler(FluidFilter.SLOTS) {
            @Override
            public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
                return false;
            }
        };
        for (int i = 0; i < FluidFilter.SLOTS; i++) {
            h.setStackInSlot(i, filter.displayStack(i));
        }
        return h;
    }

    public static Slot ghostSlot(ItemStackHandler ghosts, int index, int x, int y) {
        return ghostSlot(ghosts, index, x, y, () -> true);
    }

    public static Slot ghostSlot(ItemStackHandler ghosts, int index, int x, int y, BooleanSupplier active) {
        return new SlotItemHandler(ghosts, index, x, y) {
            @Override
            public boolean mayPlace(@Nonnull ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public boolean isActive() {
                return active.getAsBoolean();
            }
        };
    }

    /**
     * @return true if handled (caller must not call super.clicked).
     */
    public static boolean handle(AbstractContainerMenu menu, TileEntityLaserRelay tile,
                                 ItemStackHandler ghosts, int slotId, ClickType type, int filterSlots) {
        if (slotId < 0 || slotId >= menu.slots.size()) return false;
        Slot slot = menu.getSlot(slotId);
        FluidFilter filter = FluidRelay.fluidFilter(tile);

        if (type == ClickType.QUICK_MOVE) {
            if (slotId < filterSlots) return true; // no quick-move out of ghosts
            // Shift-click inventory: record fluid into next empty filter slot if qualifying.
            ItemStack stack = slot.getItem();
            ResourceLocation id = FluidFilter.fluidFromItem(stack);
            if (id == null) return false;
            if (filter.contains(id)) return true;
            int empty = filter.nextEmpty();
            if (empty < 0) return true;
            filter.set(empty, id);
            ghosts.setStackInSlot(empty, filter.displayStack(empty));
            com.aamoreadditions.laser.FluidTransfer.invalidate();
            tile.setChanged();
            tile.sendUpdate();
            return true;
        }

        if (slotId >= filterSlots) return false;
        if (type != ClickType.PICKUP && type != ClickType.PICKUP_ALL) return true;

        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) {
            filter.clear(slotId);
            ghosts.setStackInSlot(slotId, ItemStack.EMPTY);
        } else {
            ResourceLocation id = FluidFilter.fluidFromItem(carried);
            if (id == null) return true; // ignore non-fluid items
            filter.set(slotId, id);
            ghosts.setStackInSlot(slotId, filter.displayStack(slotId));
        }
        com.aamoreadditions.laser.FluidTransfer.invalidate();
        tile.setChanged();
        tile.sendUpdate();
        return true;
    }
}
