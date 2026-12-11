package com.aamoreadditions.mixin;

import com.aamoreadditions.p2p.ItemRelayP2P;
import de.ellpeck.actuallyadditions.mod.blocks.BlockLaserRelay;
import de.ellpeck.actuallyadditions.mod.blocks.base.FullyDirectionalBlock;
import de.ellpeck.actuallyadditions.mod.items.ItemLaserWrench;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItem;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayItemAdvanced;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Right-click opens the regular item-relay GUI (even when P2P is off).
 * For the advanced relay, P2P-on opens the AAMA menu instead of AA's whitelist GUI.
 * Empty-hand clicks follow the same paths.
 */
@Mixin(value = BlockLaserRelay.class, remap = false)
public abstract class BlockLaserRelayMixin extends FullyDirectionalBlock.Container {
    public BlockLaserRelayMixin(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /**
     * AA's {@code useItemOn} calls {@code this.openGui2(...)} for the advanced item relay.
     * In bytecode that INVOKEVIRTUAL is owned by {@link BlockLaserRelay} (not
     * {@code BlockContainerBase}), so wrapping the base-class method never matched and
     * crashed mixin apply at load. Inject before that call instead.
     */
    @Inject(method = "useItemOn",
            at = @At(value = "INVOKE",
                    target = "Lde/ellpeck/actuallyadditions/mod/blocks/BlockLaserRelay;openGui2(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Ljava/lang/Class;)Lnet/minecraft/world/ItemInteractionResult;"),
            cancellable = true)
    private void aamoreadditions$openAdvanced(ItemStack stack, BlockState state, Level world, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit,
                                              CallbackInfoReturnable<ItemInteractionResult> cir) {
        BlockEntity tile = world.getBlockEntity(pos);
        if (tile instanceof TileEntityLaserRelayItemAdvanced advanced && ItemRelayP2P.isEnabled(advanced)) {
            ItemRelayP2P.openAdvanced(world, player, advanced);
            cir.setReturnValue(ItemInteractionResult.SUCCESS);
        }
    }

    @Inject(method = "useItemOn", at = @At("RETURN"), cancellable = true)
    private void aamoreadditions$openRegularItemRelay(ItemStack stack, BlockState state, Level world, BlockPos pos,
                                                      Player player, InteractionHand hand, BlockHitResult hit,
                                                      CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (cir.getReturnValue() != ItemInteractionResult.FAIL) return;
        if (stack.getItem() instanceof ItemLaserWrench) return;
        BlockEntity tile = world.getBlockEntity(pos);
        if (tile instanceof TileEntityLaserRelayItem item && !(item instanceof TileEntityLaserRelayItemAdvanced)) {
            ItemRelayP2P.openRegular(world, player, item);
            cir.setReturnValue(ItemInteractionResult.SUCCESS);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        BlockEntity be = world.getBlockEntity(pos);
        if (!(be instanceof TileEntityLaserRelay relay)) {
            return super.useWithoutItem(state, world, pos, player, hit);
        }
        if (player.isShiftKeyDown()) {
            ItemStack inRelay = relay.inv.getStackInSlot(0).copy();
            if (!inRelay.isEmpty()) {
                if (!world.isClientSide) {
                    relay.inv.setStackInSlot(0, ItemStack.EMPTY);
                    if (!player.getInventory().add(inRelay)) player.spawnAtLocation(inRelay, 0);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (relay instanceof TileEntityLaserRelayItemAdvanced advanced) {
            if (ItemRelayP2P.isEnabled(advanced)) {
                ItemRelayP2P.openAdvanced(world, player, advanced);
                return InteractionResult.SUCCESS;
            }
            return this.openGui(world, player, pos, TileEntityLaserRelayItemAdvanced.class);
        }
        if (relay instanceof TileEntityLaserRelayItem item) {
            ItemRelayP2P.openRegular(world, player, item);
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, world, pos, player, hit);
    }
}
