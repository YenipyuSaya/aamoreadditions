package com.aamoreadditions.mixin;

import com.aamoreadditions.p2p.ItemRelayP2P;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityItemInterface;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An item interface (including the hopping one) must not use a P2P item relay as its
 * connected network entry, even if the two blocks are still adjacent.
 */
@Mixin(value = TileEntityItemInterface.class, remap = false)
public abstract class TileEntityItemInterfaceMixin {
    @Inject(method = "saveDataOnChangeOrWorldStart", at = @At("RETURN"))
    private void aamoreadditions$rejectP2PRelay(CallbackInfo ci) {
        TileEntityItemInterface self = (TileEntityItemInterface) (Object) this;
        TileEntityLaserRelayItem relay = self.connectedRelay;
        if (relay != null && ItemRelayP2P.isEnabled(relay)) self.connectedRelay = null;
    }
}
