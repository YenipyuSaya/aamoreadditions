package com.aamoreadditions.laser;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

@EventBusSubscriber(modid = com.aamoreadditions.AAMoreAdditions.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class LaserRelayConfigEvents {
    private LaserRelayConfigEvents() {}

    @SubscribeEvent
    public static void onReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != com.aamoreadditions.effect.UpgradeConfig.SPEC) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        server.execute(() -> {
            for (ServerLevel level : server.getAllLevels()) {
                LaserConnections.enforceAll(level);
            }
            EnergyTransfer.invalidate();
            FluidTransfer.invalidate();
        });
    }
}
