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
import com.jme3.scene.Spatial.CullHint;

/**
 * Biomechanically authentic Conventional Barbell Deadlift controller:
 *
 * Stage 1 – Setup:
 *   Approaches DeadliftPlatform_1, stands hip-width over midfoot behind the resting barbell,
 *   hinges hips back while knees flex slightly forward so shins approach bar, keeps spine neutral
 *   and braced, reaches straight down with extended arms, and grips the knurled shaft tightly.
 * Stage 2 – Initial Lift:
 *   Pulls slack out of bar, drives through legs (knee extension first while maintaining torso angle)
 *   until bar passes knees, then drives hips powerfully forward into lockout with bar staying close
 *   to legs along a vertical trajectory.
 * Stage 3 – Lockout:
 *   Stands tall and upright with neutral spine, extended hips/knees, settled shoulders, and controlled
 *   horizontal barbell (zero exaggerated backward lean).
 * Stage 4 – Controlled Lowering:
 *   Hinges hips backward first to clear knees, then flexes knees smoothly to return plates cleanly
 *   onto the oak/rubber platform with zero clipping or floating.
 * Stage 5 – Completion:
 *   Releases grip, restores the platform's resting DeadliftBar cleanly on the deck, rises to idle,
 *   and steps off the platform.
 */
public class DeadliftController implements ExerciseController {

    // Platform surface top Y = 0.062f; 25kg bumper radius = 0.225f -> resting shaft center Y = 0.287f
    public static final float PLATFORM_TOP_Y = 0.062f;
    public static final float BAR_REST_Y = 0.287f;

    // Anthropometric segment lengths calibrated to the 1.78m Universal Base Character rig
    private static final float THIGH_LEN = 0.43f;
    private static final float CALF_LEN = 0.43f;

    private final Vector3f stationPos = new Vector3f();
    private final Vector3f approachPoint = new Vector3f();
    private final Vector3f footAnchorPos = new Vector3f();
    private final Vector3f barRestWorldPos = new Vector3f();
    private final Vector3f exitPoint = new Vector3f();

    private final Vector3f handL = new Vector3f();
    private final Vector3f handR = new Vector3f();
    private final Vector3f rootScratch = new Vector3f();
    private final Vector3f barPosScratch = new Vector3f();
    private final Quaternion barRotScratch = new Quaternion();

    private Spatial restingPlatformBar;
    private boolean touchdownPlayedThisRep = false;
    private float lastRepPhase = 0f;

    @Override
    public ExerciseType getType() {
        return ExerciseType.BARBELL_DEADLIFT;
    }

