package com.aamoreadditions.p2p;

import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;

/**
 * Extra P2P data mixed into every item laser relay (regular and advanced).
 * Regular relays get a 12-slot P2P filter; advanced relays get a separate 24-slot P2P filter
 * that is independent of AA's inbound/outbound lists.
 */
public interface ItemRelayP2PState {
    boolean aamoreadditions$isP2P();
    void aamoreadditions$setP2P(boolean enabled);

    /** The relay's own P2P filter (12 slots regular, 24 slots advanced). Never {@code null}. */
    FilterSettings aamoreadditions$p2pFilter();

    /** {@link P2PRedstoneMode} ordinal. */
    int aamoreadditions$redstoneMode();
    void aamoreadditions$setRedstoneMode(int mode);

    /** {@link P2PDistributionMode} ordinal. */
    int aamoreadditions$distMode();
    void aamoreadditions$setDistMode(int mode);

    /** {@link P2PIoMode} ordinal. */
    int aamoreadditions$ioMode();
    void aamoreadditions$setIoMode(int mode);

    /** Server-computed distribution-mode flags (synced): bit 0 = polling/split in effect, bit 1 = sync in effect. */
    int aamoreadditions$distFlags();
    void aamoreadditions$setDistFlags(int flags);

    /** Max items in one transfer to one Export relay on one line, all item types together (0 = unlimited, never negative). */
    int aamoreadditions$extractAmount();
    void aamoreadditions$setExtractAmount(int amount);

    /** Extract rate in ticks (always >= 1). */
    int aamoreadditions$extractRate();
    void aamoreadditions$setExtractRate(int ticks);

    /** Channel name ("" = none; at most 16 legal chat characters). Never {@code null}. */
    String aamoreadditions$channel();
    void aamoreadditions$setChannel(String channel);

    /** Saved polling pointer (index in the governor's OM list). Missing key loads as 0. */
    int aamoreadditions$pollPointer();
    void aamoreadditions$setPollPointer(int pointer);

    /** Filter/channel in effect (server computes, synced). See {@link ItemRelayP2PTransfer#updateGoverning}. */
    boolean aamoreadditions$governing();
    void aamoreadditions$setGoverning(boolean governing);

    /** Transient transfer cache owned by {@link ItemRelayP2PTransfer} (not saved). */
    Object aamoreadditions$transferState();
    void aamoreadditions$setTransferState(Object state);

    /** Redstone powered: AA's server-side {@code isRedstonePowered}, or the synced copy on the client. */
    boolean aamoreadditions$isPowered();

    /** Server: copy AA's powered flag into the synced field; true if it changed. */
    boolean aamoreadditions$updatePoweredSync();
}
