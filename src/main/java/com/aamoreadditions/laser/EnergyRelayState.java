package com.aamoreadditions.laser;

/** Extra AAMA data mixed into every energy laser relay. */
public interface EnergyRelayState {
    int aamoreadditions$redstoneMode();
    void aamoreadditions$setRedstoneMode(int mode);

    int aamoreadditions$extractAmount();
    void aamoreadditions$setExtractAmount(int amount);

    int aamoreadditions$extractRate();
    void aamoreadditions$setExtractRate(int ticks);

    String aamoreadditions$channel();
    void aamoreadditions$setChannel(String channel);

    boolean aamoreadditions$isPowered();
    /** Server: copy AA isRedstonePowered into the synced field; returns true if it changed. */
    boolean aamoreadditions$updatePoweredSync();

    de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode aamoreadditions$getMode();
    void aamoreadditions$setMode(de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode mode);

    Object aamoreadditions$transferState();
    void aamoreadditions$setTransferState(Object state);

    /**
     * Game time of the last <em>real</em> external push (energy actually accepted).
     * {@link Long#MIN_VALUE} if never. Saved with the block.
     */
    long aamoreadditions$lastPushTick();
    void aamoreadditions$setLastSeenPushTick(long tick);

    /** FE accepted in the last real push call (for push-in state / amount-change tracking). Saved. */
    int aamoreadditions$lastPushAmount();
    void aamoreadditions$setLastPushAmount(int amount);

    /** Game time when the current external-push cooldown window opened. Saved. */
    long aamoreadditions$pushWindowTick();
    void aamoreadditions$setPushWindowTick(long tick);

    /** FE accepted from real external pushes within the current window. Saved. */
    int aamoreadditions$pushWindowUsed();
    void aamoreadditions$setPushWindowUsed(int used);
}
