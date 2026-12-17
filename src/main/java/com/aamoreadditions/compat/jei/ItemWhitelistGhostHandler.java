package com.aamoreadditions.compat.jei;

import de.ellpeck.actuallyadditions.mod.inventory.ContainerLaserRelayItemWhitelist;
import de.ellpeck.actuallyadditions.mod.inventory.gui.GuiLaserRelayItemWhitelist;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;

import java.util.List;

/**
 * JEI for AA's advanced item laser-relay whitelist GUI (P2P off): drag-and-drop only, onto any of
 * the 24 filter slots (0..11 left/inbound, 12..23 right/outbound). Shift+left-click is not offered
 * (user decision: with two grids it is ambiguous which side to fill), so quickMove is not overridden.
 */
public final class ItemWhitelistGhostHandler implements IGhostIngredientHandler<GuiLaserRelayItemWhitelist> {
    static final int FILTER_SLOTS = 24;

    @Override
    public <I> List<Target<I>> getTargetsTyped(GuiLaserRelayItemWhitelist screen, ITypedIngredient<I> ingredient, boolean doStart) {
        ContainerLaserRelayItemWhitelist menu = screen.getMenu();
        return ItemRelayJeiSupport.targets(screen, menu, menu.tile.getBlockPos(), FILTER_SLOTS, ingredient);
    }

    @Override
    public void onComplete() {}
}
