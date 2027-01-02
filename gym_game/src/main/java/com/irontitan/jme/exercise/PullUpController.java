package com.irontitan.jme.exercise;

import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.irontitan.jme.env.StreetWorkoutBuilder;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

/**
 * Outdoor Street Workout Pull-Up Controller with analytical 2-bone arm IK bar-grip locking:
 * - Approaches Pull-Up Rig and positions torso directly beneath the horizontal crossbar
 * - Locks both hands symmetrically onto the ±0.34m rubberized grip collars at y = 2.26m
 *   with true overhand pronated grip, wrapped fingers, and opposing thumbs
 * - Smooth vertical pull with elbows flexing cleanly downward until chin clears bar,
 *   controlled eccentric lower back to athletic dead hang (feet safely above rubber pad)
 * - Clean drop-off landing back onto safety pad on completion
 */
public class PullUpController implements ExerciseController {

    private static final float GRIP_HALF_WIDTH = 0.30f; // Centered cleanly on StreetPullUp GripL / GripR rubber collars (clear of braces!)
    private static final float BAR_GRIP_RADIUS = 0.023f;
    private static final float DEAD_HANG_ROOT_Y = 0.25f;
    private static final float TOP_PULL_ROOT_Y = 0.72f;
    private static final float TORSO_BAR_OFFSET_Z = -0.13f; // Bar sits cleanly in front of upper chest & chin

    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f barCenterXZ = new Vector3f();
    private final Vector3f hangRootXZ = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();
    private final Vector3f rootScratch = new Vector3f();

    private final Vector3f gripWorldL = new Vector3f();
    private final Vector3f gripWorldR = new Vector3f();
    private final Vector3f gripCharL = new Vector3f();
    private final Vector3f gripCharR = new Vector3f();

    @Override
    public ExerciseType getType() {
        return ExerciseType.PULL_UPS;
    }

    @Override
    public void begin(Node stationNode, Vector3f stationPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.barCenterXZ.set(stationPos.x, 0f, stationPos.z);
        this.hangRootXZ.set(stationPos.x, 0f, stationPos.z + TORSO_BAR_OFFSET_Z);
        this.approachPoint.set(stationPos.x, 0f, stationPos.z + 1.10f);
        this.exitPoint.set(stationPos.x, 0f, stationPos.z + 1.15f);
    }

