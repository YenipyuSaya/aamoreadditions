package com.aamoreadditions.crusher;

import de.ellpeck.actuallyadditions.mod.crafting.CrushingRecipe;

import java.util.List;

/**
 * Mixin extension interface implemented by AA's {@link CrushingRecipe}:
 * exposes all up-to-4 outputs, optional duration multiplier (default 1, raw block = 8),
 * and optional per-output tag ids for same-tag OutputChoices resolution.
 */
public interface CrushingRecipeExt {
    List<CrushingRecipe.CrushingResult> aamoreadditions$allOutputs();

    int aamoreadditions$timeMultiplier();
    void aamoreadditions$setTimeMultiplier(int multiplier);

    /** Parallel to {@code aamoreadditions$allOutputs()}; null entry = fixed item, non-null = tag id like "c:dusts/iron". */
    List<String> aamoreadditions$outputTags();
    void aamoreadditions$setOutputTags(List<String> tags);

    static List<CrushingRecipe.CrushingResult> allOutputs(CrushingRecipe recipe) {
        if (recipe instanceof CrushingRecipeExt ext) return ext.aamoreadditions$allOutputs();
        return List.of(
                new CrushingRecipe.CrushingResult(recipe.getOutputOne(), recipe.getFirstChance()),
                new CrushingRecipe.CrushingResult(recipe.getOutputTwo(), recipe.getSecondChance())
        );
    }

    static int timeMultiplier(CrushingRecipe recipe) {
        return recipe instanceof CrushingRecipeExt ext ? Math.max(1, ext.aamoreadditions$timeMultiplier()) : 1;
    }

    static String outputTag(CrushingRecipe recipe, int index) {
        if (recipe instanceof CrushingRecipeExt ext) {
            List<String> tags = ext.aamoreadditions$outputTags();
            if (tags != null && index >= 0 && index < tags.size()) return tags.get(index);
        }
        return null;
    }
}
