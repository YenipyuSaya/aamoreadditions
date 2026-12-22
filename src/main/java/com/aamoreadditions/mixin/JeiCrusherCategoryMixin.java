package com.aamoreadditions.mixin;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.crusher.CrusherDynamicRecipes;
import com.aamoreadditions.crusher.CrushingRecipeExt;
import de.ellpeck.actuallyadditions.mod.crafting.CrushingRecipe;
import de.ellpeck.actuallyadditions.mod.jei.crusher.CrusherCategory;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Updates AA's JEI CrusherCategory to a 2x2 four-slot output display:
 * - Width 116, Height 93 (56x93 crop of gui_grinder_4slot.png centered at x=30);
 * - Left column probabilities (slots 0, 2) drawn to the left; right column (slots 1, 3) drawn to the right;
 * - Tag-backed outputs cycle through all candidate items and show their tag tooltip;
 */
@Mixin(value = CrusherCategory.class, remap = false)
public abstract class JeiCrusherCategoryMixin {
    @Unique private static final ResourceLocation AAMA$TEX =
            ResourceLocation.fromNamespaceAndPath(AAMoreAdditions.MODID, "textures/gui/gui_grinder_4slot.png");
    @Unique private static final int AAMA$BG_X = 30;
    @Unique private static final int AAMA$WIDTH = 116;
    @Unique private static final int AAMA$HEIGHT = 93;
    @Unique private static final int[][] AAMA$OUT_POS = {
            {AAMA$BG_X + 11, 55}, // slot 0: top-left
            {AAMA$BG_X + 29, 55}, // slot 1: top-right
            {AAMA$BG_X + 11, 73}, // slot 2: bottom-left
            {AAMA$BG_X + 29, 73}  // slot 3: bottom-right
    };

    @Unique private IDrawableStatic aama$bg;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void aamoreadditions$initBg(IGuiHelper helper, CallbackInfo ci) {
        this.aama$bg = helper.drawableBuilder(AAMA$TEX, 60, 13, 56, 93).build();
    }

    @Inject(method = "getWidth", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$width(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(AAMA$WIDTH);
    }

    @Inject(method = "getHeight", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$height(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(AAMA$HEIGHT);
    }

    @Inject(method = "setRecipe", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$setRecipe4Slots(IRecipeLayoutBuilder builder, CrushingRecipe recipe, IFocusGroup focuses, CallbackInfo ci) {
        builder.addSlot(RecipeIngredientRole.INPUT, AAMA$BG_X + 20, 8).addIngredients(recipe.getInput());
        List<CrushingRecipe.CrushingResult> outputs = CrushingRecipeExt.allOutputs(recipe);
        int limit = Math.min(4, outputs.size());
        for (int i = 0; i < limit; i++) {
            CrushingRecipe.CrushingResult r = outputs.get(i);
            if (r.stack().isEmpty()) continue;
            IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.OUTPUT, AAMA$OUT_POS[i][0], AAMA$OUT_POS[i][1]);
            String tag = CrushingRecipeExt.outputTag(recipe, i);
            if (tag != null) {
                List<Item> cands = CrusherDynamicRecipes.candidatesForTag(tag);
                if (!cands.isEmpty()) {
                    List<ItemStack> stacks = new ArrayList<>(cands.size());
                    for (Item item : cands) stacks.add(new ItemStack(item, r.stack().getCount()));
                    slot.addItemStacks(stacks);
                    slot.addRichTooltipCallback((v, t) -> t.add(
                            Component.translatable("jei.aamoreadditions.alloying.tag", "#" + tag).withStyle(ChatFormatting.GRAY)));
                } else {
                    slot.addItemStack(r.stack());
                }
            } else {
                slot.addItemStack(r.stack());
            }
        }
        ci.cancel();
    }

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$draw4Slots(CrushingRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY, CallbackInfo ci) {
        if (this.aama$bg != null) {
            this.aama$bg.draw(guiGraphics, AAMA$BG_X, 0);
        }
        Minecraft mc = Minecraft.getInstance();
        List<CrushingRecipe.CrushingResult> outputs = CrushingRecipeExt.allOutputs(recipe);
        int limit = Math.min(4, outputs.size());
        for (int i = 0; i < limit; i++) {
            CrushingRecipe.CrushingResult r = outputs.get(i);
            if (r.stack().isEmpty() || r.chance() >= 1.0F) continue;
            String pct = Math.round(r.chance() * 100.0F) + "%";
            int textY = AAMA$OUT_POS[i][1] + 4;
            if ((i & 1) == 0) {
                // Left column -> draw right-aligned to the left of the 2x2
                int w = mc.font.width(pct);
                guiGraphics.drawString(mc.font, pct, AAMA$OUT_POS[i][0] - 3 - w, textY, 0x404040, false);
            } else {
                // Right column -> draw left-aligned to the right of the 2x2
                guiGraphics.drawString(mc.font, pct, AAMA$OUT_POS[i][0] + 19, textY, 0x404040, false);
            }
        }
        ci.cancel();
    }
}
