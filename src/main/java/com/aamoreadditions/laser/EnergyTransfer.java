package com.aamoreadditions.laser;

import de.ellpeck.actuallyadditions.api.laser.IConnectionPair;
import de.ellpeck.actuallyadditions.api.laser.Network;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Energy laser-relay transfer for AAMA.
 * <ul>
 *   <li>Only the base-face neighbour interacts (pull and deliver).</li>
 *   <li>Receivers are found along connection paths (like fluid): an intermediate relay that is
 *       shut down by redstone or on a different channel blocks the path.</li>
 *   <li>Per-transfer source limit: active extraction and external push are both capped by the
 *       relay's effective extract amount (filled 0 = config cap).</li>
 *   <li>External push has a cooldown of extractRate ticks. Only real (non-simulate) pushes that
 *       accept FE count. Active extraction stays paused until push-in state changes (amount) or
 *       more than one cooldown passes without a real push. Push state is saved with the block.</li>
 *   <li>Active extraction is deferred to the end of the server level tick so a same-tick real
 *       push can cancel it before it runs.</li>
 *   <li>BOTH prefers extraction when other ports have demand; otherwise it acts as output.
 *       When demand is only other BOTH relays, earlier coordinate rank may send to later; later
 *       must not extract toward earlier.</li>
 *   <li>Several bases on one machine: even split while the machine has room for all planned
 *       inputs; otherwise only the best relay by coordinate order (Y, Z, X, smaller first)
 *       delivers, up to the remaining room, and the rest stays in the source.</li>
 * </ul>
 */
public final class EnergyTransfer {
    private static int epoch;

    /** Active extracts scheduled during BE ticks; flushed (or cancelled by a real push) at level tick end. */
    private static final Map<ServerLevel, Map<BlockPos, Integer>> PENDING_EXTRACT = new WeakHashMap<>();

    private EnergyTransfer() {}

    public static void invalidate() { epoch++; }

    /** Cancel a deferred active extract for this relay (e.g. a real push arrived the same tick). */
    public static void cancelPendingExtract(TileEntityLaserRelayEnergy tile) {
        Level level = tile.getLevel();
        if (!(level instanceof ServerLevel server)) return;
        Map<BlockPos, Integer> map = PENDING_EXTRACT.get(server);
        if (map != null) map.remove(tile.getBlockPos());
    }

    /** Run deferred active extracts that were not cancelled by a same-tick real push. */
    public static void flushPendingExtracts(ServerLevel server) {
        Map<BlockPos, Integer> map = PENDING_EXTRACT.remove(server);
        if (map == null || map.isEmpty()) return;
        for (Map.Entry<BlockPos, Integer> e : map.entrySet()) {
            BlockEntity be = server.getBlockEntity(e.getKey());
            if (!(be instanceof TileEntityLaserRelayEnergy tile)) continue;
            runActiveExtract(tile, e.getValue());
        }
    }

    static final class Node {
        final TileEntityLaserRelayEnergy tile;
        final BlockPos pos;
        List<Node> neighbours = new ArrayList<>();

        Node(TileEntityLaserRelayEnergy tile) {
            this.tile = tile;
            this.pos = tile.getBlockPos();
        }
    }

    static final class Cache {
        int epoch = -1;
        Network network;
        int change = -1;
        Map<BlockPos, Node> nodes = Map.of();
    }

    /** One delivery base: the relay, its base side, and the machine it touches. */
    record Target(TileEntityLaserRelayEnergy relay, Direction side, BlockPos machinePos) {}

    private static Cache cache(TileEntityLaserRelayEnergy tile) {
        EnergyRelayState s = EnergyRelay.state(tile);
        Object o = s.aamoreadditions$transferState();
        if (o instanceof Cache c) return c;
        Cache c = new Cache();
        s.aamoreadditions$setTransferState(c);
        return c;
    }

