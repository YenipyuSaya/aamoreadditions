package com.aamoreadditions.mixin;

import com.aamoreadditions.laser.LaserConnections;
import com.aamoreadditions.laser.LaserRelayConfig;
import com.aamoreadditions.laser.LaserRelayKind;
import de.ellpeck.actuallyadditions.mod.items.ActuallyItems;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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
}
