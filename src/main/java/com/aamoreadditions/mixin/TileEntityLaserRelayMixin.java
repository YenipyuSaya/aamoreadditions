package com.aamoreadditions.mixin;

import com.aamoreadditions.laser.LaserConnections;
import com.aamoreadditions.laser.LaserRelayConfig;
import com.aamoreadditions.laser.LaserRelayKind;
import com.llamalad7.mixinextras.sugar.Local;
import de.ellpeck.actuallyadditions.api.laser.IConnectionPair;
import de.ellpeck.actuallyadditions.mod.items.ActuallyItems;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TileEntityLaserRelay.class, remap = false)
public abstract class TileEntityLaserRelayMixin {
    @Inject(method = "getMaxRange", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$configuredRange(CallbackInfoReturnable<Integer> cir) {
        TileEntityLaserRelay self = (TileEntityLaserRelay) (Object) this;
        LaserRelayKind kind = LaserRelayKind.of(self);
        int configured = LaserRelayConfig.maxDistance(kind);
        ItemStack upgrade = self.inv.getStackInSlot(0);
        if (!upgrade.isEmpty() && upgrade.getItem() == ActuallyItems.LASER_UPGRADE_RANGE.get()) {
            cir.setReturnValue(LaserRelayConfig.rangedDistance(configured));
        } else {
            cir.setReturnValue(configured);
        }
    }

    /**
     * When a relay's own max range changes (range upgrade inserted/removed, first tick after load), AA
     * drops every link of that relay longer than its OWN range. Because a link's limit is the larger of
     * both ends' ranges, a link may legitimately be longer than one end's range while still within the
     * other end's range. The measured distance is therefore replaced: 0 when within the max-of-both limit,
     * {@link Double#MAX_VALUE} when beyond it.
     * The client copy of this loop never sees connections (AA only lists them on the server).
     */
    @Redirect(method = {"serverTick", "clientTick"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;distSqr(Lnet/minecraft/core/Vec3i;)D"))
    private double aamoreadditions$maxRangeDrop(BlockPos end, Vec3i other, @Local IConnectionPair pair) {
        TileEntityLaserRelay self = (TileEntityLaserRelay) (Object) this;
        BlockPos[] ends = pair.getPositions();
        if (ends[0] == null || ends[1] == null) return end.distSqr(other);
        return LaserConnections.withinLinkDistance(self.getLevel(), ends[0], ends[1]) ? 0D : Double.MAX_VALUE;
    }
}