    @Override
    public void updatePose(ExerciseState state, float stateProgress, float repCycleProgress, float tpf,
                           PlayerController player, PlayerModel model, ExerciseProps props) {
        CharacterAnimationController anim = model.getAnimController();
        anim.clearManualTargets();

        switch (state) {
            case APPROACHING -> {
                anim.setManualPoseMode(false);
                model.setRootTransform(player.getPosition(), player.getFacingYaw(), 0f);
            }
            case POSITIONING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(16.0f);
                float moveT = smoothStep(stateProgress / 0.65f);
                float hopT = smoothStep((stateProgress - 0.35f) / 0.65f);
                float gripT = smoothStep((stateProgress - 0.55f) / 0.45f);

                rootScratch.interpolateLocal(approachPoint, hangRootXZ, moveT);
                rootScratch.y = hopT * DEAD_HANG_ROOT_Y;
                float yaw = lerpAngle(getApproachYaw(), 0f, moveT);
                model.setRootTransform(rootScratch, yaw, 0f);

                applyPullUpBodyAndGrip(anim, model, 0f, hopT, gripT);
            }
            case READY -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(24.0f);
                rootScratch.set(hangRootXZ.x, DEAD_HANG_ROOT_Y, hangRootXZ.z);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyPullUpBodyAndGrip(anim, model, 0f, 1f, 1f);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(28.0f);
                float pull = computePullCurve(repCycleProgress);
                float rootY = FastMath.interpolateLinear(pull, DEAD_HANG_ROOT_Y, TOP_PULL_ROOT_Y);
                // Slight natural chest-to-bar lean at top without unrealistic body swinging
                rootScratch.set(hangRootXZ.x, rootY, hangRootXZ.z + pull * 0.015f);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyPullUpBodyAndGrip(anim, model, pull, 1f, 1f);
            }
            case COMPLETING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(14.0f);
                float t = smoothStep(stateProgress);
                rootScratch.set(hangRootXZ.x, DEAD_HANG_ROOT_Y * (1f - t), hangRootXZ.z);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyPullUpBodyAndGrip(anim, model, 0f, 1f - t, 1f - t);
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(12.0f);
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(hangRootXZ, exitPoint, t);
                rootScratch.y = 0f;
                model.setRootTransform(rootScratch, 0f, 0f);
                applyStandingNeutral(anim);
            }
            default -> {}
        }
    }

    private float computePullCurve(float p) {
        if (p < 0.40f) return smoothStep(p / 0.40f);
        if (p < 0.52f) return 1.0f;
        if (p < 0.92f) return 1.0f - smoothStep((p - 0.52f) / 0.40f);
        return 0.0f;
    }

    private void applyStandingNeutral(CharacterAnimationController anim) {
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.05f, 0f, -CharacterAnimationController.ARM_DOWN_Z);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.24f);
        anim.setGripPose(true, 0.14f, 0.14f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.05f, 0f, CharacterAnimationController.ARM_DOWN_Z);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.24f);
        anim.setGripPose(false, 0.14f, 0.14f);
    }

    private void applyPullUpBodyAndGrip(CharacterAnimationController anim, PlayerModel model,
                                        float pull, float hangBlend, float gripBlend) {
        // Athletic bent knees while hanging cleanly above rubber safety pad (zero floor clipping!)
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.22f * hangBlend, 0f, 0.04f * hangBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 0.84f * hangBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, 0.16f * hangBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.22f * hangBlend, 0f, -0.04f * hangBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 0.84f * hangBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.16f * hangBlend, 0f, 0f);

        // Proud upright torso with gentle chest lift toward bar at peak contraction
        anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.04f * pull, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.09f * pull, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.14f * hangBlend + 0.08f * pull, 0f, 0f);

        // Baseline neutral arms for clean blending during hop-up & drop-off
        applyStandingNeutral(anim);

        if (gripBlend > 0.01f) {
            // Character faces +Z -> character Left (+X) grabs world +0.34m collar, Right (-X) grabs -0.34m collar
            float barY = StreetWorkoutBuilder.PULLUP_BAR_HEIGHT;
            gripWorldL.set(barCenterXZ.x + GRIP_HALF_WIDTH, barY, barCenterXZ.z);
            gripWorldR.set(barCenterXZ.x - GRIP_HALF_WIDTH, barY, barCenterXZ.z);
            model.worldToCharSpace(gripWorldL, gripCharL);
            model.worldToCharSpace(gripWorldR, gripCharR);

            // True overhand pronated grip: fingers reach up & hook over the bar, palms press forward-down
            // onto the bar, thumbs wrap underneath pointing inward toward bar center
            Vector3f fingerDir = new Vector3f(0f, 0.94f - 0.14f * pull, 0.34f + 0.22f * pull).normalizeLocal();
            Vector3f palmNormal = new Vector3f(0f, -0.34f - 0.22f * pull, 0.94f - 0.14f * pull).normalizeLocal();
            // Natural athletic pull-up elbow path (pointing downward, slightly forward, and slightly outward)
            Vector3f poleL = new Vector3f(0.42f, -0.68f, 0.60f);
            Vector3f poleR = new Vector3f(-0.42f, -0.68f, 0.60f);

            anim.solveArmIK(true, gripCharL, poleL, fingerDir, palmNormal, BAR_GRIP_RADIUS, gripBlend);
            anim.solveArmIK(false, gripCharR, poleR, fingerDir, palmNormal, BAR_GRIP_RADIUS, gripBlend);

            anim.setGripPose(true, 0.94f * gripBlend, 0.86f * gripBlend);
            anim.setGripPose(false, 0.94f * gripBlend, 0.86f * gripBlend);
        }
    }

    @Override
    public void cleanup(Node stationNode, ExerciseProps props, PlayerModel model) {
        model.getAnimController().setManualPoseMode(false);
        model.setRootTransform(exitPoint, 0f, 0f);
    }

    @Override
    public Vector3f getApproachPoint() {
        return approachPoint;
    }

    @Override
    public Vector3f getExitPoint() {
        return exitPoint;
    }

    @Override
    public float getApproachYaw() {
        return FastMath.PI;
    }

    private static float lerpAngle(float current, float target, float t) {
        float diff = target - current;
        while (diff > FastMath.PI) diff -= FastMath.TWO_PI;
        while (diff < -FastMath.PI) diff += FastMath.TWO_PI;
        return current + diff * t;
    }

    private float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
