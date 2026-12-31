package com.aamoreadditions.mixin;

import com.aamoreadditions.laser.LaserConnections;
import de.ellpeck.actuallyadditions.api.ActuallyAdditionsAPI;
import de.ellpeck.actuallyadditions.api.laser.IConnectionPair;
import de.ellpeck.actuallyadditions.api.laser.LaserType;
import de.ellpeck.actuallyadditions.mod.misc.apiimpl.LaserRelayConnectionHandler;
import io.netty.util.internal.ConcurrentSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Authoritative connection rules on the relay blocks themselves, so every tool that connects relays
 * (AA Laser Wrench, Advanced Wrench improved relay mode, anything else calling the handler) is checked:
 * type rule (the Universal Laser Relay links to every type; other relays need the same type), max-of-both distance rule (larger of both ends' max ranges) and per-relay connection cap. Also records establishment
 * order in the dimension's saved data, and forgets it when a link or relay is removed.
 * AA rebuilds networks by removing the network and re-adding the remaining pairs through addConnection;
 * those re-adds skip checks and never change recorded order.
 */
@Mixin(value = LaserRelayConnectionHandler.class, remap = false)
public abstract class LaserRelayConnectionHandlerMixin {

    @Unique
    private static boolean aamoreadditions$isServer(Level world) {
        return world instanceof ServerLevel && !world.isClientSide;
    }

    @Unique
    private static boolean aamoreadditions$validPair(BlockPos a, BlockPos b) {
        return a != null && b != null && a != b && !a.equals(b);
    }

    @Inject(method = "addConnection(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lde/ellpeck/actuallyadditions/api/laser/LaserType;Lnet/minecraft/world/level/Level;ZZ)Z",
            at = @At("HEAD"), cancellable = true)
    private void aamoreadditions$authorize(BlockPos firstRelay, BlockPos secondRelay, LaserType type, Level world,
                                           boolean suppressConnectionRender, boolean removeIfConnected,
                                           CallbackInfoReturnable<Boolean> cir) {
        if (!aamoreadditions$isServer(world) || !aamoreadditions$validPair(firstRelay, secondRelay)) return;
        if (LaserConnections.isRebuilding()) return;
        if (LaserConnections.areConnected(world, firstRelay, secondRelay)) return; // disconnect or no-op
        if (LaserConnections.inSameNetwork(world, firstRelay, secondRelay)) return; // AA adds nothing here
        if (!LaserConnections.tryAuthorizeConnection(world, firstRelay, secondRelay, null)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "addConnection(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lde/ellpeck/actuallyadditions/api/laser/LaserType;Lnet/minecraft/world/level/Level;ZZ)Z",
            at = @At("RETURN"))
    private void aamoreadditions$record(BlockPos firstRelay, BlockPos secondRelay, LaserType type, Level world,
                                        boolean suppressConnectionRender, boolean removeIfConnected,
                                        CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        if (!aamoreadditions$isServer(world) || !aamoreadditions$validPair(firstRelay, secondRelay)) return;
        if (LaserConnections.isRebuilding()) return;
        // Only a link that now exists is recorded; a disconnect (or AA's same-network no-op) is not.
        if (LaserConnections.areConnected(world, firstRelay, secondRelay)) {
            LaserConnections.recordIfAbsent(world, firstRelay, secondRelay);
        }
    }

    @Inject(method = "removeConnection", at = @At("HEAD"))
    private void aamoreadditions$removeHead(Level world, BlockPos firstRelay, BlockPos secondRelay, CallbackInfo ci) {
        if (!aamoreadditions$isServer(world)) return;
        LaserConnections.beginRebuild();
        if (aamoreadditions$validPair(firstRelay, secondRelay)
                && LaserConnections.areConnected(world, firstRelay, secondRelay)) {
            LaserConnections.forget(world, firstRelay, secondRelay);
        }
    }

    @Inject(method = "removeConnection", at = @At("RETURN"))
    private void aamoreadditions$removeReturn(Level world, BlockPos firstRelay, BlockPos secondRelay, CallbackInfo ci) {
        if (!aamoreadditions$isServer(world)) return;
        LaserConnections.endRebuild();
    }

    @Inject(method = "removeRelayFromNetwork", at = @At("HEAD"))
    private void aamoreadditions$removeRelayHead(BlockPos relay, Level world, CallbackInfo ci) {
        if (!aamoreadditions$isServer(world) || relay == null) return;
        LaserConnections.beginRebuild();
        ConcurrentSet<IConnectionPair> set = ActuallyAdditionsAPI.connectionHandler.getConnectionsFor(relay, world);
        if (set == null) return;
        List<IConnectionPair> snapshot = new ArrayList<>(set);
        for (IConnectionPair pair : snapshot) {
            BlockPos[] ends = pair.getPositions();
            if (ends[0] == null || ends[1] == null) continue;
            LaserConnections.forget(world, ends[0], ends[1]);
        }
    }

    @Inject(method = "removeRelayFromNetwork", at = @At("RETURN"))
    private void aamoreadditions$removeRelayReturn(BlockPos relay, Level world, CallbackInfo ci) {
        if (!aamoreadditions$isServer(world)) return;
        LaserConnections.endRebuild();
    }
}
