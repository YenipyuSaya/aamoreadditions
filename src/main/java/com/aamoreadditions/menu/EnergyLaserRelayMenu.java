package com.aamoreadditions.menu;

import com.aamoreadditions.laser.EnergyRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/** Energy laser-relay settings GUI (same outer size as the ordinary item relay). */
public class EnergyLaserRelayMenu extends AbstractContainerMenu {
    public final TileEntityLaserRelayEnergy tile;

    public EnergyLaserRelayMenu(int windowId, Inventory inventory, TileEntityLaserRelayEnergy tile) {
        super(ModMenus.ENERGY_LASER_RELAY.get(), windowId);
        this.tile = tile;
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 9; j++) {
                this.addSlot(new Slot(inventory, j + i * 9 + 9, 8 + j * 18, 97 + i * 18));
            }
        }
        for (int i = 0; i < 9; i++) {
            this.addSlot(new Slot(inventory, i, 8 + i * 18, 155));
        }
    }

    public static EnergyLaserRelayMenu fromNetwork(int windowId, Inventory inv, FriendlyByteBuf data) {
        return new EnergyLaserRelayMenu(windowId, inv,
                (TileEntityLaserRelayEnergy) Objects.requireNonNull(inv.player.level().getBlockEntity(data.readBlockPos())));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < 27) {
                if (!this.moveItemStackTo(stack, 27, 36, false)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(stack, 0, 27, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.tile.canPlayerUse(player);
    }
}
