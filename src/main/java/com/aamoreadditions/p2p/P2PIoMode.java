package com.aamoreadditions.p2p;

/**
 * P2P I/O mode: Relay (routes only), Extract (EM, pulls from its container) or Export (OM,
 * pushes into its container). Stored as the ordinal; missing NBT = {@link #RELAY}.
 * {@code placeholder} is the temporary language-independent button label until real icons exist.
 */
public enum P2PIoMode {
    RELAY("relay", "R"),
    EXTRACT("extract", "Ex"),
    EXPORT("export", "Ep");

    public final String langKey;
    public final String placeholder;

    P2PIoMode(String id, String placeholder) {
        this.langKey = "gui.aamoreadditions.p2p.io." + id;
        this.placeholder = placeholder;
    }

    public static P2PIoMode of(int ordinal) {
        P2PIoMode[] v = values();
        return ordinal >= 0 && ordinal < v.length ? v[ordinal] : RELAY;
    }
}
