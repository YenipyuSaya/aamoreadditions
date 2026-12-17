package com.aamoreadditions.mixin;

import com.aamoreadditions.laser.EnergyRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergyExtreme;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Extreme (超级) energy relays declare their own static {@code serverTick}, so the basic-energy
 * mixin never runs for them. Hook the same {@link EnergyRelay#serverTickSync} tail as basic.
 */
@Mixin(value = TileEntityLaserRelayEnergyExtreme.class, remap = false)
public abstract class TileEntityLaserRelayEnergyExtremeMixin {
    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void aamoreadditions$tick(Level level, BlockPos pos, BlockState state, BlockEntity t, CallbackInfo ci) {
        if (t instanceof TileEntityLaserRelayEnergyExtreme tile) EnergyRelay.serverTickSync(tile);
    }
}
