package com.irontitan.jme.locker;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.GymCollisionWorld;
import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.CharacterAnimationController.BoneSlot;
import com.irontitan.jme.character.CharacterAppearance.UpperGarment;
import com.irontitan.model.CharacterStats;
import com.jme3.asset.AssetManager;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;

/**
 * Phase 3 Locker Room Interaction, Realistic Shirt Removal & Bodybuilding Posing System.
 *
 * State Machine (strictly prevents overlapping menus, double shirt-removal triggers, movement
 * while changing clothes, exercise conflicts, stuck shirtless states, or duplicate meshes):
 *   INACTIVE -> LOCKER_MENU -> WALKING_TO_SPOT -> REMOVING_SHIRT -> POSING <-> RESTORING_SHIRT -> INACTIVE
 *
 * Preserves all existing systems and integrates directly into the single CharacterAnimationController.
 */
public final class LockerRoomPosingSystem {

    public enum PosingPhase {
        INACTIVE,
        LOCKER_MENU,
        WALKING_TO_SPOT,
        REMOVING_SHIRT,
        POSING,
        RESTORING_SHIRT
    }

    // Locker room interior interaction bounds (X in [-4.55, +5.15], Z in [+6.70, +11.45])
    public static final float LOCKER_MIN_X = -4.55f;
    public static final float LOCKER_MAX_X = 5.15f;
    public static final float LOCKER_MIN_Z = 6.70f;
    public static final float LOCKER_MAX_Z = 11.45f;

    // Designated posing spot directly facing the full-length LockerPosingMirror (South-East bay, Z=+11.54)!
    public static final Vector3f POSING_SPOT = new Vector3f(4.12f, 0f, 10.30f);
    public static final Vector3f MIRROR_CENTER = new Vector3f(4.14f, 1.16f, 11.54f);
    private static final float BASE_FACING_YAW = 0.0f; // Facing South (+Z) directly into the full-length posing mirror!

    private static final float WALK_DURATION = 0.56f;
    private static final float SHIRT_REMOVE_DURATION = 2.65f;
    private static final float SHIRT_RESTORE_DURATION = 2.25f;

    private final LockerRoomPosingUI ui;
    private final RemovableShirtAnimator shirtAnimator = new RemovableShirtAnimator();

    private PosingPhase phase = PosingPhase.INACTIVE;
    private float phaseTimer = 0f;
    private float poseBreathTime = 0f;
    private BodybuildingPose activePose = null;
    private int posePage = 0; // 0 = Poses 1..8, 1 = Poses 9..16
    private int mirrorCamPreset = 0; // 0 = Mirror & Athlete Split 3/4, 1 = Over-Shoulder Direct Mirror, 2 = Front Physique

    // Alignment & smooth body rotation during posing
    private final Vector3f walkStartPos = new Vector3f();
    private float walkStartYaw = BASE_FACING_YAW;
    private float currentBodyYaw = BASE_FACING_YAW;
    private float targetBodyYaw = BASE_FACING_YAW;

    // Full-body mirror inspection camera orbit state (kept clear of locker room walls & benches)
    private float camOrbitAzimuth = 0f;
    private float camOrbitPitch = 0.06f;
    private float camDistance = 2.55f;
    private float smoothedClearance = 1.0f;

    // Latest cloth-phase parameters for zero-lag post-slerp cloth sync!
    private boolean clothSyncActive = false;
    private float latestLift01 = 0f;
    private float latestHead01 = 0f;
    private float latestAside01 = 0f;
    private boolean freezePhaseForVerify = false;

    // Scratch vectors for cloth-arm tracking (zero GC pressure)
    private final Vector3f shPosL = new Vector3f();
    private final Vector3f shPosR = new Vector3f();
    private final Vector3f elPosL = new Vector3f();
    private final Vector3f elPosR = new Vector3f();
    private final Vector3f haPosL = new Vector3f();
    private final Vector3f haPosR = new Vector3f();
    private final Quaternion tmpRot = new Quaternion();

    public LockerRoomPosingSystem(AssetManager assetManager, Node guiNode, int screenW, int screenH) {
        this.ui = new LockerRoomPosingUI(assetManager, guiNode, screenW, screenH);
    }

    public static boolean isInsideLockerRoom(Vector3f pos) {
        if (pos == null) {
            return false;
        }
        return pos.x >= LOCKER_MIN_X && pos.x <= LOCKER_MAX_X
                && pos.z >= LOCKER_MIN_Z && pos.z <= LOCKER_MAX_Z;
    }

    public PosingPhase getPhase() {
        return phase;
    }

    public BodybuildingPose getActivePose() {
        return activePose;
    }

    public boolean isLockerMenuOpen() {
        return phase == PosingPhase.LOCKER_MENU;
    }

    public boolean isPosingActive() {
        return phase == PosingPhase.WALKING_TO_SPOT
                || phase == PosingPhase.REMOVING_SHIRT
                || phase == PosingPhase.POSING
                || phase == PosingPhase.RESTORING_SHIRT;
    }

    public boolean isAnyActive() {
        return phase != PosingPhase.INACTIVE;
    }

    public boolean isChangingClothes() {
        return phase == PosingPhase.WALKING_TO_SPOT
                || phase == PosingPhase.REMOVING_SHIRT
                || phase == PosingPhase.RESTORING_SHIRT;
    }

    public String getPromptHint(Vector3f playerPos) {
        if (phase == PosingPhase.POSING) {
            return "Mirror Posing: [1-8] Select | [Tab] Page " + (posePage + 1) + "/2 | [Q]/[R] Prev/Next | [V] Cam View | [9] Relaxed | [0/E/Esc] Put Shirt On";
        }
        if (phase == PosingPhase.REMOVING_SHIRT) {
            return "Removing shirt in front of mirror...";
        }
        if (phase == PosingPhase.RESTORING_SHIRT) {
            return "Putting shirt back on...";
        }
        if (phase == PosingPhase.INACTIVE && isInsideLockerRoom(playerPos)) {
            return "Press [E] for Locker Room (Mirror Bodybuilding Posing / Freshen Up / Outfit)";
        }
        return "";
    }

    public boolean openLockerMenu(Vector3f playerPos, CharacterStats stats, PlayerModel playerModel) {
        if (phase != PosingPhase.INACTIVE || !isInsideLockerRoom(playerPos)) {
            return false;
        }
        phase = PosingPhase.LOCKER_MENU;
        ui.openLockerMenu(stats, playerModel.getActiveUpperGarment(), playerModel.isShirtless(),
                "Locker Room — Select Bodybuilding Posing, Freshen Up, or Outfit.");
        return true;
    }

    public void closeLockerMenu() {
        if (phase == PosingPhase.LOCKER_MENU) {
            ui.closeLockerMenu();
            phase = PosingPhase.INACTIVE;
        }
    }

    /**
     * Handles numeric menu choices [1-9, 0] for both the Locker Room Menu and the Bodybuilding Posing HUD.
     */
    public String handleChoiceKey(int choiceNum, PlayerController player, PlayerModel playerModel, CharacterStats stats) {
        if (phase == PosingPhase.LOCKER_MENU) {
            switch (choiceNum) {
                case 1 -> {
                    ui.closeLockerMenu();
                    return startBodybuildingPosing(player, playerModel);
                }
                case 2 -> {
                    if (stats != null) {
                        stats.restoreEnergy(25.0);
                    }
                    SoundFX.playDrink();
                    ui.setLockerFeedbackAndRefresh(stats, playerModel.getActiveUpperGarment(), playerModel.isShirtless(),
                            "Refreshed at the grooming vanity! +25 Energy restored.");
                    return "Locker Room: Freshened up at vanity (+25 Energy)!";
                }
                case 3 -> {
                    UpperGarment next = playerModel.cycleUpperGarment();
                    shirtAnimator.prepareForPlayer(playerModel);
                    SoundFX.playDash();
                    String name = next.name().replace('_', ' ');
                    ui.setLockerFeedbackAndRefresh(stats, next, false,
                            "Switched upper sportswear to " + name + ".");
                    return "Locker Room: Switched top to " + name;
                }
                case 4 -> {
                    if (playerModel.isShirtless()) {
                        ui.closeLockerMenu();
                        return startPutShirtBackOn(player, playerModel);
                    }
                    return null;
                }
                default -> {
                    return null;
                }
            }
        }

        if (phase == PosingPhase.POSING) {
            if (choiceNum >= 1 && choiceNum <= 8) {
                int absoluteSlot = posePage * 8 + choiceNum;
                BodybuildingPose pose = BodybuildingPose.fromSlotNumber(absoluteSlot);
                if (pose != null) {
                    selectPose(pose);
                    SoundFX.playFlex();
                    return "Pose [" + absoluteSlot + "/16]: " + pose.getDisplayName();
                }
            } else if (choiceNum == 9) {
                selectPose(BodybuildingPose.FRONT_RELAXED);
                return "Pose [3/16]: Front Relaxed";
            } else if (choiceNum == 0) {
                return startPutShirtBackOn(player, playerModel);
            }
        }
        return null;
    }

