package com.aamoreadditions.laser;

/**
 * Fluid laser-relay transfer logic. Stored as ordinal; missing NBT = {@link #NEAREST}.
 * Button cycle order: Nearest, Farthest, Polling, Force Polling, Split, Force Split, Force Sync.
 * Placeholders NF / FF / Po / Po! / Sp / Sp! / Sy! until real icons exist.
 */
public enum FluidDistMode {
    NEAREST("nearest", "NF"),
    FARTHEST("farthest", "FF"),
    POLLING("polling", "Po"),
    POLLING_FORCE("polling_force", "Po!"),
    SPLIT("split", "Sp"),
    SPLIT_FORCE("split_force", "Sp!"),
    SYNC_FORCE("sync_force", "Sy!");

    /** Button cycle order (ordinals). */
    public static final int[] CYCLE = {0, 1, 2, 3, 4, 5, 6};

    public final String langKey;
    public final String placeholder;

    FluidDistMode(String id, String placeholder) {
        this.langKey = "gui.aamoreadditions.laser.fluid.dist." + id;
        this.placeholder = placeholder;
    }

    public static FluidDistMode of(int ordinal) {
        FluidDistMode[] v = values();
        return ordinal >= 0 && ordinal < v.length ? v[ordinal] : NEAREST;
    }

    public static int cycle(int ordinal, int step) {
        int idx = 0;
        for (int i = 0; i < CYCLE.length; i++) if (CYCLE[i] == ordinal) idx = i;
        return CYCLE[Math.floorMod(idx + (step < 0 ? -1 : 1), CYCLE.length)];
    }

    public boolean isPollingOrSplit() {
        return this == POLLING || this == POLLING_FORCE || this == SPLIT || this == SPLIT_FORCE;
    }

    public boolean isForce() {
        return this == POLLING_FORCE || this == SPLIT_FORCE;
    }

    public boolean isDistanceOrder() {
        return this == NEAREST || this == FARTHEST;
    }
}
