package com.irontitan.jme.character;

import com.jme3.anim.Armature;
import com.jme3.anim.Joint;
import com.jme3.anim.SkinningControl;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;

import java.util.EnumMap;
import java.util.Map;

/**
 * Character-space procedural skeletal animation controller for the 65-joint Universal Base Character rig.
 * Converts desired character-space rotations (X=Right/Pitch, Y=Up/Yaw, Z=Forward/Roll) into each
 * bone's local space using its rest model-space orientation, ensuring natural human arm/leg movement.
 */
public class CharacterAnimationController {

    public enum AnimState {
        IDLE,
        IDLE_ARMS_CROSSED,
        IDLE_READY,
        WALKING,
        RUNNING,
        SPRINTING,
        TURNING,
        STOP,
        FLEXING,
        PUNCHING,
        KICKING,
        BLOCKING,
        HIT_REACTION,
        BENCH_PRESS,
        SQUAT,
        DEADLIFT,
        BICEP_CURL,
        SHOULDER_PRESS
    }

    public enum BoneSlot {
        PELVIS("pelvis"),
        SPINE_01("spine_01"),
        SPINE_02("spine_02"),
        SPINE_03("spine_03"),
        HEAD("Head"),
        CLAVICLE_L("clavicle_l"),
        UPPERARM_L("upperarm_l"),
        LOWERARM_L("lowerarm_l"),
        HAND_L("hand_l"),
        CLAVICLE_R("clavicle_r"),
        UPPERARM_R("upperarm_r"),
        LOWERARM_R("lowerarm_r"),
        HAND_R("hand_r"),
        THIGH_L("thigh_l"),
        CALF_L("calf_l"),
        FOOT_L("foot_l"),
        THIGH_R("thigh_r"),
        CALF_R("calf_r"),
        FOOT_R("foot_r"),
        INDEX_01_L("index_01_l"),
        INDEX_02_L("index_02_l"),
        INDEX_03_L("index_03_l"),
        MIDDLE_01_L("middle_01_l"),
        MIDDLE_02_L("middle_02_l"),
        MIDDLE_03_L("middle_03_l"),
        RING_01_L("ring_01_l"),
        RING_02_L("ring_02_l"),
        RING_03_L("ring_03_l"),
        PINKY_01_L("pinky_01_l"),
        PINKY_02_L("pinky_02_l"),
        PINKY_03_L("pinky_03_l"),
        THUMB_01_L("thumb_01_l"),
        THUMB_02_L("thumb_02_l"),
        INDEX_01_R("index_01_r"),
        INDEX_02_R("index_02_r"),
        INDEX_03_R("index_03_r"),
        MIDDLE_01_R("middle_01_r"),
        MIDDLE_02_R("middle_02_r"),
        MIDDLE_03_R("middle_03_r"),
        RING_01_R("ring_01_r"),
        RING_02_R("ring_02_r"),
        RING_03_R("ring_03_r"),
        PINKY_01_R("pinky_01_r"),
        PINKY_02_R("pinky_02_r"),
        PINKY_03_R("pinky_03_r"),
        THUMB_01_R("thumb_01_r"),
        THUMB_02_R("thumb_02_r");

        final String jointName;

        BoneSlot(String jointName) {
            this.jointName = jointName;
        }
    }

    // T-pose to natural arms-down angle (~71 degrees)
    public static final float ARM_DOWN_Z = 1.24f;

    private final Map<BoneSlot, Joint> joints = new EnumMap<>(BoneSlot.class);
    private final Map<BoneSlot, Quaternion> restLocalRots = new EnumMap<>(BoneSlot.class);
    private final Map<BoneSlot, Quaternion> restModelRots = new EnumMap<>(BoneSlot.class);
    private final Map<BoneSlot, Quaternion> invRestModelRots = new EnumMap<>(BoneSlot.class);
    private final Map<BoneSlot, Quaternion> currentCharRots = new EnumMap<>(BoneSlot.class);
    private final Map<BoneSlot, Quaternion> targetCharRots = new EnumMap<>(BoneSlot.class);

