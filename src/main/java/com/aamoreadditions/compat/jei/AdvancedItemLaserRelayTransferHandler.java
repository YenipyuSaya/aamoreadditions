package com.aamoreadditions.compat.jei;

import com.aamoreadditions.menu.AdvancedItemLaserRelayMenu;
import com.aamoreadditions.menu.ModMenus;
import com.aamoreadditions.p2p.ItemRelayP2P;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Universal "+" transfer for the advanced item laser relay with P2P on: records the recipe's
 * output items into empty P2P filter slots (24) in order. No real items are moved.
 * Not registered for AA's whitelist GUI (P2P off), per user decision.
 */
public final class AdvancedItemLaserRelayTransferHandler implements IUniversalRecipeTransferHandler<AdvancedItemLaserRelayMenu> {
    private static final IRecipeTransferError HIDDEN = () -> IRecipeTransferError.Type.INTERNAL;

    @Override
    public Class<? extends AdvancedItemLaserRelayMenu> getContainerClass() {
        return AdvancedItemLaserRelayMenu.class;
    }

    @Override
    public Optional<MenuType<AdvancedItemLaserRelayMenu>> getMenuType() {
        return Optional.of(ModMenus.ADVANCED_ITEM_LASER_RELAY_P2P.get());
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(AdvancedItemLaserRelayMenu menu, Object recipe,
                                                         IRecipeSlotsView recipeSlots, Player player,
                                                         boolean maxTransfer, boolean doTransfer) {
        if (!ItemRelayP2P.isEnabled(menu.tile)) return HIDDEN;
        if (!doTransfer) return null;
        List<ItemStack> outputs = ItemRelayJeiSupport.collectOutputItems(recipeSlots);
        for (ItemStack stack : outputs) {
            ItemRelayJeiSupport.fillFirstEmpty(menu, menu.tile, ItemRelayP2P.p2pFilter(menu.tile),
                    AdvancedItemLaserRelayMenu.FILTER_SLOTS, stack);
        }
        return null;
    }
}
