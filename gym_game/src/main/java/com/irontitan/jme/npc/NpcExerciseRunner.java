package com.irontitan.jme.npc;

import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.irontitan.jme.character.CharacterModelFactory.CharacterInstance;
import com.irontitan.jme.npc.GymActivitySpot.PropKind;
import com.jme3.anim.Joint;
import com.jme3.anim.SkinningControl;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.Spatial.CullHint;

/**
 * Handles smooth mounting, biomechanical alignment, prop attachment, racked-bar hiding,
 * set/rest progression, and clean dismounting for NPCs using gym equipment or resting seats.
 */
public final class NpcExerciseRunner {

    public enum Phase {
        NONE,
        MOUNTING,
        ACTIVE_SET,
        BETWEEN_SETS_REST,
        DISMOUNTING
    }

    private static final float MOUNT_DURATION = 0.55f;
    private static final float DISMOUNT_DURATION = 0.55f;

    private final Node worldRoot;
    private final Node propBarbell;
    private final Node propDbLeft;
    private final Node propDbRight;
    private final Node propPhone;
    private final Node propShaker;
    private final Node propClipboard;

    private Phase phase = Phase.NONE;
    private GymActivitySpot spot;
    private AnimState chosenAnim = AnimState.IDLE;
    private float phaseTimer = 0f;
    private float activeSetDuration = 12f;
    private float betweenSetRestDuration = 4.5f;
    private int setsRemaining = 2;
    private float repCycle = 0f;
    private boolean finished = false;
    private boolean setJustCompleted = false;

    private final Vector3f mountStartPos = new Vector3f();
    private float mountStartYaw = 0f;
    private final Vector3f handL = new Vector3f();
    private final Vector3f handR = new Vector3f();
    private final Vector3f barCenter = new Vector3f();
    private final Vector3f barAxis = new Vector3f();
    private final Quaternion barRot = new Quaternion();

    private Spatial hiddenRackedBar;
    private Spatial hiddenRackedPlateL;
    private Spatial hiddenRackedPlateR;
    private Node activeBagPivot;
    private Node activePecPivotL;
    private Node activePecPivotR;
    private Node activePecWeightStack;
    private float bagPhase = 0f;
    private CharacterInstance propOwner;
    private boolean holdingClipboard = false;

    public NpcExerciseRunner(String npcId, Node worldRoot, NpcPropFactory props) {
        this.worldRoot = worldRoot;
        this.propBarbell = props.createBarbell(npcId);
        this.propDbLeft = props.createDumbbell(npcId + "_L");
        this.propDbRight = props.createDumbbell(npcId + "_R");
        this.propPhone = props.createPhone(npcId);
        this.propShaker = props.createShakerCup(npcId);
        this.propClipboard = props.createClipboard(npcId);
    }

    public boolean isRunning() {
        return phase != Phase.NONE;
    }

    public boolean isFinished() {
        return finished;
    }

    public boolean consumeSetCompletedFlag() {
        boolean v = setJustCompleted;
        setJustCompleted = false;
        return v;
    }

    public Phase getPhase() {
        return phase;
    }

    public GymActivitySpot getSpot() {
        return spot;
    }

    public boolean isHoldingClipboard() {
        return holdingClipboard;
    }

    public void attachPhoneProp(CharacterInstance instance) {
        detachAllProps();
        this.propOwner = instance;
        Node handRNode = getAttach(instance, "hand_r");
        if (handRNode != null) {
            propPhone.setLocalTranslation(0.01f, 0.055f, 0.025f);
            propPhone.setLocalRotation(new Quaternion().fromAngles(0.35f, -0.35f, 0f));
            handRNode.attachChild(propPhone);
        }
    }

    public void attachShakerProp(CharacterInstance instance) {
        detachAllProps();
        this.propOwner = instance;
        Node handRNode = getAttach(instance, "hand_r");
        if (handRNode != null) {
            // Seat cylinder vertically along hand_r +Z (thumb-side up) snugly against palm (-X) inside curled fingers
            propShaker.setLocalTranslation(-0.056f, 0.088f, -0.010f);
            propShaker.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
            handRNode.attachChild(propShaker);
        }
    }

