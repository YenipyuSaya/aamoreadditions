package com.aamoreadditions.client.drill;

/**
 * Camera-only state. The server's true sprint/use flags may arrive out of
 * phase with local input, so do not let one or two contradictory packets
 * repeatedly zoom the camera. No movement, combat or use decisions are made here.
 */
public final class DrillChargeFovState {
    public static final int USE_GRACE_TICKS = 4;
    public static final int SPRINT_GRACE_TICKS = 5;
    private boolean controlling;
    private boolean visualSprint;
    private int useGrace;
    private int sprintGrace;
    private int lastTick = Integer.MIN_VALUE;

    public record Inputs(boolean holdingDrill, boolean drillUse, boolean otherUse,
                         boolean useKey, boolean hasCharge, boolean forward,
                         boolean sprintFlag, boolean sprintKey, boolean canSprint) {}
    public record Result(boolean controlling, boolean visualSprint) {}

    public Result update(int tick, Inputs in) {
        boolean elapsed = tick != lastTick;
        lastTick = tick;
        if (!in.holdingDrill() || in.otherUse()
                || (!in.drillUse() && (!in.useKey() || !in.hasCharge()))) {
            return clear();
        }
        if (in.drillUse()) {
            controlling = true;
            useGrace = USE_GRACE_TICKS;
        } else {
            if (!controlling) return clear();
            if (elapsed && --useGrace < 0) return clear();
        }
        if (!in.forward() || !in.canSprint()) {
            visualSprint = false;
            sprintGrace = 0;
        } else if (in.sprintFlag() || in.sprintKey()) {
            // Also respect the sustained local sprint request while the
            // replicated flag briefly disagrees; never start actual sprint.
            visualSprint = true;
            sprintGrace = SPRINT_GRACE_TICKS;
        } else if (elapsed && --sprintGrace <= 0) {
            visualSprint = false;
            sprintGrace = 0;
        }
        return new Result(controlling, visualSprint);
    }

    public Result clear() {
        controlling = visualSprint = false;
        useGrace = sprintGrace = 0;
        return new Result(false,false);
    }

    /** Vanilla movement-FOV formula; the configured FOV Effects slider
     * still blends toward 1.0 (including a completely disabled setting). */
    public static float target(double cameraSpeed, float walkingSpeed, boolean flying, double effectsScale) {
        float raw=1f;
        if(walkingSpeed>0f && Double.isFinite(cameraSpeed)) {
            raw=(float)((cameraSpeed/walkingSpeed+1d)*0.5d);
            if(flying) raw*=1.1f;
            if(!Float.isFinite(raw)) raw=1f;
        }
        float scale=(float)Math.max(0d,Math.min(1d,effectsScale));
        return 1f+(raw-1f)*scale;
    }
}
