package com.irontitan.jme.exercise;

import com.irontitan.audio.SoundFX;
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
 * Phase 5 Realistic Pec Deck / Butterfly Chest Fly Exercise Controller:
 * - Smoothly approaches, aligns, sits centered on SeatPad (feet flat on floor, back flush against BackPad),
 *   and reaches symmetrically to wrap fingers & thumbs cleanly around the vertical rubber handles
 * - Drives both overhead cam pivot assemblies (FlyArmPivot_L & FlyArmPivot_R) and the rear sliding
 *   weight stack carriage (WeightStackMoving) in exact mechanical synchrony with the player's arms
 * - Locks both palms via analytical 2-bone IK directly onto the moving vertical FlyGrip handles
 *   throughout concentric close, peak chest squeeze hold, and controlled eccentric return
 * - Cleanly returns arms to open rest, releases handles, stands up clear of the machine on exit
 */
public final class PecDeckController implements ExerciseController {

    // Exact mechanical constants matching GymEquipmentBuilder.buildPecDeckMachine
    public static final float PIVOT_HALF_X = 0.26f;
    public static final float PIVOT_Y = 1.88f;
    public static final float PIVOT_Z = 0.34f;
    public static final float GRIP_LOCAL_X = 0.37f;
    public static final float GRIP_LOCAL_Y = -0.795f; // World Y = 1.085m (aligned with seated shoulders!)
    public static final float GRIP_LOCAL_Z = 0.12f;
    public static final float HANDLE_RADIUS = 0.022f;
    public static final float MAX_SWEEP_ANGLE = 1.68f; // ~96 deg inward sweep -> grips meet ~20cm apart cleanly in front of sternum!
    public static final float WEIGHT_TRAVEL_Y = 0.28f;

    public static final float SEATED_PELVIS_DROP = 0.37f;

    private final Vector3f stationPos = new Vector3f();
    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f seatedRootPos = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();

    private Node flyPivotL;
    private Node flyPivotR;
    private Node weightStackMoving;

    private float entryYaw = FastMath.PI;
    private float currentContraction = 0f;
    private boolean playedConcentricSound = false;
    private float verifyFrozenRepProgress = -1f;

    private final Quaternion rotL = new Quaternion();
    private final Quaternion rotR = new Quaternion();
    private final Vector3f gripWorldL = new Vector3f();
    private final Vector3f gripWorldR = new Vector3f();
    private final Vector3f gripCharL = new Vector3f();
    private final Vector3f gripCharR = new Vector3f();
    private final Vector3f shoulderCharL = new Vector3f();
    private final Vector3f shoulderCharR = new Vector3f();
    private final Quaternion tmpRot = new Quaternion();

    @Override
    public ExerciseType getType() {
        return ExerciseType.PEC_DECK;
    }

    @Override
    public void begin(Node stationNode, Vector3f sPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.stationPos.set(sPos);
        // Machine faces +Z (South); stand in front of seat, sit centered on SeatPad (z=+0.35), back flush on BackPad (+0.195)!
        this.approachPoint.set(sPos.x, 0f, sPos.z + 1.38f);
        this.seatedRootPos.set(sPos.x, 0f, sPos.z + 0.34f);
        this.exitPoint.set(sPos.x, 0f, sPos.z + 1.48f);

        this.flyPivotL = findSubNode(stationNode, "FlyArmPivot_L");
        this.flyPivotR = findSubNode(stationNode, "FlyArmPivot_R");
        this.weightStackMoving = findSubNode(stationNode, "WeightStackMoving");

        this.entryYaw = player != null ? player.getFacingYaw() : FastMath.PI;
        this.currentContraction = 0f;
        this.playedConcentricSound = false;
        this.verifyFrozenRepProgress = -1f;
        applyMachineMechanics(0f);
    }

    /** Optional verification helper (--verify-pecdeck) to freeze an exact fly contraction angle cleanly. */
    public void setVerifyContraction(float repProgress01) {
        this.verifyFrozenRepProgress = repProgress01;
    }

