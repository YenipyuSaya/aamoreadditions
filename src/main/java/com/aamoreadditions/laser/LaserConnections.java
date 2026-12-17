package com.aamoreadditions.laser;

import de.ellpeck.actuallyadditions.api.ActuallyAdditionsAPI;
import de.ellpeck.actuallyadditions.api.laser.IConnectionPair;
import de.ellpeck.actuallyadditions.api.laser.Network;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import io.netty.util.internal.ConcurrentSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Connection-limit and connection-order tracking for laser relays.
 * "Most recently made" uses a monotonic sequence recorded (in the dimension's {@link LaserConnectionOrderData})
 * when a connection is successfully added, whichever tool added it.
 */
public final class LaserConnections {
    /** Depth of AA network rebuilds (removeConnection / removeRelayFromNetwork re-add remaining pairs). */
    private static final ThreadLocal<int[]> REBUILD_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private LaserConnections() {}

    /** Key: canonical "x1,y1,z1|x2,y2,z2" with ordered positions. Dimension is implicit (per-dimension data). */
    public static String key(BlockPos a, BlockPos b) {
        BlockPos first = a;
        BlockPos second = b;
        if (a.asLong() > b.asLong()) {
            first = b;
            second = a;
        }
        return first.getX() + "," + first.getY() + "," + first.getZ()
                + "|" + second.getX() + "," + second.getY() + "," + second.getZ();
    }

    private static LaserConnectionOrderData data(Level level) {
        if (level instanceof ServerLevel server && !level.isClientSide) {
            return LaserConnectionOrderData.get(server);
        }
        return null;
    }

    /** Records order of a newly made connection; keeps an existing order (rebuilds re-add old pairs). */
    public static void recordIfAbsent(Level level, BlockPos a, BlockPos b) {
        LaserConnectionOrderData d = data(level);
        if (d != null) d.recordIfAbsent(key(a, b));
    }

    public static void forget(Level level, BlockPos a, BlockPos b) {
        LaserConnectionOrderData d = data(level);
        if (d != null) d.forget(key(a, b));
    }

    /** 0 when unknown / unrecorded (treated as oldest). */
    public static long sequence(Level level, BlockPos a, BlockPos b) {
        LaserConnectionOrderData d = data(level);
        return d == null ? 0L : d.sequence(key(a, b));
    }

    // ---- rebuild tracking (called from LaserRelayConnectionHandlerMixin) ----

    public static void beginRebuild() {
        REBUILD_DEPTH.get()[0]++;
    }

    public static void endRebuild() {
        int[] d = REBUILD_DEPTH.get();
        if (d[0] > 0) d[0]--;
    }

    public static boolean isRebuilding() {
        return REBUILD_DEPTH.get()[0] > 0;
    }

    // ---- queries ----

    public static boolean areConnected(Level level, BlockPos a, BlockPos b) {
        if (level == null || level.isClientSide || a == null || b == null) return false;
        Network network = ActuallyAdditionsAPI.connectionHandler.getNetworkFor(a, level);
        if (network == null) return false;
        for (IConnectionPair pair : network.connections) {
            if (pair.contains(a) && pair.contains(b)) return true;
        }
        return false;
    }

    public static boolean inSameNetwork(Level level, BlockPos a, BlockPos b) {
        Network n = ActuallyAdditionsAPI.connectionHandler.getNetworkFor(a, level);
        return n != null && n == ActuallyAdditionsAPI.connectionHandler.getNetworkFor(b, level);
    }

    public static int connectionCount(Level level, BlockPos relay) {
        ConcurrentSet<IConnectionPair> set = ActuallyAdditionsAPI.connectionHandler.getConnectionsFor(relay, level);
        return set == null ? 0 : set.size();
    }

    public static boolean hasCapacity(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof TileEntityLaserRelay relay)) return false;
        LaserRelayKind kind = LaserRelayKind.of(relay);
        int max = LaserRelayConfig.maxConnections(kind);
        return connectionCount(level, pos) < max;
    }

    /**
     * Called before AA addConnection by wrenches (for the failure message). Returns false to block the
     * connection and optionally message the player when either end is at its connection cap.
     */
    public static boolean canConnect(Level level, BlockPos a, BlockPos b, Player player) {
        if (!hasCapacity(level, a) || !hasCapacity(level, b)) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.aamoreadditions.laser.max_connections"), true);
            }
            return false;
        }
        return true;
    }

    /** Distance judged by the relay blocks: within the smaller of both relays' current max range. */
    public static boolean canConnectDistance(Level level, BlockPos a, BlockPos b) {
        BlockEntity ba = level.getBlockEntity(a);
        BlockEntity bb = level.getBlockEntity(b);
        if (!(ba instanceof TileEntityLaserRelay ra) || !(bb instanceof TileEntityLaserRelay rb)) return false;
        long lowest = Math.min(ra.getMaxRange(), rb.getMaxRange());
        return a.distSqr(b) <= lowest * lowest;
    }

    /**
     * Authoritative check used by the addConnection mixin for any tool. Capacity failure shows the
     * max_connections message if a player is given; distance failure shows nothing here.
     */
    public static boolean tryAuthorizeConnection(Level level, BlockPos a, BlockPos b, Player player) {
        if (!canConnect(level, a, b, player)) return false;
        return canConnectDistance(level, a, b);
    }

    /**
     * Trim connections of {@code relay} down to the configured max, disconnecting the most
     * recently made links first. Also drops links beyond the current max range.
     */
    public static void enforceLimits(TileEntityLaserRelay relay) {
        Level level = relay.getLevel();
        if (level == null || level.isClientSide) return;
        BlockPos pos = relay.getBlockPos();
        LaserRelayKind kind = LaserRelayKind.of(relay);
        int maxConn = LaserRelayConfig.maxConnections(kind);
        int maxRange = relay.getMaxRange();
        long maxRangeSq = (long) maxRange * (long) maxRange;

        ConcurrentSet<IConnectionPair> set = ActuallyAdditionsAPI.connectionHandler.getConnectionsFor(pos, level);
        if (set == null || set.isEmpty()) return;

        List<IConnectionPair> pairs = new ArrayList<>(set);
        // Drop over-range first.
        for (IConnectionPair pair : pairs) {
            BlockPos[] ends = pair.getPositions();
            if (ends[0] == null || ends[1] == null) continue;
            if (ends[0].distSqr(ends[1]) > maxRangeSq) {
                ActuallyAdditionsAPI.connectionHandler.removeConnection(level, ends[0], ends[1]);
                forget(level, ends[0], ends[1]);
                bump(level, ends[0]);
                bump(level, ends[1]);
            }
        }

        set = ActuallyAdditionsAPI.connectionHandler.getConnectionsFor(pos, level);
        if (set == null) return;
        pairs = new ArrayList<>(set);
        if (pairs.size() <= maxConn) return;

        // Most recently made first; unrecorded (sequence 0) connections count as oldest.
        pairs.sort(Comparator.comparingLong((IConnectionPair p) -> {
            BlockPos[] ends = p.getPositions();
            return sequence(level, ends[0], ends[1]);
        }).reversed());

        int toRemove = pairs.size() - maxConn;
        for (int i = 0; i < toRemove; i++) {
            IConnectionPair pair = pairs.get(i);
            BlockPos[] ends = pair.getPositions();
            ActuallyAdditionsAPI.connectionHandler.removeConnection(level, ends[0], ends[1]);
            forget(level, ends[0], ends[1]);
            bump(level, ends[0]);
            bump(level, ends[1]);
        }
    }

    private static void bump(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof TileEntityLaserRelay relay) {
            relay.sendUpdate();
            relay.setChanged();
        }
    }

    /** Enforce limits on every loaded laser relay in the level (config reload). */
    public static void enforceAll(Level level) {
        if (level == null || level.isClientSide) return;
        // Walk known networks.
        for (var network : de.ellpeck.actuallyadditions.mod.data.WorldData.get(level).laserRelayNetworks) {
            java.util.Set<BlockPos> seen = new java.util.HashSet<>();
            for (IConnectionPair pair : network.connections) {
                for (BlockPos p : pair.getPositions()) {
                    if (p == null || !seen.add(p)) continue;
                    BlockEntity be = level.getBlockEntity(p);
                    if (be instanceof TileEntityLaserRelay relay) enforceLimits(relay);
                }
            }
        }
    }
}