    public void attachClipboardProp(CharacterInstance instance) {
        detachAllProps();
        this.propOwner = instance;
        Node handLNode = getAttach(instance, "hand_l");
        if (handLNode != null) {
            // Upright reading orientation: front page (+Z) -> hand_l +X (up out of palm),
            // top chrome clip (+Y) -> hand_l +Z (up toward coach's eyes), width (+X) -> hand_l +Y (along fingers).
            // Back cover rests squarely ON palm surface (+0.030m) and outer edge aligns cleanly at +0.144m fingertips!
            Quaternion rotDiary = new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X)
                    .multLocal(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
            propClipboard.setLocalTranslation(0.037f, 0.056f, 0.042f);
            propClipboard.setLocalRotation(rotDiary);
            handLNode.attachChild(propClipboard);
            holdingClipboard = true;
            instance.getAnimController().setLeftHandHoldDiary(true);
        }
    }

    public void attachDumbbellsProp(CharacterInstance instance) {
        detachAllProps();
        this.propOwner = instance;
        Node hL = getAttach(instance, "hand_l");
        Node hR = getAttach(instance, "hand_r");
        if (hL != null) {
            propDbLeft.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, 0f));
            propDbLeft.setLocalTranslation(0f, 0.05f, 0.02f);
            hL.attachChild(propDbLeft);
        }
        if (hR != null) {
            propDbRight.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, 0f));
            propDbRight.setLocalTranslation(0f, 0.05f, 0.02f);
            hR.attachChild(propDbRight);
        }
    }

    public void syncExternalDeadliftBarbell(CharacterInstance instance, float charYaw) {
        if (worldRoot != null && propBarbell.getParent() != worldRoot) {
            worldRoot.attachChild(propBarbell);
        }
        propBarbell.setCullHint(CullHint.Inherit);
        boolean okL = getJointWorldPos(instance, "middle_01_l", handL) || getJointWorldPos(instance, "hand_l", handL);
        boolean okR = getJointWorldPos(instance, "middle_01_r", handR) || getJointWorldPos(instance, "hand_r", handR);
        if (!okL || !okR) {
            return;
        }
        barCenter.set(handL).addLocal(handR).multLocal(0.5f);
        barCenter.y = Math.max(com.irontitan.jme.exercise.DeadliftController.BAR_REST_Y, barCenter.y - 0.012f);
        propBarbell.setLocalRotation(new Quaternion().fromAngleAxis(charYaw, Vector3f.UNIT_Y));
        propBarbell.setLocalTranslation(barCenter);
    }

    public void detachAllProps() {
        propBarbell.removeFromParent();
        propDbLeft.removeFromParent();
        propDbRight.removeFromParent();
        propPhone.removeFromParent();
        propShaker.removeFromParent();
        propClipboard.removeFromParent();
        holdingClipboard = false;
        if (propOwner != null) {
            propOwner.getAnimController().setLeftHandHoldDiary(false);
        }
    }

    public void startActivity(GymActivitySpot targetSpot,
                              Vector3f currentPos,
                              float currentYaw,
                              AnimState animChoice,
                              int sets,
                              float setDuration,
                              float restBetweenSets) {
        this.spot = targetSpot;
        this.chosenAnim = animChoice != null ? animChoice : targetSpot.getPrimaryAnim();
        this.setsRemaining = Math.max(1, sets);
        this.activeSetDuration = setDuration;
        this.betweenSetRestDuration = restBetweenSets;
        this.mountStartPos.set(currentPos);
        this.mountStartYaw = currentYaw;
        this.phase = Phase.MOUNTING;
        this.phaseTimer = 0f;
        this.repCycle = 0f;
        this.finished = false;
        this.setJustCompleted = false;
        this.bagPhase = 0f;
        locateSceneStationHooks(targetSpot);
    }

    public void requestGracefulDismount() {
        if (phase == Phase.ACTIVE_SET || phase == Phase.BETWEEN_SETS_REST) {
            setsRemaining = 0;
            phase = Phase.DISMOUNTING;
            phaseTimer = 0f;
            detachAllProps();
            restoreRackedStationVisuals();
            resetPecDeckVisuals();
        }
    }

    /**
     * Immediately cleans up props, restores racked station barbells, turns off manual pose mode,
     * and grounds the NPC cleanly at the station's approach point (used when player initiates dialogue/cinematic).
     */
    public void abortAndResetToFloor(CharacterInstance instance, Vector3f npcPosOut) {
        detachAllProps();
        restoreRackedStationVisuals();
        resetPecDeckVisuals();
        activePecPivotL = null;
        activePecPivotR = null;
        activePecWeightStack = null;
        if (activeBagPivot != null) {
            activeBagPivot.setLocalRotation(new Quaternion());
            activeBagPivot = null;
        }
        instance.getAnimController().setManualPoseMode(false);
        instance.getAnimController().setPelvisDrop(0f);
        if (spot != null && phase != Phase.NONE) {
            npcPosOut.set(spot.getApproachPos().x, 0f, spot.getApproachPos().z);
        }
        phase = Phase.NONE;
        spot = null;
        finished = true;
    }

    /**
     * Steps the mount -> active set -> rest between sets -> dismount cycle and updates the NPC's transform & animation.
     */
    public void update(float tpf, CharacterInstance instance, Vector3f posOut, float[] yawPitchOut) {
        if (phase == Phase.NONE || spot == null) {
            return;
        }
        phaseTimer += tpf;
        CharacterAnimationController anim = instance.getAnimController();

        switch (phase) {
            case MOUNTING -> {
                float t = smoothStep(phaseTimer / MOUNT_DURATION);
                posOut.interpolateLocal(mountStartPos, spot.getActivePos(), t);
                yawPitchOut[0] = lerpAngle(mountStartYaw, spot.getActiveYaw(), t);
                yawPitchOut[1] = FastMath.interpolateLinear(t, 0f, spot.getActivePitch());

                if (spot.isSupineBench()) {
                    anim.setManualPoseMode(true);
                    anim.clearManualTargets();
                    applySupineBenchPose(anim, 0f, t);
                } else if (isPecDeckSpot()) {
                    anim.setManualPoseMode(true);
                    anim.clearManualTargets();
                    float s = getCharacterScale(instance);
                    com.irontitan.jme.exercise.PecDeckController.applySharedSeatedFlyPose(anim, 0f, s, t, Math.max(0f, (t - 0.45f) / 0.55f));
                    resetPecDeckVisuals();
                } else {
                    anim.setManualPoseMode(false);
                    anim.setLocomotionState(t < 0.45f ? AnimState.WALKING : chosenAnim);
                }

                if (phaseTimer >= MOUNT_DURATION) {
                    phase = Phase.ACTIVE_SET;
                    phaseTimer = 0f;
                    repCycle = 0f;
                    equipPropsForActiveSet(instance);
                }
            }
            case ACTIVE_SET -> {
                posOut.set(spot.getActivePos());
                yawPitchOut[0] = spot.getActiveYaw();
                yawPitchOut[1] = spot.getActivePitch();

                if (spot.isSupineBench()) {
                    repCycle = (repCycle + tpf / 2.65f) % 1.0f;
                    anim.setManualPoseMode(true);
                    anim.clearManualTargets();
                    applySupineBenchPose(anim, computeBenchCurve(repCycle), 1f);
                    syncBarbellToHands(instance);
                } else if (isPecDeckSpot()) {
                    repCycle = (repCycle + tpf / 2.80f) % 1.0f;
                    float contraction = com.irontitan.jme.exercise.PecDeckController.evaluateFlyContractionCurve(repCycle);
                    anim.setManualPoseMode(true);
                    anim.clearManualTargets();
                    com.irontitan.jme.exercise.PecDeckController.applyMachineArms(
                            activePecPivotL, activePecPivotR, activePecWeightStack, contraction);
                    com.irontitan.jme.exercise.PecDeckController.applySharedSeatedFlyPose(
                            anim, contraction, getCharacterScale(instance), 1f, 1f);
                } else {
                    anim.setManualPoseMode(false);
                    anim.setLocomotionState(chosenAnim);
                    // Synchronize root Y & Z offset cleanly for outdoor street-workout pull-ups & dips!
                    if (chosenAnim == AnimState.PULL_UP) {
                        repCycle = (repCycle + tpf * 3.0f) % FastMath.TWO_PI;
                        float pull01 = (FastMath.sin(repCycle) + 1f) * 0.5f;
                        posOut.y = spot.getActivePos().y + pull01 * 0.44f;
                        posOut.z = spot.getActivePos().z - 0.13f;
                    } else if (chosenAnim == AnimState.DIPS) {
                        repCycle = (repCycle + tpf * 3.0f) % FastMath.TWO_PI;
                        float dip01 = (FastMath.sin(repCycle) + 1f) * 0.5f;
                        posOut.y = spot.getActivePos().y - dip01 * 0.26f;
                    }
                    if (spot.getPropKind() == PropKind.BARBELL_HANDS) {
                        syncBarbellToHands(instance);
                    } else if (spot.getPropKind() == PropKind.BARBELL_SHOULDERS) {
                        syncBarbellToRearShoulders(instance, spot.getActiveYaw());
                    }
                    if (activeBagPivot != null) {
                        bagPhase += tpf * 5.5f;
                        float swing = FastMath.sin(bagPhase) * 0.14f;
                        activeBagPivot.setLocalRotation(new Quaternion().fromAngles(-Math.abs(swing), 0f, swing * 0.4f));
                    }
                }

                if (phaseTimer >= activeSetDuration) {
                    setsRemaining--;
                    setJustCompleted = spot.isExerciseSpot();
                    if (setsRemaining > 0 && spot.isExerciseSpot()) {
                        phase = Phase.BETWEEN_SETS_REST;
                        phaseTimer = 0f;
                        detachAllProps();
                        restoreRackedStationVisuals();
                        resetPecDeckVisuals();
                        if (activeBagPivot != null) {
                            activeBagPivot.setLocalRotation(new Quaternion());
                        }
                        if (!spot.isSupineBench()) {
                            // Subtle phone or bottle check during short rest between sets
                            if (spot.getCategory() == GymActivitySpot.SpotCategory.WEIGHTLIFTING
                                    || spot.getCategory() == GymActivitySpot.SpotCategory.COMBAT) {
                                attachShakerProp(instance);
                            }
                        }
                    } else {
                        phase = Phase.DISMOUNTING;
                        phaseTimer = 0f;
                        detachAllProps();
                        restoreRackedStationVisuals();
                        resetPecDeckVisuals();
                        if (activeBagPivot != null) {
                            activeBagPivot.setLocalRotation(new Quaternion());
                        }
                    }
                }
            }
            case BETWEEN_SETS_REST -> {
                if (spot.isSupineBench()) {
                    // Sit upright briefly or rest hands cleanly above chest while reracked
                    posOut.set(spot.getActivePos());
                    yawPitchOut[0] = spot.getActiveYaw();
                    yawPitchOut[1] = spot.getActivePitch();
                    anim.setManualPoseMode(true);
                    anim.clearManualTargets();
                    applySupineBenchPose(anim, 0.85f, 1f);
                } else {
                    posOut.set(spot.getActivePos());
                    yawPitchOut[0] = spot.getActiveYaw();
                    yawPitchOut[1] = 0f;
                    anim.setManualPoseMode(false);
                    boolean seatedMachine = (chosenAnim == AnimState.LAT_PULLDOWN
                            || chosenAnim == AnimState.CHEST_PRESS_SEATED
                            || chosenAnim == AnimState.PEC_DECK
                            || chosenAnim == AnimState.LEG_EXTENSION
                            || chosenAnim == AnimState.LEG_PRESS
                            || chosenAnim == AnimState.ROWING
                            || chosenAnim == AnimState.CYCLING);
                    anim.setLocomotionState(seatedMachine ? AnimState.SITTING_IDLE : AnimState.DRINKING);
                }

                if (phaseTimer >= betweenSetRestDuration) {
                    phase = Phase.ACTIVE_SET;
                    phaseTimer = 0f;
                    repCycle = 0f;
                    equipPropsForActiveSet(instance);
                }
            }
            case DISMOUNTING -> {
                float t = smoothStep(phaseTimer / DISMOUNT_DURATION);
                posOut.interpolateLocal(spot.getActivePos(), spot.getApproachPos(), t);
                yawPitchOut[0] = lerpAngle(spot.getActiveYaw(), mountStartYaw, t);
                yawPitchOut[1] = FastMath.interpolateLinear(t, spot.getActivePitch(), 0f);

                if (spot.isSupineBench()) {
                    anim.setManualPoseMode(true);
                    anim.clearManualTargets();
                    applySupineBenchPose(anim, 0f, 1f - t);
                } else {
                    anim.setManualPoseMode(false);
                    anim.setLocomotionState(t > 0.45f ? AnimState.WALKING : AnimState.IDLE);
                }

                if (phaseTimer >= DISMOUNT_DURATION) {
                    posOut.set(spot.getApproachPos().x, 0f, spot.getApproachPos().z);
                    yawPitchOut[1] = 0f;
                    anim.setManualPoseMode(false);
                    anim.setPelvisDrop(0f);
                    anim.setLocomotionState(AnimState.IDLE);
                    resetPecDeckVisuals();
                    activePecPivotL = null;
                    activePecPivotR = null;
                    activePecWeightStack = null;
                    phase = Phase.NONE;
                    spot = null;
                    activeBagPivot = null;
                    finished = true;
                }
            }
            default -> {}
        }
    }

    private void locateSceneStationHooks(GymActivitySpot targetSpot) {
        hiddenRackedBar = null;
        hiddenRackedPlateL = null;
        hiddenRackedPlateR = null;
        activeBagPivot = null;
        activePecPivotL = null;
        activePecPivotR = null;
        activePecWeightStack = null;
        if (worldRoot == null || targetSpot.getSceneNodeName() == null) {
            return;
        }
        Spatial s = worldRoot.getChild(targetSpot.getSceneNodeName());
        if (!(s instanceof Node stationNode)) {
            return;
        }
        if (targetSpot.isSupineBench()) {
            hiddenRackedBar = stationNode.getChild("BarbellGroup");
        } else if (targetSpot.getPropKind() == PropKind.BARBELL_HANDS && "DeadliftPlatform_1".equals(targetSpot.getSceneNodeName())) {
            hiddenRackedBar = stationNode.getChild("DeadliftBar");
        } else if (targetSpot.getPropKind() == PropKind.BARBELL_SHOULDERS) {
            hiddenRackedBar = stationNode.getChild("Barbell");
            hiddenRackedPlateL = stationNode.getChild("PlateL");
            hiddenRackedPlateR = stationNode.getChild("PlateR");
        } else if ("PecDeckMachine_1".equals(targetSpot.getSceneNodeName())) {
            if (stationNode.getChild("FlyArmPivot_L") instanceof Node nL) activePecPivotL = nL;
            if (stationNode.getChild("FlyArmPivot_R") instanceof Node nR) activePecPivotR = nR;
            if (stationNode.getChild("WeightStackMoving") instanceof Node nW) activePecWeightStack = nW;
        } else if (targetSpot.getCategory() == GymActivitySpot.SpotCategory.COMBAT) {
            Spatial piv = stationNode.getChild("BagPivot");
            if (piv instanceof Node pn) {
                activeBagPivot = pn;
            }
        }
    }

    private boolean isPecDeckSpot() {
        return spot != null && "PecDeckMachine_1".equals(spot.getSceneNodeName()) && chosenAnim == AnimState.PEC_DECK;
    }

    private void resetPecDeckVisuals() {
        com.irontitan.jme.exercise.PecDeckController.applyMachineArms(
                activePecPivotL, activePecPivotR, activePecWeightStack, 0f);
    }

    private static float getCharacterScale(CharacterInstance instance) {
        if (instance != null && instance.getRootNode() != null && instance.getRootNode().getQuantity() > 0) {
            float sy = instance.getRootNode().getChild(0).getLocalScale().y;
            if (sy > 1e-4f) return sy;
        }
        return 1.0f;
    }

    private void equipPropsForActiveSet(CharacterInstance instance) {
        detachAllProps();
        if (spot == null) {
            return;
        }
        switch (spot.getPropKind()) {
            case BARBELL_HANDS -> {
                setRackedVisible(false);
                if (worldRoot != null && propBarbell.getParent() != worldRoot) {
                    worldRoot.attachChild(propBarbell);
                }
                propBarbell.setCullHint(CullHint.Inherit);
            }
            case BARBELL_SHOULDERS -> {
                setRackedVisible(false);
                if (worldRoot != null && propBarbell.getParent() != worldRoot) {
                    worldRoot.attachChild(propBarbell);
                }
                propBarbell.setCullHint(CullHint.Inherit);
                syncBarbellToRearShoulders(instance, spot.getActiveYaw());
            }
            case DUMBBELLS_BOTH -> {
                Node hL = getAttach(instance, "hand_l");
                Node hR = getAttach(instance, "hand_r");
                if (hL != null) {
                    propDbLeft.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, 0f));
                    propDbLeft.setLocalTranslation(0f, 0.05f, 0.02f);
                    hL.attachChild(propDbLeft);
                }
                if (hR != null) {
                    propDbRight.setLocalRotation(new Quaternion().fromAngles(0f, FastMath.HALF_PI, 0f));
                    propDbRight.setLocalTranslation(0f, 0.05f, 0.02f);
                    hR.attachChild(propDbRight);
                }
            }
            case SHAKE_CUP -> {
                if (chosenAnim == AnimState.SITTING_PHONE || chosenAnim == AnimState.USING_PHONE) {
                    attachPhoneProp(instance);
                } else {
                    attachShakerProp(instance);
                }
            }
            case SMARTPHONE -> {
                if (chosenAnim == AnimState.SITTING_PHONE || chosenAnim == AnimState.USING_PHONE) {
                    attachPhoneProp(instance);
                }
            }
            case NONE -> {}
        }
    }

    private void syncBarbellToHands(CharacterInstance instance) {
        boolean okL = getJointWorldPos(instance, "middle_01_l", handL) || getJointWorldPos(instance, "hand_l", handL);
        boolean okR = getJointWorldPos(instance, "middle_01_r", handR) || getJointWorldPos(instance, "hand_r", handR);
        if (!okL || !okR) {
            return;
        }
        barCenter.set(handL).addLocal(handR).multLocal(0.5f);
        if (spot != null && "DeadliftPlatform_1".equals(spot.getSceneNodeName())) {
            barCenter.y = Math.max(com.irontitan.jme.exercise.DeadliftController.BAR_REST_Y, barCenter.y - 0.012f);
            propBarbell.setLocalRotation(new Quaternion().fromAngleAxis(spot.getActiveYaw(), Vector3f.UNIT_Y));
            propBarbell.setLocalTranslation(barCenter);
            return;
        }
        barCenter.y += 0.015f;
        barAxis.set(handR).subtractLocal(handL);
        if (barAxis.lengthSquared() > 1e-4f) {
            barAxis.normalizeLocal();
            Vector3f fwd = barAxis.cross(Vector3f.UNIT_Y).normalizeLocal();
            Vector3f orthoUp = fwd.cross(barAxis).normalizeLocal();
            barRot.fromAxes(barAxis, orthoUp, fwd);
            propBarbell.setLocalRotation(barRot);
        }
        propBarbell.setLocalTranslation(barCenter);
    }

    /**
     * Positions the squat barbell cleanly behind the character's neck across the upper trapezius
     * in world space, independent of joint local-axis orientation differences between male/female rigs.
     */
    private void syncBarbellToRearShoulders(CharacterInstance instance, float charYaw) {
        if (!getJointWorldPos(instance, "spine_03", barCenter)) {
            return;
        }
        float fwdX = FastMath.sin(charYaw);
        float fwdZ = FastMath.cos(charYaw);
        // Slightly behind the upper spine (-forward * 0.11m) and up on the rear traps (+0.15m)
        barCenter.x -= fwdX * 0.11f;
        barCenter.y += 0.15f;
        barCenter.z -= fwdZ * 0.11f;
        propBarbell.setLocalTranslation(barCenter);
        barRot.fromAngleAxis(charYaw, Vector3f.UNIT_Y);
        propBarbell.setLocalRotation(barRot);
    }

    private void restoreRackedStationVisuals() {
        setRackedVisible(true);
    }

    private void setRackedVisible(boolean visible) {
        CullHint hint = visible ? CullHint.Inherit : CullHint.Always;
        if (hiddenRackedBar != null) hiddenRackedBar.setCullHint(hint);
        if (hiddenRackedPlateL != null) hiddenRackedPlateL.setCullHint(hint);
        if (hiddenRackedPlateR != null) hiddenRackedPlateR.setCullHint(hint);
    }

    private Node getAttach(CharacterInstance instance, String jointName) {
        SkinningControl sc = instance.getSkinningControl();
        return sc != null ? sc.getAttachmentsNode(jointName) : null;
    }

    private boolean getJointWorldPos(CharacterInstance instance, String jointName, Vector3f out) {
        SkinningControl sc = instance.getSkinningControl();
        if (sc == null || sc.getArmature() == null) {
            return false;
        }
        Joint j = sc.getArmature().getJoint(jointName);
        if (j == null) {
            return false;
        }
        Vector3f modelPos = j.getModelTransform().getTranslation();
        instance.getRootNode().getWorldTransform().transformVector(modelPos, out);
        return true;
    }

    private float computeBenchCurve(float p) {
        if (p < 0.40f) return smoothStep(p / 0.40f);
        if (p < 0.52f) return 1.0f;
        if (p < 0.90f) return 1.0f - smoothStep((p - 0.52f) / 0.38f);
        return 0.0f;
    }

    private void applySupineBenchPose(CharacterAnimationController anim, float lowerAmount, float lieBlend) {
        anim.setBoneCharEuler(BoneSlot.THIGH_L, 0.20f * lieBlend, 0f, 0.14f * lieBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 1.36f * lieBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.18f * lieBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, 0.20f * lieBlend, 0f, -0.14f * lieBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 1.36f * lieBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.18f * lieBlend, 0f, 0f);

        // Analytical 2-bone IK symmetrical overhand barbell grip matching BenchPressController
        float barCharY = FastMath.interpolateLinear(lowerAmount, 1.42f, 1.32f);
        float barCharZ = FastMath.interpolateLinear(lowerAmount, 0.46f, 0.17f);
        Vector3f fingerDir = new Vector3f(0f, 0.84f, 0.54f).normalizeLocal();
        Vector3f palmNormal = new Vector3f(0f, -0.54f, 0.84f).normalizeLocal();
        anim.solveArmIK(true, new Vector3f(0.35f, barCharY, barCharZ),
                new Vector3f(0.66f, -0.50f, -0.56f), fingerDir, palmNormal, 0.016f, lieBlend);
        anim.solveArmIK(false, new Vector3f(-0.35f, barCharY, barCharZ),
                new Vector3f(-0.66f, -0.50f, -0.56f), fingerDir, palmNormal, 0.016f, lieBlend);
        anim.setGripPose(true, 0.96f * lieBlend, 0.92f * lieBlend);
        anim.setGripPose(false, 0.96f * lieBlend, 0.92f * lieBlend);
    }

    private float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private float lerpAngle(float current, float target, float t) {
        float diff = target - current;
        while (diff > FastMath.PI) diff -= FastMath.TWO_PI;
        while (diff < -FastMath.PI) diff += FastMath.TWO_PI;
        return current + diff * t;
    }
}
