package com.aamoreadditions.client;

import com.aamoreadditions.p2p.ItemRelayP2P;
import de.ellpeck.actuallyadditions.mod.inventory.slot.SlotFilter;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * P2P filter not in effect (Relay mode with no directly connected Extract/Export relay):
 * empty filter slots show a barrier ghost, filled ones are dimmed. Call from renderLabels
 * (pose at leftPos/topPos), after slots and items, before the settings panel.
 */
public final class P2PFilterGhosts {
    private static final ItemStack BARRIER = new ItemStack(Items.BARRIER);
    private static final int OVERLAY = 0xA08B8B8B;

    private P2PFilterGhosts() {}

    public static void render(GuiGraphics g, AbstractContainerMenu menu, TileEntityLaserRelayItem tile) {
        if (!ItemRelayP2P.isEnabled(tile) || ItemRelayP2P.isGoverning(tile)) return;
        for (Slot slot : menu.slots) {
            if (!(slot instanceof SlotFilter) || !slot.isActive()) continue;
            if (!slot.hasItem()) g.renderFakeItem(BARRIER, slot.x, slot.y);
            g.pose().pushPose();
            g.pose().translate(0, 0, 250);
            g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, OVERLAY);
            g.pose().popPose();
        }
    }
}
