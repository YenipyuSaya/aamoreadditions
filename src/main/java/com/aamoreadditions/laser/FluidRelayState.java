package com.aamoreadditions.laser;

/** Extra AAMA data mixed into every fluid laser relay. */
public interface FluidRelayState {
    int aamoreadditions$redstoneMode();
    void aamoreadditions$setRedstoneMode(int mode);

    int aamoreadditions$distMode();
    void aamoreadditions$setDistMode(int mode);

    int aamoreadditions$distFlags();
    void aamoreadditions$setDistFlags(int flags);

    int aamoreadditions$extractAmount();
    void aamoreadditions$setExtractAmount(int amount);

    int aamoreadditions$extractRate();
    void aamoreadditions$setExtractRate(int ticks);

    String aamoreadditions$channel();
    void aamoreadditions$setChannel(String channel);

    int aamoreadditions$pollPointer();
    void aamoreadditions$setPollPointer(int pointer);

    boolean aamoreadditions$isPowered();
    boolean aamoreadditions$updatePoweredSync();

    de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode aamoreadditions$getMode();
    void aamoreadditions$setMode(de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode mode);

    Object aamoreadditions$transferState();
    void aamoreadditions$setTransferState(Object state);

    FluidFilter aamoreadditions$fluidFilter();
}