    private Vector3f pelvisRestLocalPos = Vector3f.ZERO;
    private float currentPelvisDrop = 0f;
    private float targetPelvisDrop = 0f;

    private AnimState currentState = AnimState.IDLE;
    private float phase = 0f;
    private float actionTimer = 0f;
    private boolean actionLocked = false;
    private boolean manualPoseMode = false;

    private final Quaternion scratchA = new Quaternion();
    private final Quaternion scratchB = new Quaternion();
    private final Vector3f scratchVec = new Vector3f();

    public CharacterAnimationController(SkinningControl skinningControl) {
        if (skinningControl == null) {
            return;
        }
        Armature armature = skinningControl.getArmature();
        if (armature == null) {
            return;
        }
        armature.update();
        for (BoneSlot slot : BoneSlot.values()) {
            Joint j = armature.getJoint(slot.jointName);
            if (j != null) {
                joints.put(slot, j);
                restLocalRots.put(slot, j.getLocalRotation().clone());
                Quaternion modelRot = j.getModelTransform().getRotation().clone();
                restModelRots.put(slot, modelRot);
                invRestModelRots.put(slot, modelRot.inverse());
                currentCharRots.put(slot, new Quaternion());
                targetCharRots.put(slot, new Quaternion());
                if (slot == BoneSlot.PELVIS) {
                    pelvisRestLocalPos = j.getLocalTranslation().clone();
                }
            }
        }
    }

    public void triggerTimedAction(AnimState state, float durationSeconds) {
        this.currentState = state;
        this.actionTimer = durationSeconds;
        this.actionLocked = true;
        this.phase = 0f;
    }

    public void setLocomotionState(AnimState state) {
        if (actionLocked) {
            return;
        }
        if (this.currentState != state) {
            this.currentState = state;
        }
    }

    public void setPhaseOffset(float phaseOffset) {
        this.phase = phaseOffset;
    }

    public AnimState getCurrentState() {
        return currentState;
    }

    public boolean isActionLocked() {
        return actionLocked;
    }

    public void setManualPoseMode(boolean manualPoseMode) {
        this.manualPoseMode = manualPoseMode;
        if (manualPoseMode) {
            this.actionLocked = false;
        }
    }

    public void clearManualTargets() {
        resetTargets();
    }

    public void setBoneCharEuler(BoneSlot slot, float rx, float ry, float rz) {
        setCharEuler(slot, rx, ry, rz);
    }

    public void setBoneArmPose(BoneSlot slot, float swingX, float twistY, float abductZ) {
        setArmPose(slot, slot == BoneSlot.UPPERARM_L, swingX, twistY, abductZ);
    }

    public void setPelvisDrop(float drop) {
        this.targetPelvisDrop = drop;
    }

