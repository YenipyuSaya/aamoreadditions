package com.aamoreadditions.client.drill;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client-side configuration for the 3D animated AA Drill remodel.
 */
public final class DrillClientConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue CLASSIC_TOOLS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        CLASSIC_TOOLS = builder
                .comment("For pragmatic players who don't like fancy animations, please turn it off.")
                .translation("aamoreadditions.configuration.classic_tools")
                .define("classic_tools", false);
        SPEC = builder.build();
    }

    private DrillClientConfig() {}

    public static boolean isClassicTools() {
        try {
            return SPEC.isLoaded() && CLASSIC_TOOLS.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }
}
