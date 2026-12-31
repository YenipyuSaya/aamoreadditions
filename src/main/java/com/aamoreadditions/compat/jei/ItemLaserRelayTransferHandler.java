package com.aamoreadditions.compat.jei;

import com.aamoreadditions.menu.ItemLaserRelayMenu;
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
 * Universal "+" transfer for the regular item laser relay while P2P is on: records the recipe's
 * output items into empty P2P filter slots in order. No real items are moved.
 * With P2P off the button is hidden (internal error).
 */
public final class ItemLaserRelayTransferHandler implements IUniversalRecipeTransferHandler<ItemLaserRelayMenu> {
    private static final IRecipeTransferError HIDDEN = () -> IRecipeTransferError.Type.INTERNAL;

    @Override
    public Class<? extends ItemLaserRelayMenu> getContainerClass() {
        return ItemLaserRelayMenu.class;
    }

    @Override
    public Optional<MenuType<ItemLaserRelayMenu>> getMenuType() {
        return Optional.of(ModMenus.ITEM_LASER_RELAY.get());
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(ItemLaserRelayMenu menu, Object recipe,
                                                         IRecipeSlotsView recipeSlots, Player player,
                                                         boolean maxTransfer, boolean doTransfer) {
        if (!ItemRelayP2P.isEnabled(menu.tile)) return HIDDEN;
        if (!doTransfer) return null;
        List<ItemStack> outputs = ItemRelayJeiSupport.collectOutputItems(recipeSlots);
        for (ItemStack stack : outputs) {
            ItemRelayJeiSupport.fillFirstEmpty(menu, menu.tile, ItemRelayP2P.p2pFilter(menu.tile),
                    ItemLaserRelayMenu.FILTER_SLOTS, stack);
        }
        return null;
    }
}
