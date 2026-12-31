package com.aamoreadditions.chainsaw;

import com.aamoreadditions.drill.DrillColorPalette;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Identical 16 dye colours to the AA drill, with independent chainsaw item ids. */
public final class ChainsawColors {
    private static final Map<String, Integer> COLORS;
    static {
        var colors = new LinkedHashMap<String, Integer>();
        DrillColorPalette.allColors().forEach((path, color) ->
                colors.put("chainsaw_" + path.substring("drill_".length()), color));
        COLORS = Collections.unmodifiableMap(colors);
    }
    private ChainsawColors() {}
    public static Map<String,Integer> allColors() { return COLORS; }
    public static int colorForPath(String path) {
        return path == null ? DrillColorPalette.DEFAULT_LIGHT_BLUE :
                COLORS.getOrDefault(path, DrillColorPalette.DEFAULT_LIGHT_BLUE);
    }
}