    public String cyclePose(boolean next) {
        if (phase != PosingPhase.POSING) {
            return null;
        }
        BodybuildingPose base = activePose != null ? activePose : BodybuildingPose.FRONT_DOUBLE_BICEPS;
        BodybuildingPose target = next ? base.next() : base.previous();
        posePage = (target.getSlotNumber() - 1) / 8;
        selectPose(target);
        SoundFX.playFlex();
        return "Pose [" + target.getSlotNumber() + "/16]: " + target.getDisplayName();
    }

    public String togglePosePage() {
        if (phase != PosingPhase.POSING) {
            return null;
        }
        posePage = 1 - posePage;
        ui.refreshPosingPanel(activePose, posePage, mirrorCamPreset);
        return posePage == 0 ? "Posing Library: Page 1 (Front & Side 1-8)" : "Posing Library: Page 2 (Side, Back & Classic 9-16)";
    }

    public String cycleMirrorCameraPreset() {
        if (phase != PosingPhase.POSING) {
            return null;
        }
        mirrorCamPreset = (mirrorCamPreset + 1) % 3;
        camOrbitAzimuth = 0f;
        camOrbitPitch = 0.06f;
        ui.refreshPosingPanel(activePose, posePage, mirrorCamPreset);
        return switch (mirrorCamPreset) {
            case 0 -> "Posing Camera: Mirror & Physique 3/4";
            case 1 -> "Posing Camera: Direct Mirror Reflection";
            default -> "Posing Camera: Close Physique Orbit";
        };
    }

    public String startBodybuildingPosing(PlayerController player, PlayerModel playerModel) {
        if (isChangingClothes() || phase == PosingPhase.POSING) {
            return null;
        }
        ui.closeLockerMenu();
        shirtAnimator.prepareForPlayer(playerModel);

        walkStartPos.set(player.getPosition());
        walkStartYaw = player.getFacingYaw();
        currentBodyYaw = walkStartYaw;
        targetBodyYaw = BASE_FACING_YAW;
        activePose = null;
        posePage = 0;
        mirrorCamPreset = 0;
        camOrbitAzimuth = 0f;
        camOrbitPitch = 0.06f;
        smoothedClearance = 1.0f;

        if (playerModel.isShirtless()) {
            player.getPosition().set(POSING_SPOT);
            player.setFacingYaw(BASE_FACING_YAW);
            currentBodyYaw = BASE_FACING_YAW;
            phase = PosingPhase.POSING;
            phaseTimer = 0f;
            activePose = BodybuildingPose.FRONT_DOUBLE_BICEPS;
            ui.openPosingPanel(activePose, posePage, mirrorCamPreset);
            return "Mirror Posing Ready! [1-8] Select, [Tab] Page 2, [Q]/[R] Cycle, [V] Camera.";
        }

        phase = PosingPhase.WALKING_TO_SPOT;
        phaseTimer = 0f;
        return "Stepping up to the full-length locker room mirror...";
    }

    public void selectPose(BodybuildingPose pose) {
        if (phase != PosingPhase.POSING) {
            return;
        }
        this.activePose = pose;
        if (pose != null) {
            this.posePage = (pose.getSlotNumber() - 1) / 8;
        }
        this.targetBodyYaw = normalizeAngle(BASE_FACING_YAW + (pose != null ? pose.getIdealBodyYawOffset() : 0f));
        ui.refreshPosingPanel(pose, posePage, mirrorCamPreset);
    }

    public String startPutShirtBackOn(PlayerController player, PlayerModel playerModel) {
        if (phase != PosingPhase.POSING && !playerModel.isShirtless()) {
            return null;
        }
        if (phase == PosingPhase.RESTORING_SHIRT || phase == PosingPhase.REMOVING_SHIRT) {
            return null;
        }
        ui.closeAll();
        activePose = null;
        targetBodyYaw = BASE_FACING_YAW;
        shirtAnimator.prepareForPlayer(playerModel);
        phase = PosingPhase.RESTORING_SHIRT;
        phaseTimer = 0f;
        return "Putting shirt back on...";
    }

    /**
     * Immediately and cleanly restores the player's original clothed outfit & normal animation state
     * (used as a safety guard if the player ever exits the locker room unexpectedly or resets).
     */
    public void forceRestoreOutfitAndExit(PlayerController player, PlayerModel playerModel) {
        ui.closeAll();
        shirtAnimator.setVisible(false);
        playerModel.restoreClothedOutfit();
        CharacterAnimationController anim = playerModel.getAnimController();
        anim.setManualPoseMode(false);
        anim.setPelvisDrop(0f);
        activePose = null;
        phase = PosingPhase.INACTIVE;
        phaseTimer = 0f;
        if (player != null) {
            player.setFacingYaw(currentBodyYaw);
        }
    }

    public void onCameraOrbitMouse(float dx, float dy) {
        if (phase != PosingPhase.POSING && phase != PosingPhase.REMOVING_SHIRT && phase != PosingPhase.RESTORING_SHIRT) {
            return;
        }
        camOrbitAzimuth = normalizeAngle(camOrbitAzimuth - dx * 2.1f);
        camOrbitPitch = FastMath.clamp(camOrbitPitch + dy * 1.4f, -0.16f, 0.42f);
    }

