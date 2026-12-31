package com.aamoreadditions.client.drill;

/**
 * Pure client-side animation state machine for the 3D AA Drill.
 * Handles all 6 animations with snappy real-gameplay transition speeds (< 1s):
 *  1. Static resting pose (locked v7: 16 deg yaw, 22 deg pitch, pulled back)
 *  2. Walk / Sprint / Fall bobbing (disabled when view bobbing is off)
 *  3. Jump / upward flight raises drill on the right, ready for a diving sweep
 *  4. Mining thrust + 10t spin ramp-up + 40t inertia coast-down + instant reset on switch/drop
 *  5. 25-tick outer-arc attack sweep
 *  6. Upgrade slot open/close (+112 deg hatch flip UP & BACK, +5.25 px I-core pop-up)
 */
public final class DrillAnimationState {
    // Spin constants
    public static final int SPIN_RAMP_TICKS = 10;
    public static final int SPIN_COAST_TICKS = 40;
    public static final float MAX_SPIN_DEG_PER_TICK = 48.0f;
    public static final float IDLE_SPIN_DEG_PER_TICK = 6.0f;

    // Attack duration
    public static final int ATTACK_DURATION_TICKS = 25;
    public static final int ATTACK_SWEEP_TICKS = 6; // 0.30 s; remaining 19 ticks recover

    // Sweep targets in camera-space pixels/degrees. Less lateral translation,
    // more genuine heading change; axial twist is applied after the base pose.
    public static final float SWEEP_X = -23f;
    public static final float SWEEP_YAW = 75f;
    public static final float SWEEP_TWIST = 36f;
    // The downward tangent begins before the lateral swing finishes. A
    // shared envelope crosses the phase boundary with non-zero velocity.
    public static final float SWEEP_DROP_START = ATTACK_SWEEP_TICKS - 1.25f;
    public static final float SWEEP_DROP_BOTTOM = ATTACK_SWEEP_TICKS + 4.18f;
    public static final float SWEEP_RISE_START = ATTACK_SWEEP_TICKS
            + (ATTACK_DURATION_TICKS - ATTACK_SWEEP_TICKS) * .70f;

    // Snappy transition speeds (all well under 1 second = 20 ticks)
    public static final float JUMP_IN_RATE = 1.0f / 4.0f;      // 0.20s
    public static final float JUMP_OUT_RATE = 1.0f / 5.0f;     // 0.25s
    public static final float MINING_IN_RATE = 1.0f / 3.5f;    // 0.175s
    public static final float MINING_THRUST_PX = -4.5f;
    public static final float MINING_OUT_RATE = 1.0f / 4.5f;   // 0.225s
    public static final float UPGRADE_TILT_RATE = 1.0f / 5.0f; // 0.25s
    public static final float HATCH_RATE = 1.0f / 6.0f;        // 0.30s
    public static final float CORE_RATE = 1.0f / 5.0f;         // 0.25s

    // Locked pose targets
    public static final float BASE_YAW = 16.0f;
    public static final float BASE_PITCH = 22.0f;
    public static final float BASE_ROLL = 0.0f;
    public static final float BASE_X = 8.0f;
    public static final float BASE_Y = -7.0f;
    public static final float BASE_Z = -19.0f;

    // Jump/Fly: stay on dominant side, tip raised and support hand closer.
    public static final float FLY_DX = -0.6f;
    public static final float FLY_DY = -0.8f;
    public static final float FLY_DZ = 2.0f;
    public static final float FLY_PITCH = 15.0f;
    public static final float FLY_YAW = -3.0f;
    public static final float FLY_ROLL = 0.0f;

    public static final float HATCH_OPEN_DEG = 112.0f;
    public static final float CORE_POP_PX = 5.25f;

