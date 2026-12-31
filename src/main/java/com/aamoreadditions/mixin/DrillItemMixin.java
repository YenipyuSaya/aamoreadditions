package com.aamoreadditions.mixin;

import com.aamoreadditions.drill.DrillCombatStats;
import com.aamoreadditions.drill.DrillCharge;
import com.aamoreadditions.drill.DrillPower;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Rebalances all 16 Actually Additions drills to 12 Attack Damage (powered) and 0.8 Attack Speed.
 */
@Mixin(DrillItem.class)
public abstract class DrillItemMixin {
    @Shadow @Final @Mutable
    private ItemAttributeModifiers attributes_unpowered;

    @Shadow @Final @Mutable
    private ItemAttributeModifiers attributes_powered;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void aama$rebalanceDrillCombatStats(CallbackInfo ci) {
        this.attributes_powered = DrillCombatStats.buildPoweredModifiers();
        this.attributes_unpowered = DrillCombatStats.buildUnpoweredModifiers();
    }

    @Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
    private void aama$unpoweredDestroySpeed(ItemStack stack, BlockState state, CallbackInfoReturnable<Float> cir) {
        if (!DrillPower.isPowered(stack)) cir.setReturnValue(Items.WOODEN_PICKAXE.getDefaultInstance().getDestroySpeed(state));
    }

    @Inject(method = "isCorrectToolForDrops", at = @At("HEAD"), cancellable = true)
    private void aama$unpoweredDrops(ItemStack stack, BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (!DrillPower.isPowered(stack)) cir.setReturnValue(Items.WOODEN_PICKAXE.getDefaultInstance().isCorrectToolForDrops(state));
    }

    @Inject(method = "getDefaultAttributeModifiers", at = @At("HEAD"), cancellable = true)
    private void aama$chargeAwareAttributes(ItemStack stack, CallbackInfoReturnable<ItemAttributeModifiers> cir) {
        cir.setReturnValue(DrillPower.isPowered(stack) ? attributes_powered : attributes_unpowered);
    }

    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return DrillCharge.USE_DURATION;
    }

    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return !DrillCharge.isActive(player);
    }

    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remainingTicks) {
        if (level instanceof ServerLevel server && user instanceof Player player) DrillCharge.tick(server, player, stack);
    }

    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remainingTicks) {
        if (user instanceof Player player) DrillCharge.updateMovement(player, false);
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void aama$startCharge(Level level, Player player, InteractionHand hand,
                                 CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack stack = player.getItemInHand(hand);
        if (DrillCharge.tryStart(player, hand, stack)) cir.setReturnValue(InteractionResultHolder.consume(stack));
    }

    @Inject(method = "useOn", at = @At("RETURN"), cancellable = true)
    private void aama$startChargeOnBlock(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        Player player = context.getPlayer();
        if (cir.getReturnValue() == InteractionResult.PASS && player != null
                && DrillCharge.tryStart(player, context.getHand(), context.getItemInHand()))
            cir.setReturnValue(InteractionResult.CONSUME);
    }

    @Inject(method = "interactLivingEntity", at = @At("HEAD"), cancellable = true)
    private void aama$startChargeOnEntity(ItemStack stack, Player player, LivingEntity target,
                                         InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown()) return;
        cir.setReturnValue(DrillCharge.tryStart(player, hand, stack) ? InteractionResult.CONSUME : InteractionResult.PASS);
    }
}