    @Override
    public void updatePose(ExerciseState state, float stateProgress, float repCycleProgress, float tpf,
                           PlayerController player, PlayerModel model, ExerciseProps props) {
        CharacterAnimationController anim = model.getAnimController();
        anim.clearManualTargets();

        switch (state) {
            case APPROACHING -> {
                anim.setManualPoseMode(false);
                if (player != null) {
                    entryYaw = player.getFacingYaw();
                }
                model.setRootTransform(player.getPosition(), player.getFacingYaw(), 0f);
                applyMachineMechanics(0f);
            }
            case POSITIONING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(12.0f);
                // 0.00..0.55: step cleanly onto seat & turn forward (yaw = 0); 0.55..1.00: reach out & establish handle grip
                float sitT = smoothStep(FastMath.clamp(stateProgress / 0.55f, 0f, 1f));
                float reachT = smoothStep(FastMath.clamp((stateProgress - 0.50f) / 0.50f, 0f, 1f));

                Vector3f pos = new Vector3f().interpolateLocal(approachPoint, seatedRootPos, sitT);
                float yaw = lerpAngle(entryYaw, 0f, smoothStep(FastMath.clamp(stateProgress / 0.45f, 0f, 1f)));
                model.setRootTransform(pos, yaw, 0f);
                if (player != null) {
                    player.getPosition().set(pos);
                    player.setFacingYaw(yaw);
                }

                applySeatedPosture(anim, sitT, 0f);
                applyMachineMechanics(0f);
                if (reachT > 0.01f) {
                    applyRelaxedSeatedArms(anim, sitT);
                    applyFlyHandleGripIK(anim, model, 0f, reachT, reachT * 0.90f);
                } else {
                    applyRelaxedSeatedArms(anim, sitT);
                }
            }
            case READY -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(14.0f);
                model.setRootTransform(seatedRootPos, 0f, 0f);
                if (player != null) {
                    player.getPosition().set(seatedRootPos);
                    player.setFacingYaw(0f);
                }
                applyMachineMechanics(0f);
                applySeatedPosture(anim, 1f, 0f);
                applyFlyHandleGripIK(anim, model, 0f, 1f, 0.96f);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(16.0f);
                model.setRootTransform(seatedRootPos, 0f, 0f);
                if (player != null) {
                    player.getPosition().set(seatedRootPos);
                    player.setFacingYaw(0f);
                }

                float p = (verifyFrozenRepProgress >= 0f) ? verifyFrozenRepProgress : repCycleProgress;
                float contraction = evaluateFlyContractionCurve(p);
                currentContraction = contraction;

                // Subtle synchronized cable slide sound right as concentric pull begins
                if (verifyFrozenRepProgress < 0f) {
                    if (p >= 0.04f && p < 0.15f && !playedConcentricSound) {
                        playedConcentricSound = true;
                        SoundFX.playCableMachineSlide();
                    } else if (p > 0.90f) {
                        playedConcentricSound = false;
                    }
                }

                applyMachineMechanics(contraction);
                applySeatedPosture(anim, 1f, contraction);
                applyFlyHandleGripIK(anim, model, contraction, 1f, 0.96f);
            }
            case COMPLETING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(12.0f);
                model.setRootTransform(seatedRootPos, 0f, 0f);
                // 0.00..0.55: return handles smoothly to open rest; 0.55..1.00: open grip & lower arms naturally to lap
                if (stateProgress < 0.55f) {
                    float retT = smoothStep(stateProgress / 0.55f);
                    float c = FastMath.interpolateLinear(retT, currentContraction, 0f);
                    applyMachineMechanics(c);
                    applySeatedPosture(anim, 1f, c);
                    applyFlyHandleGripIK(anim, model, c, 1f, 0.95f);
                } else {
                    float relT = smoothStep((stateProgress - 0.55f) / 0.45f);
                    applyMachineMechanics(0f);
                    applySeatedPosture(anim, 1f, 0f);
                    applyRelaxedSeatedArms(anim, 1f);
                    applyFlyHandleGripIK(anim, model, 0f, 1f - relT, (1f - relT) * 0.90f);
                }
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(11.0f);
                float t = smoothStep(stateProgress);
                Vector3f pos = new Vector3f().interpolateLocal(seatedRootPos, exitPoint, t);
                model.setRootTransform(pos, 0f, 0f);
                if (player != null) {
                    player.getPosition().set(pos);
                    player.setFacingYaw(0f);
                }
                applyMachineMechanics(0f);
                applySeatedPosture(anim, 1f - t, 0f);
                applyRelaxedSeatedArms(anim, 1f - t);
            }
            default -> {}
        }
    }

    /**
     * Biomechanically authentic chest fly tempo curve:
     * - 0.00..0.42: Controlled concentric closing movement (0 -> 1)
     * - 0.42..0.56: Brief peak pectoral contraction squeeze hold (1)
     * - 0.56..0.94: Slow, controlled eccentric opening stretch (1 -> 0)
     * - 0.94..1.00: Brief open starting-position pause before next rep (0)
     */
    public static float evaluateFlyContractionCurve(float p) {
        float t = FastMath.clamp(p, 0f, 1f);
        if (t < 0.42f) {
            return smoothStep(t / 0.42f);
        }
        if (t < 0.56f) {
            return 1.0f;
        }
        if (t < 0.94f) {
            return 1.0f - smoothStep((t - 0.56f) / 0.38f);
        }
        return 0.0f;
    }

    /**
     * Rotates both overhead cam pivot assemblies symmetrically inward and slides the rear
     * selected weight stack plates smoothly upward along the chrome guide rods.
     */
    public static void applyMachineArms(Node pivotL, Node pivotR, Node movingStack, float contraction01) {
        float c = FastMath.clamp(contraction01, 0f, 1f);
        float angle = c * MAX_SWEEP_ANGLE;
        // Left arm (+X) rotates negatively around +Y to sweep inward & forward; Right arm (-X) rotates positively!
        if (pivotL != null) {
            pivotL.setLocalRotation(new Quaternion().fromAngleAxis(-angle, Vector3f.UNIT_Y));
        }
        if (pivotR != null) {
            pivotR.setLocalRotation(new Quaternion().fromAngleAxis(angle, Vector3f.UNIT_Y));
        }
        if (movingStack != null) {
            movingStack.setLocalTranslation(0f, c * WEIGHT_TRAVEL_Y, 0f);
        }
    }

    private void applyMachineMechanics(float contraction01) {
        float c = FastMath.clamp(contraction01, 0f, 1f);
        float angle = c * MAX_SWEEP_ANGLE;
        rotL.fromAngleAxis(-angle, Vector3f.UNIT_Y);
        rotR.fromAngleAxis(angle, Vector3f.UNIT_Y);
        if (flyPivotL != null) {
            flyPivotL.setLocalRotation(rotL);
        }
        if (flyPivotR != null) {
            flyPivotR.setLocalRotation(rotR);
        }
        if (weightStackMoving != null) {
            weightStackMoving.setLocalTranslation(0f, c * WEIGHT_TRAVEL_Y, 0f);
        }
    }

    /**
     * Natural athletic seated posture: glutes centered on SeatPad, upper back pressed firmly against
     * BackPad, chest proud & lifted during squeeze without shrugging shoulders, feet flat on gym mat.
     */
    private void applySeatedPosture(CharacterAnimationController anim, float sitBlend, float contraction) {
        anim.setPelvisDrop(SEATED_PELVIS_DROP * sitBlend);
        // Back solidly supported against backrest + subtle chest lift at peak pectoral squeeze!
        anim.setBoneCharEuler(BoneSlot.SPINE_01, (-0.03f - 0.02f * contraction) * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, (-0.04f - 0.04f * contraction) * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, (0.04f + 0.03f * contraction) * sitBlend, 0f, 0f);

        // Keep shoulders packed down & stable (avoid excessive shoulder elevation!), slight natural protraction at peak squeeze
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, (0.06f - 0.14f * contraction) * sitBlend, -0.04f * sitBlend);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, (-0.06f + 0.14f * contraction) * sitBlend, 0.04f * sitBlend);

        // Balanced seated stance: knees flexed ~85 deg, feet planted flat & comfortably wide on floor
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -1.45f * sitBlend, 0.06f * sitBlend, 0.11f * sitBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 1.45f * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, 0.0f, 0f, 0f);

        anim.setBoneCharEuler(BoneSlot.THIGH_R, -1.45f * sitBlend, -0.06f * sitBlend, -0.11f * sitBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 1.45f * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.0f, 0f, 0f);
    }

    private void applyRelaxedSeatedArms(CharacterAnimationController anim, float sitBlend) {
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.24f * sitBlend, -0.06f * sitBlend, -CharacterAnimationController.ARM_DOWN_Z + 0.14f * sitBlend);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 1.05f * sitBlend);
        anim.setGripPose(true, 0.18f, 0.14f);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.24f * sitBlend, 0.06f * sitBlend, CharacterAnimationController.ARM_DOWN_Z - 0.14f * sitBlend);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 1.05f * sitBlend);
        anim.setGripPose(false, 0.18f, 0.14f);
    }

    /**
     * Analytically locks both palms directly onto the exact rotated world positions of FlyGrip_L and FlyGrip_R,
     * keeping thumbs pointing straight up along the vertical handles, wrists straight/neutral,
     * fingers wrapped cleanly around the rubber grips, and elbows gliding symmetrically in the chest fly arc!
     */
    private void applyFlyHandleGripIK(CharacterAnimationController anim, PlayerModel model,
                                      float contraction, float ikBlend, float gripCurl) {
        float angle = FastMath.clamp(contraction, 0f, 1f) * MAX_SWEEP_ANGLE;
        rotL.fromAngleAxis(-angle, Vector3f.UNIT_Y);
        rotR.fromAngleAxis(angle, Vector3f.UNIT_Y);

        // Exact analytical world positions of FlyGrip_L and FlyGrip_R (zero scene-graph frame lag!)
        Vector3f offL = rotL.mult(new Vector3f(GRIP_LOCAL_X, GRIP_LOCAL_Y, GRIP_LOCAL_Z));
        Vector3f offR = rotR.mult(new Vector3f(-GRIP_LOCAL_X, GRIP_LOCAL_Y, GRIP_LOCAL_Z));
        gripWorldL.set(stationPos.x + PIVOT_HALF_X + offL.x, PIVOT_Y + offL.y, stationPos.z + PIVOT_Z + offL.z);
        gripWorldR.set(stationPos.x - PIVOT_HALF_X + offR.x, PIVOT_Y + offR.y, stationPos.z + PIVOT_Z + offR.z);

        model.worldToCharSpace(gripWorldL, gripCharL);
        model.worldToCharSpace(gripWorldR, gripCharR);

        // Evaluate live seated shoulders so wrist orientation aligns cleanly with each arm's fly direction (zero wrist kink!)
        anim.evaluateUpperBodyTarget(BoneSlot.UPPERARM_L, shoulderCharL, tmpRot);
        anim.evaluateUpperBodyTarget(BoneSlot.UPPERARM_R, shoulderCharR, tmpRot);

        Vector3f dirL = new Vector3f(gripCharL.x - shoulderCharL.x, 0f, gripCharL.z - shoulderCharL.z);
        if (dirL.lengthSquared() < 1e-4f) dirL.set(0f, 0f, 1f);
        else dirL.normalizeLocal();
        Vector3f dirR = new Vector3f(gripCharR.x - shoulderCharR.x, 0f, gripCharR.z - shoulderCharR.z);
        if (dirR.lengthSquared() < 1e-4f) dirR.set(0f, 0f, 1f);
        else dirR.normalizeLocal();

        // Vertical handle grip frames: fHat along forearm into handle, pHat inward pushing handle -> hColZ = +Y (thumbs UP!)
        Vector3f fHatL = dirL;
        Vector3f pHatL = new Vector3f(-dirL.z, 0f, dirL.x).normalizeLocal();
        Vector3f fHatR = dirR;
        Vector3f pHatR = new Vector3f(dirR.z, 0f, -dirR.x).normalizeLocal();

        // Smooth wide athletic chest-fly elbow poles (elbows slightly below shoulders & gliding outward in semicircular arc!)
        float outFlare = FastMath.interpolateLinear(contraction, 0.72f, 0.92f);
        float backPull = FastMath.interpolateLinear(contraction, -0.58f, -0.22f);
        Vector3f poleL = new Vector3f(outFlare, -0.34f, backPull);
        Vector3f poleR = new Vector3f(-outFlare, -0.34f, backPull);

        anim.solveArmIK(true, gripCharL, poleL, fHatL, pHatL, HANDLE_RADIUS, ikBlend);
        anim.solveArmIK(false, gripCharR, poleR, fHatR, pHatR, HANDLE_RADIUS, ikBlend);

        float curl = FastMath.clamp(gripCurl, 0f, 1f);
        anim.setGripPose(true, 0.95f * curl, 0.88f * curl);
        anim.setGripPose(false, 0.95f * curl, 0.88f * curl);
    }

    /**
     * Shared analytical seated chest-fly pose & vertical handle IK (used by NPCs on PecDeckMachine_1
     * so NPC hands stay locked onto the exact same rotating FlyGrip_L/R handles as the player).
     */
    public static void applySharedSeatedFlyPose(CharacterAnimationController anim, float contraction01,
                                                float charScale, float sitBlend, float ikBlend) {
        float c = FastMath.clamp(contraction01, 0f, 1f);
        float s = Math.max(0.75f, charScale);

        anim.setPelvisDrop(SEATED_PELVIS_DROP * sitBlend);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, (-0.03f - 0.02f * c) * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, (-0.04f - 0.04f * c) * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, (0.04f + 0.03f * c) * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, (0.06f - 0.14f * c) * sitBlend, -0.04f * sitBlend);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, (-0.06f + 0.14f * c) * sitBlend, 0.04f * sitBlend);
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -1.45f * sitBlend, 0.06f * sitBlend, 0.11f * sitBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 1.45f * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, 0f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, -1.45f * sitBlend, -0.06f * sitBlend, -0.11f * sitBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 1.45f * sitBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, 0f, 0f, 0f);

        float angle = c * MAX_SWEEP_ANGLE;
        Quaternion qL = new Quaternion().fromAngleAxis(-angle, Vector3f.UNIT_Y);
        Quaternion qR = new Quaternion().fromAngleAxis(angle, Vector3f.UNIT_Y);
        Vector3f offL = qL.mult(new Vector3f(GRIP_LOCAL_X, GRIP_LOCAL_Y, GRIP_LOCAL_Z));
        Vector3f offR = qR.mult(new Vector3f(-GRIP_LOCAL_X, GRIP_LOCAL_Y, GRIP_LOCAL_Z));
        // Seated root is at (stationX, 0, stationZ + PIVOT_Z) facing +Z -> char-space grip = (pivotOff + rotOff) / charScale
        Vector3f gCharL = new Vector3f(PIVOT_HALF_X + offL.x, PIVOT_Y + offL.y, offL.z).divideLocal(s);
        Vector3f gCharR = new Vector3f(-PIVOT_HALF_X + offR.x, PIVOT_Y + offR.y, offR.z).divideLocal(s);

        Vector3f shL = new Vector3f();
        Vector3f shR = new Vector3f();
        Quaternion qTmp = new Quaternion();
        anim.evaluateUpperBodyTarget(BoneSlot.UPPERARM_L, shL, qTmp);
        anim.evaluateUpperBodyTarget(BoneSlot.UPPERARM_R, shR, qTmp);

        Vector3f dirL = new Vector3f(gCharL.x - shL.x, 0f, gCharL.z - shL.z);
        if (dirL.lengthSquared() < 1e-4f) dirL.set(0f, 0f, 1f); else dirL.normalizeLocal();
        Vector3f dirR = new Vector3f(gCharR.x - shR.x, 0f, gCharR.z - shR.z);
        if (dirR.lengthSquared() < 1e-4f) dirR.set(0f, 0f, 1f); else dirR.normalizeLocal();

        Vector3f pHatL = new Vector3f(-dirL.z, 0f, dirL.x).normalizeLocal();
        Vector3f pHatR = new Vector3f(dirR.z, 0f, -dirR.x).normalizeLocal();
        float outFlare = FastMath.interpolateLinear(c, 0.72f, 0.92f);
        float backPull = FastMath.interpolateLinear(c, -0.58f, -0.22f);

        anim.solveArmIK(true, gCharL, new Vector3f(outFlare, -0.34f, backPull), dirL, pHatL, HANDLE_RADIUS / s, ikBlend);
        anim.solveArmIK(false, gCharR, new Vector3f(-outFlare, -0.34f, backPull), dirR, pHatR, HANDLE_RADIUS / s, ikBlend);
        anim.setGripPose(true, 0.94f * ikBlend, 0.88f * ikBlend);
        anim.setGripPose(false, 0.94f * ikBlend, 0.88f * ikBlend);
    }

    @Override
    public void cleanup(Node stationNode, ExerciseProps props, PlayerModel model) {
        applyMachineMechanics(0f);
        currentContraction = 0f;
        verifyFrozenRepProgress = -1f;
        if (model != null) {
            model.getAnimController().setManualPoseMode(false);
            model.getAnimController().setPelvisDrop(0f);
            model.setRootTransform(exitPoint, 0f, 0f);
        }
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
        return 0f;
    }

    private static Node findSubNode(Node root, String name) {
        if (root == null) {
            return null;
        }
        Spatial s = root.getChild(name);
        return (s instanceof Node n) ? n : null;
    }

    private static float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float lerpAngle(float from, float to, float t) {
        float diff = to - from;
        while (diff > FastMath.PI) diff -= FastMath.TWO_PI;
        while (diff < -FastMath.PI) diff += FastMath.TWO_PI;
        return from + diff * FastMath.clamp(t, 0f, 1f);
    }
}
