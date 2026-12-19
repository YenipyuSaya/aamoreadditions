package com.aamoreadditions.laser;

import com.aamoreadditions.config.EnglishConfigBuilder;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server config root "Laser Relay" with Energy / Fluid / Item / Universal branches.
 * Registered into {@link com.aamoreadditions.effect.UpgradeConfig}'s SPEC builder during static init.
 */
public final class LaserRelayConfig {
    private LaserRelayConfig() {}

    public static ModConfigSpec.BooleanValue ENERGY_LOSS;

    public static ModConfigSpec.IntValue ENERGY_BASIC_MAX_CONNECTIONS;
    public static ModConfigSpec.IntValue ENERGY_BASIC_MAX_DISTANCE;
    public static ModConfigSpec.IntValue ENERGY_BASIC_EXTRACT_CAP;

    public static ModConfigSpec.IntValue ENERGY_ADVANCED_MAX_CONNECTIONS;
    public static ModConfigSpec.IntValue ENERGY_ADVANCED_MAX_DISTANCE;
    public static ModConfigSpec.IntValue ENERGY_ADVANCED_EXTRACT_CAP;

    public static ModConfigSpec.IntValue ENERGY_EXTREME_MAX_CONNECTIONS;
    public static ModConfigSpec.IntValue ENERGY_EXTREME_MAX_DISTANCE;

    public static ModConfigSpec.IntValue FLUID_MAX_CONNECTIONS;
    public static ModConfigSpec.IntValue FLUID_MAX_DISTANCE;

    public static ModConfigSpec.IntValue ITEM_BASIC_MAX_CONNECTIONS;
    public static ModConfigSpec.IntValue ITEM_BASIC_MAX_DISTANCE;
    public static ModConfigSpec.IntValue ITEM_ADVANCED_MAX_CONNECTIONS;
    public static ModConfigSpec.IntValue ITEM_ADVANCED_MAX_DISTANCE;

    public static ModConfigSpec.IntValue UNIVERSAL_MAX_CONNECTIONS;
    public static ModConfigSpec.IntValue UNIVERSAL_MAX_DISTANCE;

    public static final int DEF_ENERGY_BASIC_CONN = 8;
    public static final int DEF_ENERGY_ADVANCED_CONN = 16;
    public static final int DEF_ENERGY_EXTREME_CONN = 32;
    public static final int DEF_FLUID_CONN = 16;
    public static final int DEF_ITEM_BASIC_CONN = 16;
    public static final int DEF_ITEM_ADVANCED_CONN = 32;
    public static final int DEF_UNIVERSAL_CONN = 48;

    public static final int DEF_ENERGY_BASIC_DIST = 24;
    public static final int DEF_ENERGY_ADVANCED_DIST = 48;
    public static final int DEF_ENERGY_EXTREME_DIST = 72;
    public static final int DEF_FLUID_DIST = 32;
    public static final int DEF_ITEM_BASIC_DIST = 16;
    public static final int DEF_ITEM_ADVANCED_DIST = 32;
    public static final int DEF_UNIVERSAL_DIST = 96;

    public static final int DEF_ENERGY_BASIC_CAP = 4000;
    public static final int DEF_ENERGY_ADVANCED_CAP = 20000;

