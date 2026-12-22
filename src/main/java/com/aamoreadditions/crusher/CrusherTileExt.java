package com.aamoreadditions.crusher;

import com.aamoreadditions.recipe.OutputChoices;

/**
 * Mixin extension interface implemented by AA's {@link de.ellpeck.actuallyadditions.mod.tile.TileEntityCrusher}.
 */
public interface CrusherTileExt {
    OutputChoices aamoreadditions$outputChoices();
    void aamoreadditions$chooseOutput(String tag, String item);
    int aamoreadditions$maxCrushTimeForLane(int lane);
}