    public record Inputs(
            boolean holdingDrill,
            int selectedSlot,
            String drillKey,
            boolean mining,
            boolean airborne,
            boolean upgradeOpen,
            boolean bobViewEnabled,
            float walkSpeed,
            boolean sprinting,
            float verticalVelocity,
            boolean powered
    ) {
        public Inputs(boolean holdingDrill, int selectedSlot, String drillKey, boolean mining,
                      boolean airborne, boolean upgradeOpen, boolean bobViewEnabled, float walkSpeed,
                      boolean sprinting, float verticalVelocity) {
            this(holdingDrill, selectedSlot, drillKey, mining, airborne, upgradeOpen,
                    bobViewEnabled, walkSpeed, sprinting, verticalVelocity, true);
        }
    }

    public record Pose(
            float dx, float dy, float dz,
            float pitch, float yaw, float roll,
            float spinDeg,
            float hatchDeg,
            float coreLiftPx,
            float vibration,
            float jumpWeight,
            float axialTwist
    ) {}

    private int lastSlot = -1;
    private String lastDrillKey = "";

    private float prevSpinAngle, spinAngle;
    private float prevSpinNorm, spinNorm; // 0..1
    private float prevPowerBlend, powerBlend;
    private float slowSpinBlend;

    private float prevMiningBlend, miningBlend;
    private float prevJumpBlend, jumpBlend;
    private float prevUpgradeTilt, upgradeTilt;
    private float prevHatchBlend, hatchBlend;
    private float prevCoreBlend, coreBlend;

    private int prevAttackTick = -1;
    private int attackTick = -1;
    private boolean attackInterrupted;
    private float attackAirFactor;
    private float prevAttackBlend, attackBlend;

    private float prevWalkPhase, walkPhase;
    private float prevBobAmp, bobAmp;
    private float prevFallLift, fallLift;
    private long tickCounter;

    public void resetImmediate() {
        prevSpinAngle = spinAngle = 0f;
        prevSpinNorm = spinNorm = 0f;
        prevPowerBlend = powerBlend = slowSpinBlend = 0f;
        prevMiningBlend = miningBlend = 0f;
        prevJumpBlend = jumpBlend = 0f;
        prevUpgradeTilt = upgradeTilt = 0f;
        prevHatchBlend = hatchBlend = 0f;
        prevCoreBlend = coreBlend = 0f;
        prevAttackTick = attackTick = -1;
        prevAttackBlend = attackBlend = 0f;
        attackInterrupted = false;
        attackAirFactor = 0f;
        prevBobAmp = bobAmp = 0f;
        prevFallLift = fallLift = 0f;
    }

    public void triggerAttack() {
        attackTick = 0;
        prevAttackTick = 0;
        prevAttackBlend = attackBlend = 1f;
        attackInterrupted = false;
        attackAirFactor = smoothstep(jumpBlend);
    }

