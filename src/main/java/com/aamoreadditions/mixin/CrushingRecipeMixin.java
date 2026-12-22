package com.aamoreadditions.mixin;

import com.aamoreadditions.crusher.CrushingRecipeExt;
import de.ellpeck.actuallyadditions.mod.crafting.CrushingRecipe;
import net.minecraft.core.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = CrushingRecipe.class, remap = false)
public abstract class CrushingRecipeMixin implements CrushingRecipeExt {
    @Shadow protected NonNullList<CrushingRecipe.CrushingResult> outputs;

    @Unique private int aamoreadditions$timeMultiplier = 1;
    @Unique private List<String> aamoreadditions$outputTags = List.of();

    @Override
    public List<CrushingRecipe.CrushingResult> aamoreadditions$allOutputs() {
        List<CrushingRecipe.CrushingResult> list = new ArrayList<>(outputs.size());
        for (CrushingRecipe.CrushingResult r : outputs) {
            if (r != null && !r.stack().isEmpty()) {
                list.add(r);
            }
        }
        return list;
    }

    @Override
    public int aamoreadditions$timeMultiplier() {
        return aamoreadditions$timeMultiplier;
    }

    @Override
    public void aamoreadditions$setTimeMultiplier(int multiplier) {
        this.aamoreadditions$timeMultiplier = Math.max(1, multiplier);
    }

    @Override
    public List<String> aamoreadditions$outputTags() {
        return aamoreadditions$outputTags;
    }

    @Override
    public void aamoreadditions$setOutputTags(List<String> tags) {
        this.aamoreadditions$outputTags = tags == null ? List.of() : tags;
    }
}
