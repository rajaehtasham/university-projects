package com.irontitan.jme.exercise;

import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

/**
 * Outdoor Street Workout Push-Up Controller:
 * - Transitions smoothly onto the outdoor mat & parallettes in a rigid straight-body prone plank
 * - Hands planted cleanly shoulder-width on parallettes/mat, toes anchored at rear
 * - Chest lowers smoothly toward the mat as elbows bend cleanly at 45° -> presses back to lockout
 */
public class PushUpController implements ExerciseController {

    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f matRootPos = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();
    private final Vector3f rootScratch = new Vector3f();

    @Override
    public ExerciseType getType() {
        return ExerciseType.PUSH_UPS;
    }

    @Override
    public void begin(Node stationNode, Vector3f stationPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.approachPoint.set(stationPos.x + 0.90f, 0f, stationPos.z);
        // Prone root: feet anchor cleanly at rear of mat, hands land dead-center atop steel parallettes
        this.matRootPos.set(stationPos.x, 0.17f, stationPos.z - 1.02f);
        this.exitPoint.set(stationPos.x + 0.95f, 0f, stationPos.z);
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
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(approachPoint, matRootPos, t);
                float pitch = FastMath.interpolateLinear(t, 0f, FastMath.HALF_PI - 0.28f);
                model.setRootTransform(rootScratch, 0f, pitch);
                applyPushUpPose(anim, 0f, t);
            }
            case READY -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(matRootPos, 0f, FastMath.HALF_PI - 0.28f);
                applyPushUpPose(anim, 0f, 1f);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                float lower = computePushUpCurve(repCycleProgress);
                // Body pivots cleanly around anchored toes: top pitch = +HALF_PI - 0.28, bottom = +HALF_PI - 0.06
                float pitch = FastMath.interpolateLinear(lower, FastMath.HALF_PI - 0.28f, FastMath.HALF_PI - 0.06f);
                rootScratch.set(matRootPos.x, matRootPos.y - lower * 0.03f, matRootPos.z);
                model.setRootTransform(rootScratch, 0f, pitch);
                applyPushUpPose(anim, lower, 1f);
            }
            case COMPLETING -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(matRootPos, 0f, FastMath.HALF_PI - 0.28f);
                applyPushUpPose(anim, 0f, 1f);
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(matRootPos, exitPoint, t);
                float pitch = FastMath.interpolateLinear(t, FastMath.HALF_PI - 0.28f, 0f);
                model.setRootTransform(rootScratch, 0f, pitch);
                applyPushUpPose(anim, 0f, 1f - t);
            }
            default -> {}
        }
    }

    private float computePushUpCurve(float p) {
        if (p < 0.42f) return smoothStep(p / 0.42f);
        if (p < 0.52f) return 1.0f;
        if (p < 0.90f) return 1.0f - smoothStep((p - 0.52f) / 0.38f);
        return 0.0f;
    }

    private void applyPushUpPose(CharacterAnimationController anim, float lower, float plankBlend) {
        // Rigid straight plank alignment from ankles through knees, hips, and spine
        anim.setBoneCharEuler(BoneSlot.THIGH_L, 0f, 0f, 0.04f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, 0f, 0f, -0.04f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, 0.95f * plankBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.95f * plankBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, 0f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.35f * plankBlend, 0f, 0f);

        // Arms reach straight down to parallettes at top, bend cleanly at 45° as chest lowers to mat
        float shoulderSwing = -1.42f * plankBlend + lower * 0.64f;
        float shoulderAbduct = 0.18f + lower * 0.56f;
        float elbowBend = 0.14f + lower * 1.48f;

        anim.setBoneArmPose(BoneSlot.UPPERARM_L, shoulderSwing, 0f, -CharacterAnimationController.ARM_DOWN_Z + shoulderAbduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, elbowBend);
        anim.setBoneCharEuler(BoneSlot.HAND_L, 0.45f * plankBlend, 0f, 0f);
        anim.setFingerCurl(true, plankBlend * 0.75f);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, shoulderSwing, 0f, CharacterAnimationController.ARM_DOWN_Z - shoulderAbduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, elbowBend);
        anim.setBoneCharEuler(BoneSlot.HAND_R, 0.45f * plankBlend, 0f, 0f);
        anim.setFingerCurl(false, plankBlend * 0.75f);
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
        return -FastMath.HALF_PI;
    }

    private float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
