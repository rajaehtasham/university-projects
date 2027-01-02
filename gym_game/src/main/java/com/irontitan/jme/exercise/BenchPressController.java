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
 * Bench Press controller with analytical 2-bone arm IK bar-grip locking:
 * - Approaching beside the bench
 * - Lying supine on bench pad with eyes beneath racked bar, knees bent & sneakers planted cleanly on floor
 * - Reaching up to racked bar -> establishing symmetrical overhand grip -> wrapping fingers & thumbs
 * - Unracking & stabilizing bar above chest -> smooth J-curve lower/chest pause/press to lockout
 * - Controlled rerack onto J-cups -> releasing grip & standing up cleanly
 */
public class BenchPressController implements ExerciseController {

    private static final float GRIP_HALF_WIDTH = 0.35f; // Symmetrical 0.70m competition bench grip on knurling
    private static final float BAR_RADIUS = 0.016f;

    private final Vector3f stationPos = new Vector3f();
    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f lieRootPos = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();

    private final Vector3f rackedBarPos = new Vector3f();
    private final Vector3f lockoutBarPos = new Vector3f();
    private final Vector3f chestBarPos = new Vector3f();
    private final Vector3f currentBarPos = new Vector3f();

    private final Vector3f gripWorldL = new Vector3f();
    private final Vector3f gripWorldR = new Vector3f();
    private final Vector3f gripCharL = new Vector3f();
    private final Vector3f gripCharR = new Vector3f();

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
        // Supine root: back rests cleanly on bench pad (y=0.55), eyes beneath racked bar (-0.36),
        // knees cleanly past front pad edge (+0.70) so sneakers plant flat on rubber floor clear of bench foot
        this.lieRootPos.set(sPos.x, 0.55f, sPos.z + 1.24f);
        this.exitPoint.set(sPos.x - 0.90f, 0f, sPos.z + 0.35f);

        // Exact world barbell positions matching GymEquipmentBuilder's BarbellGroup (0, 1.02, -0.45)
        this.rackedBarPos.set(sPos.x, 1.02f, sPos.z - 0.45f);
        this.lockoutBarPos.set(sPos.x, 1.01f, sPos.z - 0.23f);
        this.chestBarPos.set(sPos.x, 0.72f, sPos.z - 0.13f);
        this.currentBarPos.set(rackedBarPos);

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
                anim.setManualBlendRate(14.0f);
                // 0.00..0.60: lie down smoothly onto bench; 0.55..1.00: reach both arms up & grip racked bar
                float lieT = smoothStep(stateProgress / 0.62f);
                float reachT = smoothStep((stateProgress - 0.50f) / 0.50f);
                float gripT = smoothStep((stateProgress - 0.72f) / 0.28f);

                Vector3f pos = new Vector3f().interpolateLocal(approachPoint, lieRootPos, lieT);
                float pitch = FastMath.interpolateLinear(lieT, 0f, -FastMath.HALF_PI);
                float yaw = FastMath.interpolateLinear(lieT, getApproachYaw(), 0f);
                model.setRootTransform(pos, yaw, pitch);

