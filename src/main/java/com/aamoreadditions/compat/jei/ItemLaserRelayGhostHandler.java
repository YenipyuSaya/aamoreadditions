package com.aamoreadditions.compat.jei;

import com.aamoreadditions.client.screen.ItemLaserRelayScreen;
import com.aamoreadditions.menu.ItemLaserRelayMenu;
import com.aamoreadditions.p2p.ItemRelayP2P;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.List;

/**
 * JEI for the regular item laser relay. Only while P2P is on (otherwise there are no filter slots):
 * drag-and-drop onto any of the 12 P2P filter slots, Shift+left-click into the first empty slot.
 */
public final class ItemLaserRelayGhostHandler implements IGhostIngredientHandler<ItemLaserRelayScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(ItemLaserRelayScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        if (!screen.isP2P()) return Collections.emptyList();
        ItemLaserRelayMenu menu = screen.getMenu();
        return ItemRelayJeiSupport.targets(screen, menu, menu.tile.getBlockPos(), ItemLaserRelayMenu.FILTER_SLOTS, ingredient);
    }

    @Override
    public <I> boolean quickMove(ItemLaserRelayScreen screen, ITypedIngredient<I> ingredient) {
        if (!screen.isP2P()) return false;
        ItemStack stack = ItemRelayJeiSupport.itemOf(ingredient);
        if (stack == null) return false;
        ItemLaserRelayMenu menu = screen.getMenu();
        ItemRelayJeiSupport.fillFirstEmpty(menu, menu.tile, ItemRelayP2P.p2pFilter(menu.tile),
                ItemLaserRelayMenu.FILTER_SLOTS, stack);
        return true;
    }

    @Override
    public void onComplete() {}
}
