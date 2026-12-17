package com.aamoreadditions.laser;

import com.aamoreadditions.p2p.P2PDistribution;
import de.ellpeck.actuallyadditions.api.laser.IConnectionPair;
import de.ellpeck.actuallyadditions.api.laser.Network;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Fluid laser-relay transfer for AAMA.
 * Extractors: base has fluid handler and mode is BOTH or INPUT_ONLY (仅传出).
 * Receivers: base has fluid handler and mode is BOTH or OUTPUT_ONLY (仅传入).
 * Relays without a fluid interface on the base do not participate in mode judgement.
 */
public final class FluidTransfer {
    private static int epoch;

    private FluidTransfer() {}

    public static void invalidate() { epoch++; }

    static final class Node {
        final TileEntityLaserRelayFluids tile;
        final BlockPos pos;
        final boolean extractor;
        final boolean receiver;
        final boolean hasInterface;
        List<Node> neighbours = new ArrayList<>();

        Node(TileEntityLaserRelayFluids tile, boolean hasInterface) {
            this.tile = tile;
            this.pos = tile.getBlockPos();
            this.hasInterface = hasInterface;
            Mode m = FluidRelay.mode(tile);
            this.extractor = hasInterface && m != Mode.OUTPUT_ONLY;
            this.receiver = hasInterface && m != Mode.INPUT_ONLY;
        }
    }

    static final class Cache {
        int epoch = -1;
        Network network;
        int change = -1;
        Map<BlockPos, Node> nodes = Map.of();
    }

    private static Cache cache(TileEntityLaserRelayFluids tile) {
        FluidRelayState s = FluidRelay.state(tile);
        Object o = s.aamoreadditions$transferState();
        if (o instanceof Cache c) return c;
        Cache c = new Cache();
        s.aamoreadditions$setTransferState(c);
        return c;
    }

    public static void tick(TileEntityLaserRelayFluids tile) {
        Level level = tile.getLevel();
        if (level == null || level.isClientSide) return;
        if (!FluidRelay.isRedstoneActive(tile)) return;
        if (!(level instanceof ServerLevel server)) return;
        Mode mode = FluidRelay.mode(tile);
        if (mode == Mode.OUTPUT_ONLY) return;
        int interval = Math.max(1, FluidRelay.state(tile).aamoreadditions$extractRate());
        if (server.getGameTime() % interval != 0) return;
        if (!hasFluidInterface(server, tile)) return;

        Network network = tile.getNetwork();
        if (network == null) return;
        Cache c = ensureCache(tile, network);
        Node self = c.nodes.get(tile.getBlockPos());
        if (self == null || !self.extractor) return;

        if (syncGoverned(self)) {
            // Item-style forced sync: the whole counted extractor group waits until every member
            // is due and can move at least 1 mB, then all extract together in this tick.
            runSyncGroup(server, self);
            return;
        }
        extractOwn(server, self);
    }

    /**
     * One extraction cycle of {@code self}: drain its own base tank (up to its own extract amount)
     * and deliver to its receivers with its own effective distribution mode. Sy! delivers like
     * Nearest First (as the item relay's Sync does with Priority).
     */
    private static void extractOwn(ServerLevel server, Node self) {
        TileEntityLaserRelayFluids tile = self.tile;
        IFluidHandler source = baseFluid(server, tile);
        if (source == null) return;
        int budget = extractBudget(tile);
        if (budget <= 0) return;

        List<Node> receivers = collectReceivers(self);
        if (receivers.isEmpty()) return;

        // BOTH: prefer extraction only while another port needs something this base holds.
        // With demand but an empty base, or with no demand, do not extract (the relay only
        // passes fluid through as a path / receives from other extractors).
        if (FluidRelay.mode(tile) == Mode.BOTH && !hasDemand(server, self, source, receivers)) return;

        FluidDistMode dist = FluidRelay.effectiveDistMode(tile);
        if (dist == FluidDistMode.SYNC_FORCE) dist = FluidDistMode.NEAREST;
        sortReceivers(self, receivers, dist);

        // Drain tank-by-tank up to budget, distributing per mode.
        int left = budget;
        for (int tank = 0; tank < source.getTanks() && left > 0; tank++) {
            FluidStack avail = source.getFluidInTank(tank);
            if (avail.isEmpty()) continue;
            if (!extractAllowed(self, avail)) continue;
            int want = Math.min(left, avail.getAmount());
            FluidStack probe = avail.copy();
            probe.setAmount(want);
            FluidStack simulated = source.drain(probe, IFluidHandler.FluidAction.SIMULATE);
            if (simulated.isEmpty()) continue;
            int moved = distribute(server, self, receivers, dist, source, simulated);
            left -= moved;
        }
    }

