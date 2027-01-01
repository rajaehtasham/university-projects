package com.irontitan.jme.exercise;

import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.Spatial.CullHint;

/**
 * Bench Press controller:
 * - Approaching beside the bench
 * - Lying supine on the bench pad with knees bent and feet planted on the floor
 * - Hands gripping the barbell above the chest, barbell following hand_l & hand_r midpoint
 * - Controlled lower -> chest pause -> press to lockout -> rerack & stand exit
 */
public class BenchPressController implements ExerciseController {

    private final Vector3f stationPos = new Vector3f();
    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f lieRootPos = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();

    private final Vector3f handL = new Vector3f();
    private final Vector3f handR = new Vector3f();
    private final Vector3f barCenter = new Vector3f();
    private final Vector3f barAxis = new Vector3f();
    private final Quaternion barRot = new Quaternion();

    private Spatial rackedBar;

    @Override
    public ExerciseType getType() {
        return ExerciseType.BENCH_PRESS;
    }

    @Override
    public void begin(Node stationNode, Vector3f sPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.stationPos.set(sPos);
        this.approachPoint.set(sPos.x - 0.85f, 0f, sPos.z + 0.35f);
        // Supine root: back rests cleanly on bench pad (y=0.56), head near rack (-0.36), knees past front edge (+0.82)
        this.lieRootPos.set(sPos.x, 0.56f, sPos.z + 1.32f);
        this.exitPoint.set(sPos.x - 0.90f, 0f, sPos.z + 0.35f);

        this.rackedBar = stationNode != null
                ? (stationNode.getChild("BarbellGroup") != null ? stationNode.getChild("BarbellGroup") : stationNode.getChild("Bar"))
                : null;
        if (props.getActiveBarbell().getParent() != worldRoot) {
            worldRoot.attachChild(props.getActiveBarbell());
        }
        props.getActiveBarbell().setCullHint(CullHint.Always);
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
                Vector3f pos = new Vector3f().interpolateLocal(approachPoint, lieRootPos, t);
                float pitch = FastMath.interpolateLinear(t, 0f, -FastMath.HALF_PI);
                float yaw = FastMath.interpolateLinear(t, getApproachYaw(), 0f);
                model.setRootTransform(pos, yaw, pitch);
                applySupineBenchPose(anim, 0f, t);
            }
            case READY -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(lieRootPos, 0f, -FastMath.HALF_PI);
                applySupineBenchPose(anim, 0f, 1f);
                unrackBarbell(props);
                attachBarbellToHands(model, props);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(lieRootPos, 0f, -FastMath.HALF_PI);
                float lowerAmount = computeBenchLowerCurve(repCycleProgress);
                applySupineBenchPose(anim, lowerAmount, 1f);
                unrackBarbell(props);
                attachBarbellToHands(model, props);
            }
            case COMPLETING -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(lieRootPos, 0f, -FastMath.HALF_PI);
                applySupineBenchPose(anim, 0f, 1f);
                rerackBarbell(props);
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                Vector3f pos = new Vector3f().interpolateLocal(lieRootPos, exitPoint, t);
                float pitch = FastMath.interpolateLinear(t, -FastMath.HALF_PI, 0f);
                float yaw = FastMath.interpolateLinear(t, 0f, FastMath.HALF_PI);
                model.setRootTransform(pos, yaw, pitch);
                applySupineBenchPose(anim, 0f, 1f - t);
                rerackBarbell(props);
            }
            default -> {}
        }
    }

    /**
     * 0..0.40: lower to chest (0 -> 1)
     * 0.40..0.52: pause at chest (1)
     * 0.52..0.90: press upward (1 -> 0)
     * 0.90..1.00: lockout pause (0)
     */
    private float computeBenchLowerCurve(float p) {
        if (p < 0.40f) {
            return smoothStep(p / 0.40f);
        }
        if (p < 0.52f) {
            return 1.0f;
        }
        if (p < 0.90f) {
            return 1.0f - smoothStep((p - 0.52f) / 0.38f);
        }
        return 0.0f;
    }

    private void applySupineBenchPose(CharacterAnimationController anim, float lowerAmount, float lieBlend) {
        // When supine (pitch = -90 deg), +rx on thigh/calf bends legs DOWNWARD toward the gym floor
        anim.setBoneCharEuler(BoneSlot.THIGH_L, 0.22f * lieBlend, 0f, 0.12f * lieBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 1.30f * lieBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.15f * lieBlend, 0f, 0f);

        anim.setBoneCharEuler(BoneSlot.THIGH_R, 0.22f * lieBlend, 0f, -0.12f * lieBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 1.30f * lieBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.15f * lieBlend, 0f, 0f);

        // Arms reach up above mid/lower chest and lower with natural elbow bend (never locked straight)
        float shoulderSwing = -1.48f + lowerAmount * 0.66f;
        float shoulderAbduct = 0.26f + lowerAmount * 0.54f;
        float elbowBend = 0.16f + lowerAmount * 1.48f;

        anim.setBoneArmPose(BoneSlot.UPPERARM_L, shoulderSwing, 0f, -CharacterAnimationController.ARM_DOWN_Z + shoulderAbduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, elbowBend);
        anim.setBoneCharEuler(BoneSlot.HAND_L, -0.05f, 0f, -0.08f);
        anim.setFingerCurl(true, lieBlend);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, shoulderSwing, 0f, CharacterAnimationController.ARM_DOWN_Z - shoulderAbduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, elbowBend);
        anim.setBoneCharEuler(BoneSlot.HAND_R, -0.05f, 0f, 0.08f);
        anim.setFingerCurl(false, lieBlend);
    }

    private void unrackBarbell(ExerciseProps props) {
        if (rackedBar != null) {
            rackedBar.setCullHint(CullHint.Always);
        }
        props.getActiveBarbell().setCullHint(CullHint.Inherit);
    }

    private void rerackBarbell(ExerciseProps props) {
        props.getActiveBarbell().setCullHint(CullHint.Always);
        if (rackedBar != null) {
            rackedBar.setCullHint(CullHint.Inherit);
        }
    }

    private void attachBarbellToHands(PlayerModel model, ExerciseProps props) {
        // Prefer palm center (middle_01) so bar sits across palms inside curled fingers, not at wrist
        boolean okL = model.getJointWorldPosition("middle_01_l", handL) || model.getJointWorldPosition("hand_l", handL);
        boolean okR = model.getJointWorldPosition("middle_01_r", handR) || model.getJointWorldPosition("hand_r", handR);
        if (!okL || !okR) {
            return;
        }
        barCenter.set(handL).addLocal(handR).multLocal(0.5f);
        barCenter.y += 0.015f;
        barAxis.set(handR).subtractLocal(handL);
        if (barAxis.lengthSquared() > 1e-4f) {
            barAxis.normalizeLocal();
            Vector3f up = Vector3f.UNIT_Y;
            Vector3f fwd = barAxis.cross(up).normalizeLocal();
            Vector3f orthoUp = fwd.cross(barAxis).normalizeLocal();
            barRot.fromAxes(barAxis, orthoUp, fwd);
            props.getActiveBarbell().setLocalRotation(barRot);
        }
        props.getActiveBarbell().setLocalTranslation(barCenter);
    }

    @Override
    public void cleanup(Node stationNode, ExerciseProps props, PlayerModel model) {
        rerackBarbell(props);
        props.detachAll();
        model.getAnimController().setManualPoseMode(false);
        model.setRootTransform(exitPoint, FastMath.HALF_PI, 0f);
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
        return FastMath.HALF_PI;
    }

    private float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
