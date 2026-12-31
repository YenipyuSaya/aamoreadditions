package com.aamoreadditions.client.drill;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Vector3f;

/** Renders the deformed arm using the original vanilla 64x64 skin UV layout.
 * The hand remains rigid; continuous sleeve surfaces meet at the elbow/wrist. */
public final class DrillRearArmRenderer {
    private static final float SCALE = 1f/16f;
    private static final float[] V = {0f,4f,8f,12f};
    private DrillRearArmRenderer() {}

    public static void render(AbstractClientPlayer player, boolean right, DrillAnimationState.Pose pose,
                              PoseStack stack, MultiBufferSource buffers, int light) {
        if (player.isSpectator() || player.isInvisible()) return;
        var skin = player.getSkin();
        boolean slim = skin.model() == PlayerSkin.Model.SLIM;
        draw(DrillRearArmMesh.build(pose,right,slim,false), right?40:32,right?16:48,slim,
                stack.last(),buffers.getBuffer(RenderType.entitySolid(skin.texture())),light);
        if (player.isModelPartShown(right?PlayerModelPart.RIGHT_SLEEVE:PlayerModelPart.LEFT_SLEEVE)) {
            draw(DrillRearArmMesh.build(pose,right,slim,true),right?40:48,right?32:48,slim,
                    stack.last(),buffers.getBuffer(RenderType.entityTranslucent(skin.texture())),light);
        }
    }

    public static void renderMesh(AbstractClientPlayer player, boolean right,
                                  java.util.function.Function<Boolean,DrillRearArmMesh.Mesh> mesh,
                                  PoseStack stack, MultiBufferSource buffers, int light) {
        if (player.isSpectator() || player.isInvisible()) return;
        var skin = player.getSkin();
        boolean slim = skin.model() == PlayerSkin.Model.SLIM;
        draw(mesh.apply(false),right?40:32,right?16:48,slim,stack.last(),
                buffers.getBuffer(RenderType.entitySolid(skin.texture())),light);
        if(player.isModelPartShown(right?PlayerModelPart.RIGHT_SLEEVE:PlayerModelPart.LEFT_SLEEVE))
            draw(mesh.apply(true),right?40:48,right?32:48,slim,stack.last(),
                    buffers.getBuffer(RenderType.entityTranslucent(skin.texture())),light);
    }

    private static void draw(DrillRearArmMesh.Mesh mesh, float u, float v, boolean slim,
                             PoseStack.Pose pose, VertexConsumer vc, int light) {
        var r=mesh.rings();
        float w=slim?3:4, d=4;
        // Identical cuboid unwrap to the standard PlayerModel arm, subdivided
        // only vertically so skins and second-layer sleeves retain their UVs.
        for(int i=0;i<3;i++){
            var a=r[i]; var b=r[i+1];
            float v0=v+d+V[i], v1=v+d+V[i+1];
            quad(pose,vc,a[0],a[3],b[3],b[0],u,u+d,v0,v1,light); // west
            quad(pose,vc,a[1],a[0],b[0],b[1],u+d,u+d+w,v0,v1,light); // north
            quad(pose,vc,a[2],a[1],b[1],b[2],u+d+w,u+2*d+w,v0,v1,light); // east
            quad(pose,vc,a[3],a[2],b[2],b[3],u+2*d+w,u+2*d+2*w,v0,v1,light); // south
        }
        quad(pose,vc,r[0][2],r[0][3],r[0][0],r[0][1],u+d,u+d+w,v,v+d,light);
        quad(pose,vc,r[3][1],r[3][0],r[3][3],r[3][2],u+d+w,u+d+2*w,v+d,v,light);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             Vector3f a, Vector3f b, Vector3f c, Vector3f d,
                             float u0,float u1,float v0,float v1,int light) {
        Vector3f n=new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a))
                .add(new Vector3f(c).sub(a).cross(new Vector3f(d).sub(a)));
        if(n.lengthSquared()<1e-7f) return;
        n.normalize();
        vertex(pose,vc,a,u1,v0,n,light);vertex(pose,vc,b,u0,v0,n,light);
        vertex(pose,vc,c,u0,v1,n,light);vertex(pose,vc,d,u1,v1,n,light);
    }

    private static void vertex(PoseStack.Pose pose,VertexConsumer vc,Vector3f p,float u,float v,Vector3f n,int light) {
        vc.addVertex(pose,p.x*SCALE,p.y*SCALE,p.z*SCALE).setColor(1f,1f,1f,1f)
                .setUv(u/64f,v/64f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose,n.x,n.y,n.z);
    }
}
