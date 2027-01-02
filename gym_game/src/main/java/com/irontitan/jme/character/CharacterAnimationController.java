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
    private final Map<BoneSlot, Vector3f> restModelPos = new EnumMap<>(BoneSlot.class);
    private final Map<BoneSlot, Quaternion> currentCharRots = new EnumMap<>(BoneSlot.class);
    private final Map<BoneSlot, Quaternion> targetCharRots = new EnumMap<>(BoneSlot.class);

    private float upperArmLenL = 0.251f;
    private float lowerArmLenL = 0.244f;
    private float palmLenL = 0.115f;
    private float upperArmLenR = 0.251f;
    private float lowerArmLenR = 0.244f;
    private float palmLenR = 0.115f;

    private Vector3f pelvisRestLocalPos = Vector3f.ZERO;
    private float currentPelvisDrop = 0f;
    private float targetPelvisDrop = 0f;

    private boolean holdDrinkRightHand = false;
    private boolean holdDiaryLeftHand = false;
    private boolean standingDrinkActive = false;
    private float standingDrinkTimer = 0f;
    private float standingDrinkDuration = 2.4f;

    private AnimState currentState = AnimState.IDLE;
    private float phase = 0f;
    private float actionTimer = 0f;
    private float transitionTimer = 0f;
    private boolean actionLocked = false;
    private boolean manualPoseMode = false;
    private float manualBlendRate = 11.0f;

    // Phase 8 Continuous Biomechanical Locomotion Blend Tree (PlayerController ground-coupled kinematics)
    private boolean continuousLocoActive = false;
    private float locoActualSpeed = 0f;
    private float locoWalkSpeed = 3.8f;
    private float locoRunSpeed = 6.08f;
    private float locoStridePhase = 0f;
    private float locoTurnRate = 0f;
    private float locoAccelTilt = 0f;
    private boolean locoDashing = false;
    private float idleClock = 0f;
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
                restModelPos.put(slot, j.getModelTransform().getTranslation().clone());
                currentCharRots.put(slot, new Quaternion());
                targetCharRots.put(slot, new Quaternion());
                if (slot == BoneSlot.PELVIS) {
                    pelvisRestLocalPos = j.getLocalTranslation().clone();
                }
            }
        }
        upperArmLenL = safeDist(BoneSlot.UPPERARM_L, BoneSlot.LOWERARM_L, 0.251f);
        lowerArmLenL = safeDist(BoneSlot.LOWERARM_L, BoneSlot.HAND_L, 0.244f);
        palmLenL = safeDist(BoneSlot.HAND_L, BoneSlot.MIDDLE_01_L, 0.115f);
        upperArmLenR = safeDist(BoneSlot.UPPERARM_R, BoneSlot.LOWERARM_R, 0.251f);
        lowerArmLenR = safeDist(BoneSlot.LOWERARM_R, BoneSlot.HAND_R, 0.244f);
        palmLenR = safeDist(BoneSlot.HAND_R, BoneSlot.MIDDLE_01_R, 0.115f);
    }

    private float safeDist(BoneSlot a, BoneSlot b, float fallback) {
        Vector3f pa = restModelPos.get(a);
        Vector3f pb = restModelPos.get(b);
        if (pa == null || pb == null) {
            return fallback;
        }
        float d = pa.distance(pb);
        return d > 1e-3f ? d : fallback;
    }

    public float getPalmLength(boolean left) {
        return left ? palmLenL : palmLenR;
    }

    public void setRightHandHoldDrink(boolean holding) {
        this.holdDrinkRightHand = holding;
    }

    public void setLeftHandHoldDiary(boolean holding) {
        this.holdDiaryLeftHand = holding;
    }

    public void startStandingDrinkSequence(float durationSeconds) {
        this.standingDrinkActive = true;
        this.standingDrinkTimer = 0f;
        this.standingDrinkDuration = Math.max(1.2f, durationSeconds);
    }

    public boolean isStandingDrinkActive() {
        return standingDrinkActive;
    }

    public void stopStandingDrinkSequence() {
        this.standingDrinkActive = false;
        this.standingDrinkTimer = 0f;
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
     * Drives the continuous Idle <-> Walk <-> Athletic Run biomechanical blend tree from real
     * floor-displacement velocity and turn angular rate (eliminates foot sliding & state snaps).
     */
    public void setContinuousLocomotion(float actualSpeed,
                                        float walkSpeed,
                                        float runSpeed,
                                        float stridePhase,
                                        float turnRateRadPerSec,
                                        float accelTilt,
                                        boolean dashing) {
        this.continuousLocoActive = true;
        this.locoActualSpeed = Math.max(0f, actualSpeed);
        this.locoWalkSpeed = Math.max(0.5f, walkSpeed);
        this.locoRunSpeed = Math.max(walkSpeed + 0.5f, runSpeed);
        this.locoStridePhase = stridePhase;
        this.locoTurnRate = turnRateRadPerSec;
        this.locoAccelTilt = accelTilt;
        this.locoDashing = dashing;
    }

    public void clearContinuousLocomotion() {
        this.continuousLocoActive = false;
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
        setGripPose(left, curl, curl);
    }

    /**
     * Independently controls finger curl and opposing thumb wrap so hands conform cleanly to
     * bars (tight ~0.92), shaker bottles (wide cylinder ~0.64), or diaries (gentle palm support ~0.46).
     */
    public void setGripPose(boolean left, float fingerCurl, float thumbCurl) {
        float c = FastMath.clamp(fingerCurl, 0f, 1f);
        float tc = FastMath.clamp(thumbCurl, 0f, 1f);
        float dir = left ? -1f : 1f;
        float k1 = dir * 1.12f * c;
        float k2 = dir * 1.24f * c;
        float k3 = dir * 0.92f * c;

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
            setCharEuler(BoneSlot.THUMB_01_L, -0.35f * tc, 0.75f * tc, 0.20f * tc);
            setCharEuler(BoneSlot.THUMB_02_L, 0f, 0.75f * tc, 0f);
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
            setCharEuler(BoneSlot.THUMB_01_R, -0.35f * tc, -0.75f * tc, -0.20f * tc);
            setCharEuler(BoneSlot.THUMB_02_R, 0f, -0.75f * tc, 0f);
        }
    }

    /**
     * Flat palm & proximal finger support underneath a diary/notebook with fingertips gently
     * hooking up around the outer edge and thumb resting lightly along the margin (zero paper piercing!).
     */
    public void setDiaryGripPose(boolean left) {
        float dir = left ? -1f : 1f;
        float k1 = dir * 0.04f; // Proximal phalanges stay flat under the back cover
        float k2 = dir * 0.36f; // Middle joints curve gently at outer edge
        float k3 = dir * 0.58f; // Fingertips hook cleanly around outer diary edge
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
            setCharEuler(BoneSlot.THUMB_01_L, -0.18f, 0.34f, 0.08f);
            setCharEuler(BoneSlot.THUMB_02_L, 0f, 0.24f, 0f);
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
            setCharEuler(BoneSlot.THUMB_01_R, -0.18f, -0.34f, -0.08f);
            setCharEuler(BoneSlot.THUMB_02_R, 0f, -0.24f, 0f);
        }
    }

    /**
     * Evaluates the ACTUAL currently slerped character-space position of any upper-body/arm joint
     * (including lowerarm_l/r and hand_l/r) for zero-lag cloth/prop anchoring on the rendered frame.
     */
    public void evaluateUpperBodyCurrent(BoneSlot targetSlot, Vector3f posOut) {
        Vector3f pelvisRest = restModelPos.get(BoneSlot.PELVIS);
        if (pelvisRest == null) {
            posOut.set(Vector3f.ZERO);
            return;
        }
        Vector3f curPos = pelvisRest.clone();
        curPos.y -= currentPelvisDrop;
        Quaternion curDelta = currentCharRots.get(BoneSlot.PELVIS).clone();

        BoneSlot[] chain = switch (targetSlot) {
            case HEAD -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.HEAD};
            case UPPERARM_L -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.CLAVICLE_L, BoneSlot.UPPERARM_L};
            case LOWERARM_L -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.CLAVICLE_L, BoneSlot.UPPERARM_L, BoneSlot.LOWERARM_L};
            case HAND_L -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.CLAVICLE_L, BoneSlot.UPPERARM_L, BoneSlot.LOWERARM_L, BoneSlot.HAND_L};
            case UPPERARM_R -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.CLAVICLE_R, BoneSlot.UPPERARM_R};
            case LOWERARM_R -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.CLAVICLE_R, BoneSlot.UPPERARM_R, BoneSlot.LOWERARM_R};
            case HAND_R -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.CLAVICLE_R, BoneSlot.UPPERARM_R, BoneSlot.LOWERARM_R, BoneSlot.HAND_R};
            default -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03};
        };

        BoneSlot prev = BoneSlot.PELVIS;
        for (BoneSlot next : chain) {
            Vector3f prevRest = restModelPos.get(prev);
            Vector3f nextRest = restModelPos.get(next);
            if (prevRest != null && nextRest != null) {
                Vector3f off = nextRest.subtract(prevRest);
                curPos.addLocal(curDelta.mult(off));
            }
            Quaternion qNext = currentCharRots.get(next);
            if (qNext != null) {
                curDelta.multLocal(qNext);
            }
            prev = next;
        }
        posOut.set(curPos);
    }

    /**
     * Evaluates the posed character-space position and accumulated rotation of an upper-body joint
     * from the current targetCharRots & targetPelvisDrop (zero-drift FK for exact IK anchoring).
     */
    public void evaluateUpperBodyTarget(BoneSlot targetSlot, Vector3f posOut, Quaternion deltaOut) {
        Vector3f pelvisRest = restModelPos.get(BoneSlot.PELVIS);
        if (pelvisRest == null) {
            posOut.set(Vector3f.ZERO);
            deltaOut.loadIdentity();
            return;
        }
        Vector3f curPos = pelvisRest.clone();
        curPos.y -= targetPelvisDrop;
        Quaternion curDelta = targetCharRots.get(BoneSlot.PELVIS).clone();

        BoneSlot[] chain = switch (targetSlot) {
            case HEAD -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.HEAD};
            case UPPERARM_L -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.CLAVICLE_L, BoneSlot.UPPERARM_L};
            case UPPERARM_R -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.CLAVICLE_R, BoneSlot.UPPERARM_R};
            case CLAVICLE_L -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.CLAVICLE_L};
            case CLAVICLE_R -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03, BoneSlot.CLAVICLE_R};
            default -> new BoneSlot[]{BoneSlot.SPINE_01, BoneSlot.SPINE_02, BoneSlot.SPINE_03};
        };

        BoneSlot prev = BoneSlot.PELVIS;
        for (BoneSlot next : chain) {
            Vector3f prevRest = restModelPos.get(prev);
            Vector3f nextRest = restModelPos.get(next);
            if (prevRest != null && nextRest != null) {
                Vector3f off = nextRest.subtract(prevRest);
                curPos.addLocal(curDelta.mult(off));
            }
            if (next == targetSlot) {
                // Return parent's accumulated delta for shoulder/upperarm IK solving (or include HEAD delta for HEAD)
                if (targetSlot == BoneSlot.HEAD) {
                    Quaternion qNext = targetCharRots.get(next);
                    if (qNext != null) {
                        curDelta.multLocal(qNext);
                    }
                }
                break;
            }
            Quaternion qNext = targetCharRots.get(next);
            if (qNext != null) {
                curDelta.multLocal(qNext);
            }
            prev = next;
        }
        posOut.set(curPos);
        deltaOut.set(curDelta);
    }

    /**
     * Closed-form analytical 2-bone Arm IK in character space with forearm pronation/supination twist split.
     * Places the palm grip center directly onto targetPalmChar (offset by gripRadius along palmNormalChar),
     * aligns fingers along fingerDirChar and palm face along palmNormalChar, constrains the elbow toward
     * elbowPoleChar, and distributes axial pronation 60/40 across forearm & wrist to eliminate wrist pinching.
     */
    public void solveArmIK(boolean isLeft,
                           Vector3f targetPalmChar,
                           Vector3f elbowPoleChar,
                           Vector3f fingerDirChar,
                           Vector3f palmNormalChar,
                           float gripRadius,
                           float blend) {
        float b = FastMath.clamp(blend, 0f, 1f);
        if (b <= 1e-4f || joints.isEmpty()) {
            return;
        }

        BoneSlot upperSlot = isLeft ? BoneSlot.UPPERARM_L : BoneSlot.UPPERARM_R;
        BoneSlot lowerSlot = isLeft ? BoneSlot.LOWERARM_L : BoneSlot.LOWERARM_R;
        BoneSlot handSlot = isLeft ? BoneSlot.HAND_L : BoneSlot.HAND_R;
        float L1 = isLeft ? upperArmLenL : upperArmLenR;
        float L2 = isLeft ? lowerArmLenL : lowerArmLenR;
        float palmLen = isLeft ? palmLenL : palmLenR;

        // 1. Exact posed shoulder position & parent clavicle delta
        Vector3f shoulderPos = new Vector3f();
        Quaternion clavDelta = new Quaternion();
        evaluateUpperBodyTarget(upperSlot, shoulderPos, clavDelta);

        // 2. Orthonormal hand frame (fHat = along fingers, pHat = out of palm face)
        Vector3f fHat = fingerDirChar.normalize();
        Vector3f pHat = palmNormalChar.subtract(fHat.mult(palmNormalChar.dot(fHat)));
        if (pHat.lengthSquared() < 1e-5f) {
            pHat.set(0f, -1f, 0f);
        } else {
            pHat.normalizeLocal();
        }

        // Compute wrist target so palm skin kisses the gripped cylinder tangentially inside curled fingers
        float palmThick = 0.021f * (palmLen / 0.115f);
        Vector3f wristTarget = targetPalmChar
                .subtract(fHat.mult(0.70f * palmLen))
                .subtractLocal(pHat.mult(palmThick + Math.max(0f, gripRadius)));

        // 3. Law of Cosines 2-bone solve
        Vector3f toWrist = wristTarget.subtract(shoulderPos);
        float rawDist = toWrist.length();
        float minDist = Math.abs(L1 - L2) + 0.035f;
        float maxDist = (L1 + L2) * 0.992f;
        float dist = FastMath.clamp(rawDist, minDist, maxDist);
        Vector3f dHat = rawDist > 1e-5f ? toWrist.divide(rawDist) : new Vector3f(0f, -1f, 0f);

        float cosAlpha = FastMath.clamp((L1 * L1 + dist * dist - L2 * L2) / (2f * L1 * dist), -1f, 1f);
        float sinAlpha = FastMath.sqrt(Math.max(0f, 1f - cosAlpha * cosAlpha));
        float cosBeta = FastMath.clamp((L1 * L1 + L2 * L2 - dist * dist) / (2f * L1 * L2), -1f, 1f);
        float elbowFlex = FastMath.clamp(FastMath.PI - FastMath.acos(cosBeta), 0.08f, 2.20f);

        // 4. Bend plane defined by elbowPoleChar
        Vector3f pole = elbowPoleChar.subtract(dHat.mult(elbowPoleChar.dot(dHat)));
        if (pole.lengthSquared() < 1e-5f) {
            pole.set(isLeft ? 1f : -1f, -0.5f, -0.5f);
            pole.subtractLocal(dHat.mult(pole.dot(dHat)));
        }
        pole.normalizeLocal();

        Vector3f u1 = dHat.mult(cosAlpha).addLocal(pole.mult(sinAlpha)).normalizeLocal();
        Vector3f elbowPos = shoulderPos.add(u1.mult(L1));
        Vector3f wristClamped = shoulderPos.add(dHat.mult(dist));
        Vector3f u2 = wristClamped.subtract(elbowPos).normalizeLocal();
        Vector3f v1 = u2.subtract(u1.mult(u2.dot(u1)));
        if (v1.lengthSquared() < 1e-5f) {
            v1.set(pole).negateLocal();
        } else {
            v1.normalizeLocal();
        }

        // 5. Desired character-space upper arm orientation
        Vector3f colX = isLeft ? u1 : u1.negate();
        Vector3f colZ = v1;
        Vector3f colY = colZ.cross(colX).normalizeLocal();
        colZ = colX.cross(colY).normalizeLocal();
        Quaternion qUpperDesired = new Quaternion().fromAxes(colX, colY, colZ);

        // 6. Desired character-space hand orientation (palm normal = -Y in T-pose, thumb = +Z)
        Vector3f hColX = isLeft ? fHat : fHat.negate();
        Vector3f hColY = pHat.negate();
        Vector3f hColZ = hColX.cross(hColY).normalizeLocal();
        hColY = hColZ.cross(hColX).normalizeLocal();
        Quaternion qHandDesired = new Quaternion().fromAxes(hColX, hColY, hColZ);

        // 7. Forearm hinge + Swing-Twist axial pronation split (60% forearm, 40% wrist)
        Quaternion qLowerHinge = new Quaternion().fromAngleAxis(isLeft ? -elbowFlex : elbowFlex, Vector3f.UNIT_Y);
        Quaternion deltaLowerHinge = qUpperDesired.mult(qLowerHinge);
        Quaternion qRel = deltaLowerHinge.inverse().multLocal(qHandDesired);

        // Twist around X (forearm bone axis)
        float twistAngle = 2f * FastMath.atan2(qRel.getX(), qRel.getW());
        while (twistAngle > FastMath.PI) twistAngle -= FastMath.TWO_PI;
        while (twistAngle < -FastMath.PI) twistAngle += FastMath.TWO_PI;
        float forearmTwist = FastMath.clamp(twistAngle * 0.60f, -1.35f, 1.35f);

        Quaternion qForearmTwist = new Quaternion().fromAngleAxis(forearmTwist, Vector3f.UNIT_X);
        Quaternion qLowerFinal = qLowerHinge.mult(qForearmTwist);
        Quaternion deltaLowerFinal = qUpperDesired.mult(qLowerFinal);
        Quaternion qHandFinal = deltaLowerFinal.inverse().multLocal(qHandDesired);
        Quaternion qUpperFinal = clavDelta.inverse().multLocal(qUpperDesired);

        // 8. Write / blend into targetCharRots
        Quaternion tUpper = targetCharRots.get(upperSlot);
        Quaternion tLower = targetCharRots.get(lowerSlot);
        Quaternion tHand = targetCharRots.get(handSlot);
        if (b >= 0.999f) {
            if (tUpper != null) tUpper.set(qUpperFinal);
            if (tLower != null) tLower.set(qLowerFinal);
            if (tHand != null) tHand.set(qHandFinal);
        } else {
            if (tUpper != null) tUpper.slerp(qUpperFinal, b);
            if (tLower != null) tLower.slerp(qLowerFinal, b);
            if (tHand != null) tHand.slerp(qHandFinal, b);
        }
    }

    /**
     * Drives a natural 4-stage right-hand shaker/drink IK sequence (Hold -> Raise -> Sip at Lips -> Lower)
     * in character space, targeting the posed Head/mouth position so the spout aligns with the lips
     * without intersecting the face, and wrapping fingers cleanly around the 38mm bottle cylinder.
     */
    public void applyDrinkingArmIK(float raise01, float tilt01, boolean seated, float blend) {
        float r = FastMath.clamp(raise01, 0f, 1f);
        float t = FastMath.clamp(tilt01, 0f, 1f);

        // Evaluate posed head & lips position in character space
        Vector3f headPos = new Vector3f();
        Quaternion headDelta = new Quaternion();
        evaluateUpperBodyTarget(BoneSlot.HEAD, headPos, headDelta);
        // Lips sit ~2.0cm above Head joint origin and ~11.8cm forward along head +Z
        Vector3f lipsOffset = headDelta.mult(new Vector3f(0f, 0.022f, 0.120f));
        Vector3f lipsPos = headPos.add(lipsOffset);

        // Upright bottle holding position (seated at table height vs standing athletic carry height)
        Vector3f holdPalmPos = seated
                ? new Vector3f(-0.23f, 0.85f, 0.31f)
                : new Vector3f(-0.24f, 1.07f, 0.25f);

        // Smooth tilt of bottle axis (+Y upright -> angled toward lips during sip)
        float tiltAngle = 0.06f + r * 0.14f + t * 0.72f; // ~0.92 rad (~53 deg) max drink tilt
        Vector3f bottleUp = new Vector3f(
                0.14f * r + 0.08f * t,
                FastMath.cos(tiltAngle),
                -FastMath.sin(tiltAngle)
        ).normalizeLocal();

        // Spout sits 0.130m above grip center along bottleUp; place spout 1.8cm cleanly at the lips
        float spoutHeight = 0.130f;
        Vector3f spoutDrinkPos = new Vector3f(
                lipsPos.x - 0.012f,
                lipsPos.y + 0.004f,
                lipsPos.z + 0.022f
        );
        Vector3f drinkPalmPos = spoutDrinkPos.subtract(bottleUp.mult(spoutHeight));

        // Ergonomic curved raise trajectory (sweeps slightly forward & out so arm never clips chest!)
        float arc = FastMath.sin(r * FastMath.PI);
        Vector3f palmPos = new Vector3f().interpolateLocal(holdPalmPos, drinkPalmPos, r);
        palmPos.x -= arc * 0.045f;
        palmPos.z += arc * 0.055f;

        // Right-hand cylinder frame: thumbDir = fHat x pHat = bottleUp
        Vector3f pRef = new Vector3f(0.92f, -0.10f * t, -0.38f + 0.10f * r).normalizeLocal();
        Vector3f pHat = pRef.subtract(bottleUp.mult(pRef.dot(bottleUp))).normalizeLocal();
        Vector3f fHat = pHat.cross(bottleUp).normalizeLocal();

        // Natural outward-downward elbow pole during hold & sip
        Vector3f elbowPole = new Vector3f(-0.78f, -0.58f + 0.18f * r, 0.24f - 0.08f * r);

        // Zero extra barRadius offset because CafePropFactory/attachDrinkToRightHand already seats the bottle surface at palm
        solveArmIK(false, palmPos, elbowPole, fHat, pHat, 0.012f, blend);
        setGripPose(false, 0.64f, 0.56f);
    }

    /**
     * Positions the left arm naturally to cradle a coach's training diary/clipboard at comfortable
     * reading height with palm supinated upward, pages tilted naturally toward her eyes, and
     * fingers supporting flat underneath & curving cleanly around the outer edge.
     */
    public void applyCoachDiaryLeftArmPose(boolean walking, float walkSin) {
        float bob = walking ? walkSin * 0.016f : 0f;
        float sw = walking ? walkSin * 0.022f : 0f;
        Vector3f headRest = restModelPos.get(BoneSlot.HEAD);
        float scaleRef = headRest != null ? (headRest.y / 1.60f) : 1.0f;
        Vector3f palmPos = new Vector3f(0.17f * scaleRef, (1.14f + bob) * scaleRef, (0.31f + sw) * scaleRef);
        // Fingers run horizontally across the diary width (-X inward/forward), palm faces UP & tilted ~35 deg toward eyes!
        Vector3f fHat = new Vector3f(-0.82f, 0.08f, 0.56f).normalizeLocal();
        Vector3f pHat = new Vector3f(-0.22f, 0.80f, -0.56f).normalizeLocal();
        Vector3f elbowPole = new Vector3f(0.58f, -0.76f, -0.26f);

        solveArmIK(true, palmPos, elbowPole, fHat, pHat, 0.0f, 1.0f);
        setDiaryGripPose(true);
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
        idleClock += tpf;

        if (!manualPoseMode) {
            resetTargets();
            if (continuousLocoActive && !actionLocked && isLocomotionState(currentState)) {
                applyContinuousPlayerLocomotion();
            } else {
                computeTargetPose();
            }

            // Layer natural handheld prop holds cleanly onto non-manual animations (zero competing controllers!)
            if (standingDrinkActive) {
                standingDrinkTimer += tpf;
                float p = FastMath.clamp(standingDrinkTimer / standingDrinkDuration, 0f, 1f);
                float raise01;
                float tilt01;
                if (p < 0.30f) {
                    float u = p / 0.30f;
                    raise01 = u * u * (3f - 2f * u);
                    tilt01 = raise01 * 0.25f;
                } else if (p < 0.68f) {
                    raise01 = 1f;
                    float u = FastMath.clamp((p - 0.30f) / 0.14f, 0f, 1f);
                    tilt01 = 0.25f + 0.75f * (u * u * (3f - 2f * u));
                } else {
                    float u = (p - 0.68f) / 0.32f;
                    float down = 1f - (u * u * (3f - 2f * u));
                    raise01 = down;
                    tilt01 = down * down;
                }
                setCharEuler(BoneSlot.SPINE_02, -0.045f * tilt01, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, -0.22f * tilt01, 0f, 0f);
                applyDrinkingArmIK(raise01, tilt01, false, 1f);
                if (p >= 1f) {
                    standingDrinkActive = false;
                }
            } else if (holdDrinkRightHand && (currentState == AnimState.IDLE || currentState == AnimState.WALKING
                    || currentState == AnimState.RUNNING || currentState == AnimState.SPRINTING
                    || currentState == AnimState.TURNING || currentState == AnimState.STOP)) {
                applyDrinkingArmIK(0f, 0f, false, 1f);
            }

            if (holdDiaryLeftHand && (currentState == AnimState.IDLE || currentState == AnimState.IDLE_READY
                    || currentState == AnimState.IDLE_ARMS_CROSSED
                    || currentState == AnimState.WALKING || currentState == AnimState.RUNNING
                    || currentState == AnimState.TURNING || currentState == AnimState.STOP
                    || currentState == AnimState.COACHING || currentState == AnimState.WAVING
                    || currentState == AnimState.TALKING || currentState == AnimState.TALKING_EXCITED)) {
                boolean isWalk = (currentState == AnimState.WALKING || currentState == AnimState.RUNNING);
                applyCoachDiaryLeftArmPose(isWalk, FastMath.sin(phase));
            }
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
                setCharEuler(BoneSlot.SPINE_02, 0.03f, p1 * 0.05f, 0f);
                setCharEuler(BoneSlot.HEAD, 0.06f + s * 0.04f, p1 * 0.06f, 0f);
                // Left arm cradles training diary cleanly at reading height; right arm gestures coaching cues
                applyCoachDiaryLeftArmPose(false, 0f);
                float point = (p1 + 1f) * 0.5f;
                setArmPose(BoneSlot.UPPERARM_R, false, -0.24f - point * 0.42f, 0.10f, ARM_DOWN_Z - 0.16f - point * 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_R, 1.18f - point * 0.48f);
                setGripPose(false, 0.18f, 0.15f);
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
                // Smooth 4-stage IK sip cycle: hold -> raise -> drink at mouth -> lower smoothly
                float cycle = (phase * 0.22f) % 1.0f;
                if (cycle < 0f) cycle += 1f;
                float raise01;
                float tilt01;
                if (cycle < 0.28f) {
                    float u = cycle / 0.28f;
                    raise01 = u * u * (3f - 2f * u);
                    tilt01 = raise01 * 0.25f;
                } else if (cycle < 0.62f) {
                    raise01 = 1f;
                    float u = FastMath.clamp((cycle - 0.28f) / 0.14f, 0f, 1f);
                    tilt01 = 0.25f + 0.75f * (u * u * (3f - 2f * u));
                } else if (cycle < 0.88f) {
                    float u = (cycle - 0.62f) / 0.26f;
                    float down = 1f - (u * u * (3f - 2f * u));
                    raise01 = down;
                    tilt01 = down * down;
                } else {
                    raise01 = 0f;
                    tilt01 = 0f;
                }
                setCharEuler(BoneSlot.SPINE_02, -0.045f * tilt01, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, -0.22f * tilt01, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.06f, 0f, -ARM_DOWN_Z + 0.08f);
                setElbowFlex(BoneSlot.LOWERARM_L, 0.26f);
                setGripPose(true, 0.14f, 0.12f);
                applyDrinkingArmIK(raise01, tilt01, false, 1f);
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
                float cycle = (phase * 0.20f) % 1.0f;
                if (cycle < 0f) cycle += 1f;
                float raise01;
                float tilt01;
                if (cycle < 0.28f) {
                    float u = cycle / 0.28f;
                    raise01 = u * u * (3f - 2f * u);
                    tilt01 = raise01 * 0.25f;
                } else if (cycle < 0.62f) {
                    raise01 = 1f;
                    float u = FastMath.clamp((cycle - 0.28f) / 0.14f, 0f, 1f);
                    tilt01 = 0.25f + 0.75f * (u * u * (3f - 2f * u));
                } else if (cycle < 0.88f) {
                    float u = (cycle - 0.62f) / 0.26f;
                    float down = 1f - (u * u * (3f - 2f * u));
                    raise01 = down;
                    tilt01 = down * down;
                } else {
                    raise01 = 0f;
                    tilt01 = 0f;
                }
                setCharEuler(BoneSlot.SPINE_01, 0.04f - 0.04f * tilt01, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, -0.20f * tilt01, 0f, 0f);
                setArmPose(BoneSlot.UPPERARM_L, true, -0.28f, -0.06f, -ARM_DOWN_Z + 0.14f);
                setElbowFlex(BoneSlot.LOWERARM_L, 1.10f);
                setGripPose(true, 0.16f, 0.14f);
                applyDrinkingArmIK(raise01, tilt01, true, 1f);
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
                Vector3f headRest = restModelPos.get(BoneSlot.HEAD);
                float rigScale = headRest != null ? (headRest.y / 1.60f) : 1.0f;
                com.irontitan.jme.exercise.PecDeckController.applySharedSeatedFlyPose(
                        this, squeeze, rigScale, 1.0f, 1.0f);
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
                // Analytical 2-bone IK overhead pull-up matching StreetPullUp grip collars (±0.34m, y=2.26m)
                float pull = (s + 1f) * 0.5f;
                setCharEuler(BoneSlot.THIGH_L, -0.24f, 0f, 0.04f);
                setCharEuler(BoneSlot.CALF_L, 0.82f, 0f, 0f);
                setCharEuler(BoneSlot.THIGH_R, -0.24f, 0f, -0.04f);
                setCharEuler(BoneSlot.CALF_R, 0.82f, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_01, -0.04f * pull, 0f, 0f);
                setCharEuler(BoneSlot.SPINE_02, -0.08f * pull, 0f, 0f);
                setCharEuler(BoneSlot.HEAD, -0.14f + 0.08f * pull, 0f, 0f);

                // Bar height relative to character root (matches rootY = 0.24 + pull * 0.44 -> bar stays fixed at y=2.26!)
                Vector3f headRest = restModelPos.get(BoneSlot.HEAD);
                float rigScale = headRest != null ? (headRest.y / 1.60f) : 1.0f;
                float barCharY = (2.02f - pull * 0.44f) * rigScale;
                float barCharZ = 0.13f;
                float gripX = 0.30f;
                Vector3f fHat = new Vector3f(0f, 0.94f - 0.14f * pull, 0.34f + 0.22f * pull).normalizeLocal();
                Vector3f pHat = new Vector3f(0f, -0.34f - 0.22f * pull, 0.94f - 0.14f * pull).normalizeLocal();

                solveArmIK(true, new Vector3f(gripX, barCharY, barCharZ),
                        new Vector3f(0.42f, -0.68f, 0.60f), fHat, pHat, 0.023f, 1.0f);
                solveArmIK(false, new Vector3f(-gripX, barCharY, barCharZ),
                        new Vector3f(-0.42f, -0.68f, 0.60f), fHat, pHat, 0.023f, 1.0f);
                setGripPose(true, 0.94f, 0.86f);
                setGripPose(false, 0.94f, 0.86f);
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

    private boolean isLocomotionState(AnimState st) {
        return st == AnimState.IDLE || st == AnimState.WALKING || st == AnimState.RUNNING
                || st == AnimState.SPRINTING || st == AnimState.TURNING || st == AnimState.STOP;
    }

    /**
     * Phase 8 Continuous Biomechanical Locomotion Blend Tree (Idle <-> Walk <-> Athletic Run):
     * - Driven directly by real floor displacement (zero foot sliding during accel, decel, turning, or wall contact)
     * - Distinct walking gait (inverted-pendulum pelvic rise, heel-strike ankle dorsiflexion, relaxed arm swing)
     *   vs athletic running gait (forward trunk lean, flight spring bob, high knee drive, bent-elbow arm pump)
     * - Smooth inward corner banking, thoracic counter-rotation, head turn lead-in, and living breathing idle!
     */
    private void applyContinuousPlayerLocomotion() {
        float speed = locoActualSpeed;
        float walkEnd = locoWalkSpeed * 0.92f;
        float rawWalk = FastMath.clamp(speed / Math.max(0.5f, walkEnd), 0f, 1f);
        float walkT = rawWalk * rawWalk * (3f - 2f * rawWalk);

        float rawRun = FastMath.clamp((speed - walkEnd) / Math.max(0.5f, locoRunSpeed - walkEnd), 0f, 1f);
        if (locoDashing) {
            rawRun = 1.0f;
            walkT = 1.0f;
        }
        float runT = rawRun * rawRun * (3f - 2f * rawRun);

        float s = FastMath.sin(locoStridePhase);
        float c = FastMath.cos(locoStridePhase);

        float idleWeight = 1.0f - walkT;
        float breath = FastMath.sin(idleClock * 1.45f);
        float slowShift = FastMath.sin(idleClock * 0.62f);
        float idleHeadYaw = FastMath.sin(idleClock * 0.42f) * 0.055f;

        // Cornering banking roll + head/torso lead into turn direction
        float turnNorm = FastMath.clamp(locoTurnRate / 3.4f, -1f, 1f);
        float bankRoll = turnNorm * (0.045f + 0.065f * runT) * walkT;
        float headTurnLead = turnNorm * (0.14f + 0.08f * walkT);

        // Forward athletic trunk inclination (upright walk -> dynamic running lean + subtle accel/brake inertia!)
        float forwardLean = walkT * FastMath.interpolateLinear(runT, 0.045f, 0.20f)
                + FastMath.clamp(locoAccelTilt, -0.8f, 0.8f) * 0.065f;

        // Biomechanical vertical pelvic oscillation:
        // Lowest at double-support / foot-strike impact (s^2), highest at single-leg mid-stance / flight!
        float walkBob = 0.004f + (s * s) * 0.026f;
        float runBob = 0.012f + (s * s) * 0.054f;
        targetPelvisDrop = walkT * FastMath.interpolateLinear(runT, walkBob, runBob);

        // Pelvis yaw & natural pelvic list (hip drop toward swing leg) + thoracic counter-rotation
        float pelvisYaw = s * walkT * FastMath.interpolateLinear(runT, 0.075f, 0.125f) + slowShift * 0.012f * idleWeight;
        float pelvisRoll = s * walkT * FastMath.interpolateLinear(runT, 0.032f, 0.048f) + slowShift * 0.014f * idleWeight - bankRoll;
        setCharEuler(BoneSlot.PELVIS, forwardLean * 0.22f, pelvisYaw, pelvisRoll);

        float spineCounterYaw = -s * walkT * FastMath.interpolateLinear(runT, 0.068f, 0.135f);
        setCharEuler(BoneSlot.SPINE_01, forwardLean * 0.56f, spineCounterYaw * 0.55f, -bankRoll * 0.45f);
        setCharEuler(BoneSlot.SPINE_02, forwardLean * 0.28f + breath * 0.026f * idleWeight + breath * 0.012f * walkT,
                spineCounterYaw * 0.45f + headTurnLead * 0.25f, -bankRoll * 0.30f);
        setCharEuler(BoneSlot.SPINE_03, breath * 0.014f * idleWeight, headTurnLead * 0.18f, 0f);

        // Head stabilized gently upright while leading naturally into corners!
        setCharEuler(BoneSlot.HEAD, -forwardLean * 0.52f + breath * 0.010f * idleWeight,
                headTurnLead + idleHeadYaw * idleWeight - spineCounterYaw * 0.30f, -bankRoll * 0.22f);

        float clavTwist = -s * walkT * FastMath.interpolateLinear(runT, 0.075f, 0.13f);
        setCharEuler(BoneSlot.CLAVICLE_L, 0f, clavTwist, breath * 0.016f * idleWeight);
        setCharEuler(BoneSlot.CLAVICLE_R, 0f, clavTwist, -breath * 0.016f * idleWeight);

        // Left & Right Asymmetric Human Gait Legs (Stance push-back vs Swing knee clearance + heel-strike/toe-off ankle!)
        applyBiomechanicalLeg(BoneSlot.THIGH_L, BoneSlot.CALF_L, BoneSlot.FOOT_L, s, c, walkT, runT, true);
        applyBiomechanicalLeg(BoneSlot.THIGH_R, BoneSlot.CALF_R, BoneSlot.FOOT_R, -s, -c, walkT, runT, false);

        // Standing-in-place turn step micro-shift when turning near zero ground speed
        if (idleWeight > 0.55f && Math.abs(turnNorm) > 0.18f) {
            float pivotStep = FastMath.sin(idleClock * 6.5f) * Math.abs(turnNorm) * idleWeight;
            setCharEuler(BoneSlot.THIGH_L, -pivotStep * 0.10f, 0f, 0.03f);
            setCharEuler(BoneSlot.CALF_L, Math.max(0f, pivotStep) * 0.18f + 0.04f, 0f, 0f);
            setCharEuler(BoneSlot.THIGH_R, pivotStep * 0.10f, 0f, -0.03f);
            setCharEuler(BoneSlot.CALF_R, Math.max(0f, -pivotStep) * 0.18f + 0.04f, 0f, 0f);
        }

        // Coordinated Opposite Arm Swing (relaxed pendulum walk -> crisp 90-deg athletic running arm pump!)
        float armSwingAmp = walkT * FastMath.interpolateLinear(runT, 0.36f, 0.80f);
        float armAbductIdle = 0.055f + breath * 0.020f;
        float armAbductMove = FastMath.interpolateLinear(runT, 0.085f, 0.135f);
        float armAbduct = FastMath.interpolateLinear(walkT, armAbductIdle, armAbductMove);

        float elbowBase = FastMath.interpolateLinear(walkT, 0.24f, FastMath.interpolateLinear(runT, 0.22f, 1.24f));
        float elbowSwingGain = walkT * FastMath.interpolateLinear(runT, 0.36f, 0.44f);
        float handCurl = FastMath.interpolateLinear(walkT, 0.14f, FastMath.interpolateLinear(runT, 0.22f, 0.64f));

        float armLX = -0.04f * idleWeight + s * armSwingAmp - runT * 0.14f * walkT;
        float armRX = -0.04f * idleWeight - s * armSwingAmp - runT * 0.14f * walkT;
        float armTwistIn = runT * 0.22f * walkT;

        setArmPose(BoneSlot.UPPERARM_L, true, armLX, -armTwistIn, -ARM_DOWN_Z + armAbduct);
        setElbowFlex(BoneSlot.LOWERARM_L, elbowBase + Math.max(0f, -s) * elbowSwingGain);
        setCharEuler(BoneSlot.HAND_L, -0.06f + s * 0.09f * walkT, -armTwistIn * 0.4f, -0.07f);
        setFingerCurl(true, handCurl);

        setArmPose(BoneSlot.UPPERARM_R, false, armRX, armTwistIn, ARM_DOWN_Z - armAbduct);
        setElbowFlex(BoneSlot.LOWERARM_R, elbowBase + Math.max(0f, s) * elbowSwingGain);
        setCharEuler(BoneSlot.HAND_R, -0.06f - s * 0.09f * walkT, armTwistIn * 0.4f, 0.07f);
        setFingerCurl(false, handCurl);
    }

    private void applyBiomechanicalLeg(BoneSlot thigh, BoneSlot calf, BoneSlot foot,
                                       float s, float c, float walkT, float runT, boolean isLeft) {
        float swingLift = Math.max(0f, c);
        float heelStrike = Math.max(0f, s);
        float toeOff = Math.max(0f, -s);

        float walkThigh = -s * 0.44f - swingLift * 0.08f;
        float walkCalf = 0.09f + swingLift * 0.72f + toeOff * 0.22f + heelStrike * 0.05f;
        float walkFoot = -heelStrike * 0.18f + toeOff * 0.30f - swingLift * 0.06f;

        float runThigh = -s * 0.84f - swingLift * 0.16f;
        float runCalf = 0.18f + swingLift * 1.38f + toeOff * 0.38f;
        float runFoot = -heelStrike * 0.14f + toeOff * 0.42f;

        float tAngle = walkT * FastMath.interpolateLinear(runT, walkThigh, runThigh);
        float cAngle = walkT * FastMath.interpolateLinear(runT, walkCalf, runCalf);
        float fAngle = walkT * FastMath.interpolateLinear(runT, walkFoot, runFoot);
        float stanceSpread = (isLeft ? 0.025f : -0.025f) * (1.0f - walkT * 0.55f);

        setCharEuler(thigh, tAngle, 0f, stanceSpread);
        setCharEuler(calf, cAngle, 0f, 0f);
        setCharEuler(foot, fAngle, 0f, 0f);
    }

    private void applyHumanStride(float legAmp, float armAmp, float kneeBendAmp, float elbowBendBase,
                                  float forwardLean, float s, float c) {
        // Upgraded shared biomechanical stride for all gym NPCs (inverted-pendulum bob + heel-strike/toe-off!)
        float runT = FastMath.clamp((legAmp - 0.44f) / 0.42f, 0f, 1f);
        targetPelvisDrop = 0.005f + (s * s) * FastMath.interpolateLinear(runT, 0.026f, 0.052f);
        setCharEuler(BoneSlot.PELVIS, forwardLean * 0.22f, s * (0.065f + 0.045f * runT), s * 0.030f);
        setCharEuler(BoneSlot.SPINE_01, forwardLean * 0.65f, -s * (0.060f + 0.050f * runT), 0f);
        setCharEuler(BoneSlot.SPINE_02, forwardLean * 0.25f, -s * (0.045f + 0.040f * runT), 0f);
        setCharEuler(BoneSlot.HEAD, -forwardLean * 0.50f, s * 0.03f, 0f);
        setCharEuler(BoneSlot.CLAVICLE_L, 0f, -s * 0.08f, 0f);
        setCharEuler(BoneSlot.CLAVICLE_R, 0f, -s * 0.08f, 0f);

        applyBiomechanicalLeg(BoneSlot.THIGH_L, BoneSlot.CALF_L, BoneSlot.FOOT_L, s, c, 1f, runT, true);
        applyBiomechanicalLeg(BoneSlot.THIGH_R, BoneSlot.CALF_R, BoneSlot.FOOT_R, -s, -c, 1f, runT, false);

        setArmPose(BoneSlot.UPPERARM_L, true, s * armAmp - runT * 0.12f, -runT * 0.18f, -ARM_DOWN_Z + 0.09f + runT * 0.04f);
        setElbowFlex(BoneSlot.LOWERARM_L, elbowBendBase + Math.max(0f, -s) * 0.40f);
        setCharEuler(BoneSlot.HAND_L, -0.06f + s * 0.09f, 0f, -0.06f);
        setFingerCurl(true, 0.18f + runT * 0.42f);

        setArmPose(BoneSlot.UPPERARM_R, false, -s * armAmp - runT * 0.12f, runT * 0.18f, ARM_DOWN_Z - 0.09f - runT * 0.04f);
        setElbowFlex(BoneSlot.LOWERARM_R, elbowBendBase + Math.max(0f, s) * 0.40f);
        setCharEuler(BoneSlot.HAND_R, -0.06f - s * 0.09f, 0f, 0.06f);
        setFingerCurl(false, 0.18f + runT * 0.42f);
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