    // ---- filters ---------------------------------------------------------------------------------

    /** Extract filter: applies when this relay takes fluid out of its base (INPUT_ONLY / BOTH). */
    private static boolean extractAllowed(Node n, FluidStack stack) {
        if (FluidRelay.mode(n.tile) == Mode.OUTPUT_ONLY) return true;
        FluidFilter f = FluidRelay.fluidFilter(n.tile);
        return f == null || f.check(stack);
    }

    /** Output filter: applies when fluid is sent into this relay's base (OUTPUT_ONLY / BOTH). */
    private static boolean outputAllowed(Node n, FluidStack stack) {
        if (FluidRelay.mode(n.tile) == Mode.INPUT_ONLY) return true;
        FluidFilter f = FluidRelay.fluidFilter(n.tile);
        return f == null || f.check(stack);
    }

    /**
     * Simulated room of {@code r}'s base for {@code ask}, 0 if its output filter rejects the fluid,
     * limited by {@link #balanceCap} for two BOTH relays on tanks that could pour back and forth.
     * Single capacity entry for demand checks and every distribution mode.
     */
    private static int room(ServerLevel level, Node origin, IFluidHandler source, Node r, FluidStack ask) {
        if (!outputAllowed(r, ask)) return 0;
        IFluidHandler sink = baseFluid(level, r.tile);
        if (sink == null) return 0;
        int accepted = sink.fill(ask, IFluidHandler.FluidAction.SIMULATE);
        int sinkAmount = matchingAmount(sink, ask);
        return Math.min(accepted, balanceCap(FluidRelay.mode(origin.tile), FluidRelay.mode(r.tile),
                matchingAmount(source, ask), sinkAmount,
                canReceiveBack(source, ask), canDrainBack(sink, ask)));
    }

    /**
     * Max mB {@code origin} may send to {@code receiver} per the BOTH anti-ping-pong rule,
     * {@link Integer#MAX_VALUE} when the rule does not apply. Between two BOTH relays whose bases
     * could pour fluid back and forth, fluid only flows from the side holding more to the side
     * holding less, at most half the difference, so both settle level and stop.
     */
    static int balanceCap(Mode originMode, Mode receiverMode,
                          int sourceAmount, int sinkAmount,
                          boolean sourceCanReceiveBack, boolean sinkCanDrainBack) {
        if (originMode != Mode.BOTH || receiverMode != Mode.BOTH) return Integer.MAX_VALUE;
        if (!sourceCanReceiveBack) return Integer.MAX_VALUE;
        if (sinkAmount > 0 && !sinkCanDrainBack) return Integer.MAX_VALUE;
        if (sourceAmount <= sinkAmount) return 0;
        return (sourceAmount - sinkAmount) / 2;
    }

    /** Total of fluid matching {@code ask} (same fluid and components) across all tanks, clamped to int. */
    private static int matchingAmount(IFluidHandler handler, FluidStack ask) {
        long total = 0;
        for (int t = 0; t < handler.getTanks(); t++) {
            FluidStack in = handler.getFluidInTank(t);
            if (!in.isEmpty() && FluidStack.isSameFluidSameComponents(in, ask)) total += in.getAmount();
        }
        return (int) Math.min(total, Integer.MAX_VALUE);
    }

    /**
     * Whether {@code source} could accept {@code ask} back. A source that is full cannot show it by
     * filling, so it counts as able to receive; only a source with free room that still refuses
     * 1 mB is treated as a fill-rejecting producer.
     */
    private static boolean canReceiveBack(IFluidHandler source, FluidStack ask) {
        FluidStack one = ask.copy();
        one.setAmount(1);
        if (source.fill(one, IFluidHandler.FluidAction.SIMULATE) > 0) return true;
        for (int t = 0; t < source.getTanks(); t++) {
            FluidStack in = source.getFluidInTank(t);
            int capacity = source.getTankCapacity(t);
            if (in.isEmpty() ? capacity > 0
                    : FluidStack.isSameFluidSameComponents(in, ask) && in.getAmount() < capacity) {
                return false; // free room, yet fill was refused
            }
        }
        return true; // full
    }

