package com.aamoreadditions.p2p;

/**
 * P2P distribution setting. Stored as the ordinal; missing NBT = {@link #PRIORITY}.
 * The enum order is the saved ordinal order and must stay stable. The button cycles in a
 * separate order: Priority, Split, Force Split, Polling, Force Polling, Sync.
 * {@code placeholder} is the temporary language-independent button label until real icons exist.
 */
public enum P2PDistributionMode {
    PRIORITY("priority", "Pr"),
    POLLING("polling", "Po"),
    POLLING_FORCE("polling_force", "Po!"),
    SPLIT("split", "Sp"),
    SPLIT_FORCE("split_force", "Sp!"),
    SYNC_FORCE("sync_force", "Sy!");

    /** Button order (ordinals): Priority, Split, Force Split, Polling, Force Polling, Sync. */
    public static final int[] CYCLE = {0, 3, 4, 1, 2, 5};

    public final String langKey;
    public final String placeholder;

    P2PDistributionMode(String id, String placeholder) {
        this.langKey = "gui.aamoreadditions.p2p.dist." + id;
        this.placeholder = placeholder;
    }

    public static P2PDistributionMode of(int ordinal) {
        P2PDistributionMode[] v = values();
        return ordinal >= 0 && ordinal < v.length ? v[ordinal] : PRIORITY;
    }

    /** Next ordinal in the button cycle, {@code step} = +1 (left) or -1 (right). */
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
}
