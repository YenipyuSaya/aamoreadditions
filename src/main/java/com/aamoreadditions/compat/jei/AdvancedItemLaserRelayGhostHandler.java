package com.aamoreadditions.compat.jei;

import com.aamoreadditions.client.screen.AdvancedItemLaserRelayScreen;
import com.aamoreadditions.menu.AdvancedItemLaserRelayMenu;
import com.aamoreadditions.p2p.ItemRelayP2P;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * JEI for the advanced item laser relay with P2P on: drag-and-drop onto any of the 24 P2P filter
 * slots, Shift+left-click into the first empty slot.
 */
public final class AdvancedItemLaserRelayGhostHandler implements IGhostIngredientHandler<AdvancedItemLaserRelayScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(AdvancedItemLaserRelayScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        AdvancedItemLaserRelayMenu menu = screen.getMenu();
        return ItemRelayJeiSupport.targets(screen, menu, menu.tile.getBlockPos(), AdvancedItemLaserRelayMenu.FILTER_SLOTS, ingredient);
    }

    @Override
    public <I> boolean quickMove(AdvancedItemLaserRelayScreen screen, ITypedIngredient<I> ingredient) {
        ItemStack stack = ItemRelayJeiSupport.itemOf(ingredient);
        if (stack == null) return false;
        AdvancedItemLaserRelayMenu menu = screen.getMenu();
        if (!ItemRelayP2P.isEnabled(menu.tile)) return false;
        ItemRelayJeiSupport.fillFirstEmpty(menu, menu.tile, ItemRelayP2P.p2pFilter(menu.tile),
                AdvancedItemLaserRelayMenu.FILTER_SLOTS, stack);
        return true;
    }

    @Override
    public void onComplete() {}
}