    private static boolean canDrainBack(IFluidHandler sink, FluidStack ask) {
        FluidStack one = ask.copy();
        one.setAmount(1);
        return !sink.drain(one, IFluidHandler.FluidAction.SIMULATE).isEmpty();
    }

    private static int fillSink(ServerLevel level, Node r, FluidStack got) {
        IFluidHandler sink = baseFluid(level, r.tile);
        return sink == null ? 0 : sink.fill(got, IFluidHandler.FluidAction.EXECUTE);
    }

    /** BOTH demand: some compatible receiver has room for at least 1 mB of a fluid in {@code source}. */
    private static boolean hasDemand(ServerLevel level, Node self, IFluidHandler source, List<Node> receivers) {
        List<Node> compatible = compatibleReceivers(self, receivers);
        if (compatible.isEmpty()) return false;
        for (int tank = 0; tank < source.getTanks(); tank++) {
            FluidStack avail = source.getFluidInTank(tank);
            if (avail.isEmpty() || !extractAllowed(self, avail)) continue;
            FluidStack one = avail.copy();
            one.setAmount(1);
            FluidStack can = source.drain(one, IFluidHandler.FluidAction.SIMULATE);
            if (can.isEmpty()) continue;
            for (Node r : compatible) {
                if (room(level, self, source, r, can) > 0) return true;
            }
        }
        return false;
    }

    private static List<Node> compatibleReceivers(Node extractor, List<Node> receivers) {
        String ch = FluidRelay.channel(extractor.tile);
        List<Node> compatible = new ArrayList<>();
        for (Node r : receivers) {
            if (!FluidRelay.isRedstoneActive(r.tile)) continue;
            if (LaserRelayCommon.channelMismatch(ch, FluidRelay.channel(r.tile))) continue;
            if (!r.receiver) continue;
            compatible.add(r);
        }
        return compatible;
    }

    // ---- forced sync (Sy!) -----------------------------------------------------------------------

    /** Sync groups that already ran on a tick, keyed by the group's first member (per level). */
    private static final Map<ServerLevel, Map<BlockPos, Long>> SYNC_RAN = new WeakHashMap<>();

    private static final Comparator<Node> BY_COORD = Comparator
            .comparingInt((Node n) -> n.pos.getY())
            .thenComparingInt(n -> n.pos.getZ())
            .thenComparingInt(n -> n.pos.getX());

    /**
     * Counted extractors for sync around {@code self}: every extractor that can feed at least one
     * Sy!-selected receiver that is in effect in {@code self}'s reachable section.
     * Empty if fewer than 2 such extractors (sync cannot activate).
     */
    private static List<Node> syncGroup(Node self) {
        List<Node> section = reachable(self);
        List<Node> syncReceivers = new ArrayList<>();
        for (Node n : section) {
            if (n.receiver && n.hasInterface
                    && FluidRelay.distMode(n.tile) == FluidDistMode.SYNC_FORCE
                    && (FluidRelay.state(n.tile).aamoreadditions$distFlags() & LaserRelayCommon.DIST_FLAG_SYNC) != 0) {
                syncReceivers.add(n);
            }
        }
        if (syncReceivers.isEmpty()) return List.of();
        // Fluid has no relay-mode gates: every section extractor can feed every section receiver.
        List<Node> ems = new ArrayList<>();
        for (Node n : section) {
            if (n.extractor && n.hasInterface) ems.add(n);
        }
        if (ems.size() < 2) return List.of();
        ems.sort(BY_COORD);
        return ems;
    }

    private static boolean due(ServerLevel level, Node n) {
        if (!FluidRelay.isRedstoneActive(n.tile)) return false;
        int interval = Math.max(1, FluidRelay.state(n.tile).aamoreadditions$extractRate());
        return level.getGameTime() % interval == 0;
    }

    /** Can this extractor move at least 1 mB of its own base fluid toward its receivers now? */
    private static boolean syncReady(ServerLevel level, Node em) {
        if (FluidRelay.mode(em.tile) == Mode.OUTPUT_ONLY) return false;
        IFluidHandler source = baseFluid(level, em.tile);
        if (source == null || extractBudget(em.tile) <= 0) return false;
        List<Node> receivers = collectReceivers(em);
        if (receivers.isEmpty()) return false;
        return hasDemand(level, em, source, receivers);
    }

