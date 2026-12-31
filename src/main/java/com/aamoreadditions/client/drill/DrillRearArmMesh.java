package com.aamoreadditions.client.drill;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * First-person, camera-space articulated rear-grip arm.
 *
 * The first-person drill is much larger than a third-person item model, and
 * its large sweep cannot be reached by a single 12-pixel rigid player arm.
 * Keep the shoulder anchored at the established rest position; bend the
 * sleeve below view and use a short rigid hand (wrist through fingertips).
 * This is a first-person visual mesh only, never player physics.
 */
public final class DrillRearArmMesh {
    public static final float WRIST_Y = 6f;
    private static final float SCALE = DrillGripPose.ARM_SCALE;
    private static final float[] RING_Y = {-2f, 2f, WRIST_Y, 10f};

    private DrillRearArmMesh() {}

    /** Each ring contains corners in vanilla cube order around the XZ section:
     * west/north, east/north, east/south, west/south. Coordinates are pixels. */
    public record Mesh(Vector3f[][] rings, Vector3f shoulder, Vector3f hand) {}

    private static float rad(float degrees) { return (float) Math.toRadians(degrees); }

    private static Matrix4f drillPose(DrillAnimationState.Pose p, boolean right) {
        float side = right ? 1f : -1f;
        return new Matrix4f()
                .translation(side * (DrillAnimationState.BASE_X + p.dx()),
                        DrillAnimationState.BASE_Y + p.dy(), DrillAnimationState.BASE_Z + p.dz())
                .rotateY(rad(side * p.yaw())).rotateX(rad(p.pitch())).rotateZ(rad(side * p.roll()))
                .rotateY(rad(side * DrillAnimationState.BASE_YAW))
                .rotateX(rad(DrillAnimationState.BASE_PITCH))
                .rotateZ(rad(side * DrillAnimationState.BASE_ROLL))
                .rotateZ(rad(p.axialTwist()))
                .translate(-7f, -8f, -8f);
    }

    private static Matrix4f armPose(DrillAnimationState.Pose p, boolean right, boolean slim) {
        var grip = DrillGripPose.of(right, false, slim, p.jumpWeight());
        return drillPose(p, right)
                .translate(grip.x(), grip.y(), grip.z())
                .rotateY(rad(grip.rotY())).rotateX(rad(grip.rotX())).rotateZ(rad(grip.rotZ()))
                .scale(SCALE)
                .translate(-grip.handLocalX(), -grip.handLocalY(), 0f);
    }

    private static DrillAnimationState.Pose restPose() {
        return new DrillAnimationState.Pose(0,0,0,0,0,0,0,0,0,0,0,0);
    }

    public static Mesh build(DrillAnimationState.Pose pose, boolean right, boolean slim, boolean sleeve) {
        var grip = DrillGripPose.of(right, false, slim, pose.jumpWeight());
        float cx = grip.handLocalX();
        float halfX = (slim ? 1.5f : 2f) + (sleeve ? .25f : 0f);
        float halfZ = 2f + (sleeve ? .25f : 0f);
        float ext = sleeve ? .25f : 0f;
        Matrix4f current = armPose(pose,right,slim);
        Matrix4f rest = armPose(restPose(),right,slim);
        // The arm's root no longer inherits the drill's translation or yaw.
        Vector3f shoulder = rest.transformPosition(new Vector3f(cx,-2f,0));
        Vector3f wrist = current.transformPosition(new Vector3f(cx,WRIST_Y,0));
        Vector3f palm = current.transformPosition(new Vector3f(cx,grip.handLocalY(),0));
        Vector3f elbow = new Vector3f(shoulder).lerp(wrist, .50f);
        // Additional bend follows the reach. The upper portion stays below
        // camera instead of travelling sideways through the centre.
        float reach = shoulder.distance(wrist);
        float extra = Math.max(0f, reach - 8f*SCALE);
        elbow.y -= Math.min(5.5f, extra*.27f);

        Vector3f handY = current.transformDirection(new Vector3f(0,1,0)).normalize();
        Vector3f handX = current.transformDirection(new Vector3f(1,0,0)).normalize();
        Vector3f handZ = current.transformDirection(new Vector3f(0,0,1)).normalize();
        Vector3f tangent = new Vector3f(wrist).sub(shoulder);
        if (tangent.lengthSquared() < 1e-6f) tangent.set(handY);
        else tangent.normalize();
        Quaternionf elbowTurn = new Quaternionf().rotationTo(handY,tangent);
        Vector3f elbowX = elbowTurn.transform(new Vector3f(handX));
        Vector3f elbowZ = elbowTurn.transform(new Vector3f(handZ));

        Vector3f[][] rings = new Vector3f[4][4];
        float[] x = {-halfX,halfX,halfX,-halfX};
        float[] z = {-halfZ,-halfZ,halfZ,halfZ};
        for(int i=0;i<4;i++) {
            rings[0][i]=rest.transformPosition(new Vector3f(cx+x[i], RING_Y[0]-ext, z[i]));
            rings[1][i]=new Vector3f(elbow).fma(x[i]*SCALE,elbowX).fma(z[i]*SCALE,elbowZ);
            rings[2][i]=current.transformPosition(new Vector3f(cx+x[i], RING_Y[2], z[i]));
            rings[3][i]=current.transformPosition(new Vector3f(cx+x[i], RING_Y[3]+ext, z[i]));
        }
        return new Mesh(rings,shoulder,palm);
    }
}
