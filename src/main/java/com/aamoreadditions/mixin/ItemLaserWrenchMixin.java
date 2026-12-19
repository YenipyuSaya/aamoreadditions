package com.aamoreadditions.mixin;

import com.aamoreadditions.laser.LaserConnections;
import de.ellpeck.actuallyadditions.api.ActuallyAdditionsAPI;
import de.ellpeck.actuallyadditions.mod.components.ActuallyComponents;
import de.ellpeck.actuallyadditions.mod.items.ItemLaserWrench;
import de.ellpeck.actuallyadditions.mod.items.ItemPhantomConnector;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
 * AA Laser Wrench, second click of a relay pair: AA's own check requires the same laser type and a
 * distance within the smaller of both max ranges, which cannot express the Universal Laser Relay
 * (links to every relay type) or the max-of-both distance rule. That second click is therefore handled here
 * with the shared rules in {@link LaserConnections} (type + max-of-both distance via
 * {@link LaserConnections#canLink}, connection caps via {@link LaserConnections#canConnect}), keeping
 * AA's messages, staging clear and client updates. The first click (storing a relay), the client side
 * and a saved position that is no longer a relay stay AA's.
 */
@Mixin(value = ItemLaserWrench.class, remap = false)
public abstract class ItemLaserWrenchMixin {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$connect(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        Level world = context.getLevel();
        if (world.isClientSide) return;
        BlockPos pos = context.getClickedPos();
        if (!(world.getBlockEntity(pos) instanceof TileEntityLaserRelay relay)) return;
        ItemStack stack = context.getItemInHand();
        BlockPos savedPos = ItemPhantomConnector.getStoredPosition(stack);
        if (savedPos == null) return;
        if (!(world.getBlockEntity(savedPos) instanceof TileEntityLaserRelay savedRelay)) return;
        Player player = context.getPlayer();

        boolean sameWorld = ItemPhantomConnector.getStoredWorld(stack) == world.dimension();
        if (sameWorld && LaserConnections.canLink(world, savedPos, pos)) {
            // Cap check for the failure message; the authoritative check is on the relay handler.
            if (!LaserConnections.areConnected(world, savedPos, pos)
                    && !LaserConnections.inSameNetwork(world, savedPos, pos)
                    && !LaserConnections.canConnect(world, savedPos, pos, player)) {
                ItemPhantomConnector.clearStorage(stack, ActuallyComponents.POSITION.get(), ActuallyComponents.LEVEL.get());
                cir.setReturnValue(InteractionResult.FAIL);
                return;
            }
            if (ActuallyAdditionsAPI.connectionHandler.addConnection(savedPos, pos, relay.type, world, false, true)) {
                ItemPhantomConnector.clearStorage(stack, ActuallyComponents.POSITION.get(), ActuallyComponents.LEVEL.get());
                savedRelay.sendUpdate();
                relay.sendUpdate();
                if (player != null) {
                    player.displayClientMessage(Component.translatable("tooltip.actuallyadditions.laser.connected.desc"), true);
                }
                cir.setReturnValue(InteractionResult.SUCCESS);
                return;
            }
        }
        if (player != null) {
            player.displayClientMessage(Component.translatable("tooltip.actuallyadditions.laser.cantConnect.desc"), false);
        }
        ItemPhantomConnector.clearStorage(stack, ActuallyComponents.POSITION.get(), ActuallyComponents.LEVEL.get());
        cir.setReturnValue(InteractionResult.SUCCESS);
    }
}