    /**
     * This extractor waits on sync when it can feed at least one receiver that selected Sy! and
     * that selection is in effect (2+ extractors can feed that receiver). A pure extractor that
     * merely selected Sy! does not activate sync.
     */
    private static boolean syncGoverned(Node self) {
        if (!self.extractor) return false;
        List<Node> group = syncGroup(self);
        return !group.isEmpty() && groupContains(group, self);
    }

    private static boolean groupContains(List<Node> group, Node self) {
        for (Node n : group) if (n.pos.equals(self.pos)) return true;
        return false;
    }

    private static void runSyncGroup(ServerLevel level, Node self) {
        List<Node> group = syncGroup(self);
        if (group.isEmpty()) {
            // Sync not possible here: behave as Nearest First.
            extractOwn(level, self);
            return;
        }
        long now = level.getGameTime();
        Map<BlockPos, Long> ran = SYNC_RAN.computeIfAbsent(level, k -> new HashMap<>());
        BlockPos key = group.get(0).pos;
        Long t = ran.get(key);
        if (t != null && t == now) return; // group already ran this tick
        for (Node em : group) if (!due(level, em)) return;
        for (Node em : group) if (!syncReady(level, em)) return;
        ran.put(key, now);
        for (Node em : group) extractOwn(level, em);
    }

    private static int extractBudget(TileEntityLaserRelayFluids tile) {
        int amount = FluidRelay.state(tile).aamoreadditions$extractAmount();
        return amount == 0 ? Integer.MAX_VALUE : amount;
    }

    private static int distribute(ServerLevel level, Node extractor, List<Node> receivers,
                                  FluidDistMode mode, IFluidHandler source, FluidStack simulated) {
        if (!extractAllowed(extractor, simulated)) return 0;
        List<Node> compatible = compatibleReceivers(extractor, receivers);
        if (compatible.isEmpty()) return 0;

        if (mode == FluidDistMode.NEAREST || mode == FluidDistMode.FARTHEST) {
            return deliverPriority(level, extractor, source, simulated, compatible);
        }
        if (mode == FluidDistMode.POLLING || mode == FluidDistMode.POLLING_FORCE) {
            return deliverPolling(level, extractor, source, simulated, compatible, mode.isForce());
        }
        if (mode == FluidDistMode.SPLIT || mode == FluidDistMode.SPLIT_FORCE) {
            return deliverSplit(level, extractor, source, simulated, compatible, mode.isForce());
        }
        // Sy! never reaches here with its duplicating path; it delivers like Nearest First.
        return deliverPriority(level, extractor, source, simulated, compatible);
    }

    private static int deliverPriority(ServerLevel level, Node origin, IFluidHandler source, FluidStack simulated, List<Node> ordered) {
        int total = 0;
        int left = simulated.getAmount();
        for (Node r : ordered) {
            if (left <= 0) break;
            FluidStack ask = simulated.copy();
            ask.setAmount(left);
            int room = room(level, origin, source, r, ask);
            if (room <= 0) continue;
            FluidStack drainAsk = simulated.copy();
            drainAsk.setAmount(room);
            FluidStack got = source.drain(drainAsk, IFluidHandler.FluidAction.EXECUTE);
            if (got.isEmpty()) break;
            int filled = fillSink(level, r, got);
            // Drop undelivered remainder of this chunk.
            total += got.getAmount();
            left -= got.getAmount();
            if (filled < got.getAmount()) {
                // dropped
            }
        }
        return total;
    }

    private static int deliverPolling(ServerLevel level, Node extractor, IFluidHandler source,
                                      FluidStack simulated, List<Node> ordered, boolean force) {
        FluidRelayState st = FluidRelay.state(extractor.tile);
        int pointer = P2PDistribution.wrapPointer(st.aamoreadditions$pollPointer(), ordered.size());
        boolean[] can = new boolean[ordered.size()];
        int shipment = simulated.getAmount();
        for (int i = 0; i < ordered.size(); i++) {
            int room = room(level, extractor, source, ordered.get(i), simulated);
            can[i] = P2PDistribution.canAccept(room, shipment, force);
        }
        P2PDistribution.Poll poll = P2PDistribution.poll(pointer, can, force);
        st.aamoreadditions$setPollPointer(poll.nextPointer());
        extractor.tile.setChanged();
        if (poll.index() < 0) return 0;
        return deliverPriority(level, extractor, source, simulated, List.of(ordered.get(poll.index())));
    }

