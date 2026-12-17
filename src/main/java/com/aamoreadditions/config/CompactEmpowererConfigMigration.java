package com.aamoreadditions.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;

/**
 * One-time key rename for the Compact Empowerer (formerly "casing_cross").
 * Moves the legacy sections {@code casing_cross} (server config) and {@code slots.casing_cross}
 * (startup/common config) to {@code compact_empowerer} before NeoForge corrects the file, so customized
 * values survive the rename. If the new key already exists, the new value wins and the legacy key is dropped.
 */
public final class CompactEmpowererConfigMigration {
    public static final String LEGACY = "casing_cross";
    public static final String CURRENT = "compact_empowerer";

    private CompactEmpowererConfigMigration() {}

    /** @return true if the config was changed. Only touches the two known legacy locations. */
    public static boolean migrate(CommentedConfig config) {
        if (config == null) return false;
        boolean changed = move(config, LEGACY, CURRENT);
        Object slots = config.get("slots");
        if (slots instanceof CommentedConfig s) changed |= move(s, LEGACY, CURRENT);
        else if (slots instanceof UnmodifiableConfig) {
            // Unmodifiable sub-config: cannot migrate in place; leave it to the normal correction.
        }
        return changed;
    }

    private static boolean move(CommentedConfig parent, String from, String to) {
        if (!parent.contains(from)) return false;
        if (!parent.contains(to)) {
            Object value = parent.getRaw(from);
            parent.set(to, value);
            String comment = parent.getComment(from);
            if (comment != null) parent.setComment(to, comment);
        }
        parent.remove(from);
        return true;
    }
}