                applySupineLegsAndTorso(anim, lieT);
                rerackBarbell(props);
                applyRelaxedSupineArms(anim, lieT);
                if (reachT > 0.01f) {
                    applyBarbellGripIK(anim, model, rackedBarPos, reachT, gripT);
                }
            }
            case READY -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(22.0f);
                model.setRootTransform(lieRootPos, 0f, -FastMath.HALF_PI);
                applySupineLegsAndTorso(anim, 1f);

                // 0.00..0.32: establish tight symmetrical grip on racked bar
                // 0.32..0.80: lift off J-cups & bring smoothly forward over upper chest
                // 0.80..1.00: stabilize bar squarely at lockout before rep 1 begins
                if (stateProgress < 0.32f) {
                    float tighten = smoothStep(stateProgress / 0.32f);
                    currentBarPos.set(rackedBarPos);
                    rerackBarbell(props);
                    applyBarbellGripIK(anim, model, currentBarPos, 1f, 0.75f + 0.25f * tighten);
                } else {
                    float unrackT = smoothStep((stateProgress - 0.32f) / 0.48f);
                    currentBarPos.interpolateLocal(rackedBarPos, lockoutBarPos, unrackT);
                    // Clear J-hook lip with a realistic subtle upward lift arc
                    currentBarPos.y += FastMath.sin(unrackT * FastMath.PI) * 0.035f;
                    unrackBarbell(props);
                    placeActiveBarbell(props, currentBarPos);
                    applyBarbellGripIK(anim, model, currentBarPos, 1f, 1f);
                }
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(28.0f);
                model.setRootTransform(lieRootPos, 0f, -FastMath.HALF_PI);
                applySupineLegsAndTorso(anim, 1f);

                float lowerAmount = computeBenchLowerCurve(repCycleProgress);
                currentBarPos.interpolateLocal(lockoutBarPos, chestBarPos, lowerAmount);
                unrackBarbell(props);
                placeActiveBarbell(props, currentBarPos);
                applyBarbellGripIK(anim, model, currentBarPos, 1f, 1f);
            }
            case COMPLETING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(18.0f);
                model.setRootTransform(lieRootPos, 0f, -FastMath.HALF_PI);
                applySupineLegsAndTorso(anim, 1f);

                // 0.00..0.65: guide barbell back onto J-hooks; 0.65..1.00: release grip & lower arms
                if (stateProgress < 0.65f) {
                    float rackT = smoothStep(stateProgress / 0.65f);
                    currentBarPos.interpolateLocal(lockoutBarPos, rackedBarPos, rackT);
                    currentBarPos.y += FastMath.sin(rackT * FastMath.PI) * 0.03f;
                    unrackBarbell(props);
                    placeActiveBarbell(props, currentBarPos);
                    applyBarbellGripIK(anim, model, currentBarPos, 1f, 1f);
                } else {
                    float releaseT = smoothStep((stateProgress - 0.65f) / 0.35f);
                    rerackBarbell(props);
                    applyRelaxedSupineArms(anim, 1f);
                    applyBarbellGripIK(anim, model, rackedBarPos, 1f - releaseT, 1f - releaseT);
                }
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                anim.setManualBlendRate(12.0f);
                float t = smoothStep(stateProgress);
                Vector3f pos = new Vector3f().interpolateLocal(lieRootPos, exitPoint, t);
                float pitch = FastMath.interpolateLinear(t, -FastMath.HALF_PI, 0f);
                float yaw = FastMath.interpolateLinear(t, 0f, FastMath.HALF_PI);
                model.setRootTransform(pos, yaw, pitch);
                applySupineLegsAndTorso(anim, 1f - t);
                applyRelaxedSupineArms(anim, 1f - t);
                rerackBarbell(props);
            }
            default -> {}
        }
    }

    /**
     * 0..0.40: controlled eccentric lower to chest (0 -> 1)
     * 0.40..0.52: brief athletic pause at chest (1)
     * 0.52..0.90: smooth concentric press to lockout (1 -> 0)
     * 0.90..1.00: lockout stabilization pause (0)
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

    private void applySupineLegsAndTorso(CharacterAnimationController anim, float lieBlend) {
        // When supine (pitch = -90 deg), +rx on thigh/calf bends legs DOWNWARD to plant soles cleanly on y=0
        anim.setBoneCharEuler(BoneSlot.THIGH_L, 0.12f * lieBlend, 0f, 0.22f * lieBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 1.12f * lieBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.24f * lieBlend, 0f, 0f);

        anim.setBoneCharEuler(BoneSlot.THIGH_R, 0.12f * lieBlend, 0f, -0.22f * lieBlend);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 1.12f * lieBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.24f * lieBlend, 0f, 0f);

        // Subtle athletic scapular retraction & chest arch on the bench pad
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.04f * lieBlend, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, 0.05f * lieBlend, 0f, 0f);
    }

    private void applyRelaxedSupineArms(CharacterAnimationController anim, float blend) {
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.15f * blend, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.16f * blend);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.32f);
        anim.setGripPose(true, 0.15f, 0.15f);

        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.15f * blend, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.16f * blend);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.32f);
        anim.setGripPose(false, 0.15f, 0.15f);
    }

    /**
     * Analytically locks both palms symmetrically at ±0.35m on the barbell shaft with true overhand
     * pronated grip (palms facing ceiling into bar, fingers wrapping over bar, thumbs opposing inward)
     * and natural ~45-degree tucked elbow poles.
     */
    private void applyBarbellGripIK(CharacterAnimationController anim, PlayerModel model,
                                    Vector3f barWorldPos, float ikBlend, float gripCurl) {
        // Character lies supine facing +Y with +X = character Left, -X = character Right
        gripWorldL.set(barWorldPos.x + GRIP_HALF_WIDTH, barWorldPos.y, barWorldPos.z);
        gripWorldR.set(barWorldPos.x - GRIP_HALF_WIDTH, barWorldPos.y, barWorldPos.z);
        model.worldToCharSpace(gripWorldL, gripCharL);
        model.worldToCharSpace(gripWorldR, gripCharR);

        // Strong neutral-stacked overhand pronated bench grip in character space:
        // fingers angle slightly up & over bar (no backward wrist hyperextension!), palm presses
        // solidly up into bar shaft, and thumbs wrap around the bar pointing inward toward center
        Vector3f fingerDir = new Vector3f(0f, 0.84f, 0.54f).normalizeLocal();
        Vector3f palmNormal = new Vector3f(0f, -0.54f, 0.84f).normalizeLocal();
        // Natural ~45-degree tucked elbow poles (outward ±X, toward hips -Y, down toward floor -Z)
        Vector3f poleL = new Vector3f(0.66f, -0.50f, -0.56f);
        Vector3f poleR = new Vector3f(-0.66f, -0.50f, -0.56f);

        anim.solveArmIK(true, gripCharL, poleL, fingerDir, palmNormal, BAR_RADIUS, ikBlend);
        anim.solveArmIK(false, gripCharR, poleR, fingerDir, palmNormal, BAR_RADIUS, ikBlend);

        float curl = FastMath.clamp(gripCurl, 0f, 1f);
        anim.setGripPose(true, 0.96f * curl, 0.92f * curl);
        anim.setGripPose(false, 0.96f * curl, 0.92f * curl);
    }

    private void placeActiveBarbell(ExerciseProps props, Vector3f worldPos) {
        props.getActiveBarbell().setLocalRotation(Quaternion.IDENTITY);
        props.getActiveBarbell().setLocalTranslation(worldPos);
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
