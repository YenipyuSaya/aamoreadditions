package com.aamoreadditions.mixin;

import com.aamoreadditions.laser.LaserRelayCommon;
import com.aamoreadditions.laser.UniversalLaserVisuals;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import de.ellpeck.actuallyadditions.mod.blocks.render.RenderLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Grey pulsing laser for an inactive item connection: one end P2P and the other normal, or
 * both P2P with at least one switched off by its redstone setting.
 * The colour goes #AAAAAA → #555555 over 60 ticks and back over 60 ticks (120-tick loop),
 * interpolated with partialTicks so it is smooth per frame. Same-mode connections keep AA's
 * colour (item green #007C10). The invisibility upgrade does not change the grey: when both
 * ends are invisible, AA still decides whether the beam is drawn (goggles etc.) and keeps its
 * low alpha, but a mixed pair is drawn grey instead of AA's infrared #D1B3EF.
 */
@Mixin(value = RenderLaserRelay.class, remap = false)
public abstract class RenderLaserRelayMixin {
    @Unique private static final int AAMOREADDITIONS$GREY_LIGHT = 0xAA;
    @Unique private static final int AAMOREADDITIONS$GREY_DARK = 0x55;
    @Unique private static final float AAMOREADDITIONS$HALF_CYCLE = 60F;
    /** AA RenderLaserRelay.COLOR_INFRARED (#D1B3EF), used when both ends have the invisibility upgrade. */
    @Unique private static final int COLOR_INFRARED = 13743087;

    @WrapOperation(
            method = "render(Lde/ellpeck/actuallyadditions/mod/tile/TileEntityLaserRelay;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At(value = "INVOKE",
                    target = "Lde/ellpeck/actuallyadditions/mod/util/AssetUtil;renderLaser(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;FIFF)V"))
    private void aamoreadditions$mixedModeColor(PoseStack matrices, MultiBufferSource buffer, Vec3 start, Vec3 end,
                                                float rotationTime, int color, float alpha, float beamWidth,
                                                Operation<Void> original,
                                                @Local(argsOnly = true) TileEntityLaserRelay tile,
                                                @Local(argsOnly = true) float partialTicks,
                                                @Local BlockEntity secondTile) {
        int used = color;
        float width = beamWidth;
        UniversalLaserVisuals.Look ulr = UniversalLaserVisuals.look(tile, secondTile);
        if (ulr != null) {
            // Universal Laser Relay links: decided from both ends, so either drawing end gives the same look.
            // Both ends invisible keeps AA's infrared colour; the disabled grey still overrides it (as for mixed pairs).
            width = beamWidth * ulr.widthFactor();
            if (ulr.grey()) {
                used = aamoreadditions$greyPulse(tile.getLevel(), partialTicks);
            } else if (color != COLOR_INFRARED) {
                used = ulr.ulrPulse() ? UniversalLaserVisuals.ulrPulse(tile.getLevel() == null ? 0L : tile.getLevel().getGameTime(), partialTicks)
                        : ulr.color();
            }
        }
        // Mixed pairs always use the grey pulse, even when both ends have the invisibility
        // upgrade. AA's visibility rule (only drawn with goggles etc.) and its 0.1 alpha for
        // invisible beams are decided before this call and are left untouched.
        else if (ItemRelayP2P.shouldGreyLaser(tile, secondTile) || LaserRelayCommon.shouldGreyLaser(tile, secondTile)) {
            used = aamoreadditions$greyPulse(tile.getLevel(), partialTicks);
        }
        original.call(matrices, buffer, start, end, rotationTime, used, alpha, width);
    }

    @Unique
    private static int aamoreadditions$greyPulse(Level level, float partialTicks) {
        float cycle = AAMOREADDITIONS$HALF_CYCLE * 2F;
        float t = level == null ? 0F : (level.getGameTime() % (long) cycle) + partialTicks;
        if (t >= cycle) t -= cycle;
        float f = t < AAMOREADDITIONS$HALF_CYCLE ? t / AAMOREADDITIONS$HALF_CYCLE : (cycle - t) / AAMOREADDITIONS$HALF_CYCLE;
        int v = Math.round(AAMOREADDITIONS$GREY_LIGHT + (AAMOREADDITIONS$GREY_DARK - AAMOREADDITIONS$GREY_LIGHT) * f);
        return (v << 16) | (v << 8) | v;
    }
}
