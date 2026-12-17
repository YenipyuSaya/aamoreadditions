package com.aamoreadditions.laser;

import com.aamoreadditions.p2p.P2PRedstoneMode;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy.Mode;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Shared helpers for energy and fluid laser-relay AAMA settings (facing, channel, redstone, grey lasers).
 */
public final class LaserRelayCommon {
    public static final String KEY_REDSTONE = "aamoreadditions_laser_redstone";
    public static final String KEY_EXTRACT_AMOUNT = "aamoreadditions_laser_extract_amount";
    public static final String KEY_EXTRACT_RATE = "aamoreadditions_laser_extract_rate";
    public static final String KEY_CHANNEL = "aamoreadditions_laser_channel";
    public static final String KEY_POWERED = "aamoreadditions_laser_powered";
    public static final String KEY_DIST_MODE = "aamoreadditions_laser_dist_mode";
    public static final String KEY_DIST_FLAGS = "aamoreadditions_laser_dist_flags";
    public static final String KEY_POLL_POINTER = "aamoreadditions_laser_poll_pointer";
    public static final String KEY_LAST_PUSH_TICK = "aamoreadditions_laser_last_push_tick";
    public static final String KEY_LAST_PUSH_AMOUNT = "aamoreadditions_laser_last_push_amount";
    public static final String KEY_PUSH_WINDOW_TICK = "aamoreadditions_laser_push_window_tick";
    public static final String KEY_PUSH_WINDOW_USED = "aamoreadditions_laser_push_window_used";

    public static final int DEFAULT_ENERGY_EXTRACT_RATE = 1;
    public static final int DEFAULT_FLUID_EXTRACT_RATE = 2;
    public static final int DEFAULT_EXTRACT_AMOUNT = 0;
    public static final String DEFAULT_CHANNEL = "";
    public static final int CHANNEL_MAX_LENGTH = 16;

    public static final int TEXT_EXTRACT_RATE = 0;
    public static final int TEXT_CHANNEL = 1;
    public static final int TEXT_EXTRACT_AMOUNT = 2;
    public static final int SETTING_REDSTONE = 0;
    public static final int SETTING_MODE = 1;
    public static final int SETTING_DIST_MODE = 2;

    public static final int DIST_FLAG_POLLING_SPLIT = 1;
    public static final int DIST_FLAG_SYNC = 2;

    public static final int HEAD_X = 44;
    public static final int HEAD_WIDTH = 88;

    private LaserRelayCommon() {}

    public static Direction facing(TileEntityLaserRelay relay) {
        BlockState bs = relay.getBlockState();
        return bs.hasProperty(BlockStateProperties.FACING) ? bs.getValue(BlockStateProperties.FACING) : Direction.UP;
    }

    public static BlockPos basePos(TileEntityLaserRelay relay) {
        return relay.getBlockPos().relative(facing(relay).getOpposite());
    }

    public static Direction baseTouchFace(TileEntityLaserRelay relay) {
        return facing(relay);
    }

    public static boolean channelsMatch(String a, String b) {
        return a != null && a.equals(b);
    }

    public static boolean channelMismatch(String a, String b) {
        return !channelsMatch(a == null ? "" : a, b == null ? "" : b);
    }

    public static boolean isValidChannel(String s) {
        if (s == null || s.length() > CHANNEL_MAX_LENGTH) return false;
        for (int i = 0; i < s.length(); i++) {
            if (!net.minecraft.util.StringUtil.isAllowedChatCharacter(s.charAt(i))) return false;
        }
        return true;
    }

    public static int parseExtractRate(String s) {
        if (s == null || s.isEmpty() || s.length() > 10) return -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return -1;
        }
        try {
            int v = Integer.parseInt(s);
            return v >= 1 ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static int parseExtractAmount(String s) {
        if (s == null || s.isEmpty() || s.length() > 10) return -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return -1;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static boolean shouldGreyLaser(BlockEntity a, BlockEntity b) {
        if (a instanceof TileEntityLaserRelayEnergy ea && b instanceof TileEntityLaserRelayEnergy eb) {
            return grey(EnergyRelay.settings(ea), EnergyRelay.settings(eb));
        }
        if (a instanceof TileEntityLaserRelayFluids fa && b instanceof TileEntityLaserRelayFluids fb) {
            return grey(FluidRelay.settings(fa), FluidRelay.settings(fb));
        }
        return false;
    }

    private static boolean grey(LaserSettings a, LaserSettings b) {
        if (!a.isRedstoneActive() || !b.isRedstoneActive()) return true;
        return channelMismatch(a.channel(), b.channel());
    }

    public interface LaserSettings {
        boolean isRedstoneActive();
        String channel();
    }

    /**
     * Energy/fluid relay mode wording, matching the item relay: BOTH = 双向/Both,
     * OUTPUT_ONLY (into the adjacent block) = 输出/Export, INPUT_ONLY (from the adjacent block) = 抽取/Extract.
     * AAMA keys, so AA's own lang files are left alone.
     */
    public static Component modeText(Mode mode) {
        return Component.translatable(switch (mode) {
            case BOTH -> "gui.aamoreadditions.laser.mode.both";
            case OUTPUT_ONLY -> "gui.aamoreadditions.laser.mode.export";
            case INPUT_ONLY -> "gui.aamoreadditions.laser.mode.extract";
        });
    }

    /** Look-at overlay (compass / laser wrench / goggles): AA's "<extra>: <mode>" line with the AAMA mode wording. */
    public static Component extraDisplay(String extraKey, Mode mode) {
        return Component.translatable(extraKey).append(": ").append(modeText(mode).copy().withStyle(ChatFormatting.DARK_RED));
    }
}
