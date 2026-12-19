package com.aamoreadditions.laser;

import com.aamoreadditions.menu.FluidLaserRelayMenu;
import com.aamoreadditions.p2p.P2PRedstoneMode;
import com.aamoreadditions.p2p.SeamlessMenuProvider;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import com.aamoreadditions.block.UniversalLaserRelayBlockEntity;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.level.Level;

/** AAMA settings and GUI for fluid laser relays. */
public final class FluidRelay {
    private FluidRelay() {}

    public static boolean isFluidRelay(BlockEntity be) {
        return be instanceof TileEntityLaserRelayFluids || be instanceof UniversalLaserRelayBlockEntity;
    }

    public static FluidRelayState state(TileEntityLaserRelay tile) {
        if (tile instanceof UniversalLaserRelayBlockEntity u) return u.fluidState();
        return (FluidRelayState) tile;
    }

    public static P2PRedstoneMode redstoneMode(TileEntityLaserRelay tile) {
        return P2PRedstoneMode.of(state(tile).aamoreadditions$redstoneMode());
    }

    public static boolean isRedstoneActive(TileEntityLaserRelay tile) {
        return redstoneMode(tile).isActive(state(tile).aamoreadditions$isPowered());
    }

    public static String channel(TileEntityLaserRelay tile) {
        String c = state(tile).aamoreadditions$channel();
        return c == null ? LaserRelayCommon.DEFAULT_CHANNEL : c;
    }

    public static FluidDistMode distMode(TileEntityLaserRelay tile) {
        return FluidDistMode.of(state(tile).aamoreadditions$distMode());
    }

    public static Mode mode(TileEntityLaserRelay tile) {
        return state(tile).aamoreadditions$getMode();
    }

    public static FluidFilter fluidFilter(TileEntityLaserRelay tile) {
        return state(tile).aamoreadditions$fluidFilter();
    }

    public static boolean isDistModeInEffect(TileEntityLaserRelay tile) {
        FluidDistMode m = distMode(tile);
        if (m.isDistanceOrder()) return true;
        int flags = state(tile).aamoreadditions$distFlags();
        if (m == FluidDistMode.SYNC_FORCE) return (flags & LaserRelayCommon.DIST_FLAG_SYNC) != 0;
        if (m.isPollingOrSplit()) return (flags & LaserRelayCommon.DIST_FLAG_POLLING_SPLIT) != 0;
        return true;
    }

    /** Effective mode: selected if in effect, otherwise Nearest First. */
    public static FluidDistMode effectiveDistMode(TileEntityLaserRelay tile) {
        return isDistModeInEffect(tile) ? distMode(tile) : FluidDistMode.NEAREST;
    }

    public static boolean isMenuFor(Player player, TileEntityLaserRelay tile) {
        if (player.containerMenu instanceof FluidLaserRelayMenu m && m.tile == tile) return true;
        return player.containerMenu instanceof com.aamoreadditions.menu.UniversalLaserRelayMenu m && m.tile == tile;
    }

    public static void open(Level world, Player player, TileEntityLaserRelayFluids tile) {
        if (world.isClientSide || !(player instanceof ServerPlayer sp)) return;
        MenuConstructor cons = (id, inv, p) -> new FluidLaserRelayMenu(id, inv, tile);
        sp.openMenu(new SeamlessMenuProvider(cons,
                Component.translatable(tile.getBlockState().getBlock().getDescriptionId())),
                tile.getBlockPos());
    }

    public static void serverTickSync(TileEntityLaserRelay tile) {
        boolean send = false;
        if (state(tile).aamoreadditions$updatePoweredSync()) send = true;
        if (FluidTransfer.updateDistFlags(tile)) send = true;
        if (send) tile.sendUpdate();
        FluidTransfer.tick(tile);
    }

    public static void cycleSetting(TileEntityLaserRelay tile, int setting, int step) {
        FluidRelayState s = state(tile);
        int dir = step < 0 ? -1 : 1;
        if (setting == LaserRelayCommon.SETTING_REDSTONE) {
            int n = P2PRedstoneMode.values().length;
            s.aamoreadditions$setRedstoneMode(Math.floorMod(s.aamoreadditions$redstoneMode() + dir, n));
        } else if (setting == LaserRelayCommon.SETTING_MODE) {
            Mode m = s.aamoreadditions$getMode();
            Mode[] v = Mode.values();
            s.aamoreadditions$setMode(v[Math.floorMod(m.ordinal() + dir, v.length)]);
        } else if (setting == LaserRelayCommon.SETTING_DIST_MODE) {
            s.aamoreadditions$setDistMode(FluidDistMode.cycle(s.aamoreadditions$distMode(), dir));
        } else {
            return;
        }
        tile.setChanged();
        FluidTransfer.invalidate();
        tile.sendUpdate();
    }

    public static void setTextSetting(TileEntityLaserRelay tile, int field, String value) {
        if (value == null) return;
        FluidRelayState s = state(tile);
        if (field == LaserRelayCommon.TEXT_EXTRACT_RATE) {
            int v = LaserRelayCommon.parseExtractRate(value);
            if (v < 1 || v == s.aamoreadditions$extractRate()) return;
            s.aamoreadditions$setExtractRate(v);
        } else if (field == LaserRelayCommon.TEXT_EXTRACT_AMOUNT) {
            int v = LaserRelayCommon.parseExtractAmount(value);
            if (v < 0 || v == s.aamoreadditions$extractAmount()) return;
            s.aamoreadditions$setExtractAmount(v);
        } else if (field == LaserRelayCommon.TEXT_CHANNEL) {
            if (!LaserRelayCommon.isValidChannel(value) || value.equals(s.aamoreadditions$channel())) return;
            s.aamoreadditions$setChannel(value);
        } else {
            return;
        }
        tile.setChanged();
        FluidTransfer.invalidate();
        tile.sendUpdate();
    }

    public static LaserRelayCommon.LaserSettings settings(TileEntityLaserRelay tile) {
        return new LaserRelayCommon.LaserSettings() {
            @Override public boolean isRedstoneActive() { return FluidRelay.isRedstoneActive(tile); }
            @Override public String channel() { return FluidRelay.channel(tile); }
        };
    }
}