    /**
     * Updates shirt removal/restoration cloth kinematics, bodybuilding pose blending,
     * inspection orbit camera, and safe boundary enforcement.
     */
    public String update(float dt,
                         PlayerController player,
                         PlayerModel playerModel,
                         Camera cam,
                         GymCollisionWorld collision,
                         boolean orbitLeft,
                         boolean orbitRight,
                         boolean allowCameraControl) {
        // Safety guard: never allow the player to remain stuck shirtless outside the locker room!
        if (phase == PosingPhase.INACTIVE && playerModel.isShirtless() && !isInsideLockerRoom(player.getPosition())) {
            forceRestoreOutfitAndExit(player, playerModel);
            return "Restored gym shirt outside the locker room.";
        }
        if (phase == PosingPhase.INACTIVE || phase == PosingPhase.LOCKER_MENU) {
            if (phase == PosingPhase.LOCKER_MENU && !isInsideLockerRoom(player.getPosition())) {
                closeLockerMenu();
            }
            return null;
        }

        // Smooth keyboard orbit ([A]/[D] or arrow keys) while posing/inspecting
        if (phase == PosingPhase.POSING) {
            if (orbitLeft) {
                camOrbitAzimuth = normalizeAngle(camOrbitAzimuth - dt * 1.85f);
            }
            if (orbitRight) {
                camOrbitAzimuth = normalizeAngle(camOrbitAzimuth + dt * 1.85f);
            }
        }

        CharacterAnimationController anim = playerModel.getAnimController();
        poseBreathTime += dt;
        clothSyncActive = false;
        String statusMsg = null;

        switch (phase) {
            case WALKING_TO_SPOT -> {
                if (!freezePhaseForVerify) phaseTimer += dt;
                float t = smoothStep(FastMath.clamp(phaseTimer / WALK_DURATION, 0f, 1f));
                Vector3f pos = new Vector3f().interpolateLocal(walkStartPos, POSING_SPOT, t);
                currentBodyYaw = lerpAngle(walkStartYaw, BASE_FACING_YAW, t);
                player.getPosition().set(pos);
                player.setFacingYaw(currentBodyYaw);
                playerModel.setRootTransform(pos, currentBodyYaw, 0f);

                anim.setManualPoseMode(true);
                anim.setManualBlendRate(12.0f);
                anim.clearManualTargets();
                applyNaturalStandingPose(anim, FastMath.sin(t * FastMath.TWO_PI) * (1f - t) * 0.25f);

                if (phaseTimer >= WALK_DURATION) {
                    phase = PosingPhase.REMOVING_SHIRT;
                    phaseTimer = 0f;
                    shirtAnimator.prepareForPlayer(playerModel);
                    statusMsg = "Removing shirt...";
                }
            }
            case REMOVING_SHIRT -> {
                if (!freezePhaseForVerify) phaseTimer += dt;
                float p = FastMath.clamp(phaseTimer / SHIRT_REMOVE_DURATION, 0f, 1f);
                currentBodyYaw = lerpAngle(currentBodyYaw, BASE_FACING_YAW, Math.min(1f, dt * 8f));
                player.getPosition().set(POSING_SPOT);
                player.setFacingYaw(currentBodyYaw);
                playerModel.setRootTransform(POSING_SPOT, currentBodyYaw, 0f);

                applyShirtTransitionPoseAndCloth(anim, playerModel, p, false);

                if (!freezePhaseForVerify && p >= 1.0f) {
                    shirtAnimator.setVisible(false);
                    playerModel.setShirtPresentation(true, false);
                    phase = PosingPhase.POSING;
                    phaseTimer = 0f;
                    activePose = BodybuildingPose.FRONT_DOUBLE_BICEPS;
                    posePage = 0;
                    targetBodyYaw = BASE_FACING_YAW;
                    ui.openPosingPanel(activePose, posePage, mirrorCamPreset);
                    SoundFX.playFlex();
                    statusMsg = "Mirror Posing Ready! [1-8] Select | [Tab] Page 1/2 | [Q]/[R] Prev/Next | [0/E/Esc] Put Shirt On.";
                }
            }
            case POSING -> {
                // Smooth body pivot toward pose's ideal showcase angle (e.g., Side Chest, Back Double Biceps)
                currentBodyYaw = lerpAngle(currentBodyYaw, targetBodyYaw, Math.min(1f, dt * 5.8f));
                player.getPosition().set(POSING_SPOT);
                player.setFacingYaw(currentBodyYaw);
                playerModel.setRootTransform(POSING_SPOT, currentBodyYaw, 0f);

                // Ensure strictly shirtless presentation & no duplicate dynamic cloth mesh
                shirtAnimator.setVisible(false);
                if (!playerModel.isShirtless()) {
                    playerModel.setShirtPresentation(true, false);
                }

                anim.setManualPoseMode(true);
                anim.setManualBlendRate(6.8f); // Graceful, smooth athletic pose-to-pose transitions (zero snapping!)
                anim.clearManualTargets();
                if (activePose == null) {
                    applyRelaxedShirtlessStance(anim);
                } else {
                    applyBodybuildingPose(anim, activePose);
                }
            }
            case RESTORING_SHIRT -> {
                if (!freezePhaseForVerify) phaseTimer += dt;
                float p = FastMath.clamp(phaseTimer / SHIRT_RESTORE_DURATION, 0f, 1f);
                currentBodyYaw = lerpAngle(currentBodyYaw, BASE_FACING_YAW, Math.min(1f, dt * 7.5f));
                player.getPosition().set(POSING_SPOT);
                player.setFacingYaw(currentBodyYaw);
                playerModel.setRootTransform(POSING_SPOT, currentBodyYaw, 0f);

                // Reverse cloth trajectory cleanly: 0.0..0.16 exit pose -> 0.16..0.88 pull shirt on -> 0.88..1.0 relax
                applyShirtTransitionPoseAndCloth(anim, playerModel, p, true);

                if (!freezePhaseForVerify && p >= 1.0f) {
                    shirtAnimator.setVisible(false);
                    playerModel.restoreClothedOutfit();
                    anim.setManualPoseMode(false);
                    anim.setPelvisDrop(0f);
                    phase = PosingPhase.INACTIVE;
                    phaseTimer = 0f;
                    activePose = null;
                    statusMsg = "Shirt restored! Back to normal gameplay.";
                }
            }
            default -> {}
        }

        if (allowCameraControl && cam != null) {
            updatePosingInspectionCamera(cam, collision, dt);
        }
        return statusMsg;
    }