    public void tick(Inputs in) {
        if (!in.holdingDrill()) {
            lastSlot = -1;
            lastDrillKey = "";
            resetImmediate();
            return;
        }

        String key = in.drillKey() == null ? "" : in.drillKey();
        boolean switched = lastSlot != in.selectedSlot() || !key.equals(lastDrillKey);
        if (switched) {
            lastSlot = in.selectedSlot();
            lastDrillKey = key;
            resetImmediate();
            prevPowerBlend = powerBlend = in.powered() ? 1f : 0f;
        }

        tickCounter++;

        // Snapshot previous values for smooth partial-tick interpolation
        prevSpinAngle = spinAngle;
        prevSpinNorm = spinNorm;
        prevPowerBlend = powerBlend;
        prevMiningBlend = miningBlend;
        prevJumpBlend = jumpBlend;
        prevUpgradeTilt = upgradeTilt;
        prevHatchBlend = hatchBlend;
        prevCoreBlend = coreBlend;
        prevAttackTick = attackTick;
        prevAttackBlend = attackBlend;
        prevWalkPhase = walkPhase;
        prevBobAmp = bobAmp;
        prevFallLift = fallLift;

        // Powered idle rotates slowly; empty drill rotates only during mining.
        boolean activeMining = in.mining() && !in.upgradeOpen();
        if (activeMining) {
            miningBlend = clamp01(miningBlend + MINING_IN_RATE);
            slowSpinBlend = clamp01(slowSpinBlend + 0.25f);
        } else {
            miningBlend = clamp01(miningBlend - MINING_OUT_RATE);
            slowSpinBlend = clamp01(slowSpinBlend - 0.25f);
        }
        spinNorm = clamp01(spinNorm + (activeMining && in.powered()
                ? 1.0f / SPIN_RAMP_TICKS : -1.0f / SPIN_COAST_TICKS));
        powerBlend = clamp01(powerBlend + (in.powered() ? 0.25f : -0.25f));
        float poweredSpeed = IDLE_SPIN_DEG_PER_TICK
                + (MAX_SPIN_DEG_PER_TICK - IDLE_SPIN_DEG_PER_TICK) * smoothstep(spinNorm);
        float unpoweredSpeed = IDLE_SPIN_DEG_PER_TICK * smoothstep(slowSpinBlend);
        float speedDeg = lerp(unpoweredSpeed, poweredSpeed, smoothstep(powerBlend));
        if (!switched) spinAngle += speedDeg;
        if (spinAngle >= 360000.0f) {
            spinAngle -= 360000.0f;
            prevSpinAngle -= 360000.0f;
        }

        // 2. Attack 25-tick timeline. The input event can precede vanilla's
        // mining flag on the initial block click; drop that unstarted sweep.
        if (attackTick == 0 && (activeMining || in.upgradeOpen())) {
            prevAttackTick = attackTick = -1;
            prevAttackBlend = attackBlend = 0f;
        }
        if (attackTick >= 0) {
            if (activeMining || in.upgradeOpen()) attackInterrupted = true;
            if (attackInterrupted) attackBlend = Math.max(0f, attackBlend - 0.25f);
            attackTick++;
            if (attackTick >= ATTACK_DURATION_TICKS) {
                attackTick = -1;
            }
        }

        // 3. Jump / Fly tuck (mining, attack and the upgrade GUI take priority).
        boolean wantJump = in.airborne() && !activeMining && !in.upgradeOpen();
        if (wantJump) {
            jumpBlend = clamp01(jumpBlend + JUMP_IN_RATE);
        } else {
            jumpBlend = clamp01(jumpBlend - JUMP_OUT_RATE);
        }

        // 4. Upgrade slot open/close (staged: tilt -> hatch -> core on open; core -> hatch -> tilt on close)
        if (in.upgradeOpen()) {
            upgradeTilt = clamp01(upgradeTilt + UPGRADE_TILT_RATE);
            if (upgradeTilt >= 0.35f) {
                hatchBlend = clamp01(hatchBlend + HATCH_RATE);
            }
            // Start the lift only AFTER the hatch has reached its stop.
            if (prevHatchBlend >= 1f - 1e-5f) {
                coreBlend = clamp01(coreBlend + CORE_RATE);
            }
        } else {
            coreBlend = clamp01(coreBlend - CORE_RATE);
            if (coreBlend < 1e-5f) coreBlend = 0f;
            // Retract completely before the hatch moves, including rapid reversals.
            if (prevCoreBlend <= 1e-5f) {
                hatchBlend = clamp01(hatchBlend - HATCH_RATE);
            }
            if (hatchBlend <= 0.4f) {
                upgradeTilt = clamp01(upgradeTilt - UPGRADE_TILT_RATE);
            }
        }

        // 5. Walk / Sprint / Fall bobbing (completely disabled when bobView is off)
        if (in.bobViewEnabled() && !in.upgradeOpen()) {
            float targetAmp = Math.min(1.0f, Math.max(0.0f, in.walkSpeed())) * (in.sprinting() ? 1.35f : 1.0f);
            bobAmp += (targetAmp - bobAmp) * 0.35f;
            walkPhase += (in.sprinting() ? 0.62f : 0.44f) * Math.max(0.25f, targetAmp);
            float targetFall = in.verticalVelocity() < -0.08f
                    ? Math.min(1.6f, -in.verticalVelocity() * 2.2f)
                    : 0.0f;
            fallLift += (targetFall - fallLift) * 0.3f;
        } else if (in.bobViewEnabled()) {
            // Opening the upgrade GUI eases out locomotion instead of erasing
            // the previous sample, which made the first GUI frame jump.
            bobAmp = Math.max(0f, bobAmp - 0.35f);
            fallLift = Math.max(0f, fallLift - 0.4f);
            if (bobAmp > 0f) {
                walkPhase += (in.sprinting() ? 0.62f : 0.44f) * Math.max(0.25f, bobAmp);
            }
        } else {
            // The user's explicit view-bobbing setting still disables bobbing.
            bobAmp = 0f;
            fallLift = 0f;
            prevBobAmp = 0f;
            prevFallLift = 0f;
        }
    }