    /**
     * Curls all fingers and thumb of the specified hand (0 = relaxed open, 1 = tight fist/barbell grip).
     */
    public void setFingerCurl(boolean left, float curl) {
        float c = FastMath.clamp(curl, 0f, 1f);
        float dir = left ? -1f : 1f;
        float k1 = dir * 1.15f * c;
        float k2 = dir * 1.25f * c;
        float k3 = dir * 0.95f * c;

        if (left) {
            setCharEuler(BoneSlot.INDEX_01_L, 0f, 0f, k1);
            setCharEuler(BoneSlot.INDEX_02_L, 0f, 0f, k2);
            setCharEuler(BoneSlot.INDEX_03_L, 0f, 0f, k3);
            setCharEuler(BoneSlot.MIDDLE_01_L, 0f, 0f, k1);
            setCharEuler(BoneSlot.MIDDLE_02_L, 0f, 0f, k2);
            setCharEuler(BoneSlot.MIDDLE_03_L, 0f, 0f, k3);
            setCharEuler(BoneSlot.RING_01_L, 0f, 0f, k1);
            setCharEuler(BoneSlot.RING_02_L, 0f, 0f, k2);
            setCharEuler(BoneSlot.RING_03_L, 0f, 0f, k3);
            setCharEuler(BoneSlot.PINKY_01_L, 0f, 0f, k1);
            setCharEuler(BoneSlot.PINKY_02_L, 0f, 0f, k2);
            setCharEuler(BoneSlot.PINKY_03_L, 0f, 0f, k3);
            setCharEuler(BoneSlot.THUMB_01_L, 0.55f * c, 0.45f * c, -0.45f * c);
            setCharEuler(BoneSlot.THUMB_02_L, 0.65f * c, 0f, 0f);
        } else {
            setCharEuler(BoneSlot.INDEX_01_R, 0f, 0f, k1);
            setCharEuler(BoneSlot.INDEX_02_R, 0f, 0f, k2);
            setCharEuler(BoneSlot.INDEX_03_R, 0f, 0f, k3);
            setCharEuler(BoneSlot.MIDDLE_01_R, 0f, 0f, k1);
            setCharEuler(BoneSlot.MIDDLE_02_R, 0f, 0f, k2);
            setCharEuler(BoneSlot.MIDDLE_03_R, 0f, 0f, k3);
            setCharEuler(BoneSlot.RING_01_R, 0f, 0f, k1);
            setCharEuler(BoneSlot.RING_02_R, 0f, 0f, k2);
            setCharEuler(BoneSlot.RING_03_R, 0f, 0f, k3);
            setCharEuler(BoneSlot.PINKY_01_R, 0f, 0f, k1);
            setCharEuler(BoneSlot.PINKY_02_R, 0f, 0f, k2);
            setCharEuler(BoneSlot.PINKY_03_R, 0f, 0f, k3);
            setCharEuler(BoneSlot.THUMB_01_R, 0.55f * c, -0.45f * c, 0.45f * c);
            setCharEuler(BoneSlot.THUMB_02_R, 0.65f * c, 0f, 0f);
        }
    }

    public void update(float tpf) {
        if (joints.isEmpty()) {
            return;
        }

        if (actionLocked) {
            actionTimer -= tpf;
            if (actionTimer <= 0f) {
                actionLocked = false;
                currentState = AnimState.IDLE;
            }
        }

        float speed = switch (currentState) {
            case IDLE, IDLE_ARMS_CROSSED, IDLE_READY -> 1.8f;
            case WALKING -> 7.2f;
            case RUNNING -> 11.2f;
            case SPRINTING -> 14.5f;
            case TURNING, STOP -> 6.0f;
            case PUNCHING, KICKING, HIT_REACTION -> 11.0f;
            case FLEXING, BLOCKING -> 3.5f;
            case BENCH_PRESS, SQUAT, DEADLIFT, BICEP_CURL, SHOULDER_PRESS -> 3.2f;
        };
        phase += tpf * speed;

        if (!manualPoseMode) {
            resetTargets();
            computeTargetPose();
        }

        // Smooth slerp blending prevents animation snapping
        float blend = Math.min(1f, 11.0f * tpf);
        currentPelvisDrop = FastMath.interpolateLinear(blend, currentPelvisDrop, targetPelvisDrop);

        for (Map.Entry<BoneSlot, Joint> entry : joints.entrySet()) {
            BoneSlot slot = entry.getKey();
            Joint joint = entry.getValue();
            Quaternion curChar = currentCharRots.get(slot);
            Quaternion tgtChar = targetCharRots.get(slot);
            curChar.slerp(tgtChar, blend);

            // Convert character-space rotation into joint-local delta: inv(R_model) * Q_char * R_model
            invRestModelRots.get(slot).mult(curChar, scratchA);
            scratchA.mult(restModelRots.get(slot), scratchB);
            joint.setLocalRotation(restLocalRots.get(slot).mult(scratchB, scratchA));

            if (slot == BoneSlot.PELVIS) {
                // Pelvis local Z is vertical in UE5-exported glTF
                scratchVec.set(pelvisRestLocalPos.x, pelvisRestLocalPos.y, pelvisRestLocalPos.z - currentPelvisDrop);
                joint.setLocalTranslation(scratchVec);
            }
        }
    }

