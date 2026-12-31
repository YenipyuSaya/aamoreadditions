package com.aamoreadditions.client.drill;

/**
 * Hand contact targets in drill-local pixels. Minecraft model-part cubes extend
 * along positive Y from shoulder to fingers, unlike the drill's Y-up geometry.
 * Palm normal means the inward face of the native arm (+X right, -X left).
 */
public record DrillGripPose(float x, float y, float z, float rotX, float rotY,
                            float rotZ, float handLocalX, float handLocalY) {
    public static final float ARM_SCALE = 0.85f;

    public static DrillGripPose of(boolean rightArm, boolean sideGrip, boolean slim, float jumpWeight) {
        float halfWidth = (slim ? 1.5f : 2.0f) * ARM_SCALE;
        float palmInset = halfWidth - 0.35f; // slight contact, not separated or buried
        float localX = (rightArm ? -1f : 1f) * (slim ? 0.5f : 1f);
        float localY = 8.2f; // centre of the terminal hand section, not shoulder
        if (sideGrip) {
            // Side grip runs along X, at y≈8, z≈10.
            // Anchor the terminal face rather than the middle of the hand.
            return new DrillGripPose(2.5f, 8.65f + palmInset, 10.6f, 0f,
                    rightArm ? 70f : 250f, rightArm ? -90f : 90f, localX, 10f);
        }
        // Vertical rear grip spans x=6.5..9.5, y=4.6..9.3, z=17..18.5.
        // Rotate around the palm-normal axis as the tool tucks during a jump,
        // keeping its palm in contact while moving the shoulder toward the camera.
        float jump = Math.max(0f, Math.min(1f, jumpWeight));
        float pitch = 70f + 6f * jump;
        return new DrillGripPose(rightArm ? 9.5f + palmInset : 6.5f - palmInset,
                6.8f, 17.75f, pitch, 180f, 0f, localX, localY);
    }
}
