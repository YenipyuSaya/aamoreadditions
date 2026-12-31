package com.aamoreadditions.chainsaw;

import com.aamoreadditions.drill.DrillCharge;
import de.ellpeck.actuallyadditions.mod.inventory.ContainerDrill;
import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import de.ellpeck.actuallyadditions.mod.items.ItemDrillUpgrade;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.BlockHitResult;
import java.util.List;
import de.ellpeck.actuallyadditions.mod.items.base.ItemEnergy;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.neoforged.neoforge.common.extensions.IBlockStateExtension;

/** Standalone AA-style FE tool, uses axe harvesting and AA’s shared upgrade inventory. */
public final class ChainsawItem extends ItemEnergy {
    private final ItemAttributeModifiers poweredModifiers=ChainsawStats.modifiers(true), emptyModifiers=ChainsawStats.modifiers(false);
    public ChainsawItem(){
        super(new Properties().stacksTo(1).component(DataComponents.UNBREAKABLE,new Unbreakable(false))
                .component(DataComponents.TOOL,Tiers.NETHERITE.createToolProperties(BlockTags.MINEABLE_WITH_AXE)),
                ChainsawStats.CAPACITY,ChainsawStats.TRANSFER);
    }
    public int miningCost(ItemStack s){return ChainsawUpgrades.profile(s).energyPerBlock();}
    public boolean powered(ItemStack s){return getEnergyStored(s)>=miningCost(s);}
    private ItemStack axe(ItemStack s){return (powered(s)?Items.NETHERITE_AXE:Items.WOODEN_AXE).getDefaultInstance();}
    @Override public float getDestroySpeed(ItemStack s,BlockState b){
        float speed=axe(s).getDestroySpeed(b);
        return powered(s)&&speed>1?ChainsawUpgrades.profile(s).efficiency(speed):speed;
    }
    @Override public boolean isCorrectToolForDrops(ItemStack s,BlockState b){return axe(s).isCorrectToolForDrops(b);}
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack s){return powered(s)?poweredModifiers:emptyModifiers;}
    public boolean canPerformAction(ItemStack s,ItemAbility action){return action==ItemAbilities.AXE_DIG||action==ItemAbilities.AXE_STRIP;}
    private void pay(ItemStack s,LivingEntity e,int cost){
        if(!e.level().isClientSide&&getEnergyStored(s)>=cost&&!(e instanceof Player p&&p.isCreative()))extractEnergy(s,cost,false);
    }
    // Mapped vanilla compile classpath lacks NeoForge's patched Item methods;
    // these exact signatures override IItemExtension on the real mod runtime.
    public int getEnchantmentLevel(ItemStack s,Holder<Enchantment> enchantment){
        return ChainsawUpgrades.enchantmentLevel(s,enchantment,powered(s));
    }
    public ItemEnchantments getAllEnchantments(ItemStack s,HolderLookup.RegistryLookup<Enchantment> lookup){
        return ChainsawUpgrades.enchantments(s,lookup,powered(s));
    }
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack,ItemStack newStack){return !ItemStack.isSameItem(oldStack,newStack);}
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> tooltip,TooltipFlag flag){
        super.appendHoverText(stack,context,tooltip,flag);
        tooltip.add(Component.translatable("tooltip.actuallyadditions.drill.augments",DrillItem.getUpgradesString(stack)).withStyle(ChatFormatting.GRAY));
        ItemStack placer=ChainsawUpgrades.placer(stack);
        if(!placer.isEmpty())tooltip.add(Component.translatable("tooltip.actuallyadditions.placer_augment",ItemDrillUpgrade.getSlotToPlaceFrom(placer)+1).withStyle(ChatFormatting.GRAY));
    }
    @Override public boolean mineBlock(ItemStack s,Level level,BlockState b,BlockPos pos,LivingEntity e){
        if(b.getDestroySpeed(level,pos)!=0){
            if(level instanceof ServerLevel server&&e instanceof ServerPlayer player)
                ChainsawTreeFelling.consider(this,s,server,b,pos,player);
            pay(s,e,miningCost(s));
        }
        return true;
    }
    @Override public boolean hurtEnemy(ItemStack s,LivingEntity target,LivingEntity attacker){if(powered(s))pay(s,attacker,miningCost(s));return true;}
    @Override public boolean canAttackBlock(BlockState state,Level level,BlockPos pos,Player player){return !DrillCharge.isActive(player);}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack stack=player.getItemInHand(hand);
        if(player.isShiftKeyDown()&&hand==InteractionHand.MAIN_HAND){
            if(!level.isClientSide)player.openMenu(new SimpleMenuProvider((id,inv,p)->new ContainerDrill(id,inv),Component.translatable("gui.aamoreadditions.drill.upgrade_slots")));
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
        return DrillCharge.tryStart(player,hand,stack)?InteractionResultHolder.consume(stack):InteractionResultHolder.pass(stack);
    }
    private static final class PlacementContext extends UseOnContext {
        PlacementContext(Level level,Player player,InteractionHand hand,ItemStack item,BlockHitResult hit){
            super(level,player,hand,item,hit);
        }
    }
    @Override public InteractionResult useOn(UseOnContext ctx){
        var player=ctx.getPlayer();var level=ctx.getLevel();var pos=ctx.getClickedPos();
        if(player!=null&&player.isShiftKeyDown())return InteractionResult.PASS;
        // AA placer uses the configured hotbar slot, first priority on a block.
        if(player!=null){
            ItemStack placer=ChainsawUpgrades.placer(ctx.getItemInHand());
            if(!placer.isEmpty()){
                int index=ItemDrillUpgrade.getSlotToPlaceFrom(placer);
                if(index>=0&&index<9){
                    var item=player.getInventory().getItem(index);
                    if(!item.isEmpty()&&item!=ctx.getItemInHand()&&!(item.getItem() instanceof ChainsawItem)&&!(item.getItem() instanceof DrillItem)){
                        var hit=new BlockHitResult(ctx.getClickLocation(),ctx.getClickedFace(),pos,ctx.isInside());
                        var placed=item.useOn(new PlacementContext(level,player,ctx.getHand(),item,hit));
                        if(placed!=InteractionResult.PASS)return placed;
                    }
                }
            }
        }
        var state=level.getBlockState(pos);
        // Query stripping ONLY. Never call vanilla AxeItem.useOn, which also scrapes copper and removes wax.
        BlockState stripped=((IBlockStateExtension)(Object)state).getToolModifiedState(ctx,ItemAbilities.AXE_STRIP,false);
        if(stripped!=null&&stripped!=state){
            if(!level.isClientSide){
                if(player instanceof ServerPlayer server)CriteriaTriggers.ITEM_USED_ON_BLOCK.trigger(server,pos,ctx.getItemInHand());
                level.setBlock(pos,stripped,11);
                level.gameEvent(GameEvent.BLOCK_CHANGE,pos,GameEvent.Context.of(player,stripped));
                if(player!=null)pay(ctx.getItemInHand(),player,miningCost(ctx.getItemInHand()));
            }
            level.playSound(player,pos,SoundEvents.AXE_STRIP,SoundSource.BLOCKS,1,1);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return player!=null&&DrillCharge.tryStart(player,ctx.getHand(),ctx.getItemInHand())?InteractionResult.CONSUME:InteractionResult.PASS;
    }
    @Override public InteractionResult interactLivingEntity(ItemStack stack,Player player,LivingEntity target,InteractionHand hand){
        return DrillCharge.tryStart(player,hand,stack)?InteractionResult.CONSUME:InteractionResult.PASS;
    }
    @Override public int getUseDuration(ItemStack s,LivingEntity e){return DrillCharge.USE_DURATION;}
    @Override public void onUseTick(Level level,LivingEntity e,ItemStack stack,int remaining){if(level instanceof ServerLevel s&&e instanceof Player p)DrillCharge.tick(s,p,stack);}
    @Override public void releaseUsing(ItemStack stack,Level level,LivingEntity e,int remaining){if(e instanceof Player p)DrillCharge.updateMovement(p,false);}
}