    /** Range upgrade: configuredDistance + ceil(configuredDistance * 0.5) + 20. */
    public static int rangedDistance(int configured) {
        if (configured < 1) configured = 1;
        int half = (configured + 1) / 2; // ceil(configured/2) for positive ints
        long sum = (long) configured + half + 20L;
        return sum > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) sum;
    }

    public static void build(ModConfigSpec.Builder b) {
        b.push("laser_relay");
        b.push("energy");
        ENERGY_LOSS = b.comment("If Energy Laser Relays should have energy loss (AAMA; default off).")
                .define("energy_loss", false);
        b.push("basic");
        ENERGY_BASIC_MAX_CONNECTIONS = b.comment("Maximum direct connections for a basic energy laser relay.")
                .defineInRange("max_connections", DEF_ENERGY_BASIC_CONN, 1, Integer.MAX_VALUE);
        ENERGY_BASIC_MAX_DISTANCE = b.comment("Default maximum connection distance for a basic energy laser relay.")
                .defineInRange("max_distance", DEF_ENERGY_BASIC_DIST, 2, Integer.MAX_VALUE);
        ENERGY_BASIC_EXTRACT_CAP = b.comment("Maximum extract amount (FE) for a basic energy laser relay. Also the GUI field maximum; entering this value equals entering 0 (maximum).")
                .defineInRange("extract_cap", DEF_ENERGY_BASIC_CAP, 1, Integer.MAX_VALUE);
        b.pop();
        b.push("advanced");
        ENERGY_ADVANCED_MAX_CONNECTIONS = b.comment("Maximum direct connections for an advanced energy laser relay.")
                .defineInRange("max_connections", DEF_ENERGY_ADVANCED_CONN, 1, Integer.MAX_VALUE);
        ENERGY_ADVANCED_MAX_DISTANCE = b.comment("Default maximum connection distance for an advanced energy laser relay.")
                .defineInRange("max_distance", DEF_ENERGY_ADVANCED_DIST, 2, Integer.MAX_VALUE);
        ENERGY_ADVANCED_EXTRACT_CAP = b.comment("Maximum extract amount (FE) for an advanced energy laser relay. Also the GUI field maximum; entering this value equals entering 0 (maximum).")
                .defineInRange("extract_cap", DEF_ENERGY_ADVANCED_CAP, 1, Integer.MAX_VALUE);
        b.pop();
        b.push("extreme");
        ENERGY_EXTREME_MAX_CONNECTIONS = b.comment("Maximum direct connections for an extreme energy laser relay.")
                .defineInRange("max_connections", DEF_ENERGY_EXTREME_CONN, 1, Integer.MAX_VALUE);
        ENERGY_EXTREME_MAX_DISTANCE = b.comment("Default maximum connection distance for an extreme energy laser relay.")
                .defineInRange("max_distance", DEF_ENERGY_EXTREME_DIST, 2, Integer.MAX_VALUE);
        b.pop();
        b.pop(); // energy

        b.push("fluid");
        FLUID_MAX_CONNECTIONS = b.comment("Maximum direct connections for a fluid laser relay.")
                .defineInRange("max_connections", DEF_FLUID_CONN, 1, Integer.MAX_VALUE);
        FLUID_MAX_DISTANCE = b.comment("Default maximum connection distance for a fluid laser relay.")
                .defineInRange("max_distance", DEF_FLUID_DIST, 2, Integer.MAX_VALUE);
        b.pop();

        b.push("item");
        b.push("basic");
        ITEM_BASIC_MAX_CONNECTIONS = b.comment("Maximum direct connections for a basic item laser relay.")
                .defineInRange("max_connections", DEF_ITEM_BASIC_CONN, 1, Integer.MAX_VALUE);
        ITEM_BASIC_MAX_DISTANCE = b.comment("Default maximum connection distance for a basic item laser relay.")
                .defineInRange("max_distance", DEF_ITEM_BASIC_DIST, 2, Integer.MAX_VALUE);
        b.pop();
        b.push("advanced");
        ITEM_ADVANCED_MAX_CONNECTIONS = b.comment("Maximum direct connections for an advanced item laser relay.")
                .defineInRange("max_connections", DEF_ITEM_ADVANCED_CONN, 1, Integer.MAX_VALUE);
        ITEM_ADVANCED_MAX_DISTANCE = b.comment("Default maximum connection distance for an advanced item laser relay.")
                .defineInRange("max_distance", DEF_ITEM_ADVANCED_DIST, 2, Integer.MAX_VALUE);
        b.pop();
        b.pop(); // item

        b.push("universal");
        UNIVERSAL_MAX_CONNECTIONS = b.comment("Maximum direct connections for a universal laser relay.")
                .defineInRange("max_connections", DEF_UNIVERSAL_CONN, 1, Integer.MAX_VALUE);
        UNIVERSAL_MAX_DISTANCE = b.comment("Default maximum connection distance for a universal laser relay.")
                .defineInRange("max_distance", DEF_UNIVERSAL_DIST, 2, Integer.MAX_VALUE);
        b.pop();
        b.pop(); // laser_relay
    }

    private static boolean loaded() {
        return com.aamoreadditions.effect.UpgradeConfig.SPEC.isLoaded();
    }

    public static boolean energyLoss() {
        return loaded() && ENERGY_LOSS.get();
    }

    public static int maxConnections(LaserRelayKind kind) {
        if (kind == null || !loaded()) return defaultConnections(kind);
        return switch (kind) {
            case ENERGY_BASIC -> ENERGY_BASIC_MAX_CONNECTIONS.get();
            case ENERGY_ADVANCED -> ENERGY_ADVANCED_MAX_CONNECTIONS.get();
            case ENERGY_EXTREME -> ENERGY_EXTREME_MAX_CONNECTIONS.get();
            case FLUID -> FLUID_MAX_CONNECTIONS.get();
            case ITEM_BASIC -> ITEM_BASIC_MAX_CONNECTIONS.get();
            case ITEM_ADVANCED -> ITEM_ADVANCED_MAX_CONNECTIONS.get();
            case UNIVERSAL -> UNIVERSAL_MAX_CONNECTIONS.get();
        };
    }

    public static int maxDistance(LaserRelayKind kind) {
        if (kind == null || !loaded()) return defaultDistance(kind);
        return switch (kind) {
            case ENERGY_BASIC -> ENERGY_BASIC_MAX_DISTANCE.get();
            case ENERGY_ADVANCED -> ENERGY_ADVANCED_MAX_DISTANCE.get();
            case ENERGY_EXTREME -> ENERGY_EXTREME_MAX_DISTANCE.get();
            case FLUID -> FLUID_MAX_DISTANCE.get();
            case ITEM_BASIC -> ITEM_BASIC_MAX_DISTANCE.get();
            case ITEM_ADVANCED -> ITEM_ADVANCED_MAX_DISTANCE.get();
            case UNIVERSAL -> UNIVERSAL_MAX_DISTANCE.get();
        };
    }

    /** Extract-amount GUI/config cap for basic/advanced energy; {@code Integer.MAX_VALUE} if none. */
    public static int extractCap(LaserRelayKind kind) {
        if (kind == null) return Integer.MAX_VALUE;
        if (!loaded()) {
            return switch (kind) {
                case ENERGY_BASIC -> DEF_ENERGY_BASIC_CAP;
                case ENERGY_ADVANCED -> DEF_ENERGY_ADVANCED_CAP;
                default -> Integer.MAX_VALUE;
            };
        }
        return switch (kind) {
            case ENERGY_BASIC -> ENERGY_BASIC_EXTRACT_CAP.get();
            case ENERGY_ADVANCED -> ENERGY_ADVANCED_EXTRACT_CAP.get();
            default -> Integer.MAX_VALUE;
        };
    }

    public static int defaultConnections(LaserRelayKind kind) {
        if (kind == null) return 16;
        return switch (kind) {
            case ENERGY_BASIC -> DEF_ENERGY_BASIC_CONN;
            case ENERGY_ADVANCED -> DEF_ENERGY_ADVANCED_CONN;
            case ENERGY_EXTREME -> DEF_ENERGY_EXTREME_CONN;
            case FLUID -> DEF_FLUID_CONN;
            case ITEM_BASIC -> DEF_ITEM_BASIC_CONN;
            case ITEM_ADVANCED -> DEF_ITEM_ADVANCED_CONN;
            case UNIVERSAL -> DEF_UNIVERSAL_CONN;
        };
    }

    public static int defaultDistance(LaserRelayKind kind) {
        if (kind == null) return 15;
        return switch (kind) {
            case ENERGY_BASIC -> DEF_ENERGY_BASIC_DIST;
            case ENERGY_ADVANCED -> DEF_ENERGY_ADVANCED_DIST;
            case ENERGY_EXTREME -> DEF_ENERGY_EXTREME_DIST;
            case FLUID -> DEF_FLUID_DIST;
            case ITEM_BASIC -> DEF_ITEM_BASIC_DIST;
            case ITEM_ADVANCED -> DEF_ITEM_ADVANCED_DIST;
            case UNIVERSAL -> DEF_UNIVERSAL_DIST;
        };
    }
}
