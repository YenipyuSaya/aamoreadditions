package com.aamoreadditions.p2p;

/** P2P relay response to redstone. Stored as the ordinal; missing NBT = {@link #ALWAYS}. */
public enum P2PRedstoneMode {
    ALWAYS("always"),
    WITH_SIGNAL("with_signal"),
    WITHOUT_SIGNAL("without_signal");

    public final String langKey;

    P2PRedstoneMode(String id) {
        this.langKey = "gui.aamoreadditions.p2p.redstone." + id;
    }

    public static P2PRedstoneMode of(int ordinal) {
        P2PRedstoneMode[] v = values();
        return ordinal >= 0 && ordinal < v.length ? v[ordinal] : ALWAYS;
    }

    public boolean isActive(boolean powered) {
        return switch (this) {
            case ALWAYS -> true;
            case WITH_SIGNAL -> powered;
            case WITHOUT_SIGNAL -> !powered;
        };
    }
}