    private static Cache ensureCache(TileEntityLaserRelayEnergy origin, Network network) {
        Cache c = cache(origin);
        int change = network.changeAmount;
        if (c.epoch == epoch && c.network == network && c.change == change) return c;
        c.epoch = epoch;
        c.network = network;
        c.change = change;
        Level level = origin.getLevel();
        Map<BlockPos, Node> nodes = new HashMap<>();
        if (level != null) {
            Set<BlockPos> seen = new HashSet<>();
            for (IConnectionPair pair : network.connections) {
                for (BlockPos p : pair.getPositions()) {
                    if (p == null || !seen.add(p) || !level.hasChunkAt(p)) continue;
                    BlockEntity be = level.getBlockEntity(p);
                    if (be instanceof TileEntityLaserRelayEnergy relay) nodes.put(p, new Node(relay));
                }
            }
            for (IConnectionPair pair : network.connections) {
                BlockPos[] ends = pair.getPositions();
                if (ends[0] == null || ends[1] == null) continue;
                Node a = nodes.get(ends[0]);
                Node b = nodes.get(ends[1]);
                if (a == null || b == null) continue;
                if (LaserRelayCommon.channelMismatch(EnergyRelay.channel(a.tile), EnergyRelay.channel(b.tile))) continue;
                a.neighbours.add(b);
                b.neighbours.add(a);
            }
        }
        c.nodes = nodes;
        return c;
    }

    /** Relays reachable from start along channel-compatible links through redstone-active relays (start excluded). */
    private static List<Node> reachable(Cache c, TileEntityLaserRelayEnergy start) {
        List<Node> out = new ArrayList<>();
        Node s = c.nodes.get(start.getBlockPos());
        if (s == null) return out;
        Set<BlockPos> seen = new HashSet<>();
        ArrayList<Node> q = new ArrayList<>();
        seen.add(s.pos);
        q.add(s);
        String ch = EnergyRelay.channel(start);
        for (int i = 0; i < q.size(); i++) {
            Node u = q.get(i);
            for (Node v : u.neighbours) {
                if (!seen.add(v.pos)) continue;
                if (!EnergyRelay.isRedstoneActive(v.tile)) continue;
                if (LaserRelayCommon.channelMismatch(ch, EnergyRelay.channel(v.tile))) continue;
                q.add(v);
                out.add(v);
            }
        }
        return out;
    }

    private static IEnergyStorage machineCap(Level level, TileEntityLaserRelayEnergy relay) {
        BlockPos base = LaserRelayCommon.basePos(relay);
        if (!level.hasChunkAt(base)) return null;
        BlockEntity be = level.getBlockEntity(base);
        if (be == null || be instanceof TileEntityLaserRelay) return null;
        return level.getCapability(Capabilities.EnergyStorage.BLOCK, base, LaserRelayCommon.baseTouchFace(relay));
    }

    private static boolean canReceiveNow(Level level, TileEntityLaserRelayEnergy relay) {
        IEnergyStorage cap = machineCap(level, relay);
        return cap != null && cap.canReceive() && cap.receiveEnergy(Integer.MAX_VALUE, true) > 0;
    }

    private static int compareRelayRank(TileEntityLaserRelayEnergy a, TileEntityLaserRelayEnergy b) {
        BlockPos pa = a.getBlockPos();
        BlockPos pb = b.getBlockPos();
        return EnergyShareMath.compareRank(
                new int[]{pa.getY(), pa.getZ(), pa.getX()},
                new int[]{pb.getY(), pb.getZ(), pb.getX()});
    }

    /**
     * Demand seen by {@code relay}: some reachable other port whose base can accept energy now.
     * When demand includes any non-BOTH receiver, behaviour is unchanged (OUTPUT_ONLY counts;
     * BOTH counts only when that BOTH would itself accept — recursive).
     * When demand is solely other BOTH relays: earlier coordinate rank (Y,Z,X smaller first) may
     * send to a later-ranked BOTH; a later-ranked BOTH does not treat an earlier one as demand.
     */
    private static boolean hasDemand(Cache c, Level level, TileEntityLaserRelayEnergy relay, Set<BlockPos> visiting) {
        boolean anyOutputOnly = false;
        List<TileEntityLaserRelayEnergy> bothReceivers = new ArrayList<>();
        for (Node n : reachable(c, relay)) {
            TileEntityLaserRelayEnergy r = n.tile;
            Mode m = EnergyRelay.mode(r);
            if (m == Mode.INPUT_ONLY) continue;
            if (!canReceiveNow(level, r)) continue;
            if (m == Mode.OUTPUT_ONLY) anyOutputOnly = true;
            else bothReceivers.add(r);
        }

        if (anyOutputOnly) {
            // Non-BOTH is part of demand: keep previous recursive BOTH rule.
            for (Node n : reachable(c, relay)) {
                TileEntityLaserRelayEnergy r = n.tile;
                Mode m = EnergyRelay.mode(r);
                if (m == Mode.INPUT_ONLY) continue;
                if (!canReceiveNow(level, r)) continue;
                if (m == Mode.OUTPUT_ONLY) return true;
                if (!visiting.add(n.pos)) continue;
                boolean otherDemand = hasDemand(c, level, r, visiting);
                visiting.remove(n.pos);
                if (!otherDemand) return true;
            }
            return false;
        }

        // Demand consists solely of other BOTH relays (or none).
        for (TileEntityLaserRelayEnergy r : bothReceivers) {
            // Earlier-ranked may send to later-ranked.
            if (compareRelayRank(relay, r) < 0) return true;
        }
        return false;
    }