    @Override
    public void begin(Node stationNode, Vector3f sPos, PlayerController player, PlayerModel model,
                      ExerciseProps props, Node worldRoot) {
        this.stationPos.set(sPos);
        // Platform is at (-7.2, 0, -9.4); DeadliftBar sits at local (0, 0.287, +0.12) -> world (-7.2, 0.287, -9.28)
        // Lifter stands facing +Z (toward open gym floor) with ankles ~0.16m behind the bar (midfoot directly under bar!)
        this.approachPoint.set(sPos.x, 0f, sPos.z + 1.45f);
        this.barRestWorldPos.set(sPos.x, BAR_REST_Y, sPos.z + 0.12f);
        this.footAnchorPos.set(sPos.x, PLATFORM_TOP_Y, sPos.z - 0.05f);
        this.exitPoint.set(sPos.x, 0f, sPos.z + 1.50f);

        this.restingPlatformBar = stationNode != null ? stationNode.getChild("DeadliftBar") : null;
        Node activeBar = props.getDeadliftBarbell();
        if (activeBar.getParent() != worldRoot) {
            worldRoot.attachChild(activeBar);
        }
        activeBar.setLocalTranslation(barRestWorldPos);
        activeBar.setLocalRotation(new Quaternion());
        activeBar.setCullHint(CullHint.Always);
        this.touchdownPlayedThisRep = false;
        this.lastRepPhase = 0f;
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
                showRestingBar(props);
            }
            case POSITIONING -> {
                // Step smoothly onto the oak deck behind the bar and face +Z
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(approachPoint, footAnchorPos, t);
                float yaw = lerpAngle(player.getFacingYaw(), 0f, t);
                model.setRootTransform(rootScratch, yaw, 0f);
                // Smoothly step into athletic hip-width stance and begin hinging down on second half
                float setupBlend = smoothStep((t - 0.45f) / 0.55f);
                applyDeadliftKinematics(anim, model, rootScratch, 0f, setupBlend, setupBlend * 0.85f);
                showRestingBar(props);
            }
            case READY -> {
                // Complete Stage 1 Setup: bend down to bar, tighten lats, wrap fingers around knurled shaft
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                float gripBlend = 0.85f + 0.15f * t;
                applyDeadliftKinematics(anim, model, footAnchorPos, 0f, 1.0f, gripBlend);
                activateLiftedBarAtRest(props);
                syncDeadliftBarToHands(model, props, false);
            }
            case EXERCISING -> {
                anim.setManualPoseMode(true);
                if (repCycleProgress < lastRepPhase) {
                    touchdownPlayedThisRep = false;
                }
                lastRepPhase = repCycleProgress;

                // Two-phase realistic conventional deadlift curve (separate hip & knee kinematics!)
                float[] kinematics = evaluateDeadliftCycle(repCycleProgress);
                float kneeProgress = kinematics[0];  // 0 = bent at floor, 1 = fully extended upright
                float hipProgress = kinematics[1];   // 0 = hinged at floor, 1 = locked out upright
                float slackTension = kinematics[2];  // 0..1 pre-pull brace

                applyDeadliftKinematicsSplit(anim, model, footAnchorPos, kneeProgress, hipProgress, 1.0f, slackTension);
                activateLiftedBarAtRest(props);
                boolean liftingOffFloor = repCycleProgress >= 0.08f && repCycleProgress <= 0.90f;
                syncDeadliftBarToHands(model, props, liftingOffFloor);

                // Play controlled plate touchdown thud right as plates return to rubber drop mats
                if (!touchdownPlayedThisRep && repCycleProgress >= 0.89f) {
                    touchdownPlayedThisRep = true;
                    SoundFX.playDeadliftTouchDown();
                }
            }
            case COMPLETING -> {
                // Stage 5 Completion: lower/keep bar resting on platform, open hands, rise smoothly to standing
                anim.setManualPoseMode(true);
                float t = smoothStep(stateProgress);
                showRestingBar(props);
                float downAmount = 1.0f - t;
                applyDeadliftKinematics(anim, model, footAnchorPos, 1.0f - downAmount, downAmount, Math.max(0f, 1f - t * 2.5f));
            }
            case EXITING -> {
                anim.setManualPoseMode(true);
                showRestingBar(props);
                float t = smoothStep(stateProgress);
                rootScratch.interpolateLocal(footAnchorPos, exitPoint, t);
                model.setRootTransform(rootScratch, 0f, 0f);
                // Smoothly relax from athletic stance to standing idle
                applyNeutralStandingRelax(anim, 1f - t);
            }
            default -> {}
        }
    }

    /**
     * Evaluates realistic conventional deadlift timing across [0..1]:
     * - 0.00..0.08: Pull slack out of bar (lats lock, slight chest brace, plates still on pad)
     * - 0.08..0.25: Floor to knee — primary leg drive (knees extend faster than torso opens)
     * - 0.25..0.44: Knee to lockout — coordinated hip drive brings torso upright & hips locked
     * - 0.44..0.56: Controlled upright lockout hold (neutral spine, no hyperextension)
     * - 0.56..0.73: Eccentric part 1 — hips push BACK first to clear knees cleanly
     * - 0.73..0.90: Eccentric part 2 — knees bend smoothly to set plates on platform under control
     * - 0.90..1.00: Floor touch & brace reset for next rep
     *
     * Returns {kneeExt01, hipExt01, tension01}.
     */
    public static float[] evaluateDeadliftCycle(float p) {
        if (p < 0.08f) {
            float t = smoothStep(p / 0.08f);
            return new float[]{0f, 0f, t};
        }
        if (p < 0.25f) {
            // Leg drive off the floor: knees extend 0 -> 0.68, hips open slightly 0 -> 0.22
            float t = smoothStep((p - 0.08f) / 0.17f);
            return new float[]{t * 0.68f, t * 0.22f, 1f};
        }
        if (p < 0.44f) {
            // Past knees to lockout: remaining knee extension 0.68 -> 1.0, strong hip thrust 0.22 -> 1.0
            float t = smoothStep((p - 0.25f) / 0.19f);
            return new float[]{0.68f + t * 0.32f, 0.22f + t * 0.78f, 1f};
        }
        if (p < 0.56f) {
            // Upright lockout hold
            return new float[]{1f, 1f, 1f};
        }
        if (p < 0.73f) {
            // Controlled lowering part 1: push hips BACK first (hips 1.0 -> 0.26, knees stay mostly straight 1.0 -> 0.72)
            float t = smoothStep((p - 0.56f) / 0.17f);
            return new float[]{1f - t * 0.28f, 1f - t * 0.74f, 1f};
        }
        if (p < 0.90f) {
            // Controlled lowering part 2: once bar clears knees, bend knees smoothly to return bar to floor
            float t = smoothStep((p - 0.73f) / 0.17f);
            return new float[]{0.72f * (1f - t), 0.26f * (1f - t), 1f - t * 0.35f};
        }
        // Floor touchdown pause & reset
        return new float[]{0f, 0f, 0.25f};
    }

    private void applyDeadliftKinematics(CharacterAnimationController anim, PlayerModel model,
                                         Vector3f baseFootPos, float lift01, float setupBlend, float gripBlend) {
        float kneeExt = FastMath.interpolateLinear(setupBlend, 1f, lift01);
        float hipExt = FastMath.interpolateLinear(setupBlend, 1f, lift01);
        applyDeadliftKinematicsSplit(anim, model, baseFootPos, kneeExt, hipExt, gripBlend, setupBlend * 0.5f);
    }

    /**
     * Core analytical deadlift kinematic solver (shared conceptually with NPC deadlift animation):
     * - Computes exact vertical pelvis drop AND backward hip shift from thigh/shin geometry
     *   so feet remain 100% flat & stationary on the oak platform (ZERO foot sliding or floating!).
     * - Keeps lumbar/thoracic spine straight & braced (neutral anatomical posture).
     * - Keeps arms fully extended vertically from shoulders directly to the knurled barbell grip.
     */
    private void applyDeadliftKinematicsSplit(CharacterAnimationController anim,
                                              PlayerModel model,
                                              Vector3f anchorFeetPos,
                                              float kneeExt01,
                                              float hipExt01,
                                              float gripBlend,
                                              float braceTension) {
        float kneeBend = 1f - FastMath.clamp(kneeExt01, 0f, 1f); // 1 at bottom, 0 at lockout
        float hipBend = 1f - FastMath.clamp(hipExt01, 0f, 1f);   // 1 at bottom, 0 at lockout

        // 1. Lower-body angles (calibrated so bottom curled palms grip Y = 0.287m with 0cm gap!)
        float thighFlex = kneeBend * 1.38f + hipBend * 0.16f;
        float shinTiltFwd = kneeBend * 0.30f;
        float calfFlex = thighFlex + shinTiltFwd;
        float footComp = -shinTiltFwd;

        // Exact analytical foot-grounding kinematics (zero foot sliding, zero floor penetration!)
        float pelvisDrop = THIGH_LEN * (1f - FastMath.cos(thighFlex))
                + CALF_LEN * (1f - FastMath.cos(shinTiltFwd));
        float pelvisBackShift = THIGH_LEN * FastMath.sin(thighFlex)
                - CALF_LEN * FastMath.sin(shinTiltFwd);

        // Shift character root backward in Z by exact pelvisBackShift so planted feet stay nailed to oak deck!
        rootScratch.set(anchorFeetPos.x, anchorFeetPos.y, anchorFeetPos.z - pelvisBackShift);
        model.setRootTransform(rootScratch, 0f, 0f);
        anim.setPelvisDrop(pelvisDrop);

        // Hip-width stance (~7 deg outward knee tracking so arms fit comfortably right outside knees)
        float stanceOut = 0.065f;
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -thighFlex, 0f, stanceOut);
        anim.setBoneCharEuler(BoneSlot.CALF_L, calfFlex, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, footComp, 0f, -stanceOut * 0.4f);

        anim.setBoneCharEuler(BoneSlot.THIGH_R, -thighFlex, 0f, -stanceOut);
        anim.setBoneCharEuler(BoneSlot.CALF_R, calfFlex, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, footComp, 0f, stanceOut * 0.4f);

        // 2. Neutral, braced spinal posture (straight back — NO rounded hunch, NO backward lean at lockout!)
        float spine1 = hipBend * 1.03f + kneeBend * 0.08f;
        float spine2 = hipBend * 0.18f - braceTension * 0.02f;
        float spine3 = hipBend * 0.05f - braceTension * 0.01f;
        float totalTorsoPitch = spine1 + spine2 + spine3;

        anim.setBoneCharEuler(BoneSlot.SPINE_01, spine1, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, spine2, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_03, spine3, 0f, 0f);

        // Neutral cervical spine (head looks naturally 2-3m ahead on the floor at bottom, straight ahead at lockout)
        anim.setBoneCharEuler(BoneSlot.HEAD, -totalTorsoPitch * 0.58f, 0f, 0f);

        // Natural shoulder depression/reach at bottom setup so palms lock flush around the resting bar shaft
        float clavDrop = hipBend * 0.22f;
        float shoulderPack = 0.04f * braceTension + 0.05f * hipExt01;
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, shoulderPack, -clavDrop);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, -shoulderPack, clavDrop);

        // 3. Arms hang vertically straight down from shoulders to bar shaft just outside the knees
        //    with TRUE PRONATED (double-overhand) grip via qSwing * qPronateY * qDrop:
        //    - Left pronation = -Y (-1.32 rad), Right pronation = +Y (+1.32 rad) -> palms face backward, thumbs inward!
        //    - Negative X swing reaches forward: -totalTorsoPitch keeps arms strictly vertical at bottom,
        //      and -0.14 rad at lockout keeps hands cleanly in front of thighs holding the bar!
        float armSwing = -totalTorsoPitch - 0.08f * hipBend - 0.14f * hipExt01;
        float armAbduct = 0.050f + 0.025f * hipBend;
        float pronate = 1.32f * gripBlend;
        float elbowSlack = 0.09f;

        anim.setBoneArmPosePronated(BoneSlot.UPPERARM_L, armSwing, -pronate, -CharacterAnimationController.ARM_DOWN_Z + armAbduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, elbowSlack);
        anim.setBoneCharEuler(BoneSlot.HAND_L, -0.06f, 0f, -0.04f);
        anim.setFingerCurl(true, gripBlend);

        anim.setBoneArmPosePronated(BoneSlot.UPPERARM_R, armSwing, pronate, CharacterAnimationController.ARM_DOWN_Z - armAbduct);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, elbowSlack);
        anim.setBoneCharEuler(BoneSlot.HAND_R, -0.06f, 0f, 0.04f);
        anim.setFingerCurl(false, gripBlend);
    }

    private void applyNeutralStandingRelax(CharacterAnimationController anim, float blend) {
        anim.setPelvisDrop(0f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -0.05f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.08f * blend);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, -0.05f, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.08f * blend);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.20f);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.20f);
        anim.setFingerCurl(true, 0f);
        anim.setFingerCurl(false, 0f);
    }

    private void activateLiftedBarAtRest(ExerciseProps props) {
        if (restingPlatformBar != null) {
            restingPlatformBar.setCullHint(CullHint.Always);
        }
        props.getDeadliftBarbell().setCullHint(CullHint.Inherit);
    }

    private void showRestingBar(ExerciseProps props) {
        props.getDeadliftBarbell().setCullHint(CullHint.Always);
        if (restingPlatformBar != null) {
            restingPlatformBar.setCullHint(CullHint.Inherit);
        }
    }

    /**
     * Synchronizes the heavy Olympic deadlift barbell with the lifter's curled palms:
     * - Strictly horizontal (zero roll/pitch wobble)
     * - Never sinks below BAR_REST_Y (plates stay flush on the rubber drop mats at bottom!)
     * - Tracks vertical bar path close to shins/thighs with zero clipping
     */
    private void syncDeadliftBarToHands(PlayerModel model, ExerciseProps props, boolean lifted) {
        Node bar = props.getDeadliftBarbell();
        if (!lifted) {
            bar.setLocalTranslation(barRestWorldPos);
            bar.setLocalRotation(new Quaternion());
            return;
        }
        boolean okL = model.getJointWorldPosition("middle_01_l", handL) || model.getJointWorldPosition("hand_l", handL);
        boolean okR = model.getJointWorldPosition("middle_01_r", handR) || model.getJointWorldPosition("hand_r", handR);
        if (!okL || !okR) {
            bar.setLocalTranslation(barRestWorldPos);
            return;
        }

        float midX = (handL.x + handR.x) * 0.5f;
        float midY = Math.max(BAR_REST_Y, (handL.y + handR.y) * 0.5f - 0.025f);
        float midZ = (handL.z + handR.z) * 0.5f;
        // Keep bar trajectory cleanly over midfoot / close to legs (never clipping inside shins or drifting far forward)
        float clampedZ = FastMath.clamp(midZ, barRestWorldPos.z - 0.04f, barRestWorldPos.z + 0.07f);

        barPosScratch.set(midX, midY, clampedZ);
        bar.setLocalTranslation(barPosScratch);
        // Keep Olympic bar strictly horizontal aligned with platform X axis
        barRotScratch.loadIdentity();
        bar.setLocalRotation(barRotScratch);
    }

    @Override
    public void cleanup(Node stationNode, ExerciseProps props, PlayerModel model) {
        showRestingBar(props);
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
        return 0f;
    }

    private static float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float lerpAngle(float current, float target, float t) {
        float diff = target - current;
        while (diff > FastMath.PI) diff -= FastMath.TWO_PI;
        while (diff < -FastMath.PI) diff += FastMath.TWO_PI;
        return current + diff * t;
    }
}
