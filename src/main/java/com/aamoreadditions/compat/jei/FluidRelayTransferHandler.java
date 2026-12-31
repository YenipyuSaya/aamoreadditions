package com.aamoreadditions.compat.jei;

import com.aamoreadditions.laser.FluidFilter;
import com.aamoreadditions.laser.FluidRelay;
import com.aamoreadditions.menu.FluidLaserRelayMenu;
import com.aamoreadditions.menu.ModMenus;
import com.aamoreadditions.network.ModNetwork;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Universal "+" transfer for the fluid laser-relay menu: while that GUI is open, every JEI recipe
 * page shows the button. Clicking it records qualifying product/output fluids into empty filter
 * slots in order — no real items are moved.
 */
public final class FluidRelayTransferHandler implements IUniversalRecipeTransferHandler<FluidLaserRelayMenu> {
    @Override
    public Class<? extends FluidLaserRelayMenu> getContainerClass() {
        return FluidLaserRelayMenu.class;
    }

    @Override
    public Optional<MenuType<FluidLaserRelayMenu>> getMenuType() {
        return Optional.of(ModMenus.FLUID_LASER_RELAY.get());
    }

    @Override
    public @Nullable IRecipeTransferError transferRecipe(FluidLaserRelayMenu menu, Object recipe,
                                                         IRecipeSlotsView recipeSlots, Player player,
                                                         boolean maxTransfer, boolean doTransfer) {
        List<ResourceLocation> fluids = collectOutputFluids(recipeSlots);
        if (fluids.isEmpty()) {
            // Nothing to write; still allow the button (no error highlight).
            return null;
        }
        if (!doTransfer) return null;

        var filter = FluidRelay.fluidFilter(menu.tile);
        for (ResourceLocation id : fluids) {
            if (filter.contains(id)) continue;
            int empty = filter.nextEmpty();
            if (empty < 0) break;
            PacketDistributor.sendToServer(new ModNetwork.LaserFluidFilterPayload(
                    menu.tile.getBlockPos(), empty, id.toString()));
            filter.set(empty, id);
        }
        menu.refreshGhosts();
        return null;
    }

    /** Product/output fluids of the recipe, de-duplicated, in slot order. */
    static List<ResourceLocation> collectOutputFluids(IRecipeSlotsView recipeSlots) {
        Set<ResourceLocation> ordered = new LinkedHashSet<>();
        for (IRecipeSlotView slot : recipeSlots.getSlotViews(RecipeIngredientRole.OUTPUT)) {
            for (ResourceLocation id : fluidsInSlot(slot)) {
                ordered.add(id);
            }
        }
        return new ArrayList<>(ordered);
    }

    private static List<ResourceLocation> fluidsInSlot(IRecipeSlotView slot) {
        List<ResourceLocation> out = new ArrayList<>();
        // Prefer the displayed ingredient when present; otherwise scan all.
        slot.getDisplayedIngredient(NeoForgeTypes.FLUID_STACK).map(FluidRelayGhostHandler::idOf).ifPresent(out::add);
        slot.getDisplayedItemStack().map(FluidFilter::fluidFromItem).ifPresent(out::add);
        if (!out.isEmpty()) return out;

        slot.getIngredients(NeoForgeTypes.FLUID_STACK).map(FluidRelayGhostHandler::idOf).forEach(id -> {
            if (id != null) out.add(id);
        });
        slot.getItemStacks().map(FluidFilter::fluidFromItem).forEach(id -> {
            if (id != null) out.add(id);
        });
        return out;
    }
}
