package com.aamoreadditions.phantomface;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Refreshes Universal Phantomface snapshots when a watched bound block or one of its neighbours notifies neighbours. */
@EventBusSubscriber(modid = com.aamoreadditions.AAMoreAdditions.MODID)
public final class UniversalPhantomfaceEvents {
    private UniversalPhantomfaceEvents() {}

    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var registry = UniversalPhantomfaceBlockEntity.WATCHERS;
        if (registry.watchedPositions() == 0) return;
        BlockPos pos = event.getPos();
        for (UniversalPhantomfaceBlockEntity face : registry.affected(level.dimension(), pos)) {
            if (!face.isRemoved()) face.refreshSnapshot();
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            UniversalPhantomfaceBlockEntity.WATCHERS.clearDimension(level.dimension());
        }
    }
}
