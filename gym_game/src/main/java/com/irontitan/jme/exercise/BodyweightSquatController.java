package com.irontitan.jme.exercise;

import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

/**
 * Outdoor Street Workout Bodyweight Squat Controller:
 * - Stands on the green outdoor athletic turf pad with shoulder-width stance
 * - Analytical foot-grounding kinematics (pelvisDrop + pelvisBackShift) ensure sneakers stay
 *   glued flat to the turf with zero foot sliding while arms extend forward for counterbalance
 */
public class BodyweightSquatController implements ExerciseController {

    private static final float THIGH_LEN = 0.43f;
    private static final float CALF_LEN = 0.43f;

    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f squatOrigin = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();
    private final Vector3f rootScratch = new Vector3f();

    @Override
    public ExerciseType getType() {
        return ExerciseType.BODYWEIGHT_SQUATS;
    }

    @Override
    public void begin(Node stationNode, Vector3f stationPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.approachPoint.set(stationPos.x, 0f, stationPos.z + 0.90f);
        this.squatOrigin.set(stationPos.x, 0.022f, stationPos.z);
        this.exitPoint.set(stationPos.x, 0f, stationPos.z + 0.95f);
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
                rootScratch.interpolateLocal(approachPoint, squatOrigin, t);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyBodyweightSquatPose(anim, model, rootScratch, 0f);
            }
            case READY -> {
                anim.setManualPoseMode(true);
                applyBodyweightSquatPose(anim, model, squatOrigin, 0f);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                float depth = computeSquatCurve(repCycleProgress);
                applyBodyweightSquatPose(anim, model, squatOrigin, depth);
            }
            case COMPLETING -> {
                anim.setManualPoseMode(true);
                applyBodyweightSquatPose(anim, model, squatOrigin, 0f);
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(squatOrigin, exitPoint, t);
                model.setRootTransform(rootScratch, 0f, 0f);
            }
            default -> {}
        }
    }

    private float computeSquatCurve(float p) {
        if (p < 0.42f) return smoothStep(p / 0.42f);
        if (p < 0.52f) return 1.0f;
        if (p < 0.90f) return 1.0f - smoothStep((p - 0.52f) / 0.38f);
        return 0.0f;
    }

    private void applyBodyweightSquatPose(CharacterAnimationController anim, PlayerModel model,
                                          Vector3f basePos, float depth) {
        float thighFlex = depth * 1.48f;
        float shinTiltFwd = depth * 0.36f;
        float calfFlex = thighFlex + shinTiltFwd;

        float pelvisDrop = THIGH_LEN * (1f - FastMath.cos(thighFlex))
                + CALF_LEN * (1f - FastMath.cos(shinTiltFwd));
        float backShift = THIGH_LEN * FastMath.sin(thighFlex)
                - CALF_LEN * FastMath.sin(shinTiltFwd);

        rootScratch.set(basePos.x, basePos.y, basePos.z - backShift);
        model.setRootTransform(rootScratch, 0f, 0f);
        anim.setPelvisDrop(pelvisDrop);

        anim.setBoneCharEuler(BoneSlot.SPINE_01, depth * 0.34f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, depth * 0.08f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -depth * 0.22f, 0f, 0f);

        anim.setBoneCharEuler(BoneSlot.THIGH_L, -thighFlex, 0f, 0.11f);
        anim.setBoneCharEuler(BoneSlot.CALF_L, calfFlex, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, -shinTiltFwd, 0f, -0.04f);

        anim.setBoneCharEuler(BoneSlot.THIGH_R, -thighFlex, 0f, -0.11f);
        anim.setBoneCharEuler(BoneSlot.CALF_R, calfFlex, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, -shinTiltFwd, 0f, 0.04f);

        // Arms reach forward horizontally for athletic bodyweight squat counterbalance
        float armSwing = -0.10f - depth * 1.38f;
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, armSwing, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.14f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.18f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, armSwing, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.14f);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.18f);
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
        return 0f;
    }

    private float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
