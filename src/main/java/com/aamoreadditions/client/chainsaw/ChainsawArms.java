package com.aamoreadditions.client.chainsaw;

import com.aamoreadditions.client.drill.DrillRearArmMesh;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Both native-skin arms have camera-fixed shoulders; the hands follow the actual grips. */
public final class ChainsawArms {
    private static final float SCALE=.85f;
    private static float rad(float x){return (float)Math.toRadians(x);}
    public static DrillRearArmMesh.Mesh build(ChainsawAnimation.Pose pose,boolean mainRight,boolean rear,boolean slim,boolean sleeve){
        var tool=pose.matrix(mainRight);
        // The rear palm hugs the diagonal D-grip; the front palm hugs the outer loop.
        Matrix4f hand;
        float inset=(slim?1.5f:2f)*SCALE-.25f;
        if(rear) {
            // As the rear grip rises during a cut, keep the wrist behind/
            // beside it instead of pointing back over the upper edge.
            // Rotation about the palm normal preserves the grip contact.
            float turn=Math.max(0f,Math.min(1f,(pose.roll()-ChainsawAnimation.BASE_ROLL)
                    /(ChainsawAnimation.CHOP_END_ROLL-ChainsawAnimation.BASE_ROLL)));
            float wristBend=70f-55f*turn*turn*(3f-2f*turn);
            hand=new Matrix4f(tool).translate(0,ChainsawGeometry.REAR_Y,ChainsawGeometry.REAR_Z)
                    .rotateX(rad(ChainsawGeometry.REAR_GRIP_ANGLE)).translate(mainRight?9.55f+inset:6.45f-inset,0,0)
                    .rotateY(rad(mainRight?180:0)).rotateX(rad(wristBend));
        }else{
            // Left palm at the outer ring, fingers facing toward the front of the tool.
            hand=new Matrix4f(tool).translate(.65f-inset+.20f,8.3f,ChainsawGeometry.RING_Z)
                    .rotateY(rad(mainRight?0:180)).rotateX(rad(-88));
        }
        // Fingertips point away from the camera; the wrist approaches from behind.
        // A rigid terminal hand and anchored articulated sleeve; the root cannot fly into view.
        Vector3f palm=hand.transformPosition(new Vector3f(0,0,0));
        Vector3f wrist=hand.transformPosition(new Vector3f(0,-2.5f*SCALE,0));
        Vector3f shoulder=rear?new Vector3f(mainRight?11:-11,-14,-5):new Vector3f(mainRight?-11:11,-14,-7);
        Vector3f elbow=new Vector3f(shoulder).lerp(wrist,.63f);
        elbow.y-=rear?3.0f:4.0f;
        // Bring the supporting elbow underneath its hand, below the viewport.
        if(!rear) elbow.x=wrist.x+(mainRight?-1.0f:1.0f);
        Vector3f hx=hand.transformDirection(new Vector3f(1,0,0)).normalize(), hz=hand.transformDirection(new Vector3f(0,0,1)).normalize();
        Vector3f hy=hand.transformDirection(new Vector3f(0,1,0)).normalize();
        Vector3f[] centers={shoulder,elbow,wrist,new Vector3f(palm).fma(1.5f*SCALE,hy)};
        float ext=sleeve?.25f:0f, halfX=(slim?1.5f:2f)+ext,halfZ=2+ext;
        var rings=new Vector3f[4][4];
        for(int i=0;i<4;i++){
            Vector3f x=hx,z=hz;
            if(i<2){
                // Transport the rigid hand's frame using the same forearm
                // tangent for both hidden support rings. No independent
                // cross-product sign choices or sudden sleeve-flip thresholds.
                Vector3f tangent=new Vector3f(wrist).sub(elbow).normalize();
                // Limit the correction toward the forearm tangent. At a deep
                // rolling cut the direction can oppose the hand axis, where
                // an unconstrained shortest-arc quaternion flips abruptly.
                // A positive 52/48 blend never becomes zero or antiparallel.
                Vector3f stableTangent=new Vector3f(hy).mul(.52f).fma(.48f,tangent).normalize();
                Quaternionf turn=new Quaternionf().rotationTo(hy,stableTangent);
                x=turn.transform(new Vector3f(hx));
                z=turn.transform(new Vector3f(hz));
            }
            for(int k=0;k<4;k++) {
                float sx=k==0||k==3?-halfX:halfX,sz=k<2?-halfZ:halfZ;
                rings[i][k]=new Vector3f(centers[i]).fma(sx*SCALE,x).fma(sz*SCALE,z);
            }
        }
        return new DrillRearArmMesh.Mesh(rings,shoulder,palm);
    }
    private ChainsawArms(){}
}
