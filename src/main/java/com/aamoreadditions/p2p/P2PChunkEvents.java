package com.aamoreadditions.p2p;

import com.aamoreadditions.AAMoreAdditions;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** Chunk load/unload of a chunk that holds an item relay invalidates cached P2P routes. */
@EventBusSubscriber(modid = AAMoreAdditions.MODID)
public final class P2PChunkEvents {
    private P2PChunkEvents() {}

    @SubscribeEvent
    public static void onLoad(ChunkEvent.Load event) {
        check(event);
    }

    @SubscribeEvent
    public static void onUnload(ChunkEvent.Unload event) {
        check(event);
    }

    private static void check(ChunkEvent event) {
        if (event.getLevel() == null || event.getLevel().isClientSide()) return;
        ChunkAccess chunk = event.getChunk();
        for (BlockPos pos : chunk.getBlockEntitiesPos()) {
            if (chunk.getBlockEntity(pos) instanceof TileEntityLaserRelayItem) {
                ItemRelayP2PTransfer.invalidate();
                return;
            }
        }
    }
}