    private static int deliverSplit(ServerLevel level, Node origin, IFluidHandler source, FluidStack simulated,
                                    List<Node> ordered, boolean force) {
        int n = ordered.size();
        int available = simulated.getAmount();
        int per = available / n;
        int rem = available % n; // stay in source (never extracted as part of equal shares)
        if (per <= 0 && !force) {
            // too small to split evenly — fall back to priority with remainder left in source
            FluidStack one = simulated.copy();
            one.setAmount(available - rem);
            if (one.getAmount() <= 0) return 0;
            return deliverPriority(level, origin, source, one, ordered);
        }
        if (force) {
            // each must accept `per`
            for (Node r : ordered) {
                FluidStack ask = simulated.copy();
                ask.setAmount(per);
                if (room(level, origin, source, r, ask) < per) return 0;
            }
        }
        int total = 0;
        for (Node r : ordered) {
            if (per <= 0) break;
            FluidStack ask = simulated.copy();
            ask.setAmount(per);
            int room = room(level, origin, source, r, ask);
            if (room <= 0) continue;
            int want = force ? per : Math.min(per, room);
            FluidStack drainAsk = simulated.copy();
            drainAsk.setAmount(want);
            FluidStack got = source.drain(drainAsk, IFluidHandler.FluidAction.EXECUTE);
            if (got.isEmpty()) break;
            fillSink(level, r, got);
            total += got.getAmount();
        }
        return total;
    }

    private static void sortReceivers(Node extractor, List<Node> receivers, FluidDistMode mode) {
        Comparator<Node> byCoord = Comparator
                .comparingInt((Node n) -> n.pos.getY())
                .thenComparingInt(n -> n.pos.getZ())
                .thenComparingInt(n -> n.pos.getX());
        Comparator<Node> byDist = Comparator.comparingDouble(
                (Node n) -> n.pos.distSqr(extractor.pos));
        if (mode == FluidDistMode.FARTHEST) {
            receivers.sort(byDist.reversed().thenComparing(byCoord));
        } else {
            // Nearest First and other modes use nearest-then-coord as the base order
            receivers.sort(byDist.thenComparing(byCoord));
        }
    }

    private static List<Node> collectReceivers(Node start) {
        // All channel-compatible receivers reachable through redstone-active fluid relays.
        List<Node> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayList<Node> q = new ArrayList<>();
        seen.add(start.pos);
        q.add(start);
        String ch = FluidRelay.channel(start.tile);
        for (int i = 0; i < q.size(); i++) {
            Node u = q.get(i);
            for (Node v : u.neighbours) {
                if (!seen.add(v.pos)) continue;
                if (!FluidRelay.isRedstoneActive(v.tile)) continue;
                if (LaserRelayCommon.channelMismatch(ch, FluidRelay.channel(v.tile))) continue;
                q.add(v);
                if (v.receiver && v.hasInterface) out.add(v);
            }
        }
        // Include start itself if it is also a receiver (BOTH) — usually delivering to own base
        // during extract is skipped by using distinct extract/receive roles in distribute.
        return out;
    }

    public static boolean updateDistFlags(TileEntityLaserRelayFluids tile) {
        FluidRelayState s = FluidRelay.state(tile);
        Network network = tile.getNetwork();
        Cache c = cache(tile);
        int change = network == null ? -1 : network.changeAmount;
        // Always recompute when epoch/network changes; cheap enough for fluid networks.
        if (c.epoch == epoch && c.network == network && c.change == change
                && s.aamoreadditions$distFlags() != Integer.MIN_VALUE) {
            // still refresh flags below when cache rebuilt; fall through only on rebuild
        }
        if (network == null) {
            if (s.aamoreadditions$distFlags() == 0) return false;
            s.aamoreadditions$setDistFlags(0);
            return true;
        }
        ensureCache(tile, network);
        Node self = c.nodes.get(tile.getBlockPos());
        int flags = 0;
        if (self != null && FluidRelay.isRedstoneActive(tile)) {
            List<Node> section = reachable(self);
            long receivers = section.stream().filter(n -> n.receiver && n.hasInterface).count();
            long extractors = section.stream().filter(n -> n.extractor && n.hasInterface).count();
            if (self.extractor && receivers >= 2) flags |= LaserRelayCommon.DIST_FLAG_POLLING_SPLIT;
            // Sy! is selected on the receiver. In effect only when this receiver selected Sy! and
            // at least two extractors can feed it. Pure extractors selecting Sy! do not get this flag.
            if (self.receiver && self.hasInterface
                    && FluidRelay.distMode(tile) == FluidDistMode.SYNC_FORCE
                    && extractors >= 2)
                flags |= LaserRelayCommon.DIST_FLAG_SYNC;
        }
        if (flags == s.aamoreadditions$distFlags()) return false;
        s.aamoreadditions$setDistFlags(flags);
        return true;
    }

