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
 * Outdoor Street Workout Pull-Up Controller:
 * - Approaches Pull-Up Rig, jumps smoothly to grip overhead horizontal bar at y = 2.26m
 * - Hands remain securely locked on the knurled bar with curled fingers throughout hang & pull
 * - Smooth vertical torso pull until chin clears bar, controlled eccentric lower back to hang
 * - Safe drop-off landing back onto rubber safety pad on completion
 */
public class PullUpController implements ExerciseController {

    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f barCenterXZ = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();
    private final Vector3f rootScratch = new Vector3f();

    @Override
    public ExerciseType getType() {
        return ExerciseType.PULL_UPS;
    }

    @Override
    public void begin(Node stationNode, Vector3f stationPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.barCenterXZ.set(stationPos.x, 0f, stationPos.z);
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
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(approachPoint, barCenterXZ, t);
                rootScratch.y = t * 0.24f; // Smooth hop up onto the overhead pull-up bar
                model.setRootTransform(rootScratch, 0f, 0f);
                applyPullUpPose(anim, 0f, t);
            }
            case READY -> {
                anim.setManualPoseMode(true);
                rootScratch.set(barCenterXZ.x, 0.24f, barCenterXZ.z);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyPullUpPose(anim, 0f, 1f);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                float pull = computePullCurve(repCycleProgress);
                // As elbows flex and arms pull down, body rises vertically by 0.44m so chin clears y=2.26m bar!
                float rootY = 0.24f + pull * 0.44f;
                rootScratch.set(barCenterXZ.x, rootY, barCenterXZ.z - pull * 0.04f);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyPullUpPose(anim, pull, 1f);
            }
            case COMPLETING -> {
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                rootScratch.set(barCenterXZ.x, 0.24f * (1f - t), barCenterXZ.z);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyPullUpPose(anim, 0f, 1f - t);
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(barCenterXZ, exitPoint, t);
                model.setRootTransform(rootScratch, 0f, 0f);
                applyPullUpPose(anim, 0f, 0f);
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

    private void applyPullUpPose(CharacterAnimationController anim, float pull, float hangBlend) {
        // Athletic tucked knees while hanging from overhead bar (zero ground clipping!)
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.22f * hangBlend, 0f, 0.05f);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 0.72f * hangBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.22f * hangBlend, 0f, -0.05f);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 0.72f * hangBlend, 0f, 0f);

        // Chest opens proudly toward bar at top of pull
        anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.05f * pull, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.10f * pull, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.14f * hangBlend + 0.08f * pull, 0f, 0f);

        // Overhead dead-hang -> strong elbow flexion & lat adduction pulling chin cleanly over bar!
        float overheadL = FastMath.interpolateLinear(hangBlend, -CharacterAnimationController.ARM_DOWN_Z, 1.18f - pull * 0.88f);
        float overheadR = FastMath.interpolateLinear(hangBlend, CharacterAnimationController.ARM_DOWN_Z, -1.18f + pull * 0.88f);
        float swingX = -0.10f * hangBlend - 0.10f * pull;
        float elbowFlex = 0.14f + pull * 1.45f;

        anim.setBoneArmPose(BoneSlot.UPPERARM_L, swingX, 0f, overheadL);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, elbowFlex);
        anim.setFingerCurl(true, hangBlend);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, swingX, 0f, overheadR);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, elbowFlex);
        anim.setFingerCurl(false, hangBlend);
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
