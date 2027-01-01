package com.irontitan.jme.exercise;

import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

/**
 * Outdoor Parallel Bar Dips Controller:
 * - Steps cleanly between twin parallel dip bars (spacing 0.56m, height 1.24m)
 * - Grips both parallel rails firmly, elevates bent legs off ground
 * - Controlled vertical lowering with natural elbow flexion behind torso -> press back to lockout
 */
public class DipController implements ExerciseController {

    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f dipCenter = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();
    private final Vector3f rootScratch = new Vector3f();

    @Override
    public ExerciseType getType() {
        return ExerciseType.DIPS;
    }

    @Override
    public void begin(Node stationNode, Vector3f stationPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.dipCenter.set(stationPos.x, 0f, stationPos.z);
        this.approachPoint.set(stationPos.x, 0f, stationPos.z + 1.20f);
        this.exitPoint.set(stationPos.x, 0f, stationPos.z + 1.25f);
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
                rootScratch.interpolateLocal(approachPoint, dipCenter, t);
                rootScratch.y = t * 0.36f;
                model.setRootTransform(rootScratch, 0f, 0f);
                applyDipPose(anim, 0f, t);
            }
            case READY -> {
                anim.setManualPoseMode(true);
                rootScratch.set(dipCenter.x, 0.36f, dipCenter.z);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyDipPose(anim, 0f, 1f);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                float depth = computeDipCurve(repCycleProgress);
                // Body lowers smoothly by 0.28m between the parallel rails while hands stay locked at y=1.24m!
                rootScratch.set(dipCenter.x, 0.36f - depth * 0.28f, dipCenter.z + depth * 0.04f);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyDipPose(anim, depth, 1f);
            }
            case COMPLETING -> {
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                rootScratch.set(dipCenter.x, 0.36f * (1f - t), dipCenter.z);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyDipPose(anim, 0f, 1f - t);
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(dipCenter, exitPoint, t);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyDipPose(anim, 0f, 0f);
            }
            default -> {}
        }
    }

    private float computeDipCurve(float p) {
        if (p < 0.42f) return smoothStep(p / 0.42f);
        if (p < 0.52f) return 1.0f;
        if (p < 0.92f) return 1.0f - smoothStep((p - 0.52f) / 0.40f);
        return 0.0f;
    }

    private void applyDipPose(CharacterAnimationController anim, float depth, float supportBlend) {
        // Bent knees tucked cleanly off the ground
        anim.setBoneCharEuler(BoneSlot.THIGH_L, 0.10f * supportBlend, 0f, 0.04f);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 1.15f * supportBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, 0.10f * supportBlend, 0f, -0.04f);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 1.15f * supportBlend, 0f, 0f);

        // Athletic slight forward chest lean during dip descent
        anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.12f * supportBlend + 0.18f * depth, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.06f * depth, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.10f * depth, 0f, 0f);

        // Upper arms extend backward cleanly as elbows flex to ~90 deg while hands grip parallel rails
        float armSwing = -0.04f * supportBlend + depth * 0.95f;
        float abduct = 0.10f + depth * 0.12f;
        float elbowFlex = 0.12f + depth * 1.62f;

        anim.setBoneArmPose(BoneSlot.UPPERARM_L, armSwing, 0f, -CharacterAnimationController.ARM_DOWN_Z + abduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, elbowFlex);
        anim.setBoneCharEuler(BoneSlot.HAND_L, 0.45f * supportBlend, 0f, 0f);
        anim.setFingerCurl(true, supportBlend);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, armSwing, 0f, CharacterAnimationController.ARM_DOWN_Z - abduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, elbowFlex);
        anim.setBoneCharEuler(BoneSlot.HAND_R, 0.45f * supportBlend, 0f, 0f);
        anim.setFingerCurl(false, supportBlend);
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

    private float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
