package com.aamoreadditions.chainsaw;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.enchantment.Enchantments;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import static de.ellpeck.actuallyadditions.mod.items.ItemDrillUpgrade.UpgradeType.*;
import static org.junit.jupiter.api.Assertions.*;

class ChainsawUpgradesTest {
    @Test void speedsKeepChainsawBaselineAndMatchAAIncreases(){
        var plain=ChainsawUpgrades.profile(Set.of());
        assertEquals(100,plain.energyPerBlock());assertEquals(9,plain.efficiency(9));
        var one=ChainsawUpgrades.profile(Set.of(SPEED));
        assertEquals(150,one.energyPerBlock());assertEquals(17,one.efficiency(9));
        var two=ChainsawUpgrades.profile(Set.of(SPEED,SPEED_II));
        assertEquals(225,two.energyPerBlock());assertEquals(34,two.efficiency(9));
        var three=ChainsawUpgrades.profile(Set.of(SPEED,SPEED_II,SPEED_III));
        assertEquals(400,three.energyPerBlock());assertEquals(46,three.efficiency(9));
        assertEquals(0,ChainsawUpgrades.profile(Set.of(SPEED_II,SPEED_III)).speedTier());
    }
    @Test void contactSpeedTierTracksOnlyConsecutiveSpeedAugments(){
        assertEquals(0,ChainsawUpgrades.speedTier(Set.of(FORTUNE,THREE_BY_THREE)));
        assertEquals(0,ChainsawUpgrades.speedTier(Set.of(SPEED_II,SPEED_III)));
        assertEquals(1,ChainsawUpgrades.speedTier(Set.of(SPEED,SPEED_III)));
        assertEquals(2,ChainsawUpgrades.speedTier(Set.of(SPEED,SPEED_II,SILK_TOUCH)));
        assertEquals(3,ChainsawUpgrades.speedTier(Set.of(SPEED,SPEED_II,SPEED_III,PLACER)));
    }
    @Test void fortuneAndSilkPowerRequirementAndCosts(){
        var fortune=ChainsawUpgrades.profile(Set.of(FORTUNE));
        assertEquals(140,fortune.energyPerBlock());
        assertEquals(1,fortune.enchantmentLevel(true,Enchantments.FORTUNE));
        assertEquals(0,fortune.enchantmentLevel(false,Enchantments.FORTUNE));
        var fortune3=ChainsawUpgrades.profile(Set.of(FORTUNE,FORTUNE_II));
        assertEquals(220,fortune3.energyPerBlock());
        assertEquals(3,fortune3.enchantmentLevel(true,Enchantments.FORTUNE));
        var silk=ChainsawUpgrades.profile(Set.of(SILK_TOUCH,FORTUNE,FORTUNE_II));
        assertEquals(320,silk.energyPerBlock());
        assertEquals(1,silk.enchantmentLevel(true,Enchantments.SILK_TOUCH));
        assertEquals(0,silk.enchantmentLevel(false,Enchantments.SILK_TOUCH));
        assertEquals(0,silk.enchantmentLevel(true,Enchantments.FORTUNE));
        assertEquals(0,silk.enchantmentLevel(true,Enchantments.LOOTING));
    }
    @Test void areaPenaltiesDependencyAndAllEightAvailableSlots(){
        var area=ChainsawUpgrades.profile(Set.of(THREE_BY_THREE));
        assertEquals(110,area.energyPerBlock());assertEquals(1,area.radius());
        assertEquals(4.5f,area.efficiency(9),.001);
        var wide=ChainsawUpgrades.profile(Set.of(THREE_BY_THREE,FIVE_BY_FIVE));
        assertEquals(140,wide.energyPerBlock());assertEquals(2,wide.radius());
        assertEquals(1.575f,wide.efficiency(9),.001f);
        assertEquals(0,ChainsawUpgrades.profile(Set.of(FIVE_BY_FIVE)).radius());
        var eight=ChainsawUpgrades.profile(Set.of(SPEED,SPEED_II,SPEED_III,FORTUNE,FORTUNE_II,THREE_BY_THREE,FIVE_BY_FIVE,PLACER));
        assertEquals(560,eight.energyPerBlock());assertEquals(8.05f,eight.efficiency(9),.001f);
        assertEquals(3,eight.enchantmentLevel(true,Enchantments.FORTUNE));
    }
    @Test void areaPlanesNeverRepeatOriginalAndVerticalFiveByFiveIsRaised(){
        BlockPos origin=new BlockPos(10,20,30);
        for(Direction face:Direction.values()){
            var a=ChainsawUpgrades.areaPositions(origin,face,1);
            var b=ChainsawUpgrades.areaPositions(origin,face,2);
            for(var positions:List.of(a,b)){
                assertFalse(positions.contains(origin));assertEquals(positions.size(),Set.copyOf(positions).size());
                for(var p:positions)assertEquals(origin.get(face.getAxis()),p.get(face.getAxis()));
            }
            assertEquals(8,a.size());assertEquals(24,b.size());
            if(face.getAxis()!=Direction.Axis.Y){
                assertEquals(19,b.stream().mapToInt(BlockPos::getY).min().orElseThrow());
                assertEquals(23,b.stream().mapToInt(BlockPos::getY).max().orElseThrow());
            }
        }
    }
}