    private static boolean bothAccepts(Cache c, Level level, TileEntityLaserRelayEnergy relay) {
        Set<BlockPos> visiting = new HashSet<>();
        visiting.add(relay.getBlockPos());
        return !hasDemand(c, level, relay, visiting);
    }

    // ------------------------------------------------------------------ active extraction

    public static void tick(TileEntityLaserRelayEnergy tile) {
        if (tile.getLevel() == null || tile.getLevel().isClientSide) return;
        if (!EnergyRelay.isRedstoneActive(tile)) return;
        Mode mode = EnergyRelay.mode(tile);
        if (mode == Mode.OUTPUT_ONLY) return; // does not pull from adjacent
        Level level = tile.getLevel();
        if (!(level instanceof ServerLevel server)) return;
        EnergyRelayState st = EnergyRelay.state(tile);
        int interval = Math.max(1, st.aamoreadditions$extractRate());
        long now = server.getGameTime();
        if (now % interval != 0) return;

        // Pause while a real push was seen within one cooldown; stop only after MORE than one
        // cooldown passes without another real push (push-in state: amount change is tracked on push).
        long lastPush = st.aamoreadditions$lastPushTick();
        if (lastPush != Long.MIN_VALUE && now >= lastPush && now - lastPush <= interval) return;

        Network network = tile.getNetwork();
        if (network == null) return;

        IEnergyStorage source = baseEnergy(server, tile, true);
        if (source == null || !source.canExtract()) return;

        int want = extractBudget(tile);
        if (want <= 0) return;
        int available = source.extractEnergy(want, true);

        if (mode == Mode.BOTH) {
            Cache c = ensureCache(tile, network);
            Set<BlockPos> visiting = new HashSet<>();
            visiting.add(tile.getBlockPos());
            boolean demand = hasDemand(c, level, tile, visiting);
            // No demand: act as output (receive from others), do not extract.
            if (!demand) return;
            // Demand but base empty: act as laser relay only.
            if (available <= 0) return;
        }
        if (available <= 0) return;
        // Defer until level tick end so a same-tick real push can cancel this extract.
        PENDING_EXTRACT.computeIfAbsent(server, k -> new HashMap<>()).put(tile.getBlockPos().immutable(), available);
    }

    /** Perform a deferred active extract (called from level tick end). */
    private static void runActiveExtract(TileEntityLaserRelayEnergy tile, int available) {
        if (tile.getLevel() == null || tile.getLevel().isClientSide) return;
        if (!EnergyRelay.isRedstoneActive(tile)) return;
        Level level = tile.getLevel();
        if (!(level instanceof ServerLevel server)) return;
        EnergyRelayState st = EnergyRelay.state(tile);
        int interval = Math.max(1, st.aamoreadditions$extractRate());
        long now = server.getGameTime();
        long lastPush = st.aamoreadditions$lastPushTick();
        if (lastPush != Long.MIN_VALUE && now >= lastPush && now - lastPush <= interval) return;
        IEnergyStorage source = baseEnergy(server, tile, true);
        if (source == null || !source.canExtract()) return;
        int can = Math.min(available, source.extractEnergy(available, true));
        if (can <= 0) return;
        int sent = transmit(tile, null, can, false, true);
        if (sent > 0) source.extractEnergy(sent, false);
    }

    /** Max FE moved away from the source per transfer (filled 0 = config cap; never above config cap). */
    public static int extractBudget(TileEntityLaserRelayEnergy tile) {
        int amount = EnergyRelay.state(tile).aamoreadditions$extractAmount();
        LaserRelayKind kind = LaserRelayKind.of(tile);
        int cap = LaserRelayConfig.extractCap(kind);
        if (amount == 0) return cap;
        if (cap != Integer.MAX_VALUE) return Math.min(amount, cap);
        return amount;
    }

    // ------------------------------------------------------------------ transmit

