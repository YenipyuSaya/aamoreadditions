package com.aamoreadditions.p2p;

import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuConstructor;

/**
 * Opens a new menu without sending a client-side close packet.
 * NeoForge then swaps the screen in place (no {@code setScreen(null)}, no mouse recentre),
 * which is what makes P2P on/off feel like the same window.
 */
public final class SeamlessMenuProvider implements MenuProvider {
    private final MenuConstructor constructor;
    private final Component title;

    public SeamlessMenuProvider(MenuConstructor constructor, Component title) {
        this.constructor = constructor;
        this.title = title;
    }

    @Override
    public Component getDisplayName() {
        return this.title;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return this.constructor.createMenu(containerId, playerInventory, player);
    }

    @Override
    public boolean shouldTriggerClientSideContainerClosingOnOpen() {
        return false;
    }
}
