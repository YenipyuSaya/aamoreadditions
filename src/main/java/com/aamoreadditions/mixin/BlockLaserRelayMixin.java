package com.aamoreadditions.mixin;

import com.aamoreadditions.block.UniversalLaserRelayBlockEntity;
import com.aamoreadditions.laser.EnergyRelay;
import com.aamoreadditions.menu.UniversalLaserRelayMenu;
import com.aamoreadditions.laser.FluidRelay;
import com.aamoreadditions.p2p.ItemRelayP2P;
import com.aamoreadditions.item.UpgradeWrenchItem;
import com.aamoreadditions.item.WrenchMode;
import de.ellpeck.actuallyadditions.mod.blocks.BlockLaserRelay;
import de.ellpeck.actuallyadditions.mod.blocks.base.FullyDirectionalBlock;
import de.ellpeck.actuallyadditions.mod.items.ItemLaserWrench;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelay;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayEnergy;
import de.ellpeck.actuallyadditions.mod.tile.TileEntityLaserRelayFluids;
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
        if (aamoreadditions$mainHandRelayWrench(stack, hand)) {
            // Main-hand Advanced Wrench in Improved Relay Connector mode: let the wrench item connect instead of opening a GUI.
            cir.setReturnValue(ItemInteractionResult.FAIL);
            return;
        }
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
        if (aamoreadditions$mainHandRelayWrench(stack, hand)) return; // FAIL: the wrench item's useOn connects
        BlockEntity tile = world.getBlockEntity(pos);
        if (tile instanceof UniversalLaserRelayBlockEntity universal) {
            aamoreadditions$openUniversal(world, player, universal);
            cir.setReturnValue(ItemInteractionResult.SUCCESS);
        } else if (tile instanceof TileEntityLaserRelayItem item && !(item instanceof TileEntityLaserRelayItemAdvanced)) {
            ItemRelayP2P.openRegular(world, player, item);
            cir.setReturnValue(ItemInteractionResult.SUCCESS);
        } else if (tile instanceof TileEntityLaserRelayEnergy energy) {
            EnergyRelay.open(world, player, energy);
            cir.setReturnValue(ItemInteractionResult.SUCCESS);
        } else if (tile instanceof TileEntityLaserRelayFluids fluid) {
            FluidRelay.open(world, player, fluid);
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
        if (relay instanceof UniversalLaserRelayBlockEntity universal) {
            aamoreadditions$openUniversal(world, player, universal);
            return InteractionResult.SUCCESS;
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
        if (relay instanceof TileEntityLaserRelayEnergy energy) {
            EnergyRelay.open(world, player, energy);
            return InteractionResult.SUCCESS;
        }
        if (relay instanceof TileEntityLaserRelayFluids fluid) {
            FluidRelay.open(world, player, fluid);
            return InteractionResult.SUCCESS;
        }
        return super.useWithoutItem(state, world, pos, player, hit);
    }

    /**
     * True when the main hand holds the Advanced Wrench in Improved Relay Connector mode.
     * Offhand is intentionally excluded: a direct right-click then opens the GUI (via the main-hand pass),
     * while sneak-right-click skips block use and reaches the offhand wrench's connection.
     */
    @org.spongepowered.asm.mixin.Unique
    private static void aamoreadditions$openUniversal(Level world, Player player, UniversalLaserRelayBlockEntity tile) {
        if (!world.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp) {
            sp.openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (id, inv, p) -> new UniversalLaserRelayMenu(id, inv, tile),
                    tile.getBlockState().getBlock().getName()
            ), tile.getBlockPos());
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean aamoreadditions$mainHandRelayWrench(ItemStack stack, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND
                && stack.getItem() instanceof UpgradeWrenchItem
                && WrenchMode.of(stack) == WrenchMode.RELAY;
    }
}
