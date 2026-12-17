package com.aamoreadditions.p2p;

import de.ellpeck.actuallyadditions.api.laser.IConnectionPair;
import de.ellpeck.actuallyadditions.api.laser.Network;
import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityItemInterface;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.Set;

/**
 * P2P item transfer between item laser relays.
 *
 * <ul>
 *   <li>Only Extract relays do work, every {@code interval} ticks on aligned game ticks
 *   ({@code gameTime % interval == 0}), so extractors with the same interval fire in the same
 *   tick (needed for Sync). Relay and Export relays do nothing.</li>
 *   <li>Relay mode never touches a container. Extract/Export use only the container on the
 *   relay's base side (the block it is mounted on), through that one face.</li>
 *   <li>No buffer: each move simulates extraction and insertion first, then moves exactly that
 *   amount, per slot in bulk. Amounts come from the handlers, never from an assumed 64.
 *   The extract amount is the maximum number of items in one transfer to one Export relay
 *   on one line (0 = unlimited). Each OM on each line has its own such cap; all item types
 *   sent to that OM on that line share it.</li>
 *   <li>Routing follows {@link P2PRouting}: P2P-on, redstone-active, loaded relays only; same
 *   channel between Extract and Export (exact, case-sensitive, empty = its own channel), and
 *   every governing Relay-mode relay on the route must have that channel too. On one
 *   transfer line, only routes that visit that line's governor count: an RM that blocks
 *   the item blocks it on its own line, even if another route could reach the same
 *   exporter. Exporters are
 *   ordered by AA priority (higher first; ties: nearer exporter first by straight-line distance
 *   between the two relays, then lower Y, Z, X).</li>
 *   <li>Distribution: an extractor has a direct line (exporters reachable without passing a
 *   Relay-mode relay) and one independent line per Relay-mode relay; each line uses its
 *   governor's mode (Priority, Polling, Split, their Force variants, or Sync). See
 *   {@link P2PDistribution} and {@link P2PLinks}.</li>
 *   <li>Performance: the network graph, sorted exporter list and per-item destination lists
 *   are cached per extractor and rebuilt only when the global P2P epoch, the AA network
 *   object, or its change counter changes. The epoch is bumped by mode/channel/filter/
 *   redstone/priority changes and by chunk load/unload of chunks containing item relays.
 *   Capability lookups use {@link BlockCapabilityCache}. Smart sleep: an extractor with an
 *   interval below 20 ticks that moved nothing sleeps 20 ticks; intervals of 20 or more never
 *   sleep.</li>
 * </ul>
 */
public final class ItemRelayP2PTransfer {
    /** Empty P2P filter (no items in its slots) lets everything through, even on whitelist. */
    public static final boolean EMPTY_FILTER_PASSES_ALL = true;
    private static final int ITEM_CACHE_SIZE = 64;

    private static long epoch;

    private ItemRelayP2PTransfer() {}

    /** Invalidate every cached P2P route (cheap: one increment; caches rebuild lazily). */
    public static void invalidate() {
        epoch++;
    }

    // ---- per-relay state ---------------------------------------------------------------------

    /** One participating relay in an extractor's cached component. */
    static final class Node {
        final BlockPos pos;
        final TileEntityLaserRelayItem tile;
        final P2PRouting.Role role;
        final List<Node> neighbours = new ArrayList<>(4);
        BlockCapabilityCache<IItemHandler, Direction> cap;
        P2PExtraction.Sink<ItemStack> sink;
        /** EM only: Export relays whose farther duplicate direct link from this relay carries nothing. */
        final List<BlockPos> invalidOms = new ArrayList<>(2);

        Node(BlockPos pos, TileEntityLaserRelayItem tile, P2PRouting.Role role) {
            this.pos = pos;
            this.tile = tile;
            this.role = role;
        }
    }

    private static final P2PRouting.Graph<Node> GRAPH = new P2PRouting.Graph<>() {
        @Override public P2PRouting.Role role(Node n) { return n.role; }
        @Override public Iterable<Node> neighbours(Node n) { return n.neighbours; }
    };

    private static final P2PExtraction.Ops<ItemStack> OPS = new P2PExtraction.Ops<>() {
        @Override public int count(ItemStack s) { return s.getCount(); }
        @Override public ItemStack copyWithCount(ItemStack s, int c) { return s.copyWithCount(c); }
        @Override public boolean isEmpty(ItemStack s) { return s == null || s.isEmpty(); }
    };

    /** Item identity for the per-item cache (item + components, count ignored). */
    static final class ItemKey {
        ItemStack stack;
        int hash;
        ItemKey set(ItemStack s) { this.stack = s; this.hash = ItemStack.hashItemAndComponents(s); return this; }
        @Override public int hashCode() { return this.hash; }
        @Override public boolean equals(Object o) {
            return o instanceof ItemKey k && ItemStack.isSameItemSameComponents(this.stack, k.stack);
        }
    }

    /** Cached state of one Extract relay. Lives in the relay (not saved). */
    static final class State {
        long sleepUntil;
        /** Game tick this extractor's {@link #tick} last entered (dedupe duplicate ticker hooks). */
        long ranGameTick = Long.MIN_VALUE;
        // distribution lines
        long syncDeliveredTick = Long.MIN_VALUE;
        int syncDelivered;
        // distribution lines (extractor)
        List<Line> lines = List.of();
        // sync readiness, cached per line per tick
        final P2PDistribution.SyncReadyCache syncReady = new P2PDistribution.SyncReadyCache();
        /** Sync-group claims for this tick; kept across line-cache rebuilds (not cleared in ensureCache). */
        final P2PDistribution.SyncTickSet syncGroupClaim = new P2PDistribution.SyncTickSet();
        /** Sync lines this extractor already ran on this tick (member-side dedupe). */
        final P2PDistribution.SyncTickSet syncLineRan = new P2PDistribution.SyncTickSet();
        /** Per OM, per line: items still allowed this cycle (GUI extract amount). Shared across item types. */
        final P2PDistribution.OmLineBudgets omBudgets = new P2PDistribution.OmLineBudgets();
        long flagsEpoch = -1;
        Network flagsNetwork;
        int flagsNetworkChange;
        // governing flag cache (Relay-mode relays)
        long govEpoch = -1;
        Network govNetwork;
        int govNetworkChange;
        // route cache validity
        long cacheEpoch = -1;
        Network cacheNetwork;
        int cacheNetworkChange;
        Node self;
        List<Node> exporters = List.of();
        final LinkedHashMap<ItemKey, List<List<P2PExtraction.Sink<ItemStack>>>> perItem =
                new LinkedHashMap<>(16, 0.75f, true) {
                    @Override protected boolean removeEldestEntry(Map.Entry<ItemKey, List<List<P2PExtraction.Sink<ItemStack>>>> e) {
                        return size() > ITEM_CACHE_SIZE;
                    }
                };
        final ItemKey probe = new ItemKey();
        BlockCapabilityCache<IItemHandler, Direction> sourceCap;
        IItemHandler handler;
        TileEntityLaserRelayItem tile;

