package com.aamoreadditions.mixin;

import com.aamoreadditions.laser.LaserConnections;
import de.ellpeck.actuallyadditions.api.ActuallyAdditionsAPI;
import de.ellpeck.actuallyadditions.mod.items.ItemLaserWrench;
import de.ellpeck.actuallyadditions.mod.items.ItemPhantomConnector;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AA Laser Wrench: pre-check the per-relay connection cap so the player sees the max_connections message.
 * The authoritative cap/distance check and order recording live in {@link LaserRelayConnectionHandlerMixin}.
 */
@Mixin(value = ItemLaserWrench.class, remap = false)
public abstract class ItemLaserWrenchMixin {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$capCheck(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        Level world = context.getLevel();
        if (world.isClientSide) return;
        BlockPos pos = context.getClickedPos();
        BlockEntity tile = world.getBlockEntity(pos);
        if (!(tile instanceof TileEntityLaserRelay relay)) return;
        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();
        BlockPos savedPos = ItemPhantomConnector.getStoredPosition(stack);
        if (savedPos == null) return; // storing first end — no cap check yet
        BlockEntity savedTile = world.getBlockEntity(savedPos);
        if (!(savedTile instanceof TileEntityLaserRelay savedRelay)) return;
        int distanceSq = (int) savedPos.distSqr(pos);
        int lowestRange = Math.min(relay.getMaxRange(), savedRelay.getMaxRange());
        int range = lowestRange * lowestRange;
        if (ItemPhantomConnector.getStoredWorld(stack) != world.dimension()
                || savedRelay.type != relay.type
                || distanceSq > range) {
            return; // let AA show its own failure message
        }
        // Same-network path (disconnect or AA no-op): no new link is added, no capacity check.
        if (ActuallyAdditionsAPI.connectionHandler.getNetworkFor(savedPos, world)
                == ActuallyAdditionsAPI.connectionHandler.getNetworkFor(pos, world)
                && ActuallyAdditionsAPI.connectionHandler.getNetworkFor(pos, world) != null) {
            return;
        }
        if (!LaserConnections.canConnect(world, savedPos, pos, player)) {
            ItemPhantomConnector.clearStorage(stack,
                    de.ellpeck.actuallyadditions.mod.components.ActuallyComponents.POSITION.get(),
                    de.ellpeck.actuallyadditions.mod.components.ActuallyComponents.LEVEL.get());
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}
