package com.aamoreadditions.laser;

import com.aamoreadditions.menu.EnergyLaserRelayMenu;
import com.aamoreadditions.p2p.P2PRedstoneMode;
import com.aamoreadditions.p2p.SeamlessMenuProvider;
import com.aamoreadditions.block.UniversalLaserRelayBlockEntity;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import net.minecraft.world.level.block.entity.BlockEntity;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.level.Level;

/** AAMA settings and GUI for energy laser relays (basic / advanced / extreme). */
public final class EnergyRelay {
    private EnergyRelay() {}

    public static boolean isEnergyRelay(BlockEntity be) {
        return be instanceof TileEntityLaserRelayEnergy || be instanceof UniversalLaserRelayBlockEntity;
    }

    public static EnergyRelayState state(TileEntityLaserRelay tile) {
        if (tile instanceof UniversalLaserRelayBlockEntity u) return u.energyState();
        return (EnergyRelayState) tile;
    }

    public static double lossPercentage(TileEntityLaserRelay tile) {
        if (tile instanceof TileEntityLaserRelayEnergy e) return e.getLossPercentage();
        if (tile instanceof UniversalLaserRelayBlockEntity) return 10D;
        return 0D;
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

    public static Mode mode(TileEntityLaserRelay tile) {
        return state(tile).aamoreadditions$getMode();
    }

    public static boolean isMenuFor(Player player, TileEntityLaserRelay tile) {
        if (player.containerMenu instanceof EnergyLaserRelayMenu m && m.tile == tile) return true;
        return player.containerMenu instanceof com.aamoreadditions.menu.UniversalLaserRelayMenu m && m.tile == tile;
    }

    public static void open(Level world, Player player, TileEntityLaserRelayEnergy tile) {
        if (world.isClientSide || !(player instanceof ServerPlayer sp)) return;
        MenuConstructor cons = (id, inv, p) -> new EnergyLaserRelayMenu(id, inv, tile);
        sp.openMenu(new SeamlessMenuProvider(cons,
                Component.translatable(tile.getBlockState().getBlock().getDescriptionId())),
                tile.getBlockPos());
    }

    public static void serverTickSync(TileEntityLaserRelay tile) {
        if (state(tile).aamoreadditions$updatePoweredSync()) tile.sendUpdate();
        EnergyTransfer.tick(tile);
    }

    public static void cycleSetting(TileEntityLaserRelay tile, int setting, int step) {
        EnergyRelayState s = state(tile);
        int dir = step < 0 ? -1 : 1;
        if (setting == LaserRelayCommon.SETTING_REDSTONE) {
            int n = P2PRedstoneMode.values().length;
            s.aamoreadditions$setRedstoneMode(Math.floorMod(s.aamoreadditions$redstoneMode() + dir, n));
        } else if (setting == LaserRelayCommon.SETTING_MODE) {
            Mode m = s.aamoreadditions$getMode();
            Mode[] v = Mode.values();
            s.aamoreadditions$setMode(v[Math.floorMod(m.ordinal() + dir, v.length)]);
        } else {
            return;
        }
        tile.setChanged();
        EnergyTransfer.invalidate();
        tile.sendUpdate();
    }

    public static void setTextSetting(TileEntityLaserRelay tile, int field, String value) {
        if (value == null) return;
        EnergyRelayState s = state(tile);
        LaserRelayKind kind = LaserRelayKind.of(tile);
        if (field == LaserRelayCommon.TEXT_EXTRACT_RATE) {
            int v = LaserRelayCommon.parseExtractRate(value);
            if (v < 1 || v == s.aamoreadditions$extractRate()) return;
            s.aamoreadditions$setExtractRate(v);
        } else if (field == LaserRelayCommon.TEXT_EXTRACT_AMOUNT) {
            int v = LaserRelayCommon.parseExtractAmount(value);
            if (v < 0) return;
            int cap = LaserRelayConfig.extractCap(kind);
            if (cap != Integer.MAX_VALUE && v > cap) return;
            // Keep the typed cap value so the box still shows it; 0 still means "use cap" in extractBudget.
            if (v == s.aamoreadditions$extractAmount()) return;
            s.aamoreadditions$setExtractAmount(v);
        } else if (field == LaserRelayCommon.TEXT_CHANNEL) {
            if (!LaserRelayCommon.isValidChannel(value) || value.equals(s.aamoreadditions$channel())) return;
            s.aamoreadditions$setChannel(value);
        } else {
            return;
        }
        tile.setChanged();
        EnergyTransfer.invalidate();
        tile.sendUpdate();
    }

    public static LaserRelayCommon.LaserSettings settings(TileEntityLaserRelay tile) {
        return new LaserRelayCommon.LaserSettings() {
            @Override public boolean isRedstoneActive() { return EnergyRelay.isRedstoneActive(tile); }
            @Override public String channel() { return EnergyRelay.channel(tile); }
        };
    }
}
