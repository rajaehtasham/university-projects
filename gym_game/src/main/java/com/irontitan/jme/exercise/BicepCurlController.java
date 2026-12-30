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
 * Dumbbell Bicep Curl controller:
 * - Stands upright in front of the dumbbell rack
 * - Picks up two dumbbells attached directly to hand_l and hand_r bones
 * - Elbows stay pinned close to torso while forearms curl smoothly with natural wrist supination
 * - Returns dumbbells to the rack on completion
 */
public class BicepCurlController implements ExerciseController {

    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f curlPoint = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();

    private Spatial rackedDbL;
    private Spatial rackedDbR;
    private boolean dumbbellsAttached = false;

    @Override
    public ExerciseType getType() {
        return ExerciseType.DUMBBELL_BICEP_CURL;
    }

    @Override
    public void begin(Node stationNode, Vector3f sPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.approachPoint.set(sPos.x, 0f, sPos.z + 1.05f);
        this.curlPoint.set(sPos.x, 0f, sPos.z + 1.25f);
        this.exitPoint.set(sPos.x, 0f, sPos.z + 1.30f);

        if (stationNode != null) {
            this.rackedDbL = stationNode.getChild("DBHigh_-1");
            this.rackedDbR = stationNode.getChild("DBHigh_1");
        }
        this.dumbbellsAttached = false;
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
                Vector3f pos = new Vector3f().interpolateLocal(approachPoint, curlPoint, t);
                model.setRootTransform(pos, FastMath.PI, 0f);
                applyCurlPose(anim, 0f);
                if (t > 0.5f) {
                    attachDumbbells(model, props);
                }
            }
            case READY -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(curlPoint, FastMath.PI, 0f);
                applyCurlPose(anim, 0f);
                attachDumbbells(model, props);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(curlPoint, FastMath.PI, 0f);
                float curlAmount = computeCurlCurve(repCycleProgress);
                applyCurlPose(anim, curlAmount);
                attachDumbbells(model, props);
            }
            case COMPLETING, EXITING -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(curlPoint, FastMath.PI, 0f);
                applyCurlPose(anim, 0f);
                detachDumbbells(props);
            }
            default -> {}
        }
    }

    private float computeCurlCurve(float p) {
        if (p < 0.42f) {
            return smoothStep(p / 0.42f);
        }
        if (p < 0.52f) {
            return 1.0f;
        }
        if (p < 0.92f) {
            return 1.0f - smoothStep((p - 0.52f) / 0.40f);
        }
        return 0.0f;
    }

    private void applyCurlPose(CharacterAnimationController anim, float curlAmount) {
        // Stable upright posture, elbows pinned close to sides
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.03f * curlAmount, 0f, 0f);

        float upperAngle = -0.06f - curlAmount * 0.06f;
        float elbowFlex = -0.20f - curlAmount * 1.75f;
        float wristSupination = curlAmount * 0.35f;

        anim.setBoneArmPose(BoneSlot.UPPERARM_L, upperAngle, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.10f);
        anim.setBoneCharEuler(BoneSlot.LOWERARM_L, elbowFlex, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HAND_L, -0.10f, wristSupination, 0f);
        anim.setFingerCurl(true, 1.0f);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, upperAngle, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.10f);
        anim.setBoneCharEuler(BoneSlot.LOWERARM_R, elbowFlex, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HAND_R, -0.10f, -wristSupination, 0f);
        anim.setFingerCurl(false, 1.0f);
    }

    private void attachDumbbells(PlayerModel model, ExerciseProps props) {
        if (dumbbellsAttached) {
            return;
        }
        setRackedVisible(false);

        Node handL = model.getAttachmentsNode("hand_l");
        Node handR = model.getAttachmentsNode("hand_r");
        if (handL != null) {
            Node dbL = props.getLeftDumbbell();
            dbL.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, 0f));
            dbL.setLocalTranslation(0f, 0.05f, 0.02f);
            handL.attachChild(dbL);
        }
        if (handR != null) {
            Node dbR = props.getRightDumbbell();
            dbR.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, 0f));
            dbR.setLocalTranslation(0f, 0.05f, 0.02f);
            handR.attachChild(dbR);
        }
        dumbbellsAttached = true;
    }

    private void detachDumbbells(ExerciseProps props) {
        if (dumbbellsAttached) {
            props.getLeftDumbbell().removeFromParent();
            props.getRightDumbbell().removeFromParent();
            dumbbellsAttached = false;
        }
        setRackedVisible(true);
    }

    private void setRackedVisible(boolean visible) {
        CullHint hint = visible ? CullHint.Inherit : CullHint.Always;
        if (rackedDbL != null) rackedDbL.setCullHint(hint);
        if (rackedDbR != null) rackedDbR.setCullHint(hint);
    }

    @Override
    public void cleanup(Node stationNode, ExerciseProps props, PlayerModel model) {
        detachDumbbells(props);
        props.detachAll();
        model.getAnimController().setManualPoseMode(false);
        model.setRootTransform(exitPoint, FastMath.PI, 0f);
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