        final java.util.function.Consumer<ItemStack> overflow = stack -> {
            if (this.tile != null && this.tile.getLevel() != null)
                Block.popResource(this.tile.getLevel(), this.tile.getBlockPos(), stack);
        };

        List<P2PExtraction.Sink<ItemStack>> sinksFor(ItemStack stack, Line line) {
            List<List<P2PExtraction.Sink<ItemStack>>> hit = this.perItem.get(this.probe.set(stack));
            this.probe.stack = null;
            if (hit == null) {
                hit = computeSinks(this, stack);
                this.perItem.put(new ItemKey().set(stack.copyWithCount(1)), hit);
            }
            int i = this.lines.indexOf(line);
            return i >= 0 && i < hit.size() ? hit.get(i) : List.of();
        }
    }

    private static State state(TileEntityLaserRelayItem tile) {
        ItemRelayP2PState s = ItemRelayP2P.of(tile);
        Object o = s.aamoreadditions$transferState();
        if (o instanceof State st) return st;
        State st = new State();
        st.tile = tile;
        s.aamoreadditions$setTransferState(st);
        return st;
    }

    // ---- tick ----------------------------------------------------------------------------------

    /** Server tick for every item relay. Returns immediately unless this is a due P2P extractor. */
    public static void tick(TileEntityLaserRelayItem tile) {
        if (!ItemRelayP2P.isEnabled(tile) || ItemRelayP2P.ioMode(tile) != P2PIoMode.EXTRACT) return;
        if (!(tile.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        int interval = Math.max(1, ItemRelayP2P.extractRate(tile));
        if (!P2PRouting.isDue(now, interval)) return;
        State st = state(tile);
        // Same extractor must not run twice in one game tick (e.g. duplicate ticker hooks).
        if (st.ranGameTick == now) return;
        st.ranGameTick = now;
        if (now < st.sleepUntil) return;
        if (!ItemRelayP2P.isRedstoneActive(tile)) return;
        if (ensureCache(level, tile, st)) st.sleepUntil = 0;
        int delivered = 0;
        boolean[] syncWaiting = {false};
        IItemHandler handler = st.sourceCap == null ? null : st.sourceCap.getCapability();
        if (handler != null && !st.exporters.isEmpty()) {
            delivered = runLines(level, tile, st, handler, now, syncWaiting);
        }
        // Waiting for a sync group: no smart sleep (it could skip the group's common tick).
        if (st.syncDeliveredTick == now) delivered += st.syncDelivered;
        st.sleepUntil = syncWaiting[0] ? 0 : P2PRouting.sleepUntil(now, interval, delivered);
    }

    // ---- cache --------------------------------------------------------------------------------

    private static boolean participates(TileEntityLaserRelayItem relay) {
        return relay != null && !relay.isRemoved() && ItemRelayP2P.isEnabled(relay) && ItemRelayP2P.isRedstoneActive(relay);
    }

    /** Same rule as the grey laser: both ends governing and channels differ → not traversable. */
    private static boolean channelBlocksLink(TileEntityLaserRelayItem a, TileEntityLaserRelayItem b) {
        return P2PRouting.channelMismatch(
                ItemRelayP2P.isGoverning(a), ItemRelayP2P.channel(a),
                ItemRelayP2P.isGoverning(b), ItemRelayP2P.channel(b));
    }

    private static P2PRouting.Role role(TileEntityLaserRelayItem relay) {
        return switch (ItemRelayP2P.ioMode(relay)) {
            case EXTRACT -> P2PRouting.Role.EXTRACT;
            case EXPORT -> P2PRouting.Role.EXPORT;
            default -> P2PRouting.Role.RELAY;
        };
    }

    /** The relay's base side: the block it is mounted on, and the face of that block touching the relay. */
    static Direction facing(TileEntityLaserRelayItem relay) {
        BlockState bs = relay.getBlockState();
        return bs.hasProperty(BlockStateProperties.FACING) ? bs.getValue(BlockStateProperties.FACING) : Direction.UP;
    }

    /** True when the base face exposes an item handler (absence of interface excludes judgement). */
    static boolean hasItemInterface(TileEntityLaserRelayItem relay) {
        if (!(relay.getLevel() instanceof ServerLevel level)) return false;
        BlockCapabilityCache<IItemHandler, Direction> cap = containerCap(level, relay);
        return cap != null && cap.getCapability() != null;
    }

    private static BlockCapabilityCache<IItemHandler, Direction> containerCap(ServerLevel level, TileEntityLaserRelayItem relay) {
        Direction facing = facing(relay);
        BlockPos base = relay.getBlockPos().relative(facing.getOpposite());
        BlockEntity be = level.isLoaded(base) ? level.getBlockEntity(base) : null;
        // Like AA: relays and item interfaces are never containers for a relay.
        if (be instanceof TileEntityLaserRelay || be instanceof TileEntityItemInterface) return null;
        return BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, base, facing);
    }

    /** Rebuild the cached component/exporters if anything relevant changed. Returns true if rebuilt. */
    private static boolean ensureCache(ServerLevel level, TileEntityLaserRelayItem tile, State st) {
        Network network = tile.getNetwork();
        int change = network == null ? -1 : network.changeAmount;
        if (st.cacheEpoch == epoch && st.cacheNetwork == network && st.cacheNetworkChange == change
                && exportersStillValid(st)) return false;
        st.cacheEpoch = epoch;
        st.cacheNetwork = network;
        st.cacheNetworkChange = change;
        st.perItem.clear();
        st.syncReady.clear();
        st.exporters = List.of();
        st.sourceCap = containerCap(level, tile);
        st.self = new Node(tile.getBlockPos(), tile, P2PRouting.Role.EXTRACT);
        st.lines = List.of();
        if (network == null || st.sourceCap == null) return true;

        List<Node> exporters = new ArrayList<>();
        Map<BlockPos, Node> nodes = buildComponent(level, tile, network, exporters);
        st.self = nodes.get(tile.getBlockPos());
        BlockPos origin = tile.getBlockPos();
        exporters.sort(P2PRouting.<Node>exporterOrder(n -> n.tile.getPriority(),
                n -> n.pos.distSqr(origin), Comparator.comparing(n -> n.pos)));
        st.exporters = Collections.unmodifiableList(exporters);
        buildLines(st);
        return true;
    }

    /**
     * Server: is this relay's filter/channel in effect? Extract/Export: always (P2P on).
     * Relay mode: when there is at least one redstone-active P2P Extract/Export relay
     * connected directly, or through a consecutive chain of redstone-active P2P
     * Extract/Export relays (a Relay-mode, non-P2P, or redstone-off neighbour breaks
     * the chain). Recomputed only when the
     * epoch or the AA network changes. Returns true if the value changed (caller syncs).
     */
    public static boolean updateGoverning(TileEntityLaserRelayItem tile) {
        ItemRelayP2PState s = ItemRelayP2P.of(tile);
        boolean value;
        if (!ItemRelayP2P.isEnabled(tile)) value = false;
        else if (ItemRelayP2P.ioMode(tile) != P2PIoMode.RELAY) value = true;
        else {
            State st = state(tile);
            Network network = tile.getNetwork();
            int change = network == null ? -1 : network.changeAmount;
            if (st.govEpoch == epoch && st.govNetwork == network && st.govNetworkChange == change)
                return false;
            st.govEpoch = epoch;
            st.govNetwork = network;
            st.govNetworkChange = change;
            if (network == null) value = false;
            else {
                Map<BlockPos, List<BlockPos>> adj = new HashMap<>();
                for (IConnectionPair pair : network.connections) {
                    BlockPos[] ends = pair.getPositions();
                    if (ends[0] == null || ends[1] == null) continue;
                    adj.computeIfAbsent(ends[0], k -> new ArrayList<>()).add(ends[1]);
                    adj.computeIfAbsent(ends[1], k -> new ArrayList<>()).add(ends[0]);
                }
                var level = tile.getLevel();
                value = P2PRouting.hasActiveEndpoint(tile.getBlockPos(),
                        p -> adj.getOrDefault(p, List.of()),
                        p -> {
                            TileEntityLaserRelayItem r = ItemRelayP2P.loadedItemRelay(level, p);
                            return r != null && ItemRelayP2P.isEnabled(r) && ItemRelayP2P.ioMode(r) != P2PIoMode.RELAY;
                        },
                        p -> {
                            TileEntityLaserRelayItem r = ItemRelayP2P.loadedItemRelay(level, p);
                            return r != null && ItemRelayP2P.isRedstoneActive(r);
                        });
            }
        }
        if (value == s.aamoreadditions$governing()) return false;
        s.aamoreadditions$setGoverning(value);
        return true;
    }

    private static boolean exportersStillValid(State st) {
        for (Node n : st.exporters) if (n.tile.isRemoved()) return false;
        return true;
    }

    static boolean filterPasses(FilterSettings filter, ItemStack stack) {
        if (filter == null) return true;
        if (EMPTY_FILTER_PASSES_ALL && isEmpty(filter)) return true;
        return filter.check(stack);
    }

    private static boolean isEmpty(FilterSettings filter) {
        for (int i = 0; i < filter.filterInventory.getSlots(); i++)
            if (!filter.filterInventory.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    /**
     * Destinations for one item type, one list per line (same order as {@link State#lines}).
     * An OM is included on a line only if a passing route from the extractor to that OM
     * visits the line's governor; a detour that never goes through that governor does not
     * count for this line. Computed once per item per cache.
     */
    static List<List<P2PExtraction.Sink<ItemStack>>> computeSinks(State st, ItemStack stack) {
        if (st.lines.isEmpty() || st.exporters.isEmpty() || !filterPasses(ItemRelayP2P.p2pFilter(st.tile), stack))
            return List.of();
        String channel = ItemRelayP2P.channel(st.tile);
        // A governing Relay-mode relay must match the route's channel and pass the item.
        java.util.function.Predicate<Node> pass = n -> channel.equals(ItemRelayP2P.channel(n.tile))
                && filterPasses(ItemRelayP2P.p2pFilter(n.tile), stack);
        List<List<P2PExtraction.Sink<ItemStack>>> byLine = new ArrayList<>(st.lines.size());
        for (Line line : st.lines) {
            Set<Node> reach = P2PRouting.reachableExportersVia(GRAPH, st.self, line.governor, pass);
            List<P2PExtraction.Sink<ItemStack>> out = new ArrayList<>();
            for (Node x : line.oms)
                if (reach.contains(x) && filterPasses(ItemRelayP2P.p2pFilter(x.tile), stack)) out.add(x.sink);
            byLine.add(out.isEmpty() ? List.of() : out);
        }
        return byLine;
    }

    // =========================================================================================
    // Distribution lines and modes
    // =========================================================================================

    /**
     * One transfer line of an extractor. {@code governor} is the extractor itself (direct line,
     * reached without passing a Relay-mode relay) or the Relay-mode relay the line enters.
     * {@code oms} are the line's exporters in priority order; {@code nearest} in nearest-first
     * order (straight-line distance, then Y/Z/X).
     */
    static final class Line {
        final Node governor;
        final boolean direct;
        List<Node> oms = List.of();
        List<Node> nearest = List.of();
        /** EMs that must act together when the line's mode is Sync. */
        List<Node> syncGroup = List.of();
        /** True: this line's transfers go through a Sync relay and wait for {@link #syncGroup}. */
        boolean sync;

        Line(Node governor, boolean direct) { this.governor = governor; this.direct = direct; }
    }

    private static final Function<Node, Iterable<Node>> NEIGHBOURS = n -> n.neighbours;
    private static final Predicate<Node> IS_RM = n -> n.role == P2PRouting.Role.RELAY;

    private static boolean isEM(Node n) { return n.role == P2PRouting.Role.EXTRACT; }

    /**
     * Build the extractor's lines from its cached component. Sync only covers transfers that go
     * through the sync relay: on the direct line the OMs with Sync in effect form a sync line,
     * the other OMs stay a normal line on the extractor's own interval. A Relay-mode line is a
     * sync line only if that RM has Sync in effect and this extractor is one of its counted EMs.
     */
    private static void buildLines(State st) {
        Node e = st.self;
        List<Line> lines = new ArrayList<>();
        List<Node> directSection = P2PDistribution.section(e, NEIGHBOURS, IS_RM, null);
        List<P2PLinks.Link<Node>> blocked = new ArrayList<>();
        for (BlockPos p : e.invalidOms) {
            Node om = null;
            for (Node n : st.exporters) if (n.pos.equals(p)) { om = n; break; }
            if (om != null) blocked.add(new P2PLinks.Link<>(e, om));
        }
        List<Node> sectionOms = new ArrayList<>();
        for (Node n : st.exporters) if (directSection.contains(n)) sectionOms.add(n);
        List<Node> directOms = P2PLinks.directLineOms(directSection, st.exporters, e, blocked);
        List<Node> sectionEms = compatibleEms(directSection, e);
        // Split by Sync using every OM in the section. Duplicate-direct pruning only removes
        // farther EMs from the *normal* direct line; under Sync every counted EM must still
        // deliver to those OMs (path may go through the nearest EM).
        P2PDistribution.SyncSplit<Node> split = P2PDistribution.splitBySync(sectionOms,
                n -> sectionEms.size() >= 2 && syncSelectedInEffect(n));
        List<Node> normalOms = new ArrayList<>();
        for (Node n : split.normal()) if (directOms.contains(n)) normalOms.add(n);
        if (!normalOms.isEmpty()) {
            Line l = new Line(e, true);
            l.oms = normalOms;
            lines.add(l);
        }
        if (!split.sync().isEmpty()) {
            Line l = new Line(e, true);
            l.oms = split.sync();
            l.sync = true;
            l.syncGroup = sectionEms;
            lines.add(l);
        }
        // Relay-mode relays anywhere in the component. Each RM line is independent: an OM
        // reachable through several RMs is an exporter on every such line (no exclusive owner).
        java.util.Set<Node> seen = new java.util.HashSet<>();
        ArrayDeque<Node> q = new ArrayDeque<>();
        seen.add(e);
        q.add(e);
        List<Node> rms = new ArrayList<>();
        while (!q.isEmpty()) {
            Node u = q.poll();
            for (Node v : u.neighbours) {
                if (!seen.add(v)) continue;
                q.add(v);
                if (v.role == P2PRouting.Role.RELAY) rms.add(v);
            }
        }
        rms.sort(Comparator.comparing(n -> n.pos));
        for (Node rm : rms) {
            List<Node> sec = P2PDistribution.section(rm, NEIGHBOURS, IS_RM, null);
            List<Node> oms = P2PDistribution.relayLineOms(rm, NEIGHBOURS, IS_RM, st.exporters, e);
            if (oms.isEmpty()) continue;
            Line l = new Line(rm, false);
            l.oms = oms;
            List<Node> ems = compatibleEms(sec, rm);
            if (syncSelectedInEffect(rm) && ems.size() >= 2 && ems.contains(e)) {
                l.sync = true;
                l.syncGroup = ems;
            }
            lines.add(l);
        }
        BlockPos origin = e.pos;
        for (Line l : lines) {
            List<Node> near = new ArrayList<>(l.oms);
            near.sort(Comparator.<Node>comparingDouble(n -> n.pos.distSqr(origin)).thenComparing(n -> n.pos));
            l.nearest = near;
        }
        st.lines = lines;
    }

    /** Extract relays in {@code section} that can actually transfer with {@code governor} (channel match). */
    private static List<Node> compatibleEms(List<Node> section, Node governor) {
        List<Node> ems = P2PDistribution.compatible(section, ItemRelayP2PTransfer::isEM,
                ItemRelayP2P.isGoverning(governor.tile), ItemRelayP2P.channel(governor.tile),
                n -> ItemRelayP2P.isGoverning(n.tile), n -> ItemRelayP2P.channel(n.tile));
        ems.sort(Comparator.comparing(n -> n.pos));
        return ems;
    }

    private static boolean syncSelectedInEffect(Node n) {
        return ItemRelayP2P.distMode(n.tile) == P2PDistributionMode.SYNC_FORCE
                && (ItemRelayP2P.of(n.tile).aamoreadditions$distFlags() & ItemRelayP2P.DIST_FLAG_SYNC) != 0;
    }

    /** Effective mode of a line (the governor's selection, or Priority if not in effect). */
    private static P2PDistributionMode lineMode(Line l) {
        int flags = ItemRelayP2P.of(l.governor.tile).aamoreadditions$distFlags();
        return P2PDistribution.effective(ItemRelayP2P.distMode(l.governor.tile),
                (flags & ItemRelayP2P.DIST_FLAG_POLLING_SPLIT) != 0,
                (flags & ItemRelayP2P.DIST_FLAG_SYNC) != 0);
    }

    // ---- server flags for the GUI ---------------------------------------------------------------

    /**
     * Server: distribution-mode in-effect flags of any P2P relay.
     * bit 0 (polling/split): relay is RM or EM and its endpoint section has 2+ OMs
     * that can actually transfer on that line (channel-mismatched relays, the ones
     * with the grey laser, are not counted).
     * bit 1 (sync): relay is RM or OM and its endpoint section has 2+ such EMs.
     * A relay whose channel is not in effect is ignored for the mismatch check and
     * still counts. An OM (or EM) reachable through several RMs counts in each of
     * those RM sections; there is no exclusive owner. The graph includes participating
     * relays only (redstone-off break chains).
     */
    public static boolean updateDistFlags(TileEntityLaserRelayItem tile) {
        ItemRelayP2PState s = ItemRelayP2P.of(tile);
        State st = state(tile);
        Network network = tile.getNetwork();
        int change = network == null ? -1 : network.changeAmount;
        if (st.flagsEpoch == epoch && st.flagsNetwork == network && st.flagsNetworkChange == change) return false;
        st.flagsEpoch = epoch;
        st.flagsNetwork = network;
        st.flagsNetworkChange = change;
        int flags = 0;
        if (network != null && participates(tile) && tile.getLevel() instanceof ServerLevel level) {
            Map<BlockPos, Node> nodes = buildComponent(level, tile, network, null);
            Node self = nodes.get(tile.getBlockPos());
            if (self != null) {
                List<Node> section = P2PDistribution.section(self, NEIGHBOURS, IS_RM, null);
                boolean gov = ItemRelayP2P.isGoverning(tile);
                String ch = ItemRelayP2P.channel(tile);
                List<Node> oms = P2PDistribution.compatible(section,
                        n -> n.role == P2PRouting.Role.EXPORT && hasItemInterface(n.tile),
                        gov, ch, n -> ItemRelayP2P.isGoverning(n.tile), n -> ItemRelayP2P.channel(n.tile));
                List<Node> ems = P2PDistribution.compatible(section,
                        n -> n.role == P2PRouting.Role.EXTRACT && hasItemInterface(n.tile),
                        gov, ch, n -> ItemRelayP2P.isGoverning(n.tile), n -> ItemRelayP2P.channel(n.tile));
                // Farther duplicate direct links do not count on this EM's / this OM's direct line.
                if (self.role == P2PRouting.Role.EXTRACT) oms.removeIf(n -> self.invalidOms.contains(n.pos));
                if (self.role == P2PRouting.Role.EXPORT) ems.removeIf(n -> n.invalidOms.contains(self.pos));
                P2PRouting.Role r = self.role;
                if ((r == P2PRouting.Role.RELAY || r == P2PRouting.Role.EXTRACT) && oms.size() >= 2) flags |= ItemRelayP2P.DIST_FLAG_POLLING_SPLIT;
                if ((r == P2PRouting.Role.RELAY || r == P2PRouting.Role.EXPORT) && ems.size() >= 2) flags |= ItemRelayP2P.DIST_FLAG_SYNC;
            }
        }
        if (flags == s.aamoreadditions$distFlags()) return false;
        s.aamoreadditions$setDistFlags(flags);
        return true;
    }


    /**
     * Participating relays reachable from {@code start} (same-mode P2P, redstone-active, loaded),
     * with neighbours linked. Channel-mismatched (grey) lasers are not traversable and do not
     * join the neighbour lists. For an extractor, exporters are restricted to its channel and get sinks.
     */
    private static Map<BlockPos, Node> buildComponent(ServerLevel level, TileEntityLaserRelayItem start,
                                                      Network network, List<Node> exporters) {
        Map<BlockPos, List<BlockPos>> adjacency = new HashMap<>();
        for (IConnectionPair pair : network.connections) {
            BlockPos[] ends = pair.getPositions();
            if (ends[0] == null || ends[1] == null) continue;
            adjacency.computeIfAbsent(ends[0], k -> new ArrayList<>()).add(ends[1]);
            adjacency.computeIfAbsent(ends[1], k -> new ArrayList<>()).add(ends[0]);
        }
        Map<BlockPos, Node> nodes = new HashMap<>();
        Node self = new Node(start.getBlockPos(), start, role(start));
        nodes.put(self.pos, self);
        ArrayDeque<Node> queue = new ArrayDeque<>();
        queue.add(self);
        String channel = ItemRelayP2P.channel(start);
        while (!queue.isEmpty()) {
            Node u = queue.poll();
            for (BlockPos p : adjacency.getOrDefault(u.pos, List.of())) {
                Node v = nodes.get(p);
                if (v == null) {
                    TileEntityLaserRelayItem relay = ItemRelayP2P.loadedItemRelay(level, p);
                    if (!participates(relay)) continue;
                    // Grey (channel-mismatch) lasers are visual only: do not traverse or link them.
                    if (channelBlocksLink(u.tile, relay)) continue;
                    v = new Node(p, relay, role(relay));
                    nodes.put(p, v);
                    queue.add(v);
                    if (exporters != null && v.role == P2PRouting.Role.EXPORT && channel.equals(ItemRelayP2P.channel(relay))) {
                        v.cap = containerCap(level, relay);
                        if (v.cap != null) {
                            final BlockCapabilityCache<IItemHandler, Direction> cap = v.cap;
                            v.sink = (stack, sim) -> {
                                IItemHandler h = cap.getCapability();
                                return h == null ? stack : ItemHandlerHelper.insertItem(h, stack, sim);
                            };
                            exporters.add(v);
                        }
                    }
                } else if (channelBlocksLink(u.tile, v.tile)) {
                    continue;
                }
                if (!u.neighbours.contains(v)) u.neighbours.add(v);
                if (!v.neighbours.contains(u)) v.neighbours.add(u);
            }
        }
        pruneInvalidLinks(nodes);
        return nodes;
    }

    /**
     * Duplicate direct EM-OM links (see {@link P2PLinks}): computed once from the current
     * topology, deterministically. The farther edges are dropped so they carry no items
     * (the lasers still look normal) and remembered on the EM so its direct line omits them.
     */
    private static void pruneInvalidLinks(Map<BlockPos, Node> nodes) {
        List<P2PLinks.Link<Node>> invalid = P2PLinks.invalidDirectLinks(nodes.values(), NEIGHBOURS,
                ItemRelayP2PTransfer::isEM, n -> n.role == P2PRouting.Role.EXPORT,
                (a, b) -> a.pos.distSqr(b.pos), Comparator.comparing(n -> n.pos));
        for (P2PLinks.Link<Node> l : invalid) {
            l.em().neighbours.remove(l.om());
            l.om().neighbours.remove(l.em());
            l.em().invalidOms.add(l.om().pos);
        }
    }

    // ---- per-cycle execution -----------------------------------------------------------------

    /** Slot view of one source handler, restricted to the slots that held the current item type. */
    static final class SrcView implements P2PExtraction.Source<ItemStack> {
        IItemHandler h;
        int[] slots = new int[0];
        int n;
        @Override public int slots() { return n; }
        @Override public ItemStack get(int i) { return h.getStackInSlot(slots[i]); }
        @Override public ItemStack extract(int i, int amount, boolean sim) { return h.extractItem(slots[i], amount, sim); }
        @Override public ItemStack insertBack(int i, ItemStack stack) {
            ItemStack left = h.insertItem(slots[i], stack, false);
            return left.isEmpty() ? left : ItemHandlerHelper.insertItem(h, left, false);
        }
    }

    /** A sink with a quota (max items it may take this step). */
    static final class QuotaSink implements P2PExtraction.Sink<ItemStack> {
        P2PExtraction.Sink<ItemStack> inner;
        int quota;
        @Override public ItemStack insert(ItemStack stack, boolean sim) {
            if (quota <= 0) return stack;
            ItemStack part = stack.getCount() > quota ? stack.copyWithCount(quota) : stack;
            ItemStack rest = stack.getCount() > quota ? stack.copyWithCount(stack.getCount() - quota) : ItemStack.EMPTY;
            ItemStack rem = inner.insert(part, sim);
            int accepted = part.getCount() - (rem.isEmpty() ? 0 : rem.getCount());
            if (!sim) quota -= accepted;
            if (rem.isEmpty() && rest.isEmpty()) return ItemStack.EMPTY;
            int r = (rem.isEmpty() ? 0 : rem.getCount()) + (rest.isEmpty() ? 0 : rest.getCount());
            return stack.copyWithCount(r);
        }
    }

    private static final SrcView VIEW = new SrcView();
    private static final List<P2PExtraction.Sink<ItemStack>> ONE = new ArrayList<>(1);
    private static final List<P2PExtraction.Sink<ItemStack>> MANY = new ArrayList<>();
    private static final java.util.function.Function<ItemStack, List<P2PExtraction.Sink<ItemStack>>> ONE_FN = s -> ONE;
    private static final java.util.function.Function<ItemStack, List<P2PExtraction.Sink<ItemStack>>> MANY_FN = s -> MANY;

    /** Slots of {@code h} holding the same item type as {@code item}. */
    private static int collectSlots(SrcView v, IItemHandler h, ItemStack item) {
        v.h = h;
        if (v.slots.length < h.getSlots()) v.slots = new int[h.getSlots()];
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, item)) v.slots[n++] = i;
        }
        v.n = n;
        return n;
    }

