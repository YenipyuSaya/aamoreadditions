package com.aamoreadditions.compat.jei;

import com.aamoreadditions.client.screen.FluidLaserRelayScreen;
import com.aamoreadditions.laser.FluidFilter;
import com.aamoreadditions.laser.FluidRelay;
import com.aamoreadditions.menu.FluidLaserRelayMenu;
import com.aamoreadditions.network.ModNetwork;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * JEI integration for the fluid laser-relay filter.
 * <ul>
 *   <li>Drag-and-drop ({@link #getTargetsTyped}): drop a fluid or fluid-bearing item onto any filter slot.</li>
 *   <li>Shift+left-click ({@link #quickMove}): record the fluid into the first empty filter slot.</li>
 * </ul>
 */
public final class FluidRelayGhostHandler implements IGhostIngredientHandler<FluidLaserRelayScreen> {
    @Override
    public <I> List<Target<I>> getTargetsTyped(FluidLaserRelayScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
        if (fluidId(ingredient) == null) return Collections.emptyList();
        FluidLaserRelayMenu menu = screen.getMenu();
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        List<Target<I>> targets = new ArrayList<>(FluidLaserRelayMenu.FILTER_SLOTS);
        for (int i = 0; i < FluidLaserRelayMenu.FILTER_SLOTS; i++) {
            final int slotIndex = i;
            Slot slot = menu.slots.get(i);
            Rect2i area = new Rect2i(left + slot.x, top + slot.y, 16, 16);
            targets.add(new Target<>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I accepted) {
                    ResourceLocation acceptedId = fluidIdOf(accepted);
                    if (acceptedId == null) return;
                    PacketDistributor.sendToServer(new ModNetwork.LaserFluidFilterPayload(
                            menu.tile.getBlockPos(), slotIndex, acceptedId.toString()));
                    FluidRelay.fluidFilter(menu.tile).set(slotIndex, acceptedId);
                    menu.refreshGhosts();
                }
            });
        }
        return targets;
    }

    @Override
    public <I> boolean quickMove(FluidLaserRelayScreen screen, ITypedIngredient<I> ingredient) {
        ResourceLocation id = fluidId(ingredient);
        if (id == null) return false;
        FluidLaserRelayMenu menu = screen.getMenu();
        var filter = FluidRelay.fluidFilter(menu.tile);
        if (filter.contains(id) || filter.nextEmpty() < 0) return true;
        PacketDistributor.sendToServer(new ModNetwork.LaserFluidFilterPayload(
                menu.tile.getBlockPos(), -1, id.toString()));
        int empty = filter.nextEmpty();
        if (empty >= 0) {
            filter.set(empty, id);
            menu.refreshGhosts();
        }
        return true;
    }

    @Override
    public void onComplete() {}

    @Nullable
    static <I> ResourceLocation fluidId(ITypedIngredient<I> typed) {
        return typed.getIngredient(NeoForgeTypes.FLUID_STACK).map(FluidRelayGhostHandler::idOf)
                .or(() -> typed.getIngredient(VanillaTypes.ITEM_STACK).map(FluidFilter::fluidFromItem))
                .orElse(null);
    }

    @Nullable
    static ResourceLocation fluidIdOf(Object ingredient) {
        if (ingredient instanceof FluidStack fs) return idOf(fs);
        if (ingredient instanceof ItemStack stack) return FluidFilter.fluidFromItem(stack);
        return null;
    }

    @Nullable
    static ResourceLocation idOf(FluidStack fs) {
        if (fs == null || fs.isEmpty() || fs.getFluid().isSame(Fluids.EMPTY)) return null;
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fs.getFluid());
        if (id == null || !BuiltInRegistries.FLUID.containsKey(id)) return null;
        // Record flowing fluids as their source.
        return FluidFilter.idOf(fs.getFluid());
    }
}