    /**
     * Replace AA's transferEnergyToReceiverInNeed. {@code from} is the side energy was pushed
     * into this relay (null for active pull). Returns FE counted as taken from the source
     * (including loss deduction when loss is on — matches AA's return meaning).
     */
    public static int transmit(TileEntityLaserRelayEnergy origin, Direction from, int maxTransfer,
                               boolean simulate, boolean activePull) {
        if (maxTransfer <= 0) return 0;
        if (!EnergyRelay.isRedstoneActive(origin)) return 0;
        Mode originMode = EnergyRelay.mode(origin);
        if (!activePull && originMode == Mode.OUTPUT_ONLY) return 0;
        Level level = origin.getLevel();
        if (level == null) return 0;

        if (!activePull) {
            // External push: cooldown = extractRate, limit = effective extract amount.
            // Only a real transfer (sent > 0, not simulate) counts as a detected push.
            EnergyRelayState st = EnergyRelay.state(origin);
            long now = level.getGameTime();
            int interval = Math.max(1, st.aamoreadditions$extractRate());
            long window = st.aamoreadditions$pushWindowTick();
            boolean sameTick = window != Long.MIN_VALUE && now == window;
            boolean cooling = window != Long.MIN_VALUE && now > window && now - window < interval;
            if (cooling) return 0;
            int used = sameTick ? st.aamoreadditions$pushWindowUsed() : 0;
            int budget = extractBudget(origin);
            int remaining = budget == Integer.MAX_VALUE ? Integer.MAX_VALUE : Math.max(0, budget - used);
            if (remaining <= 0) return 0;
            maxTransfer = Math.min(maxTransfer, remaining);
            int sent = transmitInner(origin, from, maxTransfer, simulate, false);
            if (!simulate && sent > 0) {
                // Real push: cancel any deferred active extract this tick, record push-in state.
                cancelPendingExtract(origin);
                st.aamoreadditions$setLastSeenPushTick(now);
                st.aamoreadditions$setLastPushAmount(sent);
                if (!sameTick) {
                    st.aamoreadditions$setPushWindowTick(now);
                    used = 0;
                }
                st.aamoreadditions$setPushWindowUsed((int) Math.min(Integer.MAX_VALUE, (long) used + sent));
            }
            return sent;
        }
        return transmitInner(origin, from, maxTransfer, simulate, true);
    }

