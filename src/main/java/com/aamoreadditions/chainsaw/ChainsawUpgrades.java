package com.aamoreadditions.chainsaw;

import de.ellpeck.actuallyadditions.mod.components.ActuallyComponents;
import de.ellpeck.actuallyadditions.mod.items.DrillItem;
import de.ellpeck.actuallyadditions.mod.items.ItemDrillUpgrade;
import de.ellpeck.actuallyadditions.mod.items.ItemDrillUpgrade.UpgradeType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import static de.ellpeck.actuallyadditions.mod.items.ItemDrillUpgrade.UpgradeType.*;

/** Read AA's original installed augments; keep the same tiers, costs and
 * loot effects, with the chainsaw's own axe mining baseline. */
public final class ChainsawUpgrades {
    private ChainsawUpgrades(){}
    public record Profile(int speedTier,int radius,boolean silk,int fortune,int energyPerBlock) {
        public float efficiency(float base){
            float added=switch(speedTier){case 1->8;case 2->25;case 3->37;default->0;};
            return (base+added)*(radius>=1?.5f:1f)*(radius>=2?.35f:1f);
        }
        public int enchantmentLevel(boolean powered,ResourceKey<Enchantment> key){
            if(!powered)return 0;
            if(key.equals(Enchantments.SILK_TOUCH))return silk?1:0;
            if(key.equals(Enchantments.FORTUNE))return silk?0:fortune;
            return 0;
        }
    }
    /** AA's consecutive speed tiers are shared by the drill and chainsaw. */
    public static int speedTier(ItemStack stack){return speedTier(DrillItem.getUpgrades(stack));}
    public static int speedTier(Collection<UpgradeType> chips){
        return chips.contains(SPEED)?chips.contains(SPEED_II)?chips.contains(SPEED_III)?3:2:1:0;
    }
    public static Profile profile(ItemStack stack){return profile(DrillItem.getUpgrades(stack));}
    public static Profile profile(Collection<UpgradeType> chips){
        int speed=speedTier(chips);
        int radius=chips.contains(THREE_BY_THREE)?chips.contains(FIVE_BY_FIVE)?2:1:0;
        boolean silk=chips.contains(SILK_TOUCH);
        int fortune=chips.contains(FORTUNE)?chips.contains(FORTUNE_II)?3:1:0;
        int energy=ChainsawStats.ENERGY_PER_ACTION+switch(speed){case 1->50;case 2->125;case 3->300;default->0;};
        if(silk)energy+=100;
        if(fortune>0)energy+=fortune==3?120:40;
        if(radius>0)energy+=radius==2?40:10;
        return new Profile(speed,radius,silk,fortune,energy);
    }
    public static ItemStack placer(ItemStack stack){
        var contents=stack.getOrDefault(ActuallyComponents.CONTENTS.get(),ItemContainerContents.EMPTY);
        for(var slot:contents.nonEmptyItems()){
            if(!slot.isEmpty()&&slot.getItem() instanceof ItemDrillUpgrade upgrade&&upgrade.type==PLACER)return slot;
        }
        return ItemStack.EMPTY;
    }
    // Gameplay enchantments are virtual; never alter the persistent component.
    // NeoForge uses these hooks for both loot predicates and fortune bonuses.
    public static int enchantmentLevel(ItemStack stack,Holder<Enchantment> enchantment,boolean powered){
        int stored=stack.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY).getLevel(enchantment);
        return enchantment.unwrapKey().map(key->Math.max(stored,profile(stack).enchantmentLevel(powered,key))).orElse(stored);
    }
    public static ItemEnchantments enchantments(ItemStack stack,HolderLookup.RegistryLookup<Enchantment> lookup,boolean powered){
        var stored=stack.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY);
        if(!powered)return stored;
        Profile p=profile(stack);
        var result=new ItemEnchantments.Mutable(stored);
        for(var key:List.of(Enchantments.SILK_TOUCH,Enchantments.FORTUNE)){
            int n=p.enchantmentLevel(true,key);
            if(n>0)lookup.get(key).ifPresent(holder->result.upgrade(holder,n));
        }
        return result.toImmutable();
    }
    /** AA's 5x5 vertical footprint is centred one block above the initial cut.
     * Initial block is excluded, all other positions appear exactly once. */
    public static List<BlockPos> areaPositions(BlockPos origin,Direction face,int radius){
        if(radius<1||radius>2)return List.of();
        var axis=face.getAxis();
        BlockPos center=radius==2&&axis!=Direction.Axis.Y?origin.above():origin;
        var positions=new ArrayList<BlockPos>();
        for(int a=-radius;a<=radius;a++)for(int b=-radius;b<=radius;b++){
            var p=switch(axis){
                case X->center.offset(0,a,b);
                case Y->center.offset(a,0,b);
                case Z->center.offset(a,b,0);
            };
            if(!p.equals(origin))positions.add(p);
        }
        positions.sort(Comparator.comparingInt((BlockPos p)->p.distManhattan(origin))
                .thenComparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        return List.copyOf(positions);
    }
}
