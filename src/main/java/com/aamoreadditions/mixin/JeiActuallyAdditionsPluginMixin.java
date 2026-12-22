package com.aamoreadditions.mixin;

import com.aamoreadditions.crusher.CrusherDynamicRecipes;
import de.ellpeck.actuallyadditions.mod.crafting.CrushingRecipe;
import de.ellpeck.actuallyadditions.mod.jei.JEIActuallyAdditionsPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Registers AAMA's dynamic & special Crusher recipes into AA's JEI Crushing category.
 * (Black Quartz Ore override replaces AA's base recipe in RecipeManager directly so no duplicates occur.)
 */
@Mixin(value = JEIActuallyAdditionsPlugin.class, remap = false)
public abstract class JeiActuallyAdditionsPluginMixin {
    @Inject(method = "registerRecipes", at = @At("TAIL"))
    private void aamoreadditions$registerDynamicCrusherRecipes(IRecipeRegistration registry, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        CrusherDynamicRecipes.rebuild(mc.level.getRecipeManager(), mc.level.registryAccess());
        var dynamic = CrusherDynamicRecipes.dynamicRecipes().stream().map(RecipeHolder::value).toList();
        if (!dynamic.isEmpty()) {
            registry.addRecipes(JEIActuallyAdditionsPlugin.CRUSHING, dynamic);
        }
    }
}