    /**
     * Drives the complete 13-stage shirt removal animation (and its physical reverse when putting
     * the shirt back on) using exact 2-bone arm IK + real-time cloth vertex deformation.
     */
    private void applyShirtTransitionPoseAndCloth(CharacterAnimationController anim,
                                                  PlayerModel playerModel,
                                                  float progress,
                                                  boolean reversePutOn) {
        anim.setManualPoseMode(true);
        anim.setManualBlendRate(14.0f);
        anim.clearManualTargets();

        // Map forward [0..1] vs reverse [0..1] onto a unified canonical shirt-off parameter u in [0..1]:
        //   u in [0.00..0.16]: Reach down & grip waist hem (original GPU-skinned shirt worn)
        //   u in [0.16..0.44]: Lift hem up across bare abs & chest (dynamic cloth peels up!)
        //   u in [0.44..0.72]: Pull gathered shirt forward & completely over the head (head ducks slightly)
        //   u in [0.72..0.90]: Carry removed shirt down to right side & set cleanly aside
        //   u in [0.90..1.00]: Settle into proud shirtless standing posture
        float u = reversePutOn ? (1.0f - progress) : progress;

        // Grounded stable standing stance (feet flat, zero drift!)
        anim.setPelvisDrop(0.008f);
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.04f, 0.06f, 0.07f);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 0.07f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.03f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.04f, -0.06f, -0.07f);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 0.07f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.03f, 0f, 0f);

        float lift01 = 0f;
        float head01 = 0f;
        float aside01 = 0f;

        Vector3f handTargetL;
        Vector3f handTargetR;
        Vector3f poleL;
        Vector3f poleR;
        Vector3f fDirL;
        Vector3f pNormL;
        Vector3f fDirR;
        Vector3f pNormR;
        float gripL;
        float gripR;

        if (u < 0.18f) {
            // Stage 1-4: Stand naturally -> reach hands smoothly to lower waist hem -> grip cloth
            float t = smoothStep(u / 0.18f);
            anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.04f * t, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.HEAD, 0.12f * t, 0f, 0f);

            handTargetL = lerpVec(new Vector3f(0.27f, 0.88f, 0.04f), new Vector3f(0.185f, 0.92f, 0.125f), t);
            handTargetR = lerpVec(new Vector3f(-0.27f, 0.88f, 0.04f), new Vector3f(-0.185f, 0.92f, 0.125f), t);
            poleL = new Vector3f(0.76f, -0.25f, -0.60f);
            poleR = new Vector3f(-0.76f, -0.25f, -0.60f);
            fDirL = new Vector3f(-0.45f, -0.86f, 0.24f).normalizeLocal();
            pNormL = new Vector3f(-0.82f, 0.48f, -0.32f).normalizeLocal();
            fDirR = new Vector3f(0.45f, -0.86f, 0.24f).normalizeLocal();
            pNormR = new Vector3f(0.82f, 0.48f, -0.32f).normalizeLocal();
            gripL = 0.20f + 0.70f * t;
            gripR = 0.20f + 0.70f * t;

            // Keep original GPU-skinned shirt worn cleanly until hands establish firm contact at u >= 0.18!
            playerModel.setShirtPresentation(false, true);
            shirtAnimator.setVisible(false);
        } else if (u < 0.46f) {
            // Stage 5-8: Firm hem grip -> lift shirt smoothly up over bare abs & chest!
            lift01 = smoothStep((u - 0.18f) / 0.28f);
            anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.04f * (1f - lift01) - 0.03f * lift01, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.04f * lift01, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.HEAD, 0.12f * (1f - lift01) + 0.06f * lift01, 0f, 0f);

            float flareX = 0.185f + FastMath.sin(lift01 * FastMath.PI) * 0.030f + lift01 * 0.015f;
            float liftY = FastMath.interpolateLinear(lift01, 0.92f, 1.46f);
            float liftZ = FastMath.interpolateLinear(lift01, 0.135f, 0.20f);
            handTargetL = new Vector3f(flareX, liftY, liftZ);
            handTargetR = new Vector3f(-flareX, liftY, liftZ);
            poleL = new Vector3f(0.88f, -0.25f + 0.28f * lift01, -0.40f + 0.48f * lift01);
            poleR = new Vector3f(-0.88f, -0.25f + 0.28f * lift01, -0.40f + 0.48f * lift01);
            fDirL = new Vector3f(-0.58f, -0.45f + 0.85f * lift01, 0.35f).normalizeLocal();
            pNormL = new Vector3f(-0.78f, 0.25f - 0.35f * lift01, -0.52f).normalizeLocal();
            fDirR = new Vector3f(0.58f, -0.45f + 0.85f * lift01, 0.35f).normalizeLocal();
            pNormR = new Vector3f(0.78f, 0.25f - 0.35f * lift01, -0.52f).normalizeLocal();
            gripL = 0.92f;
            gripR = 0.92f;

            playerModel.setShirtPresentation(true, false);
            shirtAnimator.setVisible(true);
        } else if (u < 0.74f) {
            // Stage 9-11: Pull gathered shirt forward & high over the head until completely clear!
            lift01 = 1.0f;
            head01 = smoothStep((u - 0.46f) / 0.28f);
            float duck = FastMath.sin(head01 * FastMath.PI);
            anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.04f + 0.08f * duck, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.HEAD, 0.06f + 0.24f * duck, 0f, 0f);

            float overX = FastMath.interpolateLinear(head01, 0.20f, 0.165f);
            float overY = FastMath.interpolateLinear(head01, 1.46f, 1.94f);
            float overZ = 0.20f + duck * 0.10f + head01 * 0.04f;
            handTargetL = new Vector3f(overX, overY, overZ);
            handTargetR = new Vector3f(-overX, overY, overZ);
            poleL = new Vector3f(0.84f, 0.18f, 0.50f);
            poleR = new Vector3f(-0.84f, 0.18f, 0.50f);
            fDirL = new Vector3f(-0.52f, 0.78f, -0.34f).normalizeLocal();
            pNormL = new Vector3f(-0.72f, -0.36f, -0.58f).normalizeLocal();
            fDirR = new Vector3f(0.52f, 0.78f, -0.34f).normalizeLocal();
            pNormR = new Vector3f(0.72f, -0.36f, -0.58f).normalizeLocal();
            gripL = 0.92f;
            gripR = 0.94f;

            playerModel.setShirtPresentation(true, false);
            shirtAnimator.setVisible(true);
        } else if (u < 0.92f) {
            // Stage 12: Right hand lowers removed shirt cleanly to the right side & sets it aside; left arm relaxes!
            lift01 = 1.0f;
            head01 = 1.0f;
            aside01 = smoothStep((u - 0.74f) / 0.18f);
            float leftDrop = smoothStep(FastMath.clamp((u - 0.74f) / 0.11f, 0f, 1f));
            anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.02f, -0.10f * FastMath.sin(aside01 * FastMath.PI), 0f);
            anim.setBoneCharEuler(BoneSlot.HEAD, 0.04f * FastMath.sin(aside01 * FastMath.PI), -0.16f * FastMath.sin(aside01 * FastMath.PI), 0f);

            handTargetL = lerpVec(new Vector3f(0.165f, 1.94f, 0.24f), new Vector3f(0.28f, 0.90f, 0.04f), leftDrop);
            handTargetR = lerpVec(new Vector3f(-0.165f, 1.94f, 0.24f), new Vector3f(-0.36f, 0.98f, 0.18f), aside01);
            poleL = new Vector3f(0.80f, -0.32f, -0.52f);
            poleR = new Vector3f(-0.84f, -0.20f, -0.48f);
            fDirL = new Vector3f(-0.18f, -0.95f, 0.24f).normalizeLocal();
            pNormL = new Vector3f(-0.96f, 0.16f, -0.22f).normalizeLocal();
            fDirR = new Vector3f(0.22f, -0.88f, 0.42f).normalizeLocal();
            pNormR = new Vector3f(0.90f, 0.24f, -0.35f).normalizeLocal();
            gripL = 0.85f * (1f - leftDrop);
            gripR = 0.92f * (1f - 0.55f * aside01);

            playerModel.setShirtPresentation(true, false);
            shirtAnimator.setVisible(aside01 < 0.94f);
        } else {
            // Stage 13: Shirt completely removed -> settle cleanly into natural proud shirtless stance
            float settle = smoothStep((u - 0.92f) / 0.08f);
            anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.04f * settle, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.HEAD, -0.02f * settle, 0f, 0f);

            handTargetL = new Vector3f(0.28f, 0.90f, 0.04f);
            handTargetR = lerpVec(new Vector3f(-0.36f, 0.98f, 0.18f), new Vector3f(-0.28f, 0.90f, 0.04f), settle);
            poleL = new Vector3f(0.76f, -0.32f, -0.56f);
            poleR = new Vector3f(-0.76f, -0.32f, -0.56f);
            fDirL = new Vector3f(-0.15f, -0.96f, 0.22f).normalizeLocal();
            pNormL = new Vector3f(-0.96f, 0.15f, -0.22f).normalizeLocal();
            fDirR = new Vector3f(0.15f, -0.96f, 0.22f).normalizeLocal();
            pNormR = new Vector3f(0.96f, 0.15f, -0.22f).normalizeLocal();
            gripL = 0.18f;
            gripR = 0.18f;

            playerModel.setShirtPresentation(true, false);
            shirtAnimator.setVisible(false);
        }

        anim.solveArmIK(true, handTargetL, poleL, fDirL, pNormL, 0.0f, 1.0f);
        anim.solveArmIK(false, handTargetR, poleR, fDirR, pNormR, 0.0f, 1.0f);
        anim.setGripPose(true, gripL, gripL * 0.90f);
        anim.setGripPose(false, gripR, gripR * 0.90f);

        // Record active cloth state for ZERO-LAG sync right after playerModel.updateVisual(...) slerps the rig!
        if (u >= 0.18f && u < 0.92f) {
            clothSyncActive = true;
            latestLift01 = lift01;
            latestHead01 = head01;
            latestAside01 = aside01;
        }
    }

    /**
     * Must be invoked right after {@code playerModel.updateVisual(...)} each frame so the
     * deforming shirt mesh tracks the EXACT currently slerped rendered arm/hand joint positions
     * with zero frame lag or hand-to-shirt separation.
     */
    public void syncClothToRenderedHands(PlayerModel playerModel) {
        if (!clothSyncActive || playerModel == null) {
            return;
        }
        CharacterAnimationController anim = playerModel.getAnimController();
        anim.evaluateUpperBodyCurrent(BoneSlot.UPPERARM_L, shPosL);
        anim.evaluateUpperBodyCurrent(BoneSlot.LOWERARM_L, elPosL);
        anim.evaluateUpperBodyCurrent(BoneSlot.HAND_L, haPosL);
        anim.evaluateUpperBodyCurrent(BoneSlot.UPPERARM_R, shPosR);
        anim.evaluateUpperBodyCurrent(BoneSlot.LOWERARM_R, elPosR);
        anim.evaluateUpperBodyCurrent(BoneSlot.HAND_R, haPosR);
        // Offset slightly from wrist joint into palm grip center (~5cm toward fingers along arm extension)
        Vector3f palmOffL = haPosL.subtract(elPosL).normalizeLocal().multLocal(0.055f);
        Vector3f palmOffR = haPosR.subtract(elPosR).normalizeLocal().multLocal(0.055f);
        haPosL.addLocal(palmOffL);
        haPosR.addLocal(palmOffR);
        shirtAnimator.updateClothDeform(latestLift01, latestHead01, latestAside01,
                shPosL, elPosL, haPosL, shPosR, elPosR, haPosR);
    }

    private void estimateElbow(Vector3f sh, Vector3f ha, Vector3f pole, Vector3f out) {
        Vector3f mid = sh.add(ha).multLocal(0.5f);
        Vector3f d = ha.subtract(sh);
        float dist = d.length();
        float reach = 0.495f;
        float bendOut = FastMath.sqrt(Math.max(0.002f, (reach * 0.5f) * (reach * 0.5f) - (dist * 0.5f) * (dist * 0.5f)));
        Vector3f p = pole.normalize();
        out.set(mid).addLocal(p.mult(Math.min(bendOut, 0.24f)));
    }

    private void applyNaturalStandingPose(CharacterAnimationController anim, float stepSwing) {
        anim.setPelvisDrop(0.006f);
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.04f + stepSwing, 0.05f, 0.06f);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 0.07f + Math.max(0f, -stepSwing) * 0.5f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.04f - stepSwing, -0.05f, -0.06f);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 0.07f + Math.max(0f, stepSwing) * 0.5f, 0f, 0f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_L, -stepSwing * 0.5f, 0f, -CharacterAnimationController.ARM_DOWN_Z + 0.08f);
        anim.setElbowFlex(BoneSlot.LOWERARM_L, 0.24f);
        anim.setBoneArmPose(BoneSlot.UPPERARM_R, stepSwing * 0.5f, 0f, CharacterAnimationController.ARM_DOWN_Z - 0.08f);
        anim.setElbowFlex(BoneSlot.LOWERARM_R, 0.24f);
        anim.setGripPose(true, 0.14f, 0.12f);
        anim.setGripPose(false, 0.14f, 0.12f);
    }

    /**
     * Proud, symmetrical relaxed bodybuilding front stance (classic quarter-turn presentation).
     */
    private void applyRelaxedShirtlessStance(CharacterAnimationController anim) {
        float breath = FastMath.sin(poseBreathTime * 2.0f) * 0.015f;
        anim.setPelvisDrop(0.012f);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.02f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.06f - breath, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, -0.08f, 0.03f);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, 0.08f, -0.03f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.02f, 0f, 0f);

        // Balanced wide athletic stance with planted flat feet
        anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.08f, 0.14f, 0.14f);
        anim.setBoneCharEuler(BoneSlot.CALF_L, 0.12f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.04f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.08f, -0.14f, -0.14f);
        anim.setBoneCharEuler(BoneSlot.CALF_R, 0.12f, 0f, 0f);
        anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.04f, 0f, 0f);

        // Slightly flared athletic arms showcasing delts & lats
        anim.solveArmIK(true, new Vector3f(0.35f, 0.96f, 0.05f),
                new Vector3f(0.86f, -0.18f, -0.46f),
                new Vector3f(-0.22f, -0.94f, 0.25f).normalizeLocal(),
                new Vector3f(-0.92f, 0.24f, -0.30f).normalizeLocal(), 0f, 1f);
        anim.solveArmIK(false, new Vector3f(-0.35f, 0.96f, 0.05f),
                new Vector3f(-0.86f, -0.18f, -0.46f),
                new Vector3f(0.22f, -0.94f, 0.25f).normalizeLocal(),
                new Vector3f(0.92f, 0.24f, -0.30f).normalizeLocal(), 0f, 1f);
        anim.setGripPose(true, 0.42f, 0.36f);
        anim.setGripPose(false, 0.42f, 0.36f);
    }

    /**
     * Full-body anatomical pose solver for ALL 16 Phase 8 bodybuilding poses facing the locker room mirror.
     * Every pose coordinates spine, clavicles, IK arms, wrist supination/flexion, hands/fists,
     * mirror head gaze, pelvis height, quads, knees, and grounded feet with subtle breathing tension.
     */
    private void applyBodybuildingPose(CharacterAnimationController anim, BodybuildingPose pose) {
        float flex = FastMath.sin(poseBreathTime * 2.4f) * 0.014f;

        switch (pose) {
            case FRONT_DOUBLE_BICEPS -> {
                anim.setPelvisDrop(0.022f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.04f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.10f - flex, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_03, -0.05f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, 0.06f, 0.05f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, -0.06f, -0.05f);
                anim.setBoneCharEuler(BoneSlot.HEAD, -0.04f, 0f, 0f);

                anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.06f, 0.14f, 0.16f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.12f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.06f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.22f, -0.22f, -0.18f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.30f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.06f, 0f, 0f);

                anim.solveArmIK(true, new Vector3f(0.32f - flex * 0.4f, 1.67f + flex * 0.3f, 0.06f),
                        new Vector3f(0.95f, -0.06f, 0.28f),
                        new Vector3f(-0.88f, 0.26f, -0.38f).normalizeLocal(),
                        new Vector3f(-0.22f, -0.88f, -0.42f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.32f + flex * 0.4f, 1.67f + flex * 0.3f, 0.06f),
                        new Vector3f(-0.95f, -0.06f, 0.28f),
                        new Vector3f(0.88f, 0.26f, -0.38f).normalizeLocal(),
                        new Vector3f(0.22f, -0.88f, -0.42f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 0.96f, 0.92f);
                anim.setGripPose(false, 0.96f, 0.92f);
            }

            case FRONT_LAT_SPREAD -> {
                anim.setPelvisDrop(0.025f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.03f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.11f - flex, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_03, -0.04f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, -0.22f - flex, -0.04f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, 0.22f + flex, 0.04f);
                anim.setBoneCharEuler(BoneSlot.HEAD, -0.04f, 0f, 0f);

                anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.16f, 0.20f, 0.20f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.22f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.06f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.16f, -0.20f, -0.20f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.22f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.06f, 0f, 0f);

                anim.solveArmIK(true, new Vector3f(0.17f, 1.05f, 0.05f),
                        new Vector3f(0.95f, -0.04f, 0.30f),
                        new Vector3f(-0.42f, -0.26f, 0.86f).normalizeLocal(),
                        new Vector3f(-0.88f, 0.14f, -0.45f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.17f, 1.05f, 0.05f),
                        new Vector3f(-0.95f, -0.04f, 0.30f),
                        new Vector3f(0.42f, -0.26f, 0.86f).normalizeLocal(),
                        new Vector3f(0.88f, 0.14f, -0.45f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 0.72f, 0.35f);
                anim.setGripPose(false, 0.72f, 0.35f);
            }

            case FRONT_RELAXED -> applyRelaxedShirtlessStance(anim);

            case FRONT_MOST_MUSCULAR -> {
                // Upright powerful Hands-on-Hips Front Most Muscular (distinct from hunched Crab!)
                anim.setPelvisDrop(0.044f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.10f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.08f + flex, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_03, 0.06f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, -0.24f - flex, 0.14f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, 0.24f + flex, -0.14f);
                anim.setBoneCharEuler(BoneSlot.HEAD, -0.14f, 0f, 0f);

                anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.24f, 0.24f, 0.22f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.32f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.08f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.18f, -0.18f, -0.18f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.26f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.08f, 0f, 0f);

                // Fists driven down onto outer hips/quads, elbows rolled forward crushing pecs & delts
                anim.solveArmIK(true, new Vector3f(0.18f, 0.99f, 0.13f),
                        new Vector3f(0.92f, 0.12f, 0.38f),
                        new Vector3f(-0.46f, -0.82f, -0.34f).normalizeLocal(),
                        new Vector3f(-0.84f, 0.44f, -0.30f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.18f, 0.99f, 0.13f),
                        new Vector3f(-0.92f, 0.12f, 0.38f),
                        new Vector3f(0.46f, -0.82f, -0.34f).normalizeLocal(),
                        new Vector3f(0.84f, 0.44f, -0.30f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 0.98f, 0.94f);
                anim.setGripPose(false, 0.98f, 0.94f);
            }

            case ABDOMINAL_AND_THIGH -> {
                anim.setPelvisDrop(0.036f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.11f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.16f + flex, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_03, 0.06f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, 0.06f, 0.12f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, -0.06f, -0.12f);
                anim.setBoneCharEuler(BoneSlot.HEAD, -0.18f, 0f, 0f);

                anim.setBoneCharEuler(BoneSlot.THIGH_L, 0.08f, 0.14f, 0.15f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.20f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.10f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.34f, -0.16f, -0.14f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.16f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.22f, 0f, 0f);

                anim.solveArmIK(true, new Vector3f(0.10f, 1.65f, -0.08f),
                        new Vector3f(0.84f, 0.26f, 0.48f),
                        new Vector3f(-0.90f, 0.12f, -0.40f).normalizeLocal(),
                        new Vector3f(-0.24f, -0.22f, 0.94f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.10f, 1.65f, -0.08f),
                        new Vector3f(-0.84f, 0.26f, 0.48f),
                        new Vector3f(0.90f, 0.12f, -0.40f).normalizeLocal(),
                        new Vector3f(0.24f, -0.22f, 0.94f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 0.45f, 0.35f);
                anim.setGripPose(false, 0.45f, 0.35f);
            }

            case SIDE_CHEST_LEFT -> applySideChest(anim, true, flex);
            case SIDE_CHEST_RIGHT -> applySideChest(anim, false, flex);
            case SIDE_TRICEPS_LEFT -> applySideTriceps(anim, true, flex);
            case SIDE_TRICEPS_RIGHT -> applySideTriceps(anim, false, flex);

            case BACK_DOUBLE_BICEPS -> {
                anim.setPelvisDrop(0.025f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.05f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.13f - flex, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_03, -0.05f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, 0.14f, 0.06f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, -0.14f, -0.06f);
                // Glance over shoulder toward mirror to inspect back peak!
                anim.setBoneCharEuler(BoneSlot.HEAD, -0.08f, 0.54f, 0f);

                anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.12f, 0.12f, 0.14f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.18f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.06f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, 0.24f, -0.14f, -0.16f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.34f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.26f, 0f, 0f);

                anim.solveArmIK(true, new Vector3f(0.33f - flex * 0.4f, 1.66f + flex * 0.3f, 0.04f),
                        new Vector3f(0.92f, -0.06f, -0.38f),
                        new Vector3f(-0.88f, 0.28f, -0.38f).normalizeLocal(),
                        new Vector3f(-0.22f, -0.88f, -0.42f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.33f + flex * 0.4f, 1.66f + flex * 0.3f, 0.04f),
                        new Vector3f(-0.92f, -0.06f, -0.38f),
                        new Vector3f(0.88f, 0.28f, -0.38f).normalizeLocal(),
                        new Vector3f(0.22f, -0.88f, -0.42f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 0.96f, 0.92f);
                anim.setGripPose(false, 0.96f, 0.92f);
            }

            case BACK_LAT_SPREAD -> {
                anim.setPelvisDrop(0.028f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.07f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.05f + flex * 0.5f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, -0.26f - flex, -0.04f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, 0.26f + flex, 0.04f);
                anim.setBoneCharEuler(BoneSlot.HEAD, -0.06f, -0.48f, 0f);

                anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.14f, 0.14f, 0.18f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.20f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.06f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, 0.22f, -0.14f, -0.18f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.32f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.24f, 0f, 0f);

                anim.solveArmIK(true, new Vector3f(0.165f, 1.04f, 0.04f),
                        new Vector3f(0.95f, -0.04f, 0.30f),
                        new Vector3f(-0.42f, -0.26f, 0.86f).normalizeLocal(),
                        new Vector3f(-0.88f, 0.14f, -0.45f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.165f, 1.04f, 0.04f),
                        new Vector3f(-0.95f, -0.04f, 0.30f),
                        new Vector3f(0.42f, -0.26f, 0.86f).normalizeLocal(),
                        new Vector3f(0.88f, 0.14f, -0.45f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 0.72f, 0.35f);
                anim.setGripPose(false, 0.72f, 0.35f);
            }

            case BACK_RELAXED -> {
                // Wide rear quarter-turn relaxed symmetry with subtle glance over right shoulder into mirror
                float b = FastMath.sin(poseBreathTime * 2.0f) * 0.012f;
                anim.setPelvisDrop(0.015f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.03f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.06f - b, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, -0.14f, 0.02f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, 0.14f, -0.02f);
                anim.setBoneCharEuler(BoneSlot.HEAD, -0.02f, -0.58f, 0f);

                anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.08f, 0.16f, 0.16f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.14f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.06f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.08f, -0.16f, -0.16f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.14f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.06f, 0f, 0f);

                anim.solveArmIK(true, new Vector3f(0.37f, 0.96f, 0.04f),
                        new Vector3f(0.88f, -0.16f, -0.44f),
                        new Vector3f(-0.20f, -0.94f, 0.25f).normalizeLocal(),
                        new Vector3f(-0.92f, 0.22f, -0.30f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.37f, 0.96f, 0.04f),
                        new Vector3f(-0.88f, -0.16f, -0.44f),
                        new Vector3f(0.20f, -0.94f, 0.25f).normalizeLocal(),
                        new Vector3f(0.92f, 0.22f, -0.30f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 0.44f, 0.36f);
                anim.setGripPose(false, 0.44f, 0.36f);
            }

            case CLASSIC_VACUUM -> {
                // Iconic Golden-Era Ribcage Vacuum: chest lifted high, hands raised overhead framing shoulders, waist drawn in!
                anim.setPelvisDrop(0.016f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.10f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.16f - flex * 0.6f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_03, -0.08f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, 0.08f, 0.14f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, -0.08f, -0.14f);
                anim.setBoneCharEuler(BoneSlot.HEAD, 0.12f, 0f, 0f);

                anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.08f, 0.14f, 0.12f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.12f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.04f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.20f, -0.18f, -0.14f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.24f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.14f, 0f, 0f);

                // Dramatic high open-V classic vacuum arms behind/above ears expanding serratus & ribcage!
                anim.solveArmIK(true, new Vector3f(0.24f, 1.78f + flex * 0.2f, -0.04f),
                        new Vector3f(0.88f, 0.24f, 0.36f),
                        new Vector3f(-0.70f, 0.64f, -0.32f).normalizeLocal(),
                        new Vector3f(-0.34f, -0.46f, 0.82f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.24f, 1.78f + flex * 0.2f, -0.04f),
                        new Vector3f(-0.88f, 0.24f, 0.36f),
                        new Vector3f(0.70f, 0.64f, -0.32f).normalizeLocal(),
                        new Vector3f(0.34f, -0.46f, 0.82f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 0.56f, 0.45f);
                anim.setGripPose(false, 0.56f, 0.45f);
            }

            case MOST_MUSCULAR_CRAB -> {
                // Iconic "Crab" Most Muscular: forward power crunch, elevated protracted traps, clamped forearms!
                anim.setPelvisDrop(0.068f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, 0.20f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, 0.18f + flex, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_03, 0.10f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, -0.26f - flex, 0.16f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, 0.26f + flex, -0.16f);
                anim.setBoneCharEuler(BoneSlot.HEAD, -0.26f, 0f, 0f);

                anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.32f, 0.22f, 0.22f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.44f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.12f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.26f, -0.22f, -0.20f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.38f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.12f, 0f, 0f);

                anim.solveArmIK(true, new Vector3f(0.105f - flex * 0.5f, 1.07f, 0.29f),
                        new Vector3f(0.90f, 0.14f, 0.42f),
                        new Vector3f(-0.82f, -0.44f, -0.36f).normalizeLocal(),
                        new Vector3f(-0.36f, 0.24f, -0.90f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.105f + flex * 0.5f, 1.07f, 0.29f),
                        new Vector3f(-0.90f, 0.14f, 0.42f),
                        new Vector3f(0.82f, -0.44f, -0.36f).normalizeLocal(),
                        new Vector3f(0.36f, 0.24f, -0.90f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 1.0f, 0.96f);
                anim.setGripPose(false, 1.0f, 0.96f);
            }

            case HANDS_ON_HIPS -> {
                // Confident Classic Physique Hands-on-Hips stance: upright proud chest, crisp waist frame, open palms on hips!
                anim.setPelvisDrop(0.018f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.05f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.09f - flex * 0.7f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, -0.10f, 0.04f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, 0.10f, -0.04f);
                anim.setBoneCharEuler(BoneSlot.HEAD, -0.02f, 0f, 0f);

                anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.10f, 0.18f, 0.16f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.14f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.04f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.18f, -0.20f, -0.18f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.24f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.04f, 0f, 0f);

                anim.solveArmIK(true, new Vector3f(0.185f, 1.03f, 0.02f),
                        new Vector3f(0.96f, -0.08f, -0.24f),
                        new Vector3f(-0.34f, -0.62f, 0.70f).normalizeLocal(),
                        new Vector3f(-0.92f, 0.26f, -0.28f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.185f, 1.03f, 0.02f),
                        new Vector3f(-0.96f, -0.08f, -0.24f),
                        new Vector3f(0.34f, -0.62f, 0.70f).normalizeLocal(),
                        new Vector3f(0.92f, 0.26f, -0.28f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 0.36f, 0.24f);
                anim.setGripPose(false, 0.36f, 0.24f);
            }

            case CLASSIC_BODYBUILDING_POSE -> {
                // Iconic Golden-Era 3/4 Arnold "Archer / Victory" Pose: dramatic twist, left bicep curled high, right arm swept out!
                anim.setPelvisDrop(0.038f);
                anim.setBoneCharEuler(BoneSlot.PELVIS, 0f, 0.14f, -0.04f);
                anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.04f, -0.16f, -0.08f);
                anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.10f - flex, -0.22f, -0.08f);
                anim.setBoneCharEuler(BoneSlot.SPINE_03, -0.04f, -0.08f, 0f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, 0.08f, 0.12f);
                anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, -0.10f, -0.08f);
                anim.setBoneCharEuler(BoneSlot.HEAD, -0.02f, -0.16f, 0.06f);

                // Dramatic athletic lunge stance showing quad sweep & spiked trailing calf
                anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.32f, 0.22f, 0.16f);
                anim.setBoneCharEuler(BoneSlot.CALF_L, 0.42f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.10f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.THIGH_R, 0.16f, -0.16f, -0.16f);
                anim.setBoneCharEuler(BoneSlot.CALF_R, 0.22f, 0f, 0f);
                anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.20f, 0f, 0f);

                // Left arm flexed high in classic single-bicep peak; right arm swept gracefully downward & across!
                anim.solveArmIK(true, new Vector3f(0.30f - flex * 0.4f, 1.69f + flex * 0.3f, 0.09f),
                        new Vector3f(0.92f, 0.08f, 0.34f),
                        new Vector3f(-0.88f, 0.24f, -0.38f).normalizeLocal(),
                        new Vector3f(-0.20f, -0.88f, -0.42f).normalizeLocal(), 0f, 1f);
                anim.solveArmIK(false, new Vector3f(-0.44f, 1.18f, 0.26f),
                        new Vector3f(-0.86f, -0.36f, -0.34f),
                        new Vector3f(-0.56f, -0.46f, 0.68f).normalizeLocal(),
                        new Vector3f(0.46f, 0.68f, 0.56f).normalizeLocal(), 0f, 1f);
                anim.setGripPose(true, 0.96f, 0.92f);
                anim.setGripPose(false, 0.48f, 0.38f);
            }
        }
    }

    private void applySideChest(CharacterAnimationController anim, boolean leftSideToMirror, float flex) {
        float dir = leftSideToMirror ? 1f : -1f;
        anim.setPelvisDrop(0.032f);
        anim.setBoneCharEuler(BoneSlot.PELVIS, 0f, 0.06f * dir, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.03f, -0.14f * dir, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.11f - flex, -0.24f * dir, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_03, -0.05f, -0.12f * dir, 0f);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, leftSideToMirror ? 0.12f : -0.18f, leftSideToMirror ? -0.05f : 0.04f);
        anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, leftSideToMirror ? 0.18f : -0.12f, leftSideToMirror ? 0.04f : -0.05f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.03f, -0.48f * dir, 0f);

        if (leftSideToMirror) {
            anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.22f, 0.06f, 0.06f);
            anim.setBoneCharEuler(BoneSlot.CALF_L, 0.44f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.FOOT_L, 0.18f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.12f, -0.08f, -0.08f);
            anim.setBoneCharEuler(BoneSlot.CALF_R, 0.18f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.06f, 0f, 0f);

            anim.solveArmIK(true, new Vector3f(0.05f, 1.15f + flex * 0.3f, 0.24f),
                    new Vector3f(0.54f, -0.78f, -0.32f),
                    new Vector3f(-0.84f, 0.18f, 0.50f).normalizeLocal(),
                    new Vector3f(0.18f, 0.96f, -0.20f).normalizeLocal(), 0f, 1f);
            anim.solveArmIK(false, new Vector3f(0.08f, 1.13f + flex * 0.3f, 0.24f),
                    new Vector3f(-0.74f, -0.58f, 0.34f),
                    new Vector3f(0.76f, 0.16f, 0.62f).normalizeLocal(),
                    new Vector3f(-0.22f, 0.92f, -0.32f).normalizeLocal(), 0f, 1f);
        } else {
            anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.22f, -0.06f, -0.06f);
            anim.setBoneCharEuler(BoneSlot.CALF_R, 0.44f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.18f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.12f, 0.08f, 0.08f);
            anim.setBoneCharEuler(BoneSlot.CALF_L, 0.18f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.06f, 0f, 0f);

            anim.solveArmIK(false, new Vector3f(-0.05f, 1.15f + flex * 0.3f, 0.24f),
                    new Vector3f(-0.54f, -0.78f, -0.32f),
                    new Vector3f(0.84f, 0.18f, 0.50f).normalizeLocal(),
                    new Vector3f(-0.18f, 0.96f, -0.20f).normalizeLocal(), 0f, 1f);
            anim.solveArmIK(true, new Vector3f(-0.08f, 1.13f + flex * 0.3f, 0.24f),
                    new Vector3f(0.74f, -0.58f, 0.34f),
                    new Vector3f(-0.76f, 0.16f, 0.62f).normalizeLocal(),
                    new Vector3f(0.22f, 0.92f, -0.32f).normalizeLocal(), 0f, 1f);
        }
        anim.setGripPose(true, 0.94f, 0.88f);
        anim.setGripPose(false, 0.94f, 0.88f);
    }

    private void applySideTriceps(CharacterAnimationController anim, boolean leftSideToMirror, float flex) {
        float dir = leftSideToMirror ? -1f : 1f;
        anim.setPelvisDrop(0.028f);
        anim.setBoneCharEuler(BoneSlot.PELVIS, 0f, -0.05f * dir, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_01, -0.04f, 0.12f * dir, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_02, -0.08f - flex, 0.20f * dir, 0f);
        anim.setBoneCharEuler(BoneSlot.SPINE_03, -0.04f, 0.12f * dir, 0f);
        anim.setBoneCharEuler(BoneSlot.HEAD, -0.02f, 0.48f * dir, 0f);

        if (!leftSideToMirror) {
            anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, -0.14f, 0.08f);
            anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, -0.16f, -0.04f);
            anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.22f, -0.08f, -0.06f);
            anim.setBoneCharEuler(BoneSlot.CALF_R, 0.42f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.FOOT_R, 0.16f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.10f, 0.08f, 0.08f);
            anim.setBoneCharEuler(BoneSlot.CALF_L, 0.16f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.FOOT_L, -0.06f, 0f, 0f);

            anim.solveArmIK(false, new Vector3f(-0.14f, 0.90f, -0.11f),
                    new Vector3f(-0.28f, 0.08f, -0.95f),
                    new Vector3f(0.32f, -0.92f, -0.22f).normalizeLocal(),
                    new Vector3f(0.92f, 0.34f, -0.16f).normalizeLocal(), 0f, 1f);
            anim.solveArmIK(true, new Vector3f(-0.08f, 0.93f, -0.16f),
                    new Vector3f(0.55f, -0.44f, -0.71f),
                    new Vector3f(-0.86f, -0.32f, 0.38f).normalizeLocal(),
                    new Vector3f(0.36f, -0.22f, 0.90f).normalizeLocal(), 0f, 1f);
        } else {
            anim.setBoneCharEuler(BoneSlot.CLAVICLE_L, 0f, 0.14f, -0.08f);
            anim.setBoneCharEuler(BoneSlot.CLAVICLE_R, 0f, 0.16f, 0.04f);
            anim.setBoneCharEuler(BoneSlot.THIGH_L, -0.22f, 0.08f, 0.06f);
            anim.setBoneCharEuler(BoneSlot.CALF_L, 0.42f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.FOOT_L, 0.16f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.THIGH_R, -0.10f, -0.08f, -0.08f);
            anim.setBoneCharEuler(BoneSlot.CALF_R, 0.16f, 0f, 0f);
            anim.setBoneCharEuler(BoneSlot.FOOT_R, -0.06f, 0f, 0f);

            anim.solveArmIK(true, new Vector3f(0.14f, 0.90f, -0.11f),
                    new Vector3f(0.28f, 0.08f, -0.95f),
                    new Vector3f(-0.32f, -0.92f, -0.22f).normalizeLocal(),
                    new Vector3f(-0.92f, 0.34f, -0.16f).normalizeLocal(), 0f, 1f);
            anim.solveArmIK(false, new Vector3f(0.08f, 0.93f, -0.16f),
                    new Vector3f(-0.55f, -0.44f, -0.71f),
                    new Vector3f(0.86f, -0.32f, 0.38f).normalizeLocal(),
                    new Vector3f(-0.36f, -0.22f, 0.90f).normalizeLocal(), 0f, 1f);
        }
        anim.setGripPose(true, 0.94f, 0.88f);
        anim.setGripPose(false, 0.94f, 0.88f);
    }

    /**
     * Mirror-focused full-body posing camera inside the locker room:
     * - Preset 0 (Default): Framed cleanly from the South-East corridor looking past the athlete directly
     *   into the full-length LockerPosingMirror so BOTH the full character AND his synchronized mirror
     *   reflection are clearly visible from head to sneakers!
     * - Preset 1: Over-shoulder direct mirror reflection view.
     * - Preset 2: Free 360° physique orbit around the posing athlete.
     */
    private void updatePosingInspectionCamera(Camera cam, GymCollisionWorld collision, float dt) {
        Vector3f pivot = new Vector3f(POSING_SPOT.x, 1.00f, POSING_SPOT.z);
        Vector3f desiredCamPos;
        Vector3f lookTarget;

        if (mirrorCamPreset == 0) {
            // Default Mirror & Athlete Showcase: clean full-body framing of both player AND full-length reflection!
            float baseAz = FastMath.PI + 0.62f + camOrbitAzimuth; // Positioned to the West-North looking South-East toward mirror!
            float cosP = FastMath.cos(camOrbitPitch);
            float sinP = FastMath.sin(camOrbitPitch);
            float dist = 2.62f;
            desiredCamPos = new Vector3f(
                    pivot.x + FastMath.sin(baseAz) * cosP * dist,
                    1.14f + sinP * 1.4f,
                    pivot.z + FastMath.cos(baseAz) * cosP * dist
            );
            lookTarget = new Vector3f(POSING_SPOT.x + 0.14f, 0.98f, POSING_SPOT.z + 0.52f);
        } else if (mirrorCamPreset == 1) {
            // Direct over-shoulder mirror reflection view (looking straight into LockerPosingMirror!)
            float baseAz = FastMath.PI + 0.28f + camOrbitAzimuth * 0.5f;
            desiredCamPos = new Vector3f(
                    pivot.x + FastMath.sin(baseAz) * 2.18f,
                    1.26f + camOrbitPitch * 0.8f,
                    pivot.z + FastMath.cos(baseAz) * 2.18f
            );
            lookTarget = new Vector3f(MIRROR_CENTER.x + 0.04f, 1.06f, MIRROR_CENTER.z);
        } else {
            // Free 360° physique inspection orbit
            float a = BASE_FACING_YAW + FastMath.PI + camOrbitAzimuth;
            float cosP = FastMath.cos(camOrbitPitch);
            float sinP = FastMath.sin(camOrbitPitch);
            desiredCamPos = new Vector3f(
                    pivot.x + FastMath.sin(a) * cosP * camDistance,
                    1.12f + sinP * camDistance,
                    pivot.z + FastMath.cos(a) * cosP * camDistance
            );
            lookTarget = new Vector3f(POSING_SPOT.x, 0.96f, POSING_SPOT.z);
        }

        // Clamp safely inside locker room bounds so camera never clips outside partition walls
        desiredCamPos.x = FastMath.clamp(desiredCamPos.x, LOCKER_MIN_X + 0.28f, LOCKER_MAX_X - 0.28f);
        desiredCamPos.z = FastMath.clamp(desiredCamPos.z, LOCKER_MIN_Z + 0.28f, LOCKER_MAX_Z - 0.28f);

        float targetClearance = collision != null
                ? collision.computeCameraClearance(pivot, desiredCamPos, 1.25f)
                : 1.0f;
        smoothedClearance = FastMath.interpolateLinear(Math.min(1f, dt * 10f), smoothedClearance, targetClearance);

        Vector3f finalCamPos = new Vector3f().interpolateLocal(pivot, desiredCamPos, smoothedClearance);
        cam.setLocation(finalCamPos);
        cam.lookAt(lookTarget, Vector3f.UNIT_Y);
    }

    /** Helper for automated visual verification (--verify-phase3 / --verify-phase8) to hold any exact stage cleanly. */
    public void setVerifySnapshot(PosingPhase targetPhase, float progress01, BodybuildingPose pose,
                                  PlayerController player, PlayerModel playerModel) {
        shirtAnimator.prepareForPlayer(playerModel);
        this.freezePhaseForVerify = (targetPhase == PosingPhase.REMOVING_SHIRT || targetPhase == PosingPhase.RESTORING_SHIRT);
        this.phase = targetPhase;
        this.activePose = pose;
        if (pose != null) {
            this.posePage = (pose.getSlotNumber() - 1) / 8;
        }
        this.currentBodyYaw = normalizeAngle(BASE_FACING_YAW + (pose != null ? pose.getIdealBodyYawOffset() : 0f));
        this.targetBodyYaw = this.currentBodyYaw;
        this.camOrbitAzimuth = 0f;
        this.camOrbitPitch = 0.06f;

        player.getPosition().set(POSING_SPOT);
        player.setFacingYaw(currentBodyYaw);
        playerModel.setRootTransform(POSING_SPOT, currentBodyYaw, 0f);

        if (targetPhase == PosingPhase.REMOVING_SHIRT) {
            this.phaseTimer = progress01 * SHIRT_REMOVE_DURATION;
            ui.closeAll();
            applyShirtTransitionPoseAndCloth(playerModel.getAnimController(), playerModel, progress01, false);
        } else if (targetPhase == PosingPhase.RESTORING_SHIRT) {
            this.phaseTimer = progress01 * SHIRT_RESTORE_DURATION;
            ui.closeAll();
            applyShirtTransitionPoseAndCloth(playerModel.getAnimController(), playerModel, progress01, true);
        } else if (targetPhase == PosingPhase.POSING) {
            this.phaseTimer = 0f;
            shirtAnimator.setVisible(false);
            playerModel.setShirtPresentation(true, false);
            ui.closeLockerMenu();
            ui.openPosingPanel(pose, posePage, mirrorCamPreset);
        } else if (targetPhase == PosingPhase.INACTIVE) {
            forceRestoreOutfitAndExit(player, playerModel);
        }
    }

    private static Vector3f lerpVec(Vector3f a, Vector3f b, float t) {
        return new Vector3f(
                FastMath.interpolateLinear(t, a.x, b.x),
                FastMath.interpolateLinear(t, a.y, b.y),
                FastMath.interpolateLinear(t, a.z, b.z)
        );
    }

    private static float smoothStep(float t) {
        float c = FastMath.clamp(t, 0f, 1f);
        return c * c * (3f - 2f * c);
    }

    private static float normalizeAngle(float angle) {
        while (angle > FastMath.PI) angle -= FastMath.TWO_PI;
        while (angle < -FastMath.PI) angle += FastMath.TWO_PI;
        return angle;
    }

    private static float lerpAngle(float from, float to, float t) {
        float diff = normalizeAngle(to - from);
        return normalizeAngle(from + diff * FastMath.clamp(t, 0f, 1f));
    }

    public void cleanup() {
        ui.closeAll();
        shirtAnimator.cleanup();
    }
}
