package com.aamoreadditions.laser;

import com.aamoreadditions.AAMoreAdditions;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Flushes deferred energy active-extracts at the end of each server level tick. */
@EventBusSubscriber(modid = AAMoreAdditions.MODID)
public final class EnergyTransferEvents {
    private EnergyTransferEvents() {}

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel server)) return;
        EnergyTransfer.flushPendingExtracts(server);
    }
}
