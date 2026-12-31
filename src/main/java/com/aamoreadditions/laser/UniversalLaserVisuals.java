package com.aamoreadditions.laser;

import com.aamoreadditions.block.UniversalLaserRelayBlockEntity;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.aamoreadditions.p2p.P2PRouting;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Beam appearance of links that touch a Universal Laser Relay (ULR). Decided from both ends only, so the
 * result is the same whichever end draws the link.
 * <ul>
 *   <li>ULR &lt;-&gt; ULR: #ECDEA0 &lt;-&gt; #FFFFFF breathing, 60-tick loop (twice the grey disabled frequency), 2x width.</li>
 *   <li>ULR &lt;-&gt; energy relay: AA red #FF0000; ULR &lt;-&gt; fluid relay: AA blue #0061C6; ULR &lt;-&gt; item relay: AA green #007C10; normal width.</li>
 *   <li>Disabled grey breathing (#AAAAAA &lt;-&gt; #555555, 120-tick loop): ULR &lt;-&gt; ULR only when all three channels
 *       are inactive; ULR &lt;-&gt; single-type relay when the matching channel is inactive.</li>
 * </ul>
 */
public final class UniversalLaserVisuals {
    public static final int ULR_LIGHT = 0xFFFFFF;
    public static final int ULR_WARM = 0xECDEA0;
    public static final int COLOR_ENERGY = 0xFF0000;
    public static final int COLOR_FLUID = 0x0061C6;
    public static final int COLOR_ITEM = 0x007C10;
    public static final float ULR_WIDTH_FACTOR = 2F;
    /** Half of the 60-tick ULR breathing loop. */
    public static final float ULR_HALF_CYCLE = 30F;

    private UniversalLaserVisuals() {}

    /** Result for one link. {@code grey} means the disabled grey pulse; otherwise {@code color} (or the ULR pulse). */
    public record Look(boolean ulrPulse, boolean grey, int color, float widthFactor) {}

    public static boolean isUniversal(BlockEntity be) {
        return be instanceof UniversalLaserRelayBlockEntity;
    }

    /** Null when neither end is a ULR (AA / existing rules decide). */
    public static Look look(BlockEntity a, BlockEntity b) {
        boolean ua = isUniversal(a);
        boolean ub = isUniversal(b);
        if (!ua && !ub) return null;
        if (ua && ub) {
            UniversalLaserRelayBlockEntity x = (UniversalLaserRelayBlockEntity) a;
            UniversalLaserRelayBlockEntity y = (UniversalLaserRelayBlockEntity) b;
            boolean allInactive = !energyActive(x, y) && !fluidActive(x, y) && !itemActive(x, y);
            return new Look(!allInactive, allInactive, 0, ULR_WIDTH_FACTOR);
        }
        UniversalLaserRelayBlockEntity u = (UniversalLaserRelayBlockEntity) (ua ? a : b);
        BlockEntity other = ua ? b : a;
        if (other instanceof TileEntityLaserRelayEnergy e) {
            return new Look(false, !energyActive(u, e), COLOR_ENERGY, 1F);
        }
        if (other instanceof TileEntityLaserRelayFluids f) {
            return new Look(false, !fluidActive(u, f), COLOR_FLUID, 1F);
        }
        if (other instanceof TileEntityLaserRelayItem i) {
            return new Look(false, !itemActive(u, i), COLOR_ITEM, 1F);
        }
        return null;
    }

    public static boolean energyActive(TileEntityLaserRelay a, TileEntityLaserRelay b) {
        if (!EnergyRelay.isRedstoneActive(a) || !EnergyRelay.isRedstoneActive(b)) return false;
        return !LaserRelayCommon.channelMismatch(EnergyRelay.channel(a), EnergyRelay.channel(b));
    }

    public static boolean fluidActive(TileEntityLaserRelay a, TileEntityLaserRelay b) {
        if (!FluidRelay.isRedstoneActive(a) || !FluidRelay.isRedstoneActive(b)) return false;
        return !LaserRelayCommon.channelMismatch(FluidRelay.channel(a), FluidRelay.channel(b));
    }

    public static boolean itemActive(TileEntityLaserRelayItem a, TileEntityLaserRelayItem b) {
        boolean pa = ItemRelayP2P.isEnabled(a);
        boolean pb = ItemRelayP2P.isEnabled(b);
        if (pa != pb) return false;
        if (!pa) return true;
        if (!ItemRelayP2P.isRedstoneActive(a) || !ItemRelayP2P.isRedstoneActive(b)) return false;
        return !P2PRouting.channelMismatch(
                ItemRelayP2P.isGoverning(a), ItemRelayP2P.channel(a),
                ItemRelayP2P.isGoverning(b), ItemRelayP2P.channel(b));
    }

    /** #ECDEA0 -&gt; #FFFFFF -&gt; #ECDEA0 over 60 ticks, smooth with partial ticks. */
    public static int ulrPulse(long gameTime, float partialTicks) {
        float f = triangle(gameTime, partialTicks, ULR_HALF_CYCLE);
        return lerp(ULR_WARM, ULR_LIGHT, f);
    }

    /** 0 at the start of the loop, 1 at the half point, back to 0. */
    public static float triangle(long gameTime, float partialTicks, float halfCycle) {
        float cycle = halfCycle * 2F;
        float t = (gameTime % (long) cycle) + partialTicks;
        if (t >= cycle) t -= cycle;
        return t < halfCycle ? t / halfCycle : (cycle - t) / halfCycle;
    }

    public static int lerp(int from, int to, float f) {
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * f);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * f);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * f);
        return (r << 16) | (g << 8) | b;
    }
}
