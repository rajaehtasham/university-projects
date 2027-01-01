package com.irontitan.jme.exercise;

import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

/**
 * Outdoor Forearm Plank Hold Controller:
 * - Drops cleanly onto the dedicated core mat in a rigid neutral-spine forearm plank
 * - Elbows bent at 90° supporting upper body, subtle steady breathing motion, stable duration hold
 */
public class PlankController implements ExerciseController {

    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f matRootPos = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();
    private final Vector3f rootScratch = new Vector3f();

    @Override
    public ExerciseType getType() {
        return ExerciseType.PLANKS;
    }

    @Override
    public void begin(Node stationNode, Vector3f stationPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.approachPoint.set(stationPos.x + 0.90f, 0f, stationPos.z);
        this.matRootPos.set(stationPos.x, 0.12f, stationPos.z - 0.85f);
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
                float pitch = FastMath.interpolateLinear(t, 0f, FastMath.HALF_PI - 0.15f);
                model.setRootTransform(rootScratch, 0f, pitch);
                applyPlankPose(anim, t, 0f);
            }
            case READY -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(matRootPos, 0f, FastMath.HALF_PI - 0.15f);
                applyPlankPose(anim, 1f, 0f);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                float breath = FastMath.sin(repCycleProgress * FastMath.TWO_PI);
                model.setRootTransform(matRootPos, 0f, FastMath.HALF_PI - 0.15f + breath * 0.008f);
                applyPlankPose(anim, 1f, breath);
            }
            case COMPLETING -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(matRootPos, 0f, FastMath.HALF_PI - 0.15f);
                applyPlankPose(anim, 1f, 0f);
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(matRootPos, exitPoint, t);
                float pitch = FastMath.interpolateLinear(t, FastMath.HALF_PI - 0.15f, 0f);
                model.setRootTransform(rootScratch, 0f, pitch);
                applyPlankPose(anim, 1f - t, 0f);
            }
            default -> {}
        }
    }

    private void applyPlankPose(CharacterAnimationController anim, float blend, float breath) {
        anim.setBoneCharEuler(BoneSlot.THIGH_L, 0f, 0f, 0.04f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, 0f, 0f, -0.04f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, 0.95f * blend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.95f * blend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, breath * 0.018f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.25f * blend, 0f, 0f);

        // Forearm plank: upper arms perpendicular to ground (-1.46 rad), elbows flexed 90° (1.55 rad) on elbow pad
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -1.46f * blend, -0.15f * blend, -CharacterAnimationController.ARM_DOWN_Z + 0.14f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.22f + 1.35f * blend);
        anim.setFingerCurl(true, 0.65f * blend);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -1.46f * blend, 0.15f * blend, CharacterAnimationController.ARM_DOWN_Z - 0.14f);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.22f + 1.35f * blend);
        anim.setFingerCurl(false, 0.65f * blend);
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