    private static List<Node> reachable(Node start) {
        List<Node> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayList<Node> q = new ArrayList<>();
        seen.add(start.pos);
        q.add(start);
        out.add(start);
        String ch = FluidRelay.channel(start.tile);
        for (int i = 0; i < q.size(); i++) {
            Node u = q.get(i);
            for (Node v : u.neighbours) {
                if (!seen.add(v.pos)) continue;
                if (!FluidRelay.isRedstoneActive(v.tile)) continue;
                if (LaserRelayCommon.channelMismatch(ch, FluidRelay.channel(v.tile))) continue;
                q.add(v);
                out.add(v);
            }
        }
        return out;
    }

    private static Cache ensureCache(TileEntityLaserRelayFluids origin, Network network) {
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
                    if (!(be instanceof TileEntityLaserRelayFluids relay)) continue;
                    boolean has = level instanceof ServerLevel sl && hasFluidInterface(sl, relay);
                    nodes.put(p, new Node(relay, has));
                }
            }
            for (IConnectionPair pair : network.connections) {
                BlockPos[] ends = pair.getPositions();
                if (ends[0] == null || ends[1] == null) continue;
                Node a = nodes.get(ends[0]);
                Node b = nodes.get(ends[1]);
                if (a == null || b == null) continue;
                if (LaserRelayCommon.channelMismatch(FluidRelay.channel(a.tile), FluidRelay.channel(b.tile))) continue;
                a.neighbours.add(b);
                b.neighbours.add(a);
            }
        }
        c.nodes = nodes;
        return c;
    }

    public static boolean hasFluidInterface(ServerLevel level, TileEntityLaserRelayFluids relay) {
        BlockPos base = LaserRelayCommon.basePos(relay);
        if (!level.isLoaded(base)) return false;
        BlockEntity be = level.getBlockEntity(base);
        if (be == null || be instanceof TileEntityLaserRelay) return false;
        return level.getCapability(Capabilities.FluidHandler.BLOCK, base, LaserRelayCommon.baseTouchFace(relay)) != null;
    }

    public static IFluidHandler baseFluid(ServerLevel level, TileEntityLaserRelayFluids relay) {
        BlockPos base = LaserRelayCommon.basePos(relay);
        if (!level.isLoaded(base)) return null;
        BlockEntity be = level.getBlockEntity(base);
        if (be == null || be instanceof TileEntityLaserRelay) return null;
        return level.getCapability(Capabilities.FluidHandler.BLOCK, base, LaserRelayCommon.baseTouchFace(relay));
    }

    /**
     * External fluid push into a fluid relay is disabled entirely: machines may not push fluid
     * into the relay's fluid capability (AA routes that through transmitFluid). Only the relay's
     * own active extraction from its base container moves fluid. Always returns 0, simulate and execute.
     */
    public static int transmitFill(TileEntityLaserRelayFluids origin, Direction from, FluidStack stack,
                                   IFluidHandler.FluidAction action) {
        return 0;
    }

    /** Fill empty filter slots from fluids present in tanks neighbouring this relay. */
    public static void smartFillFilter(TileEntityLaserRelayFluids tile) {
        Level level = tile.getLevel();
        if (!(level instanceof ServerLevel server)) return;
        FluidFilter filter = FluidRelay.fluidFilter(tile);
        for (Direction dir : Direction.values()) {
            BlockPos pos = tile.getBlockPos().relative(dir);
            if (!server.isLoaded(pos)) continue;
            IFluidHandler handler = server.getCapability(Capabilities.FluidHandler.BLOCK, pos, dir.getOpposite());
            if (handler == null) continue;
            for (int t = 0; t < handler.getTanks(); t++) {
                FluidStack stack = handler.getFluidInTank(t);
                if (stack.isEmpty()) continue;
                var id = FluidFilter.idOf(stack.getFluid());
                if (id == null || filter.contains(id)) continue;
                int empty = filter.nextEmpty();
                if (empty < 0) return;
                filter.set(empty, id);
            }
        }
        tile.setChanged();
        tile.sendUpdate();
    }
}
