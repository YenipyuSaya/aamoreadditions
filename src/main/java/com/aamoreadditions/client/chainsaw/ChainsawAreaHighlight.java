package com.aamoreadditions.client.chainsaw;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.chainsaw.ChainsawItem;
import com.aamoreadditions.chainsaw.ChainsawTreeFelling;
import com.aamoreadditions.chainsaw.ChainsawUpgrades;
import de.ellpeck.actuallyadditions.mod.util.AssetUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import java.util.List;

/** Like AA's area-chip block outline. Recompute at most once per world tick. */
@EventBusSubscriber(modid=AAMoreAdditions.MODID,value=Dist.CLIENT)
public final class ChainsawAreaHighlight {
    private static java.lang.ref.WeakReference<Level> lastLevel=new java.lang.ref.WeakReference<>(null);
    private static long lastTick=-1;
    private static BlockPos lastOrigin;
    private static Direction lastFace;
    private static int lastEnergy=-1,lastRadius=-1,lastCost=-1;
    private static List<BlockPos> targets=List.of();
    @SubscribeEvent public static void highlight(RenderHighlightEvent.Block e){
        var player=Minecraft.getInstance().player;
        if(player==null||player.isShiftKeyDown()||player.isCreative()||player.isUsingItem())return;
        var stack=player.getMainHandItem();
        if(!(stack.getItem() instanceof ChainsawItem saw)||!saw.powered(stack))return;
        var profile=ChainsawUpgrades.profile(stack);
        if(profile.radius()==0)return;
        var level=player.level();var origin=e.getTarget().getBlockPos();var face=e.getTarget().getDirection();
        int energy=saw.getEnergyStored(stack),cost=profile.energyPerBlock(),radius=profile.radius();
        if(level!=lastLevel.get()||level.getGameTime()!=lastTick||!origin.equals(lastOrigin)||face!=lastFace
                ||energy!=lastEnergy||radius!=lastRadius||cost!=lastCost){
            lastLevel=new java.lang.ref.WeakReference<>(level);lastTick=level.getGameTime();lastOrigin=origin.immutable();lastFace=face;
            lastEnergy=energy;lastRadius=radius;lastCost=cost;
            var state=level.getBlockState(origin);
            // Do not show a flat area outline for a recognized full-tree cut.
            targets=ChainsawTreeFelling.findTree(level,state,origin).isEmpty()
                    ?ChainsawTreeFelling.areaCandidates(saw,stack,level,state,origin,face,p->true):List.of();
        }
        var vc=e.getMultiBufferSource().getBuffer(RenderType.lines());
        var camera=e.getCamera().getPosition();
        for(var pos:targets)AssetUtil.renderHitOutline(e.getPoseStack(),vc,player,camera.x,camera.y,camera.z,level,pos,level.getBlockState(pos));
    }
    private ChainsawAreaHighlight(){}
}