    /** Items of {@code item}'s type that can be pulled from the source, capped by {@code limit}. */
    private static int available(SrcView v, int limit) {
        int total = 0;
        for (int i = 0; i < v.n && total < limit; i++) {
            ItemStack s = v.h.getStackInSlot(v.slots[i]);
            total += s.getCount();
        }
        return Math.min(total, limit);
    }

    /** How many of {@code count} items the sink can accept (simulated). */
    private static int capacity(P2PExtraction.Sink<ItemStack> sink, ItemStack item, int count) {
        if (count <= 0) return 0;
        ItemStack probe = item.copyWithCount(count);
        ItemStack rem = sink.insert(probe, true);
        return count - (rem.isEmpty() ? 0 : rem.getCount());
    }

    private static QuotaSink quota(int i) {
        return QUOTA_POOL.compute(i);
    }
    static final class Pool {
        final List<QuotaSink> list = new ArrayList<>();
        QuotaSink compute(int i) {
            while (list.size() <= i) list.add(new QuotaSink());
            return list.get(i);
        }
    }
    private static final Pool QUOTA_POOL = new Pool();

    /**
     * Run this extractor's lines (direct first, then Relay-mode lines by position). The extract
     * amount is a cap per transfer to one OM on one line; each OM and each line has its own
     * cap, shared by all item types of that transfer. Returns items delivered (for smart sleep).
     */
    private static int runLines(ServerLevel level, TileEntityLaserRelayItem tile, State st, IItemHandler src, long now, boolean[] syncWaiting) {
        st.handler = src;
        int delivered = 0;
        int cap = P2PRouting.budget(ItemRelayP2P.extractAmount(tile));
        try {
            for (Line line : st.lines) {
                if (line.sync) {
                    // A sync group runs once per tick, driven by its first due member; each EM uses its own cycle budget.
                    runSyncLine(level, line, now, syncWaiting);
                    continue;
                }
                delivered += runLine(tile, st, line, src, cap, now);
            }
        } finally {
            st.handler = null;
        }
        return delivered;
    }