    private void resetTargets() {
        targetPelvisDrop = 0f;
        for (Quaternion q : targetCharRots.values()) {
            q.loadIdentity();
        }
    }

    private void computeTargetPose() {
        float s = FastMath.sin(phase);
        float c = FastMath.cos(phase);

        switch (currentState) {
            case IDLE -> {
                // Natural relaxed standing posture with subtle breathing & weight shift
                setCharEuler(BoneSlot.PELVIS, 0f, 0f, s * 0.015f);
                setCharEuler(BoneSlot.SPINE_02, s * 0.025f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.05f, 0f, -ARM_DOWN_Z + s * 0.02f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.05f, 0f, ARM_DOWN_Z - s * 0.02f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.22f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.22f);
                setCharEuler(BoneSlot.HAND_L, -0.06f, 0f, -0.08f);
                setCharEuler(BoneSlot.HAND_R, -0.06f, 0f, 0.08f);
            }
            case IDLE_ARMS_CROSSED -> {
                setCharEuler(BoneSlot.SPINE_02, s * 0.02f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.35f, -0.45f, -ARM_DOWN_Z + 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.45f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.35f, 0.45f, ARM_DOWN_Z - 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.45f);
            }
            case IDLE_READY -> {
                targetPelvisDrop = 0.04f;
                setCharEuler(BoneSlot.SPINE_01, 0.08f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_L, -0.16f, 0f, 0.05f);
                setCharEuler(BoneSlot.CALF_L, 0.22f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, -0.16f, 0f, -0.05f);
                setCharEuler(BoneSlot.CALF_R, 0.22f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.45f, -0.15f, -ARM_DOWN_Z + 0.20f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.25f + s * 0.05f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.45f, 0.15f, ARM_DOWN_Z - 0.20f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.25f + s * 0.05f);
            }
            case WALKING -> applyHumanStride(0.42f, 0.40f, 0.62f, 0.36f, 0.04f, s, c);
            case RUNNING -> applyHumanStride(0.70f, 0.72f, 1.05f, 1.05f, 0.14f, s, c);
            case SPRINTING -> applyHumanStride(0.88f, 0.90f, 1.25f, 1.22f, 0.22f, s, c);
            case TURNING -> {
                setCharEuler(BoneSlot.SPINE_02, 0f, s * 0.16f, 0f);
                setCharEuler(BoneSlot.HEAD, 0f, s * 0.22f, 0f);
                setCharEuler(BoneSlot.CLAVICLE_L, 0f, s * 0.08f, 0f);
                setCharEuler(BoneSlot.CLAVICLE_R, 0f, s * 0.08f, 0f);
                setCharEuler(BoneSlot.THIGH_L, -s * 0.15f, 0f, 0f);
                setCharEuler(BoneSlot.CALF_L, Math.max(0f, s) * 0.25f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, s * 0.15f, 0f, 0f);
                setCharEuler(BoneSlot.CALF_R, Math.max(0f, -s) * 0.25f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.10f + s * 0.14f, 0f, -ARM_DOWN_Z + 0.08f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.10f - s * 0.14f, 0f, ARM_DOWN_Z - 0.08f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.28f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.28f);
            }
            case STOP -> {
                targetPelvisDrop = 0.04f;
                setCharEuler(BoneSlot.SPINE_01, -0.05f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_L, -0.14f, 0f, 0f);
                setCharEuler(BoneSlot.CALF_L, 0.20f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, 0.08f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, 0.10f, 0f, -ARM_DOWN_Z + 0.10f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.10f, 0f, ARM_DOWN_Z - 0.10f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.28f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.28f);
            }
            case FLEXING -> {
                // Double-biceps bodybuilding pose
                setCharEuler(BoneSlot.SPINE_02, -0.08f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.15f, 0f, 0.12f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.75f + s * 0.10f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.15f, 0f, -0.12f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.75f + s * 0.10f);
            }
            case PUNCHING -> {
                float jab = Math.max(0f, s);
                float cross = Math.max(0f, -s);
                setCharEuler(BoneSlot.SPINE_02, 0.08f, (cross - jab) * 0.25f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.75f - jab * 0.65f, -0.15f, -ARM_DOWN_Z + 0.25f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.65f - jab * 1.40f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.75f - cross * 0.65f, 0.15f, ARM_DOWN_Z - 0.25f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.65f - cross * 1.40f);
            }
            case KICKING -> {
                float kick = Math.max(0f, s);
                setCharEuler(BoneSlot.SPINE_02, -0.15f * kick, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.65f, 0f, -ARM_DOWN_Z + 0.30f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.45f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.65f, 0f, ARM_DOWN_Z - 0.30f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.45f);
                setCharEuler(BoneSlot.THIGH_R, -kick * 1.15f, 0f, 0f);
                setCharEuler(BoneSlot.CALF_R, kick * 0.35f, 0f, 0f);
            }
            case BLOCKING -> {
                setCharEuler(BoneSlot.SPINE_02, 0.12f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.85f, -0.25f, -ARM_DOWN_Z + 0.25f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.72f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.85f, 0.25f, ARM_DOWN_Z - 0.25f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.72f);
            }
            case HIT_REACTION -> {
                float recoil = Math.max(0f, s);
                setCharEuler(BoneSlot.SPINE_02, -0.32f * recoil, 0.15f * recoil, 0f);
                setCharEuler(BoneSlot.HEAD, -0.22f * recoil, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.25f, 0f, -ARM_DOWN_Z + 0.45f * recoil);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.55f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.25f, 0f, ARM_DOWN_Z - 0.45f * recoil);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.55f);
            }
            case SQUAT -> {
                float rep = (s + 1f) * 0.5f;
                targetPelvisDrop = rep * 0.36f;
                setCharEuler(BoneSlot.SPINE_01, rep * 0.22f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_L, -rep * 1.15f, 0f, 0.08f);
                setCharEuler(BoneSlot.CALF_L, rep * 1.35f, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_L, -rep * 0.20f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, -rep * 1.15f, 0f, -0.08f);
                setCharEuler(BoneSlot.CALF_R, rep * 1.35f, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_R, -rep * 0.20f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.05f, 0f, -ARM_DOWN_Z + 0.95f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.65f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.05f, 0f, ARM_DOWN_Z - 0.95f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.65f);
            }
            case DEADLIFT -> {
                float rep = (s + 1f) * 0.5f;
                targetPelvisDrop = rep * 0.22f;
                setCharEuler(BoneSlot.SPINE_01, rep * 0.58f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_L, -rep * 0.65f, 0f, 0f);
                setCharEuler(BoneSlot.CALF_L, rep * 0.68f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, -rep * 0.65f, 0f, 0f);
                setCharEuler(BoneSlot.CALF_R, rep * 0.68f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.25f, 0f, -ARM_DOWN_Z + 0.12f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.25f, 0f, ARM_DOWN_Z - 0.12f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.18f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.18f);
            }
            case BICEP_CURL -> {
                float rep = (s + 1f) * 0.5f;
                setArmPose(BoneSlot.UPPERARM_L, true, -0.08f, 0f, -ARM_DOWN_Z + 0.08f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.22f + rep * 1.78f);
                setCharEuler(BoneSlot.HAND_L, -0.15f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.08f, 0f, ARM_DOWN_Z - 0.08f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.22f + rep * 1.78f);
                setCharEuler(BoneSlot.HAND_R, -0.15f, 0f, 0f);
            }
            case SHOULDER_PRESS, BENCH_PRESS -> {
                float rep = (s + 1f) * 0.5f;
                setArmPose(BoneSlot.UPPERARM_L, true, -0.45f - rep * 0.90f, 0f, -0.25f + rep * 0.15f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.55f - rep * 1.32f);
                setCharEuler(BoneSlot.HAND_L, -0.10f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.45f - rep * 0.90f, 0f, 0.25f - rep * 0.15f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.55f - rep * 1.32f);
                setCharEuler(BoneSlot.HAND_R, -0.10f, 0f, 0f);
            }
        }
    }

    private void applyHumanStride(float legAmp, float armAmp, float kneeBendAmp, float elbowBendBase,
                                  float forwardLean, float s, float c) {
        targetPelvisDrop = Math.abs(c) * 0.035f;
        setCharEuler(BoneSlot.PELVIS, 0f, s * 0.04f, s * 0.025f);
        setCharEuler(BoneSlot.SPINE_01, forwardLean, -s * 0.06f, 0f);
        setCharEuler(BoneSlot.CLAVICLE_L, 0f, -s * 0.08f, 0f);
        setCharEuler(BoneSlot.CLAVICLE_R, 0f, -s * 0.08f, 0f);

        // Opposite arm and leg swing together: Left leg forward (-rx) <-> Right arm forward (-rx)
        setCharEuler(BoneSlot.THIGH_L, -s * legAmp, 0f, 0f);
        setCharEuler(BoneSlot.CALF_L, Math.max(0f, c) * kneeBendAmp + 0.08f, 0f, 0f);
        setCharEuler(BoneSlot.FOOT_L, Math.max(0f, s) * 0.18f, 0f, 0f);

        setCharEuler(BoneSlot.THIGH_R, s * legAmp, 0f, 0f);
        setCharEuler(BoneSlot.CALF_R, Math.max(0f, -c) * kneeBendAmp + 0.08f, 0f, 0f);
        setCharEuler(BoneSlot.FOOT_R, Math.max(0f, -s) * 0.18f, 0f, 0f);

        setArmPose(BoneSlot.UPPERARM_L, true, s * armAmp, 0f, -ARM_DOWN_Z + 0.08f);
        setElbowFlex(BoneSlot.LOWERARM_L, elbowBendBase + Math.max(0f, -s) * 0.42f);
        setCharEuler(BoneSlot.HAND_L, -0.08f + s * 0.10f, 0f, -0.06f);

        setArmPose(BoneSlot.UPPERARM_R, false, -s * armAmp, 0f, ARM_DOWN_Z - 0.08f);
        setElbowFlex(BoneSlot.LOWERARM_R, elbowBendBase + Math.max(0f, s) * 0.42f);
        setCharEuler(BoneSlot.HAND_R, -0.08f - s * 0.10f, 0f, 0.06f);
    }

    /**
     * Bends the elbow along the true anatomical hinge axis (Y in T-pose: -Y for Left, +Y for Right)
     * with safe joint limits [0.08 .. 2.20 rad] so elbows never lock straight or hyperextend.
     */
    public void setElbowFlex(BoneSlot slot, float flexRadians) {
        float clamped = FastMath.clamp(flexRadians, 0.08f, 2.20f);
        if (slot == BoneSlot.LOWERARM_L) {
            setCharEuler(slot, 0f, -clamped, 0f);
        } else if (slot == BoneSlot.LOWERARM_R) {
            setCharEuler(slot, 0f, clamped, 0f);
        }
    }

    /**
     * Applies arm abduction (Z) FIRST so the T-pose arm drops to the side,
     * then applies forward/back swing (X) and twist (Y) in character space.
     */
    private void setArmPose(BoneSlot slot, boolean isLeft, float swingX, float twistY, float abductZ) {
        Quaternion q = targetCharRots.get(slot);
        if (q == null) {
            return;
        }
        Quaternion qDrop = new Quaternion().fromAngles(0f, 0f, abductZ);
        Quaternion qSwing = new Quaternion().fromAngles(swingX, twistY, 0f);
        qSwing.mult(qDrop, q);
    }

    private void setCharEuler(BoneSlot slot, float rx, float ry, float rz) {
        Quaternion q = targetCharRots.get(slot);
        if (q != null) {
            q.fromAngles(rx, ry, rz);
        }
    }
}