    private static int transmitInner(TileEntityLaserRelayEnergy origin, Direction from, int maxTransfer,
                                     boolean simulate, boolean activePull) {
        Network network = origin.getNetwork();
        if (network == null) return 0;
        Level level = origin.getLevel();
        if (level == null) return 0;
        Cache c = ensureCache(origin, network);

        List<Target> live = new ArrayList<>();
        List<IEnergyStorage> caps = new ArrayList<>();
        String originCh = EnergyRelay.channel(origin);
        Direction originBase = LaserRelayCommon.facing(origin).getOpposite();
        List<Node> reach = reachable(c, origin);
        // The origin's own base can receive external pushes only if pushed from elsewhere (never the case: base face only).
        for (Node n : reach) {
            TileEntityLaserRelayEnergy r = n.tile;
            if (!EnergyRelay.isRedstoneActive(r)) continue;
            if (LaserRelayCommon.channelMismatch(originCh, EnergyRelay.channel(r))) continue;
            Mode m = EnergyRelay.mode(r);
            if (m == Mode.INPUT_ONLY) continue;
            if (m == Mode.BOTH && !bothAccepts(c, level, r)) continue;
            Direction baseSide = LaserRelayCommon.facing(r).getOpposite();
            IEnergyStorage cap = machineCap(level, r);
            if (cap == null || !cap.canReceive()) continue;
            if (cap.receiveEnergy(maxTransfer, true) <= 0) continue;
            live.add(new Target(r, baseSide, LaserRelayCommon.basePos(r)));
            caps.add(cap);
        }
        if (originBase == null) return 0;
        if (live.isEmpty()) return 0;

        // Group bases by machine.
        Map<BlockPos, List<Integer>> groups = new LinkedHashMap<>();
        for (int i = 0; i < live.size(); i++) {
            groups.computeIfAbsent(live.get(i).machinePos(), k -> new ArrayList<>()).add(i);
        }
        int g = groups.size();
        int[] weights = new int[g];
        int[] room = new int[g];
        List<List<Integer>> members = new ArrayList<>(groups.values());
        for (int k = 0; k < g; k++) {
            List<Integer> mem = members.get(k);
            weights[k] = mem.size();
            room[k] = caps.get(mem.get(0)).receiveEnergy(Integer.MAX_VALUE, true);
        }
        int[] slotMap = EnergyShareMath.expandSlots(weights);
        int[] canPerSlot = new int[slotMap.length];
        for (int i = 0; i < slotMap.length; i++) {
            int k = slotMap[i];
            // Multi-base machine: plan its full weighted share; room is applied afterwards so a
            // shortage caused by several bases is not redistributed to other machines.
            canPerSlot[i] = weights[k] > 1 ? Integer.MAX_VALUE : room[k];
        }
        List<EnergyShareMath.Share> plan = EnergyShareMath.plan(maxTransfer, weights, canPerSlot);
        int[] plannedPerGroup = new int[g];
        int[][] plannedPerBase = new int[g][];
        for (int k = 0; k < g; k++) plannedPerBase[k] = new int[members.get(k).size()];
        for (EnergyShareMath.Share sh : plan) {
            plannedPerGroup[slotMap[sh.slot()]] += sh.amount();
        }
        // Split each machine's planned total evenly over its bases (remainder to the best-ranked bases).
        for (int k = 0; k < g; k++) {
            int n = members.get(k).size();
            int[] order = rankOrder(live, members.get(k));
            int each = plannedPerGroup[k] / n;
            int rem = plannedPerGroup[k] % n;
            for (int i = 0; i < n; i++) plannedPerBase[k][order[i]] = each + (i < rem ? 1 : 0);
        }

        int transmitted = 0;
        for (int k = 0; k < g; k++) {
            if (plannedPerGroup[k] <= 0) continue;
            List<Integer> mem = members.get(k);
            int n = mem.size();
            int[] deliver = new int[n]; // by member index
            if (n == 1) {
                deliver[0] = Math.min(plannedPerGroup[k], room[k]);
            } else {
                int[][] coords = new int[n][3];
                for (int b = 0; b < n; b++) {
                    BlockPos p = live.get(mem.get(b)).relay().getBlockPos();
                    coords[b] = new int[]{p.getY(), p.getZ(), p.getX()};
                }
                deliver = EnergyShareMath.allocateSharedMachine(plannedPerBase[k], coords, room[k]);
            }
            for (int b = 0; b < n; b++) {
                int want = deliver[b];
                if (want <= 0) continue;
                int idx = mem.get(b);
                Target t = live.get(idx);
                IEnergyStorage cap = caps.get(idx);
                double highestLoss = Math.max(lossPct(t.relay()), lossPct(origin));
                int deduct = calcDeduction(want, highestLoss);
                if (deduct >= want) deduct = 0;
                int toSend = want - deduct;
                int actual = simulate ? Math.min(toSend, cap.receiveEnergy(toSend, true)) : cap.receiveEnergy(toSend, false);
                int counted = actual + (actual > 0 ? deduct : 0);
                transmitted += counted;
            }
        }
        return Math.min(transmitted, maxTransfer);
    }

    /** Member indices sorted by relay coordinate rank (Y, Z, X, smaller first). */
    private static int[] rankOrder(List<Target> live, List<Integer> mem) {
        Integer[] idx = new Integer[mem.size()];
        for (int i = 0; i < idx.length; i++) idx[i] = i;
        java.util.Arrays.sort(idx, (a, b) -> {
            BlockPos pa = live.get(mem.get(a)).relay().getBlockPos();
            BlockPos pb = live.get(mem.get(b)).relay().getBlockPos();
            return EnergyShareMath.compareRank(new int[]{pa.getY(), pa.getZ(), pa.getX()},
                    new int[]{pb.getY(), pb.getZ(), pb.getX()});
        });
        int[] out = new int[idx.length];
        for (int i = 0; i < idx.length; i++) out[i] = idx[i];
        return out;
    }

    private static double lossPct(TileEntityLaserRelayEnergy relay) {
        return LaserRelayConfig.energyLoss() ? relay.getLossPercentage() : 0;
    }

    private static int calcDeduction(int theoreticalReceived, double highestLoss) {
        if (!LaserRelayConfig.energyLoss() || highestLoss <= 0) return 0;
        return Mth.ceil(theoreticalReceived * (highestLoss / 100));
    }

    /** Energy storage of the base-face neighbour, or null. {@code extract} selects canExtract vs canReceive probe. */
    public static IEnergyStorage baseEnergy(ServerLevel level, TileEntityLaserRelayEnergy relay, boolean forExtract) {
        return machineCap(level, relay);
    }
}