    /** Allowed OMs of a line for {@code item}, in the given base order. */
    private static int allowedOnLine(State st, Line line, ItemStack item, List<Node> base, List<Node> out) {
        out.clear();
        List<P2PExtraction.Sink<ItemStack>> all = st.sinksFor(item, line);
        if (all.isEmpty()) return 0;
        for (Node n : base) if (line.oms.contains(n) && all.contains(n.sink)) out.add(n);
        return out.size();
    }
    private static final List<Node> ALLOWED = new ArrayList<>();

    /**
     * Run one line for one extractor. {@code cap} is the per-OM, per-line cap for the cycle;
     * item types share each OM's cap on this line, but different OMs do not share. Returns delivered.
     */
    private static int runLine(TileEntityLaserRelayItem tile, State st, Line line, IItemHandler src, int cap, long now) {
        P2PDistributionMode mode = lineMode(line);
        int delivered = 0;
        boolean pollingDone = false;
        for (int slot = 0; slot < src.getSlots(); slot++) {
            ItemStack item = src.getStackInSlot(slot);
            if (item.isEmpty()) continue;
            // skip if an earlier slot had the same type
            boolean dup = false;
            for (int k = 0; k < slot; k++) {
                ItemStack o = src.getStackInSlot(k);
                if (!o.isEmpty() && ItemStack.isSameItemSameComponents(o, item)) { dup = true; break; }
            }
            if (dup) continue;
            collectSlots(VIEW, src, item);
            int d;
            switch (mode) {
                case POLLING, POLLING_FORCE -> {
                    if (pollingDone) continue;
                    d = polling(st, line, item, cap, mode == P2PDistributionMode.POLLING_FORCE, now);
                    if (d >= 0) { delivered += d; pollingDone = true; }
                }
                case SPLIT, SPLIT_FORCE -> {
                    d = split(st, line, item, cap, mode == P2PDistributionMode.SPLIT_FORCE, now);
                    delivered += d;
                }
                default -> {
                    d = priority(st, line, item, cap, now);
                    delivered += d;
                }
            }
        }
        return delivered;
    }

