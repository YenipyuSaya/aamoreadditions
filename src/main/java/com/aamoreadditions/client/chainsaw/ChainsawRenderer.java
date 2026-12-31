package com.aamoreadditions.client.chainsaw;

import com.aamoreadditions.client.drill.Drill3DRenderer;
import com.aamoreadditions.chainsaw.ChainsawColors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import java.util.List;
import static com.aamoreadditions.client.chainsaw.ChainsawGeometry.*;

public final class ChainsawRenderer {
    private static final float S=1/16f;
    private static void parts(PoseStack p,MultiBufferSource b,List<Part> list,float r,float g,float bl,int light,int overlay) {
        var vc=b.getBuffer(RenderType.entityCutoutNoCull(Drill3DRenderer.ATLAS_TEXTURE));
        for(var part:list){
            p.pushPose();
            p.translate(part.px()*S,part.py()*S,part.pz()*S);
            if(part.rx()!=0)p.mulPose(Axis.XP.rotationDegrees(part.rx()));
            if(part.rz()!=0)p.mulPose(Axis.ZP.rotationDegrees(part.rz()));
            Drill3DRenderer.renderAtlasCubes(p.last(),vc,List.of(part.cube()),r,g,bl,light,overlay);
            p.popPose();
        }
    }
    public static int colorFor(ItemStack stack){
        return ChainsawColors.colorForPath(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
    }
    public static void render(PoseStack p,MultiBufferSource b,int light,int overlay,int tintRgb,float chain,float hatch,float lift) {
        parts(p,b,BODY,1,1,1,light,overlay);
        parts(p,b,TINT,((tintRgb>>16)&255)/255f,((tintRgb>>8)&255)/255f,(tintRgb&255)/255f,light,overlay);
        innerRing(p,b,tintRgb,light,overlay);
        parts(p,b,ENERGY,1,1,1,LightTexture.FULL_BRIGHT,overlay);
        parts(p,b,BAR,1,1,1,light,overlay);
        p.pushPose();p.translate(8*S,HATCH_PIVOT_Y*S,14*S);
        p.mulPose(Axis.XP.rotationDegrees(hatch));p.translate(-8*S,-HATCH_PIVOT_Y*S,-14*S);
        parts(p,b,HATCH,1,1,1,light,overlay);p.popPose();
        p.pushPose();p.translate(0,lift*S,0);
        parts(p,b,CORE,1,1,1,light,overlay);parts(p,b,CORE_BLUE,1,1,1,LightTexture.FULL_BRIGHT,overlay);p.popPose();
        var linkVc=b.getBuffer(RenderType.entityCutoutNoCull(Drill3DRenderer.ATLAS_TEXTURE));
        for(int i=0;i<LINK_COUNT;i++){
            var q=link(chain+i*TRACK_LENGTH/LINK_COUNT);
            p.pushPose();p.translate(0,q.y()*S,q.z()*S);p.mulPose(Axis.XP.rotationDegrees(q.angle()));
            Drill3DRenderer.renderAtlasCubes(p.last(),linkVc,List.of(LINK),1,1,1,light,overlay);p.popPose();
        }
        var toothVc=b.getBuffer(RenderType.entityCutoutNoCull(Drill3DRenderer.DIAMOND_BLOCK_TEXTURE));
        for(int i=0;i<LINK_COUNT;i++){
            var q=link(chain+i*TRACK_LENGTH/LINK_COUNT);
            p.pushPose();p.translate(0,q.y()*S,q.z()*S);p.mulPose(Axis.XP.rotationDegrees(q.angle()));
            Drill3DRenderer.renderDiamondCubes(p.last(),toothVc,List.of(TOOTH),1,light,overlay);p.popPose();
        }
    }
    private static void innerRing(PoseStack p,MultiBufferSource b,int rgb,int light,int overlay){
        var vc=b.getBuffer(RenderType.entityCutoutNoCull(Drill3DRenderer.ATLAS_TEXTURE));
        var pose=p.last();
        float r=((rgb>>16)&255)/255f,g=((rgb>>8)&255)/255f,bl=(rgb&255)/255f;
        float u0=.1f/256f,u1=15.9f/256f,v0=.1f/128f,v1=15.9f/128f;
        for(var f:INNER_RING_FACES){
            float x0=f.x0()*S,y0=f.y0()*S,x1=f.x1()*S,y1=f.y1()*S,z0=f.z0()*S,z1=f.z1()*S;
            vc.addVertex(pose,x0,y0,z0).setColor(r,g,bl,1).setUv(u0,v0).setOverlay(overlay).setLight(light).setNormal(pose,f.nx(),f.ny(),0);
            vc.addVertex(pose,x1,y1,z0).setColor(r,g,bl,1).setUv(u0,v1).setOverlay(overlay).setLight(light).setNormal(pose,f.nx(),f.ny(),0);
            vc.addVertex(pose,x1,y1,z1).setColor(r,g,bl,1).setUv(u1,v1).setOverlay(overlay).setLight(light).setNormal(pose,f.nx(),f.ny(),0);
            vc.addVertex(pose,x0,y0,z1).setColor(r,g,bl,1).setUv(u1,v0).setOverlay(overlay).setLight(light).setNormal(pose,f.nx(),f.ny(),0);
        }
    }
    public static void item(ItemStack stack,PoseStack p,MultiBufferSource b,ItemDisplayContext ctx,boolean left,int light,int overlay){
        p.pushPose();
        switch(ctx){
            case GUI -> {p.scale(.47f,.47f,.47f);p.mulPose(Axis.XP.rotationDegrees(25));p.mulPose(Axis.YP.rotationDegrees(-120));}
            case GROUND -> {p.translate(0,.12,0);p.scale(.37f,.37f,.37f);}
            case FIXED -> {p.scale(.47f,.47f,.47f);p.mulPose(Axis.YP.rotationDegrees(-90));}
            default -> {p.scale(.53f,.53f,.53f);p.mulPose(Axis.XP.rotationDegrees(12));}
        }
        p.translate(-8*S,-8*S,-6.2*S);render(p,b,light,overlay,colorFor(stack),0,0,0);p.popPose();
    }
    private ChainsawRenderer(){}
}
