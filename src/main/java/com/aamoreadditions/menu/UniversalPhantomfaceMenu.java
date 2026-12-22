package com.aamoreadditions.menu;

import com.aamoreadditions.phantomface.UniversalPhantomfaceBlockEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/** Standalone Universal Phantomface GUI: no slots, the four toggles are switched by packet. */
public class UniversalPhantomfaceMenu extends AbstractContainerMenu {
    public final UniversalPhantomfaceBlockEntity tile;

    public UniversalPhantomfaceMenu(int windowId, Inventory inventory, UniversalPhantomfaceBlockEntity tile) {
        super(ModMenus.UNIVERSAL_PHANTOMFACE.get(), windowId);
        this.tile = tile;
    }

    public static UniversalPhantomfaceMenu fromNetwork(int windowId, Inventory inv, FriendlyByteBuf data) {
        return new UniversalPhantomfaceMenu(windowId, inv,
                (UniversalPhantomfaceBlockEntity) Objects.requireNonNull(inv.player.level().getBlockEntity(data.readBlockPos())));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.tile.canPlayerUse(player);
    }
}