    /**
     * Priority: walk allowed OMs high→low (ties already nearest-first). Each OM may receive up to
     * its own remaining cap on this line (the extract amount, minus what earlier item types of
     * this cycle already sent to that OM on this line). OMs do not share a budget. One
     * {@link P2PExtraction#run} so the once-per-cycle slot move cap still holds.
     */
    private static int priority(State st, Line line, ItemStack item, int cap, long now) {
        if (allowedOnLine(st, line, item, line.oms, ALLOWED) == 0) return 0;
        MANY.clear();
        for (int i = 0; i < ALLOWED.size(); i++) {
            QuotaSink q = quota(i);
            q.inner = ALLOWED.get(i).sink;
            // Each OM has its own cap on this line; earlier item types of this cycle already used part of it.
            q.quota = omRemaining(st, line, ALLOWED.get(i), now, cap);
            MANY.add(q);
        }
        // No shared budget across OMs: the per-OM quotas are the only limits.
        int d = P2PExtraction.run(VIEW, MANY_FN, Integer.MAX_VALUE, OPS, overflowOf(st));
        for (int i = 0; i < ALLOWED.size(); i++) {
            QuotaSink q = quota(i);
            int before = omRemaining(st, line, ALLOWED.get(i), now, cap);
            st.omBudgets.consume(now, omKey(line, ALLOWED.get(i)), cap, before - q.quota);
        }
        return d;
    }