    public Pose sample(float partialTick) {
        float pt = clamp01(partialTick);
        float spin = lerp(prevSpinAngle, spinAngle, pt);
        float vib = lerp(prevSpinNorm, spinNorm, pt);
        float mK = smoothstep(lerp(prevMiningBlend, miningBlend, pt));
        float jK = smoothstep(lerp(prevJumpBlend, jumpBlend, pt));
        float uK = smoothstep(lerp(prevUpgradeTilt, upgradeTilt, pt));
        float hK = smoothstep(lerp(prevHatchBlend, hatchBlend, pt));
        float rawC = lerp(prevCoreBlend, coreBlend, pt);
        float cK = smoothstep(rawC);

        float dx = 0f, dy = 0f, dz = 0f;
        float pitch = 0f, yaw = 0f, roll = 0f, axialTwist = 0f;

        // Cross-fade incompatible pose targets, rather than summing full poses.
        // Upgrade > mining > jump; the attack overlay is faded below.
        float miningPose = mK * (1f - uK);
        float jumpPose = jK * (1f - mK) * (1f - uK);
        float jumpSuppression = 0f;
        float attackWeight = smoothstep(lerp(prevAttackBlend, attackBlend, pt)) * (1f - mK) * (1f - uK);

        // Mining thrust
        dz += MINING_THRUST_PX * miningPose;
        dy += 0.4f * miningPose;

        // Upgrade slot tilt & pullback
        pitch += 22.0f * uK;
        dz += 1.8f * uK;
        dy += 1.5f * uK;
        roll += -6.0f * uK;

        // Attack 25-tick outer-arc sweep
        if (attackTick >= 0 || prevAttackTick >= 0) {
            float u;
            if (prevAttackTick >= 0 && attackTick >= 0) {
                u = lerp(prevAttackTick, attackTick, pt);
            } else if (prevAttackTick >= 0) {
                u = lerp(prevAttackTick, ATTACK_DURATION_TICKS, pt);
            } else {
                u = attackTick;
            }
            if (u >= 0f && u < ATTACK_DURATION_TICKS && attackWeight > 0f) {
                float attackX = 0f, attackY = 0f, attackZ = 0f;
                float attackYaw = 0f, attackTwist = 0f, attackPitch = 0f;
                if (u < ATTACK_SWEEP_TICKS) {
                    // Move toward the left immediately; no backward wind-up.
                    // Ease only the lateral/heading motion at the far-left
                    // point. The shared downward motion below is still moving.
                    float t = u / ATTACK_SWEEP_TICKS;
                    float k = 1f - (1f - t) * (1f - t);
                    float arc = (float) Math.sin(Math.PI * k);
                    attackX = SWEEP_X * k;
                    attackY = 3.0f * arc - 2.5f * k;
                    attackZ = -7.0f * arc * (1.0f - 0.3f * k) - 4.9f * k;
                    // Positive yaw turns the drill head left. A world-space
                    // clockwise roll used to cancel this visually as the pivot
                    // translated. Instead, rotate around the drill's own axis
                    // after its base pitch/yaw; the left grip normal turns down.
                    attackYaw = SWEEP_YAW * k;
                    attackTwist = SWEEP_TWIST * k * k;
                    attackY -= 2.5f * attackAirFactor * k;
                    attackPitch -= 10f * attackAirFactor * k;
                    jumpSuppression = k * attackWeight;
                } else {
                    float k = (u - ATTACK_SWEEP_TICKS) / (ATTACK_DURATION_TICKS - ATTACK_SWEEP_TICKS);
                    // Drop swiftly below view, traverse underneath the
                    // screen, then raise into the original right-side stance.
                    // Do not visibly counter-swing the drill across the screen.
                    float travel = smoothstep((k - 0.16f) / 0.60f);
                    float remaining = 1f - travel;
                    attackX = SWEEP_X * remaining;
                    attackY = -2.5f * remaining;
                    attackZ = -4.9f * remaining;
                    attackYaw = SWEEP_YAW * remaining;
                    attackTwist = SWEEP_TWIST * remaining;
                    attackY -= 2.5f * attackAirFactor * remaining;
                    attackPitch -= 10f * attackAirFactor * remaining;
                    jumpSuppression = remaining * attackWeight;
                }
                // Start dipping during the last 1.25 sweep ticks and keep
                // the exact same curve through the recovery boundary. X and
                // yaw ease into the turn, but Y is already descending, so
                // there is no frame where the complete pose comes to a stop.
                float lower = smoothstep((u - SWEEP_DROP_START) / (SWEEP_DROP_BOTTOM - SWEEP_DROP_START));
                float raise = smoothstep((u - SWEEP_RISE_START) / (ATTACK_DURATION_TICKS - SWEEP_RISE_START));
                float dip = lower * (1f - raise);
                attackY -= 23f * dip;
                attackZ += 1.8f * dip;
                dx += attackX * attackWeight;
                dy += attackY * attackWeight;
                dz += attackZ * attackWeight;
                yaw += attackYaw * attackWeight;
                axialTwist += attackTwist * attackWeight;
                pitch += attackPitch * attackWeight;
            }
        }

        // Suppress the airborne stance smoothly during the left sweep, then
        // return to the current airborne/ground stance, without snapping.
        jumpPose *= 1f - jumpSuppression;
        dx += FLY_DX * jumpPose;
        dy += FLY_DY * jumpPose;
        dz += FLY_DZ * jumpPose;
        pitch += FLY_PITCH * jumpPose;
        yaw += FLY_YAW * jumpPose;
        roll += FLY_ROLL * jumpPose;

        // Walk / Sprint / Fall bobbing (zero when bobView is off)
        float bAmp = lerp(prevBobAmp, bobAmp, pt);
        float fLift = lerp(prevFallLift, fallLift, pt);
        if (bAmp > 0.001f || fLift > 0.001f) {
            float phase = lerp(prevWalkPhase, walkPhase, pt);
            dx += (float) Math.sin(phase) * 0.45f * bAmp;
            dy += (float) Math.abs(Math.cos(phase)) * -0.35f * bAmp + fLift * 0.6f;
            roll += (float) Math.sin(phase) * 1.1f * bAmp;
        }

        // Subtle high-frequency mining vibration
        if (vib > 0.001f) {
            float t = tickCounter + pt;
            dx += 0.08f * (float) Math.sin(t * 2.7f) * vib;
            dy += 0.08f * (float) Math.cos(t * 3.1f) * vib;
        }

        return new Pose(dx, dy, dz, pitch, yaw, roll, spin, HATCH_OPEN_DEG * hK, CORE_POP_PX * cK, vib, jumpPose, axialTwist);
    }

    public float getSpinNorm() {
        return spinNorm;
    }

    public float getSpinAngle() {
        return spinAngle;
    }

    public float getJumpBlend() {
        return jumpBlend;
    }

    public float getMiningBlend() {
        return miningBlend;
    }

    public float getHatchBlend() {
        return hatchBlend;
    }

    public float getCoreBlend() {
        return coreBlend;
    }

    public int getAttackTick() {
        return attackTick;
    }

    public static float smoothstep(float t) {
        float c = clamp01(t);
        return c * c * (3.0f - 2.0f * c);
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(1f, v);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
