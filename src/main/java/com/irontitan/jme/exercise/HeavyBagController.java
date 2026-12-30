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

/**
 * Heavy Bag Boxing controller:
 * - Adopts an orthodox boxing stance at realistic punching distance with high guard & closed fists
 * - Executes a 4-punch combination: Left Jab -> Right Cross -> Left Hook -> Right Hook
 * - Synchronizes punch peaks with damped pendulum swing physics on the bag's BagPivot node
 */
public class HeavyBagController implements ExerciseController {

    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f stancePoint = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();

    private Node bagPivot;
    private float bagAngleX = 0f;
    private float bagAngleZ = 0f;
    private float bagVelX = 0f;
    private float bagVelZ = 0f;
    private int lastHitIndex = -1;
    private final Quaternion bagRot = new Quaternion();

    @Override
    public ExerciseType getType() {
        return ExerciseType.BOXING_BAG;
    }

    @Override
    public void begin(Node stationNode, Vector3f sPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        // Bag hangs at sPos.z + 0.05; stand ~0.92m in front facing -Z so fists connect cleanly
        this.approachPoint.set(sPos.x, 0f, sPos.z + 1.10f);
        this.stancePoint.set(sPos.x, 0f, sPos.z + 0.96f);
        this.exitPoint.set(sPos.x, 0f, sPos.z + 1.25f);

        Spatial pivot = stationNode != null ? stationNode.getChild("BagPivot") : null;
        this.bagPivot = (pivot instanceof Node n) ? n : null;
        this.bagAngleX = 0f;
        this.bagAngleZ = 0f;
        this.bagVelX = 0f;
        this.bagVelZ = 0f;
        this.lastHitIndex = -1;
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
            case POSITIONING, READY -> {
                anim.setManualPoseMode(true);
                float t = (state == ExerciseState.READY) ? 1f : smoothStep(stateProgress);
                Vector3f pos = new Vector3f().interpolateLocal(approachPoint, stancePoint, t);
                model.setRootTransform(pos, FastMath.PI, 0f);
                applyBoxingComboPose(anim, 0f, 0f, 0f, 0f, t);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(stancePoint, FastMath.PI, 0f);
                updateComboAndImpact(anim, repCycleProgress);
            }
            case COMPLETING, EXITING -> {
                anim.setManualPoseMode(true);
                model.setRootTransform(stancePoint, FastMath.PI, 0f);
                applyBoxingComboPose(anim, 0f, 0f, 0f, 0f, 1f - stateProgress);
            }
            default -> {}
        }

        // Update damped pendulum swing physics on the heavy bag using delta time
        updateBagPhysics(tpf);
    }

    private void updateComboAndImpact(CharacterAnimationController anim, float p) {
        float jab = 0f;
        float cross = 0f;
        float hookL = 0f;
        float hookR = 0f;

        if (p < 0.22f) {
            jab = punchPulse(p / 0.22f);
            if (p >= 0.10f && lastHitIndex != 0) {
                triggerBagImpulse(-2.1f, 0.2f);
                lastHitIndex = 0;
            }
        } else if (p < 0.46f) {
            cross = punchPulse((p - 0.22f) / 0.24f);
            if (p >= 0.33f && lastHitIndex != 1) {
                triggerBagImpulse(-2.7f, -0.3f);
                lastHitIndex = 1;
            }
        } else if (p < 0.72f) {
            hookL = punchPulse((p - 0.46f) / 0.26f);
            if (p >= 0.58f && lastHitIndex != 2) {
                triggerBagImpulse(-2.0f, 1.9f);
                lastHitIndex = 2;
            }
        } else {
            hookR = punchPulse((p - 0.72f) / 0.28f);
            if (p >= 0.84f && lastHitIndex != 3) {
                triggerBagImpulse(-2.2f, -2.0f);
                lastHitIndex = 3;
            }
            if (p < 0.75f && lastHitIndex == 3) {
                lastHitIndex = -1;
            }
        }
        if (p < 0.05f) {
            lastHitIndex = -1;
        }

        applyBoxingComboPose(anim, jab, cross, hookL, hookR, 1f);
    }

    private void triggerBagImpulse(float impulseX, float impulseZ) {
        bagVelX += impulseX;
        bagVelZ += impulseZ;
    }

    private void updateBagPhysics(float dt) {
        if (bagPivot == null) {
            return;
        }
        float stiffness = 20.0f;
        float damping = 3.8f;
        float accX = -stiffness * bagAngleX - damping * bagVelX;
        float accZ = -stiffness * bagAngleZ - damping * bagVelZ;

        bagVelX += accX * dt;
        bagVelZ += accZ * dt;
        bagAngleX = FastMath.clamp(bagAngleX + bagVelX * dt, -0.40f, 0.40f);
        bagAngleZ = FastMath.clamp(bagAngleZ + bagVelZ * dt, -0.35f, 0.35f);

        bagRot.fromAngles(bagAngleX, 0f, bagAngleZ);
        bagPivot.setLocalRotation(bagRot);
    }

    private void applyBoxingComboPose(CharacterAnimationController anim,
                                      float jab, float cross, float hookL, float hookR, float stanceBlend) {
        // Stable orthodox boxing stance: left foot forward, knees slightly bent
        anim.setPelvisDrop(0.05f * stanceBlend);
        float torsoTwist = (-jab * 0.16f + cross * 0.28f - hookL * 0.30f + hookR * 0.30f);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.10f * stanceBlend, torsoTwist * 0.45f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.06f * stanceBlend, -0.18f * stanceBlend + torsoTwist, 0f);

        anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.24f * stanceBlend, 0f, 0.08f * stanceBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 0.32f * stanceBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, 0.18f * stanceBlend, 0f, -0.08f * stanceBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 0.24f * stanceBlend, 0f, 0f);

        // Guard base + jab/hook on Left arm (elbows bend along true Y hinge axis)
        float swingL = -0.82f - jab * 0.68f - hookL * 0.45f;
        float abductL = -CharacterAnimationController.ARM_DOWN_Z + 0.24f + hookL * 0.85f;
        float elbowL = 1.75f - jab * 1.50f - hookL * 0.35f;
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, swingL, -hookL * 0.55f, abductL);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, elbowL);
        anim.setBoneCharEuler(BoneSlot.HAND_L, -0.08f, 0f, 0f);
        anim.setFingerCurl(true, stanceBlend);

        // Guard base + cross/hook on Right arm
        float swingR = -0.82f - cross * 0.72f - hookR * 0.45f;
        float abductR = CharacterAnimationController.ARM_DOWN_Z - 0.24f - hookR * 0.85f;
        float elbowR = 1.75f - cross * 1.50f - hookR * 0.35f;
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, swingR, hookR * 0.55f, abductR);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, elbowR);
        anim.setBoneCharEuler(BoneSlot.HAND_R, -0.08f, 0f, 0f);
        anim.setFingerCurl(false, stanceBlend);
    }

    private float punchPulse(float t) {
        float x = FastMath.clamp(t, 0f, 1f);
        return FastMath.sin(x * FastMath.PI);
    }

    @Override
    public void cleanup(Node stationNode, ExerciseProps props, PlayerModel model) {
        if (bagPivot != null) {
            bagPivot.setLocalRotation(new Quaternion());
        }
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