    private static java.util.function.Consumer<ItemStack> overflowOf(State st) { return st.overflow; }

    /** Reusable scratch array for polling's per-OM "can accept" flags (server thread only). */
    private static boolean[] CAN = new boolean[16];

    /**
     * Polling. Returns delivered (>= 0) if this item type was handled (pointer decided), or -1 if
     * no OM of the line accepts this item type at all (try the next item type).
     */
    private static int polling(State st, Line line, ItemStack item, int cap, boolean force, long now) {
        if (allowedOnLine(st, line, item, line.oms, ALLOWED) == 0) return -1;
        int n = ALLOWED.size();
        boolean[] can = CAN.length >= n ? CAN : (CAN = new boolean[n]);
        boolean any = false;
        for (int i = 0; i < n; i++) {
            int ship = pollingShipment(st, line, ALLOWED.get(i), now, cap);
            can[i] = ship > 0 && P2PDistribution.canAccept(capacity(ALLOWED.get(i).sink, item, ship), ship, force);
            any |= can[i];
        }
        if (!any && !force) return -1;
        // The pointer counts positions in the line's full OM list, so it stays stable across item types.
        int ptr = pointerIndex(line, pollPointer(line));
        boolean[] canRot = new boolean[n];
        for (int i = 0; i < n; i++) canRot[i] = can[i];
        P2PDistribution.Poll p = P2PDistribution.poll(ptr, canRot, force);
        if (p.index() < 0) return force ? 0 : -1;   // force: wait, keep pointer
        Node chosen = ALLOWED.get(p.index());
        int shipment = pollingShipment(st, line, chosen, now, cap);
        ONE.clear();
        ONE.add(chosen.sink);
        int d = P2PExtraction.run(VIEW, ONE_FN, shipment, OPS, st.overflow);
        st.omBudgets.consume(now, omKey(line, chosen), cap, d);
        if (d > 0) {
            Node next = ALLOWED.get((p.index() + 1) % n);
            int nextPtr = line.oms.indexOf(next);
            if (nextPtr >= 0) setPollPointer(line.governor.tile, nextPtr);
        }
        return d;
    }

