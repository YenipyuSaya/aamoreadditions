package com.aamoreadditions.compat.jei;

import com.aamoreadditions.menu.P2PFilterSlots;
import com.aamoreadditions.network.ModNetwork;
import de.ellpeck.actuallyadditions.mod.inventory.slot.SlotFilter;
import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Shared client-side logic for JEI on the item laser-relay filter slots. */
final class ItemRelayJeiSupport {
    private ItemRelayJeiSupport() {}

    /** Non-empty item stack carried by the JEI ingredient, or null. */
    @Nullable
    static ItemStack itemOf(ITypedIngredient<?> typed) {
        return typed.getIngredient(VanillaTypes.ITEM_STACK).filter(s -> !s.isEmpty()).orElse(null);
    }

    /** Drag targets: every active filter slot in {@code [0, count)}. Dropping sets that exact slot. */
    static <I> List<IGhostIngredientHandler.Target<I>> targets(AbstractContainerScreen<?> screen, AbstractContainerMenu menu,
                                                              BlockPos pos, int count, ITypedIngredient<I> ingredient) {
        if (itemOf(ingredient) == null) return Collections.emptyList();
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        List<IGhostIngredientHandler.Target<I>> targets = new ArrayList<>(count);
        for (int i = 0; i < count && i < menu.slots.size(); i++) {
            final int slotIndex = i;
            Slot slot = menu.slots.get(i);
            if (!(slot instanceof SlotFilter) || !slot.isActive()) continue;
            Rect2i area = new Rect2i(left + slot.x, top + slot.y, 16, 16);
            targets.add(new IGhostIngredientHandler.Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I accepted) {
                    if (!(accepted instanceof ItemStack stack) || stack.isEmpty()) return;
                    ItemStack one = stack.copyWithCount(1);
                    PacketDistributor.sendToServer(new ModNetwork.LaserItemFilterPayload(pos, slotIndex, one));
                    Slot target = menu.slots.get(slotIndex);
                    if (target instanceof SlotFilter && target.isActive()) target.set(one.copy());
                }
            });
        }
        return targets;
    }

    /**
     * Put {@code stack} into the first empty active P2P filter slot, unless it is already present
     * under the filter's equality rules (same rule as {@link P2PFilterSlots} shift-click).
     * Sends slot = -1 so the server picks the slot itself.
     */
    static boolean fillFirstEmpty(AbstractContainerMenu menu, TileEntityLaserRelayItem tile, @Nullable FilterSettings filter,
                                  int count, ItemStack stack) {
        if (filter == null || stack.isEmpty()) return false;
        if (P2PFilterSlots.alreadyPresent(filter, stack)) return false;
        for (int i = 0; i < count && i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (!(slot instanceof SlotFilter) || !slot.isActive() || slot.hasItem()) continue;
            ItemStack one = stack.copyWithCount(1);
            PacketDistributor.sendToServer(new ModNetwork.LaserItemFilterPayload(tile.getBlockPos(), -1, one));
            slot.set(one.copy());
            return true;
        }
        return false;
    }

    /** Product/output item stacks of the recipe, de-duplicated, in slot order. */
    static List<ItemStack> collectOutputItems(IRecipeSlotsView recipeSlots) {
        List<ItemStack> out = new ArrayList<>();
        for (IRecipeSlotView slot : recipeSlots.getSlotViews(RecipeIngredientRole.OUTPUT)) {
            List<ItemStack> inSlot = new ArrayList<>();
            slot.getDisplayedItemStack().filter(s -> !s.isEmpty()).ifPresent(inSlot::add);
            if (inSlot.isEmpty()) {
                slot.getItemStacks().filter(s -> !s.isEmpty()).forEach(inSlot::add);
            }
            for (ItemStack stack : inSlot) {
                boolean dup = out.stream().anyMatch(o -> ItemStack.isSameItemSameComponents(o, stack));
                if (!dup) out.add(stack.copyWithCount(1));
            }
        }
        return out;
    }
}
