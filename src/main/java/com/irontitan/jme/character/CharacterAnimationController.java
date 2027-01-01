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
        SHOULDER_PRESS,
        // Phase 4 Living Gym Human Behaviour Animations
        TALKING,
        TALKING_EXCITED,
        SITTING_IDLE,
        SITTING_PHONE,
        SITTING_DRINKING,
        USING_PHONE,
        DRINKING,
        WAVING,
        COACHING,
        CYCLING,
        ROWING,
        LAT_PULLDOWN,
        CHEST_PRESS_SEATED,
        PEC_DECK,
        LEG_PRESS,
        LEG_EXTENSION,
        STRETCHING,
        // Phase 5 Outdoor Street Workout & Task Animations
        PULL_UP,
        DIPS,
        PUSH_UP,
        PLANK,
        BODYWEIGHT_SQUAT,
        WIPING_BENCH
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
    private float transitionTimer = 0f;
    private boolean actionLocked = false;
    private boolean manualPoseMode = false;
    private float manualBlendRate = 11.0f;
    private float headLookYawTarget = 0f;
    private float headLookPitchTarget = 0f;
    private float headLookYawCurrent = 0f;
    private float headLookPitchCurrent = 0f;
    private final Quaternion headLookScratch = new Quaternion();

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
        if (this.currentState != state) {
            this.transitionTimer = 0.22f;
        }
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
            this.transitionTimer = 0.26f;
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
        } else {
            this.manualBlendRate = 11.0f;
        }
    }

    /**
     * Adjusts slerp blend speed while in manualPoseMode (default 11.0f; higher values enable crisp strike/recoil poses).
     */
    public void setManualBlendRate(float blendRate) {
        this.manualBlendRate = Math.max(1.0f, blendRate);
    }

    /**
     * Smoothly layers a subtle natural head glance (yaw/pitch in radians) onto any non-manual pose.
     */
    public void setHeadLookTarget(float yawRadians, float pitchRadians) {
        this.headLookYawTarget = FastMath.clamp(yawRadians, -0.75f, 0.75f);
        this.headLookPitchTarget = FastMath.clamp(pitchRadians, -0.35f, 0.35f);
    }

    public void clearHeadLookTarget() {
        this.headLookYawTarget = 0f;
        this.headLookPitchTarget = 0f;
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

    /**
     * Composes arm drop (Z), axial pronation/supination twist (Y around hanging arm),
     * and sagittal forward/back swing (X) in exact anatomical order: qSwing * qTwist * qDrop.
     * Prevents Euler Y-Z-X cross-coupling from splaying arms sideways during forward torso hinges.
     */
    public void setBoneArmPosePronated(BoneSlot slot, float swingX, float twistY, float abductZ) {
        Quaternion q = targetCharRots.get(slot);
        if (q == null) {
            return;
        }
        Quaternion qDrop = new Quaternion().fromAngleAxis(abductZ, Vector3f.UNIT_Z);
        Quaternion qTwist = new Quaternion().fromAngleAxis(twistY, Vector3f.UNIT_Y);
        Quaternion qSwing = new Quaternion().fromAngleAxis(swingX, Vector3f.UNIT_X);
        qTwist.mult(qDrop, scratchA);
        qSwing.mult(scratchA, q);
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
            case SITTING_IDLE, SITTING_PHONE, USING_PHONE -> 1.5f;
            case DRINKING, SITTING_DRINKING -> 1.9f;
            case TALKING -> 2.8f;
            case TALKING_EXCITED, COACHING -> 3.6f;
            case WAVING -> 5.8f;
            case STRETCHING -> 2.0f;
            case WALKING -> 7.2f;
            case RUNNING -> 11.2f;
            case SPRINTING -> 14.5f;
            case CYCLING -> 7.6f;
            case ROWING -> 3.2f;
            case TURNING, STOP -> 6.0f;
            case PUNCHING, KICKING, HIT_REACTION -> 11.0f;
            case FLEXING, BLOCKING -> 3.5f;
            case BENCH_PRESS, SQUAT, DEADLIFT, BICEP_CURL, SHOULDER_PRESS,
                    LAT_PULLDOWN, CHEST_PRESS_SEATED, PEC_DECK, LEG_PRESS, LEG_EXTENSION,
                    PULL_UP, DIPS, PUSH_UP, BODYWEIGHT_SQUAT -> 3.0f;
            case PLANK -> 1.8f;
            case WIPING_BENCH -> 5.5f;
        };
        phase += tpf * speed;

        if (!manualPoseMode) {
            resetTargets();
            computeTargetPose();
        }

        // Smoothly layer subtle head glance onto non-manual animations
        float lookBlend = Math.min(1f, 6.5f * tpf);
        headLookYawCurrent = FastMath.interpolateLinear(lookBlend, headLookYawCurrent, manualPoseMode ? 0f : headLookYawTarget);
        headLookPitchCurrent = FastMath.interpolateLinear(lookBlend, headLookPitchCurrent, manualPoseMode ? 0f : headLookPitchTarget);
        if (!manualPoseMode && (Math.abs(headLookYawCurrent) > 0.004f || Math.abs(headLookPitchCurrent) > 0.004f)) {
            Quaternion headTarget = targetCharRots.get(BoneSlot.HEAD);
            if (headTarget != null) {
                headLookScratch.fromAngles(headLookPitchCurrent, headLookYawCurrent, 0f);
                headLookScratch.mult(headTarget, headTarget);
            }
        }

        // Framerate-independent exponential slerp blending with smooth state-transition easing (zero snapping!)
        if (transitionTimer > 0f) {
            transitionTimer = Math.max(0f, transitionTimer - tpf);
        }
        float rate;
        if (manualPoseMode) {
            rate = manualBlendRate;
        } else if (transitionTimer > 0f) {
            // Smooth gradual blend-in across state transitions (Idle <-> Walk <-> Exercise <-> Sit <-> Talk)
            float tNorm = transitionTimer / 0.26f;
            rate = FastMath.interpolateLinear(tNorm, 11.5f, 7.2f);
        } else {
            rate = 11.5f;
        }
        float blend = FastMath.clamp(1.0f - FastMath.exp(-rate * tpf), 0f, 1f);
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
                // Natural relaxed standing posture with subtle thoracic breathing, gentle weight shift & relaxed hands
                float breath = FastMath.sin(phase * 0.85f);
                setCharEuler(BoneSlot.PELVIS, 0f, s * 0.010f, s * 0.014f);
                setCharEuler(BoneSlot.SPINE_02, breath * 0.026f, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_03, breath * 0.014f, 0f, 0f);
                setCharEuler(BoneSlot.CLAVICLE_L, 0f, 0f, breath * 0.018f);
                setCharEuler(BoneSlot.CLAVICLE_R, 0f, 0f, -breath * 0.018f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.05f, 0f, -ARM_DOWN_Z + breath * 0.022f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.05f, 0f, ARM_DOWN_Z - breath * 0.022f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.24f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.24f);
                setCharEuler(BoneSlot.HAND_L, -0.06f, 0f, -0.08f);
                setCharEuler(BoneSlot.HAND_R, -0.06f, 0f, 0.08f);
                setFingerCurl(true, 0.14f);
                setFingerCurl(false, 0.14f);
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
                setArmPose(BoneSlot.UPPERARM_L, true, 0.16f, 0f, -ARM_DOWN_Z + 1.08f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.78f);
                setFingerCurl(true, 1.0f);
                setArmPose(BoneSlot.UPPERARM_R, false, 0.16f, 0f, ARM_DOWN_Z - 1.08f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.78f);
                setFingerCurl(false, 1.0f);
            }
            case DEADLIFT -> {
                // Biomechanically accurate conventional barbell deadlift cycle (synchronized with DeadliftController)
                float cycle = (phase % FastMath.TWO_PI) / FastMath.TWO_PI;
                if (cycle < 0f) cycle += 1f;
                float[] k = com.irontitan.jme.exercise.DeadliftController.evaluateDeadliftCycle(cycle);
                float kneeBend = 1f - k[0];
                float hipBend = 1f - k[1];
                float brace = k[2];

                float thighFlex = kneeBend * 1.38f + hipBend * 0.16f;
                float shinTiltFwd = kneeBend * 0.30f;
                float calfFlex = thighFlex + shinTiltFwd;
                targetPelvisDrop = 0.43f * (1f - FastMath.cos(thighFlex))
                        + 0.43f * (1f - FastMath.cos(shinTiltFwd));

                setCharEuler(BoneSlot.THIGH_L, -thighFlex, 0f, 0.065f);
                setCharEuler(BoneSlot.CALF_L, calfFlex, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_L, -shinTiltFwd, 0f, -0.025f);
                setCharEuler(BoneSlot.THIGH_R, -thighFlex, 0f, -0.065f);
                setCharEuler(BoneSlot.CALF_R, calfFlex, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_R, -shinTiltFwd, 0f, 0.025f);

                float sp1 = hipBend * 1.03f + kneeBend * 0.08f;
                float sp2 = hipBend * 0.18f - brace * 0.02f;
                float sp3 = hipBend * 0.05f - brace * 0.01f;
                float torsoPitch = sp1 + sp2 + sp3;
                setCharEuler(BoneSlot.SPINE_01, sp1, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_02, sp2, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_03, sp3, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, -torsoPitch * 0.58f, 0f, 0f);
                setCharEuler(BoneSlot.CLAVICLE_L, 0f, 0.04f, -hipBend * 0.22f);
                setCharEuler(BoneSlot.CLAVICLE_R, 0f, -0.04f, hipBend * 0.22f);

                float armSwing = -torsoPitch - 0.10f * hipBend - 0.13f * k[1];
                float armAbduct = 0.055f + 0.025f * hipBend;
                float pronate = 1.32f;
                setBoneArmPosePronated(BoneSlot.UPPERARM_L, armSwing, -pronate, -ARM_DOWN_Z + armAbduct);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.09f);
                setCharEuler(BoneSlot.HAND_L, -0.06f, 0f, -0.04f);
                setFingerCurl(true, 1.0f);
                setBoneArmPosePronated(BoneSlot.UPPERARM_R, armSwing, pronate, ARM_DOWN_Z - armAbduct);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.09f);
                setCharEuler(BoneSlot.HAND_R, -0.06f, 0f, 0.04f);
                setFingerCurl(false, 1.0f);
            }
            case BICEP_CURL -> {
                float rep = (s + 1f) * 0.5f;
                setArmPose(BoneSlot.UPPERARM_L, true, -0.06f, 0f, -ARM_DOWN_Z + 0.10f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.24f + rep * 1.78f);
                setCharEuler(BoneSlot.HAND_L, -0.12f, 0.28f * rep, 0f);
                setFingerCurl(true, 1.0f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.06f, 0f, ARM_DOWN_Z - 0.10f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.24f + rep * 1.78f);
                setCharEuler(BoneSlot.HAND_R, -0.12f, -0.28f * rep, 0f);
                setFingerCurl(false, 1.0f);
            }
            case SHOULDER_PRESS -> {
                // Overhead dumbbell/machine shoulder press: elbows out to sides, pressing cleanly UP
                float rep = (s + 1f) * 0.5f;
                setCharEuler(BoneSlot.SPINE_02, -0.04f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.18f, -0.25f, 0.05f + rep * 1.02f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.65f - rep * 1.38f);
                setCharEuler(BoneSlot.HAND_L, -0.10f, 0f, 0f);
                setFingerCurl(true, 1.0f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.18f, 0.25f, -0.05f - rep * 1.02f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.65f - rep * 1.38f);
                setCharEuler(BoneSlot.HAND_R, -0.10f, 0f, 0f);
                setFingerCurl(false, 1.0f);
            }
            case BENCH_PRESS -> {
                float rep = (s + 1f) * 0.5f;
                setArmPose(BoneSlot.UPPERARM_L, true, -0.45f - rep * 0.90f, 0f, -0.25f + rep * 0.15f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.55f - rep * 1.32f);
                setCharEuler(BoneSlot.HAND_L, -0.10f, 0f, 0f);
                setFingerCurl(true, 1.0f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.45f - rep * 0.90f, 0f, 0.25f - rep * 0.15f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.55f - rep * 1.32f);
                setCharEuler(BoneSlot.HAND_R, -0.10f, 0f, 0f);
                setFingerCurl(false, 1.0f);
            }
            case TALKING -> {
                float gest = FastMath.sin(phase * 0.85f);
                float nod = FastMath.sin(phase * 1.15f) * 0.06f;
                setCharEuler(BoneSlot.PELVIS, 0f, s * 0.02f, s * 0.015f);
                setCharEuler(BoneSlot.SPINE_02, 0.03f + s * 0.02f, gest * 0.05f, 0f);
                setCharEuler(BoneSlot.HEAD, nod, c * 0.07f, 0f);
                // Natural conversational alternating hand gestures
                float rightRaise = Math.max(0f, gest);
                float leftRaise = Math.max(0f, -gest);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.12f - leftRaise * 0.36f, -0.08f, -ARM_DOWN_Z + 0.10f + leftRaise * 0.16f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.42f + leftRaise * 0.92f);
                setCharEuler(BoneSlot.HAND_L, -0.10f, 0.12f * leftRaise, 0f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.16f - rightRaise * 0.40f, 0.08f, ARM_DOWN_Z - 0.10f - rightRaise * 0.18f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.50f + rightRaise * 0.95f);
                setCharEuler(BoneSlot.HAND_R, -0.10f, -0.12f * rightRaise, 0f);
                setFingerCurl(true, 0.16f);
                setFingerCurl(false, 0.16f);
            }
            case TALKING_EXCITED -> {
                float g1 = FastMath.sin(phase);
                float g2 = FastMath.cos(phase * 0.7f);
                setCharEuler(BoneSlot.SPINE_02, 0.05f + g1 * 0.03f, g2 * 0.09f, 0f);
                setCharEuler(BoneSlot.HEAD, g1 * 0.08f, g2 * 0.11f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.35f - Math.abs(g1) * 0.25f, -0.12f, -ARM_DOWN_Z + 0.24f + Math.max(0f, g2) * 0.18f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.05f + g1 * 0.35f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.38f - Math.abs(g2) * 0.28f, 0.12f, ARM_DOWN_Z - 0.24f - Math.max(0f, -g2) * 0.18f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.12f - g1 * 0.35f);
                setFingerCurl(true, 0.12f);
                setFingerCurl(false, 0.12f);
            }
            case WAVING -> {
                float wave = FastMath.sin(phase * 1.4f);
                setCharEuler(BoneSlot.SPINE_02, -0.02f, 0.04f, -0.03f);
                setCharEuler(BoneSlot.HEAD, -0.04f, 0.05f, -0.04f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.06f, 0f, -ARM_DOWN_Z + 0.08f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.26f);
                // Right arm lifted cheerfully to shoulder/head height with side-to-side hand wave
                setArmPose(BoneSlot.UPPERARM_R, false, -0.35f, 0.18f, -0.35f + wave * 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.45f + wave * 0.22f);
                setCharEuler(BoneSlot.HAND_R, -0.08f, 0f, wave * 0.25f);
                setFingerCurl(false, 0.05f);
            }
            case COACHING -> {
                float p1 = FastMath.sin(phase * 0.75f);
                setCharEuler(BoneSlot.SPINE_02, 0.04f, p1 * 0.06f, 0f);
                setCharEuler(BoneSlot.HEAD, 0.04f + s * 0.05f, p1 * 0.09f, 0f);
                // Left arm holding coaching tablet/clipboard at waist-chest; right arm gesturing / pointing form cues
                setArmPose(BoneSlot.UPPERARM_L, true, -0.36f, -0.22f, -ARM_DOWN_Z + 0.18f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.42f);
                setFingerCurl(true, 0.65f);
                float point = (p1 + 1f) * 0.5f;
                setArmPose(BoneSlot.UPPERARM_R, false, -0.28f - point * 0.55f, 0.10f, ARM_DOWN_Z - 0.18f - point * 0.16f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.25f - point * 0.58f);
                setFingerCurl(false, 0.22f);
            }
            case USING_PHONE -> {
                float scroll = FastMath.sin(phase * 2.2f) * 0.04f;
                setCharEuler(BoneSlot.SPINE_02, 0.08f, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, 0.36f + s * 0.025f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.10f, 0f, -ARM_DOWN_Z + 0.08f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.34f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.56f, 0.32f, ARM_DOWN_Z - 0.18f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.56f + scroll);
                setCharEuler(BoneSlot.HAND_R, -0.22f, -0.20f, 0f);
                setFingerCurl(false, 0.72f);
            }
            case DRINKING -> {
                // Rhythmic sip cycle: raise bottle to mouth, sip, lower smoothly
                float sip = FastMath.clamp(FastMath.sin(phase * 0.75f) * 1.4f, 0f, 1f);
                setCharEuler(BoneSlot.SPINE_02, -0.05f * sip, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, -0.22f * sip, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.06f, 0f, -ARM_DOWN_Z + 0.08f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.26f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.24f - sip * 0.85f, 0.25f * sip, ARM_DOWN_Z - 0.14f - sip * 0.12f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.92f + sip * 1.05f);
                setCharEuler(BoneSlot.HAND_R, -0.28f * sip, 0f, 0f);
                setFingerCurl(false, 0.85f);
            }
            case SITTING_IDLE -> {
                applySeatedLowerBody(0f);
                setCharEuler(BoneSlot.SPINE_01, 0.04f, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_02, s * 0.025f, c * 0.03f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.26f, -0.08f, -ARM_DOWN_Z + 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.08f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.26f, 0.08f, ARM_DOWN_Z - 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.08f);
                setFingerCurl(true, 0.15f);
                setFingerCurl(false, 0.15f);
            }
            case SITTING_PHONE -> {
                applySeatedLowerBody(0f);
                float scroll = FastMath.sin(phase * 2.0f) * 0.035f;
                setCharEuler(BoneSlot.SPINE_01, 0.10f, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_02, 0.08f, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, 0.34f + s * 0.02f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.40f, -0.18f, -ARM_DOWN_Z + 0.16f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.38f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.58f, 0.28f, ARM_DOWN_Z - 0.18f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.62f + scroll);
                setFingerCurl(false, 0.72f);
            }
            case SITTING_DRINKING -> {
                applySeatedLowerBody(0f);
                float sip = FastMath.clamp(FastMath.sin(phase * 0.72f) * 1.4f, 0f, 1f);
                setCharEuler(BoneSlot.SPINE_01, 0.04f - 0.04f * sip, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, -0.20f * sip, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.28f, -0.06f, -ARM_DOWN_Z + 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.10f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.30f - sip * 0.82f, 0.24f * sip, ARM_DOWN_Z - 0.16f - sip * 0.10f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.05f + sip * 0.96f);
                setFingerCurl(false, 0.85f);
            }
            case CYCLING -> {
                // Seated athletic forward lean gripping handlebars + smooth circular pedaling
                targetPelvisDrop = 0.08f;
                setCharEuler(BoneSlot.SPINE_01, 0.34f, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_02, 0.14f, 0f, s * 0.025f);
                setCharEuler(BoneSlot.HEAD, -0.22f, 0f, 0f);
                float pedL = -0.82f - s * 0.44f;
                float kneeL = 1.05f + c * 0.46f;
                float pedR = -0.82f + s * 0.44f;
                float kneeR = 1.05f - c * 0.46f;
                setCharEuler(BoneSlot.THIGH_L, pedL, 0f, 0.06f);
                setCharEuler(BoneSlot.CALF_L, kneeL, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_L, -0.18f + s * 0.12f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, pedR, 0f, -0.06f);
                setCharEuler(BoneSlot.CALF_R, kneeR, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_R, -0.18f - s * 0.12f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.92f, 0f, -ARM_DOWN_Z + 0.16f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.42f);
                setFingerCurl(true, 0.90f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.92f, 0f, ARM_DOWN_Z - 0.16f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.42f);
                setFingerCurl(false, 0.90f);
            }
            case ROWING -> {
                // Seated cable row / rowing ergometer pull cycle
                float pull = (s + 1f) * 0.5f;
                applySeatedLowerBody(0.28f - pull * 0.22f);
                setCharEuler(BoneSlot.SPINE_01, 0.26f - pull * 0.36f, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_02, 0.10f - pull * 0.16f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -1.18f + pull * 1.38f, 0f, -ARM_DOWN_Z + 0.14f + pull * 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.22f + pull * 1.56f);
                setFingerCurl(true, 0.92f);
                setArmPose(BoneSlot.UPPERARM_R, false, -1.18f + pull * 1.38f, 0f, ARM_DOWN_Z - 0.14f - pull * 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.22f + pull * 1.56f);
                setFingerCurl(false, 0.92f);
            }
            case LAT_PULLDOWN -> {
                float pull = (s + 1f) * 0.5f;
                applySeatedLowerBody(0f);
                setCharEuler(BoneSlot.SPINE_02, -0.06f - pull * 0.08f, 0f, 0f);
                // Arms reach overhead (abducted wide) and pull down cleanly to shoulder level
                setArmPose(BoneSlot.UPPERARM_L, true, -0.18f, 0f, 0.92f - pull * 1.35f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.32f + pull * 1.48f);
                setFingerCurl(true, 0.95f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.18f, 0f, -0.92f + pull * 1.35f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.32f + pull * 1.48f);
                setFingerCurl(false, 0.95f);
            }
            case CHEST_PRESS_SEATED -> {
                float press = (s + 1f) * 0.5f;
                applySeatedLowerBody(0f);
                setCharEuler(BoneSlot.SPINE_02, -0.04f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.30f - press * 1.05f, 0f, -ARM_DOWN_Z + 0.85f - press * 0.52f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.62f - press * 1.32f);
                setFingerCurl(true, 0.92f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.30f - press * 1.05f, 0f, ARM_DOWN_Z - 0.85f + press * 0.52f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.62f - press * 1.32f);
                setFingerCurl(false, 0.92f);
            }
            case PEC_DECK -> {
                float squeeze = (s + 1f) * 0.5f;
                applySeatedLowerBody(0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.25f - squeeze * 1.05f, -0.25f * squeeze, -0.15f - squeeze * 0.65f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.35f - squeeze * 0.25f);
                setFingerCurl(true, 0.88f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.25f - squeeze * 1.05f, 0.25f * squeeze, 0.15f + squeeze * 0.65f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.35f - squeeze * 0.25f);
                setFingerCurl(false, 0.88f);
            }
            case LEG_PRESS -> {
                // Reclined torso pushing legs smoothly up and down on 45° sled
                float push = (s + 1f) * 0.5f;
                targetPelvisDrop = 0.44f;
                setCharEuler(BoneSlot.SPINE_01, -0.45f, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_02, -0.12f, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, 0.32f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_L, -1.85f + push * 0.65f, 0f, 0.08f);
                setCharEuler(BoneSlot.CALF_L, 1.72f - push * 1.28f, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_L, -0.35f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, -1.85f + push * 0.65f, 0f, -0.08f);
                setCharEuler(BoneSlot.CALF_R, 1.72f - push * 1.28f, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_R, -0.35f, 0f, 0f);
                // Gripping side safety handles
                setArmPose(BoneSlot.UPPERARM_L, true, -0.20f, 0f, -ARM_DOWN_Z + 0.22f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.85f);
                setFingerCurl(true, 0.90f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.20f, 0f, ARM_DOWN_Z - 0.22f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.85f);
                setFingerCurl(false, 0.90f);
            }
            case LEG_EXTENSION -> {
                float ext = (s + 1f) * 0.5f;
                targetPelvisDrop = 0.44f;
                setCharEuler(BoneSlot.SPINE_01, -0.12f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_L, -1.48f, 0f, 0.06f);
                setCharEuler(BoneSlot.CALF_L, 1.52f - ext * 1.32f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, -1.48f, 0f, -0.06f);
                setCharEuler(BoneSlot.CALF_R, 1.52f - ext * 1.32f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.12f, 0f, -ARM_DOWN_Z + 0.16f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.55f);
                setFingerCurl(true, 0.85f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.12f, 0f, ARM_DOWN_Z - 0.16f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.55f);
                setFingerCurl(false, 0.85f);
            }
            case STRETCHING -> {
                float stretch = FastMath.sin(phase * 0.65f);
                setCharEuler(BoneSlot.SPINE_02, -0.04f, stretch * 0.18f, stretch * 0.10f);
                setCharEuler(BoneSlot.HEAD, 0f, -stretch * 0.10f, stretch * 0.08f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.25f, 0f, 0.35f + stretch * 0.18f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.15f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.25f, 0f, -0.35f + stretch * 0.18f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.15f);
            }
            case PULL_UP -> {
                float pull = (s + 1f) * 0.5f;
                setCharEuler(BoneSlot.THIGH_L, -0.22f, 0f, 0.05f);
                setCharEuler(BoneSlot.CALF_L, 0.72f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, -0.22f, 0f, -0.05f);
                setCharEuler(BoneSlot.CALF_R, 0.72f, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_02, -0.10f * pull, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, -0.14f + 0.08f * pull, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.10f - 0.10f * pull, 0f, 1.18f - pull * 0.88f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.14f + pull * 1.45f);
                setFingerCurl(true, 1.0f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.10f - 0.10f * pull, 0f, -1.18f + pull * 0.88f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.14f + pull * 1.45f);
                setFingerCurl(false, 1.0f);
            }
            case DIPS -> {
                float depth = (s + 1f) * 0.5f;
                setCharEuler(BoneSlot.THIGH_L, 0.10f, 0f, 0.04f);
                setCharEuler(BoneSlot.CALF_L, 1.15f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, 0.10f, 0f, -0.04f);
                setCharEuler(BoneSlot.CALF_R, 1.15f, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_01, 0.12f + 0.18f * depth, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.04f + depth * 0.95f, 0f, -ARM_DOWN_Z + 0.10f + depth * 0.12f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.12f + depth * 1.62f);
                setFingerCurl(true, 1.0f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.04f + depth * 0.95f, 0f, ARM_DOWN_Z - 0.10f - depth * 0.12f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.12f + depth * 1.62f);
                setFingerCurl(false, 1.0f);
            }
            case PUSH_UP -> {
                float lower = (s + 1f) * 0.5f;
                setCharEuler(BoneSlot.FOOT_L, 0.95f, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_R, 0.95f, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, -0.35f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -1.42f + lower * 0.64f, 0f, -ARM_DOWN_Z + 0.18f + lower * 0.56f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.14f + lower * 1.48f);
                setFingerCurl(true, 0.75f);
                setArmPose(BoneSlot.UPPERARM_R, false, -1.42f + lower * 0.64f, 0f, ARM_DOWN_Z - 0.18f - lower * 0.56f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.14f + lower * 1.48f);
                setFingerCurl(false, 0.75f);
            }
            case PLANK -> {
                setCharEuler(BoneSlot.FOOT_L, 0.95f, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_R, 0.95f, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_02, s * 0.018f, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, -0.25f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -1.46f, -0.15f, -ARM_DOWN_Z + 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.55f);
                setFingerCurl(true, 0.65f);
                setArmPose(BoneSlot.UPPERARM_R, false, -1.46f, 0.15f, ARM_DOWN_Z - 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.55f);
                setFingerCurl(false, 0.65f);
            }
            case BODYWEIGHT_SQUAT -> {
                float depth = (s + 1f) * 0.5f;
                float thighFlex = depth * 1.42f;
                float shinFwd = depth * 0.34f;
                targetPelvisDrop = 0.43f * (1f - FastMath.cos(thighFlex)) + 0.43f * (1f - FastMath.cos(shinFwd));
                setCharEuler(BoneSlot.SPINE_01, depth * 0.34f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_L, -thighFlex, 0f, 0.11f);
                setCharEuler(BoneSlot.CALF_L, thighFlex + shinFwd, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_L, -shinFwd, 0f, -0.04f);
                setCharEuler(BoneSlot.THIGH_R, -thighFlex, 0f, -0.11f);
                setCharEuler(BoneSlot.CALF_R, thighFlex + shinFwd, 0f, 0f);
                setCharEuler(BoneSlot.FOOT_R, -shinFwd, 0f, 0.04f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.10f - depth * 1.38f, 0f, -ARM_DOWN_Z + 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.18f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.10f - depth * 1.38f, 0f, ARM_DOWN_Z - 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.18f);
            }
            case WIPING_BENCH -> {
                setCharEuler(BoneSlot.SPINE_01, 0.32f, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, 0.25f, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.25f, 0f, -ARM_DOWN_Z + 0.12f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.45f);
                setArmPose(BoneSlot.UPPERARM_R, false, -0.82f + s * 0.16f, 0.15f + c * 0.28f, ARM_DOWN_Z - 0.24f);
                setElbowFlex(BoneSlot.LOWERARM_R, 0.72f + s * 0.25f);
                setFingerCurl(false, 0.85f);
            }
        }
    }

    private void applySeatedLowerBody(float extraHipFlex) {
        targetPelvisDrop = 0.44f;
        setCharEuler(BoneSlot.THIGH_L, -1.48f - extraHipFlex, 0f, 0.07f);
        setCharEuler(BoneSlot.CALF_L, 1.48f + extraHipFlex * 0.65f, 0f, 0f);
        setCharEuler(BoneSlot.FOOT_L, 0.04f, 0f, 0f);
        setCharEuler(BoneSlot.THIGH_R, -1.48f - extraHipFlex, 0f, -0.07f);
        setCharEuler(BoneSlot.CALF_R, 1.48f + extraHipFlex * 0.65f, 0f, 0f);
        setCharEuler(BoneSlot.FOOT_R, 0.04f, 0f, 0f);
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