    /** Saved pointer of the line's governor, wrapped into the current OM list (and written back if it was out of range). */
    private static int pollPointer(Line line) {
        return wrapPollPointer(line.governor.tile, line.oms.size());
    }

    private static int wrapPollPointer(TileEntityLaserRelayItem tile, int omCount) {
        ItemRelayP2PState s = ItemRelayP2P.of(tile);
        int wrapped = P2PDistribution.wrapPointer(s.aamoreadditions$pollPointer(), omCount);
        if (wrapped != s.aamoreadditions$pollPointer()) setPollPointer(tile, wrapped);
        return wrapped;
    }

    private static void setPollPointer(TileEntityLaserRelayItem tile, int value) {
        ItemRelayP2PState s = ItemRelayP2P.of(tile);
        if (s.aamoreadditions$pollPointer() == value) return;
        s.aamoreadditions$setPollPointer(value);
        tile.setChanged();
    }

    /** Map a pointer stored as an index in {@code line.oms} to an index in {@link #ALLOWED}. */
    private static int pointerIndex(Line line, int stored) {
        int full = line.oms.size();
        if (full == 0) return 0;
        for (int k = 0; k < full; k++) {
            Node cand = line.oms.get(Math.floorMod(stored + k, full));
            int idx = ALLOWED.indexOf(cand);
            if (idx >= 0) return idx;
        }
        return 0;
    }

