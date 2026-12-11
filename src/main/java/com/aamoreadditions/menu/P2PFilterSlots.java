package com.aamoreadditions.menu;

import de.ellpeck.actuallyadditions.mod.inventory.slot.SlotFilter;
import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;
import de.ellpeck.actuallyadditions.mod.util.ItemStackHandlerAA;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Click handling for P2P filter slots: pure data (ghost items).
 *
 * <ul>
 *   <li>Normal click on a filter slot: record a 1-count copy of the carried stack, or clear
 *       when the hand is empty. Never consumes the carried stack.</li>
 *   <li>Shift-click an inventory stack: ghost-copy it into the next empty filter slot in
 *       order, only if that item is not already present under the filter's equality rules.
 *       Never consumes the inventory stack. One click fills at most one slot.</li>
 * </ul>
 */
public final class P2PFilterSlots {
    private P2PFilterSlots() {}

    /**
     * Handle a click that targets a filter slot or a shift-click from the player inventory.
     * @return true if the click was fully handled (caller must not call {@code super.clicked}).
     */
    public static boolean handle(AbstractContainerMenu menu, int slotId, ClickType type, int filterSlots) {
        if (slotId < 0 || slotId >= menu.slots.size()) return false;
        Slot slot = menu.getSlot(slotId);

        if (type == ClickType.QUICK_MOVE) {
            if (slot instanceof SlotFilter) return true; // never quick-move ghost slots
            if (slotId < filterSlots) return true;
            return shiftGhostFromInventory(menu, slot, filterSlots);
        }

        if (!(slot instanceof SlotFilter)) return false;
        if (type != ClickType.PICKUP && type != ClickType.PICKUP_ALL) return true;
        if (!slot.isActive()) return true;
        ItemStack carried = menu.getCarried();
        slot.set(carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1));
        return true;
    }

    /**
     * Shift-click from a player-inventory slot: ghost-copy into the next empty filter slot
     * unless the item is already present (same equality as {@link FilterSettings}).
     */
    static boolean shiftGhostFromInventory(AbstractContainerMenu menu, Slot from, int filterSlots) {
        if (!from.hasItem() || from instanceof SlotFilter) return false;
        ItemStack stack = from.getItem();
        if (stack.isEmpty()) return false;

        FilterSettings filter = filterOf(menu, filterSlots);
        if (filter == null) return true;
        if (alreadyPresent(filter, stack)) return true;

        ItemStackHandlerAA inv = filter.filterInventory;
        // Fill in slot-index order. The grid is stored column by column (index = row + column * 4,
        // 4 rows), like AA's own filter, so this goes top to bottom down each column.
        int count = Math.min(filterSlots, inv.getSlots());
        for (int i = 0; i < count; i++) {
            if (!inv.getStackInSlot(i).isEmpty()) continue;
            Slot filterSlot = menu.getSlot(i);
            if (!(filterSlot instanceof SlotFilter) || !filterSlot.isActive()) continue;
            filterSlot.set(stack.copyWithCount(1));
            return true;
        }
        return true; // no empty slot: still consume the click (no vanilla quick-move into filter)
    }

    /**
     * True if {@code stack} already matches a non-empty filter slot under the filter's
     * current Mod / Damage / NBT flags (same equality {@link FilterSettings} uses for
     * ordinary item entries).
     */
    public static boolean alreadyPresent(FilterSettings filter, ItemStack stack) {
        if (stack == null || stack.isEmpty() || filter == null) return false;
        ItemStackHandlerAA inv = filter.filterInventory;
        for (int i = 0; i < inv.getSlots(); i++) {
            ItemStack slot = inv.getStackInSlot(i);
            if (slot.isEmpty()) continue;
            if (filter.respectMod) {
                if (FilterSettings.checkMod(slot, stack) && FilterSettings.checkDamage(slot, stack, filter.matchDamage))
                    return true;
            } else if (FilterSettings.checkItem(slot, stack, filter.matchNBT)
                    && FilterSettings.checkDamage(slot, stack, filter.matchDamage)) {
                return true;
            }
        }
        return false;
    }

    private static FilterSettings filterOf(AbstractContainerMenu menu, int filterSlots) {
        if (menu instanceof ItemLaserRelayMenu m) return com.aamoreadditions.p2p.ItemRelayP2P.p2pFilter(m.tile);
        if (menu instanceof AdvancedItemLaserRelayMenu m) return com.aamoreadditions.p2p.ItemRelayP2P.p2pFilter(m.tile);
        return null;
    }
}
