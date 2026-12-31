package com.aamoreadditions.client.chainsaw;

import com.aamoreadditions.AAMoreAdditions;
import com.aamoreadditions.chainsaw.ChainsawItem;
import com.aamoreadditions.client.drill.DrillRearArmRenderer;
import com.aamoreadditions.drill.DrillCharge;
import com.mojang.math.Axis;
import de.ellpeck.actuallyadditions.mod.inventory.gui.GuiDrill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

@EventBusSubscriber(modid=AAMoreAdditions.MODID,value=Dist.CLIENT)
public final class ChainsawFirstPerson {
    private static final ChainsawAnimation STATE=new ChainsawAnimation();
    private static final float S=1/16f;
    @SubscribeEvent public static void tick(ClientTickEvent.Pre e){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||!(p.getMainHandItem().getItem() instanceof ChainsawItem item)){STATE.reset();return;}
        STATE.tick(new ChainsawAnimation.Inputs(true,p.getInventory().selected,mc.gameMode!=null&&mc.gameMode.isDestroying(),
                DrillCharge.isActive(p),(!p.onGround()&&!p.isInWater())||p.getAbilities().flying,mc.screen instanceof GuiDrill,item.powered(p.getMainHandItem())));
    }
    @SubscribeEvent public static void attack(InputEvent.InteractionKeyMappingTriggered e){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(e.isAttack()&&p!=null&&mc.screen==null&&p.getMainHandItem().getItem() instanceof ChainsawItem
                &&!DrillCharge.isActive(p)&&(mc.hitResult==null||mc.hitResult.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK)&&(mc.gameMode==null||!mc.gameMode.isDestroying())) STATE.triggerAttack();
    }
    @SubscribeEvent public static void hand(RenderHandEvent e){
        var p=Minecraft.getInstance().player;if(p==null)return;
        boolean main=p.getMainHandItem().getItem() instanceof ChainsawItem;
        boolean off=p.getOffhandItem().getItem() instanceof ChainsawItem;
        if(main&&e.getHand()==InteractionHand.OFF_HAND&&p.getOffhandItem().isEmpty()){e.setCanceled(true);return;}
        boolean isMain=e.getHand()==InteractionHand.MAIN_HAND;
        if(!(isMain?main:off))return;
        e.setCanceled(true);
        boolean right=(p.getMainArm()==HumanoidArm.RIGHT)==isMain;
        var pose=isMain?STATE.sample(e.getPartialTick()):new ChainsawAnimation().sample(1);
        var stack=e.getPoseStack();stack.pushPose();
        float sign=right?1:-1;
        stack.translate(sign*pose.x()*S,pose.y()*S,pose.z()*S);
        stack.mulPose(Axis.YP.rotationDegrees(sign*pose.yaw()));
        stack.mulPose(Axis.XP.rotationDegrees(pose.pitch()));
        stack.mulPose(Axis.ZP.rotationDegrees(pose.roll()));
        stack.translate(-7*S,-8*S,-8*S);
        ChainsawRenderer.render(stack,e.getMultiBufferSource(),e.getPackedLight(),OverlayTexture.NO_OVERLAY,ChainsawRenderer.colorFor(p.getItemInHand(e.getHand())),pose.chain(),pose.hatch(),pose.lift());
        stack.popPose();
        boolean slim=p.getSkin().model()==PlayerSkin.Model.SLIM;
        DrillRearArmRenderer.renderMesh(p,right,sleeve->ChainsawArms.build(pose,right,true,slim,sleeve),stack,e.getMultiBufferSource(),e.getPackedLight());
        if(isMain&&p.getOffhandItem().isEmpty())DrillRearArmRenderer.renderMesh(p,!right,sleeve->ChainsawArms.build(pose,right,false,slim,sleeve),stack,e.getMultiBufferSource(),e.getPackedLight());
    }
    private ChainsawFirstPerson(){}
}