    /**
     * Split this item type among the line's allowed OMs. Total is min(source, sum of each OM's
     * remaining cap on this line). Each OM may receive up to its own cap; item types share that
     * OM's cap.
     */
    private static int split(State st, Line line, ItemStack item, int cap, boolean force, long now) {
        if (allowedOnLine(st, line, item, line.nearest, ALLOWED) == 0) return 0;
        int n = ALLOWED.size();
        // Each OM's own remaining cap on this line (shared by item types, not by OMs).
        int[] omLeft = new int[n];
        long sumLeft = 0;
        for (int i = 0; i < n; i++) {
            omLeft[i] = omRemaining(st, line, ALLOWED.get(i), now, cap);
            sumLeft += omLeft[i];
        }
        int ceiling = sumLeft >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) sumLeft;
        int avail = available(VIEW, ceiling);
        if (avail <= 0) return 0;
        int total = Math.min(avail, ceiling);
        int[] caps = new int[n];
        for (int i = 0; i < n; i++) {
            int probe = omLeft[i] == Integer.MAX_VALUE ? avail : Math.min(avail, omLeft[i]);
            caps[i] = omLeft[i] <= 0 ? 0 : capacity(ALLOWED.get(i).sink, item, probe);
        }
        int[] shares = force ? P2PDistribution.splitForce(total, caps) : P2PDistribution.splitRegular(total, caps);
        if (shares == null) return 0; // force: wait
        int delivered = 0;
        for (int i = 0; i < n && shares[i] > 0; i++) {
            QuotaSink q = quota(i);
            q.inner = ALLOWED.get(i).sink;
            q.quota = Math.min(shares[i], omLeft[i]);
            ONE.clear();
            ONE.add(q);
            int d = P2PExtraction.run(VIEW, ONE_FN, q.quota, OPS, st.overflow);
            st.omBudgets.consume(now, omKey(line, ALLOWED.get(i)), cap, d);
            delivered += d;
        }
        return delivered;
    }

    /** Stable key of this OM's transfer on this line. */
    private static P2PDistribution.OmTransferKey omKey(Line line, Node om) {
        return new P2PDistribution.OmTransferKey(line.direct, line.direct ? null : line.governor.pos, om.pos);
    }

    private static int omRemaining(State st, Line line, Node om, long now, int cap) {
        return st.omBudgets.remaining(now, omKey(line, om), cap);
    }

    /** Polling shipment to one OM: source items of this type, capped by that OM's remaining budget on this line. */
    private static int pollingShipment(State st, Line line, Node om, long now, int cap) {
        return available(VIEW, omRemaining(st, line, om, now, cap));
    }

    // ---- sync ------------------------------------------------------------------------------------

    /**
     * Sync line. The first counted EM that runs this tick evaluates the whole group: every counted
     * EM must be due this tick (its own interval) and ready (can move at least one item on its
     * matching sync line). Only then all of them run their sync line, in position order, in this
     * same tick. Returns items delivered by this extractor.
     */
    private static void runSyncLine(ServerLevel level, Line line, long now, boolean[] syncWaiting) {
        List<Node> group = line.syncGroup;
        P2PDistribution.SyncLineId id = syncLineId(line);
        // Claim lives on the first EM's State (not on a Line object): ensureCache may replace
        // Line instances mid-tick, which used to drop Line.syncDoneTick and let a later EM
        // run the whole group a second time (~2× over-delivery on EM-chain + single OM Sync).
        State first = state(group.get(0).tile);
        if (ensureCache(level, group.get(0).tile, first)) first.sleepUntil = 0;
        if (matchingSyncLine(first, line) == null) return;
        if (first.syncGroupClaim.contains(now, id)) return;
        // all due?
        for (Node em : group) {
            int interval = Math.max(1, ItemRelayP2P.extractRate(em.tile));
            if (!P2PRouting.isDue(now, interval) || !participates(em.tile)) { syncWaiting[0] = true; return; }
        }
        // all ready?
        for (Node em : group) {
            if (!syncReady(level, em, line, now)) { syncWaiting[0] = true; return; }
        }
        // Claim only once the group will actually transfer, so a not-ready first EM does not
        // block later EMs in the same tick from retrying the group check.
        if (!first.syncGroupClaim.claim(now, id)) return;
        for (Node em : group) {
            State s = state(em.tile);
            // Member-side dedupe: survives if this EM's lines are rebuilt before a second enter.
            if (s.syncLineRan.contains(now, id)) continue;
            Line l = matchingSyncLine(s, line);
            if (l == null) continue;
            IItemHandler h = s.sourceCap == null ? null : s.sourceCap.getCapability();
            if (h == null) continue;
            s.syncLineRan.claim(now, id);
            s.handler = h;
            try {
                int d = runLine(em.tile, s, l, h, P2PRouting.budget(ItemRelayP2P.extractAmount(em.tile)), now);
                // Remember this EM's own delivery for its smart-sleep decision this tick.
                if (s.syncDeliveredTick != now) { s.syncDeliveredTick = now; s.syncDelivered = 0; }
                s.syncDelivered += d;
            } finally {
                s.handler = null;
            }
        }
    }

    /**
     * The EM's sync line that corresponds to {@code line}: its own direct sync line (for an OM's
     * sync) or the sync line of the same Relay-mode relay.
     */
    private static Line matchingSyncLine(State s, Line line) {
        for (Line l : s.lines) {
            if (!l.sync || l.direct != line.direct) continue;
            if (l.direct || l.governor.pos.equals(line.governor.pos)) return l;
        }
        return null;
    }

    /** This EM's identity for {@code line}: the direct sync line, or the same Relay-mode governor. */
    private static P2PDistribution.SyncLineId syncLineId(Line line) {
        return line.direct ? P2PDistribution.SyncLineId.directLine()
                           : P2PDistribution.SyncLineId.relayLine(line.governor.pos);
    }

    /**
     * Whether this EM can move at least one item on its matching sync line this tick.
     * Cached per line: an EM that sits on two sync lines (a direct sync line and an RM
     * sync line, or two RM sync lines) evaluates each one independently.
     */
    private static boolean syncReady(ServerLevel level, Node em, Line line, long now) {
        State s = state(em.tile);
        if (ensureCache(level, em.tile, s)) s.sleepUntil = 0;
        Line l = matchingSyncLine(s, line);
        IItemHandler h = s.sourceCap == null ? null : s.sourceCap.getCapability();
        if (l == null || h == null) return false;
        P2PDistribution.SyncLineId id = syncLineId(l);
        Boolean cached = s.syncReady.get(now, id);
        if (cached != null) return cached;
        boolean ready = false;
        outer:
        for (int slot = 0; slot < h.getSlots(); slot++) {
            ItemStack item = h.getStackInSlot(slot);
            if (item.isEmpty()) continue;
            if (allowedOnLine(s, l, item, l.oms, ALLOWED) == 0) continue;
            for (Node om : ALLOWED) {
                if (capacity(om.sink, item, Math.min(item.getCount(), P2PRouting.budget(ItemRelayP2P.extractAmount(em.tile)))) > 0) {
                    ready = true;
                    break outer;
                }
            }
        }
        s.syncReady.put(now, id, ready);
        return ready;
    }
}
