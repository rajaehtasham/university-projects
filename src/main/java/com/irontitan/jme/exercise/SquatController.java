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
 * Barbell Back Squat controller:
 * - Aligns player under the squat rack bar facing outward (+Z)
 * - Attaches barbell across the rear shoulders/upper back (spine_03 attachment)
 * - Hands grip the bar naturally behind shoulders
 * - Controlled hip hinge + knee/ankle flexion with grounded feet -> pause -> drive up -> rerack
 */
public class SquatController implements ExerciseController {

    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f squatPoint = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();

    private Spatial rackedBar;
    private Spatial rackedPlateL;
    private Spatial rackedPlateR;
    private boolean attachedToSpine = false;

    @Override
    public ExerciseType getType() {
        return ExerciseType.BARBELL_SQUAT;
    }

    @Override
    public void begin(Node stationNode, Vector3f sPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.approachPoint.set(sPos.x, 0f, sPos.z + 1.25f);
        this.squatPoint.set(sPos.x, 0f, sPos.z + 0.65f);
        this.exitPoint.set(sPos.x, 0f, sPos.z + 1.30f);

        if (stationNode != null) {
            this.rackedBar = stationNode.getChild("Barbell");
            this.rackedPlateL = stationNode.getChild("PlateL");
            this.rackedPlateR = stationNode.getChild("PlateR");
        }
        this.attachedToSpine = false;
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
                Vector3f pos = new Vector3f().interpolateLocal(approachPoint, squatPoint, t);
                model.setRootTransform(pos, 0f, 0f);
                applySquatPose(anim, 0f, t);
            }
            case READY -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(squatPoint, 0f, 0f);
                applySquatPose(anim, 0f, 1f);
                attachBarToRearShoulders(model, props);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(squatPoint, 0f, 0f);
                float depth = computeSquatDepthCurve(repCycleProgress);
                applySquatPose(anim, depth, 1f);
                attachBarToRearShoulders(model, props);
            }
            case COMPLETING -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(squatPoint, 0f, 0f);
                applySquatPose(anim, 0f, 1f);
                rerackBarbell(props);
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                rerackBarbell(props);
                float t = smoothStep(stateProgress);
                Vector3f pos = new Vector3f().interpolateLocal(squatPoint, exitPoint, t);
                model.setRootTransform(pos, 0f, 0f);
                applySquatPose(anim, 0f, 1f - t);
            }
            default -> {}
        }
    }

    private float computeSquatDepthCurve(float p) {
        if (p < 0.42f) {
            return smoothStep(p / 0.42f);
        }
        if (p < 0.54f) {
            return 1.0f;
        }
        if (p < 0.92f) {
            return 1.0f - smoothStep((p - 0.54f) / 0.38f);
        }
        return 0.0f;
    }

    private void applySquatPose(CharacterAnimationController anim, float depth, float gripBlend) {
        // Pelvis drops & shifts slightly back while feet remain grounded
        anim.setPelvisDrop(depth * 0.42f);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, depth * 0.28f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, depth * 0.10f, 0f, 0f);

        anim.setBoneCharEuler(BoneSlot.THIGH_L, -depth * 1.22f, 0f, 0.12f);
        anim.setBoneCharEuler(BoneSlot.CALF_L, depth * 1.42f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, -depth * 0.20f, 0f, 0f);

        anim.setBoneCharEuler(BoneSlot.THIGH_R, -depth * 1.22f, 0f, -0.12f);
        anim.setBoneCharEuler(BoneSlot.CALF_R, depth * 1.42f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, -depth * 0.20f, 0f, 0f);

        // Back-squat bar grip: elbows out & back, forearms bent up, hands gripping bar securely with curled fingers
        float abduct = 0.22f + gripBlend * 0.92f;
        float swing = -0.05f + gripBlend * 0.22f;
        float elbow = -0.20f - gripBlend * 1.62f;

        anim.setBoneArmPose(BoneSlot.UPPERARM_L, swing, 0f, -CharacterAnimationController.ARM_DOWN_Z + abduct);
        anim.setBoneCharEuler(BoneSlot.LOWERARM_L, elbow, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HAND_L, -0.18f * gripBlend, 0f, 0f);
        anim.setFingerCurl(true, gripBlend);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, swing, 0f, CharacterAnimationController.ARM_DOWN_Z - abduct);
        anim.setBoneCharEuler(BoneSlot.LOWERARM_R, elbow, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HAND_R, -0.18f * gripBlend, 0f, 0f);
        anim.setFingerCurl(false, gripBlend);
    }

    private void attachBarToRearShoulders(PlayerModel model, ExerciseProps props) {
        if (attachedToSpine) {
            return;
        }
        setRackedVisible(false);
        Node spineAttach = model.getAttachmentsNode("spine_03");
        if (spineAttach != null) {
            Node bar = props.getActiveBarbell();
            bar.setCullHint(CullHint.Inherit);
            bar.setLocalRotation(new Quaternion());
            // Rear traps / upper back position behind neck, aligned with hands
            bar.setLocalTranslation(0f, 0.13f, -0.14f);
            spineAttach.attachChild(bar);
            attachedToSpine = true;
        }
    }

    private void rerackBarbell(ExerciseProps props) {
        if (attachedToSpine) {
            props.getActiveBarbell().removeFromParent();
            attachedToSpine = false;
        }
        setRackedVisible(true);
    }

    private void setRackedVisible(boolean visible) {
        CullHint hint = visible ? CullHint.Inherit : CullHint.Always;
        if (rackedBar != null) rackedBar.setCullHint(hint);
        if (rackedPlateL != null) rackedPlateL.setCullHint(hint);
        if (rackedPlateR != null) rackedPlateR.setCullHint(hint);
    }

    @Override
    public void cleanup(Node stationNode, ExerciseProps props, PlayerModel model) {
        rerackBarbell(props);
        props.detachAll();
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
