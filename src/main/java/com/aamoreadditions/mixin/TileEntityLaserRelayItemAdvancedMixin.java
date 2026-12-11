package com.aamoreadditions.mixin;

import com.aamoreadditions.p2p.ItemRelayP2P;
import de.ellpeck.actuallyadditions.mod.tile.FilterSettings;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItemAdvanced;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * P2P-on button packets go to the independent 24-slot P2P filter. Also blocks
 * item-interface whitelist checks (the parent method is overridden, so it needs its own hook).
 */
@Mixin(value = TileEntityLaserRelayItemAdvanced.class, remap = false)
public abstract class TileEntityLaserRelayItemAdvancedMixin {
    @Inject(method = "onButtonPressed", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$p2pButtons(int buttonID, Player player, CallbackInfo ci) {
        TileEntityLaserRelayItemAdvanced tile = (TileEntityLaserRelayItemAdvanced) (Object) this;
        if (!ItemRelayP2P.isEnabled(tile)) return;
        FilterSettings filter = ItemRelayP2P.p2pFilter(tile);
        switch (buttonID) {
            case 0, 1, 2, 3 -> filter.onButtonPressed(buttonID);
            case 8 -> ItemRelayP2P.smartFill(tile, filter);
        }
        tile.setChanged();
        ci.cancel();
    }

    @Inject(method = "isWhitelisted", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$blockInterface(ItemStack stack, boolean output, CallbackInfoReturnable<Boolean> cir) {
        TileEntityLaserRelayItemAdvanced tile = (TileEntityLaserRelayItemAdvanced) (Object) this;
        if (ItemRelayP2P.isEnabled(tile)) cir.setReturnValue(false);
    }

    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void aamoreadditions$syncP2PFilter(Level level, BlockPos pos, BlockState state,
                                                      BlockEntity be, CallbackInfo ci) {
        if (!(be instanceof TileEntityLaserRelayItemAdvanced tile)) return;
        ItemRelayP2P.serverTickSync(tile);
    }
}
