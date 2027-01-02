package com.irontitan.jme.boxing;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.GymCollisionWorld;
import com.irontitan.jme.GymZoneBuilder;
import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.boxing.BoxingPoseEngine.HitReactionKind;
import com.irontitan.jme.boxing.BoxingTrainingUI.SparringOpponentEntry;
import com.irontitan.jme.character.CharacterAnimationController;
import com.irontitan.jme.character.NpcManager;
import com.irontitan.jme.character.NpcManager.NpcAgent;
import com.irontitan.model.CharacterStats;
import com.irontitan.model.MuscleGroup;
import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Phase 4 Championship Boxing Ring & Controlled NPC Sparring System.
 *
 * Uses the existing Championship SparringRing in the SE Combat Arena (cx=10.90, cz=5.60,
 * canvas Y=0.405m) and extends existing NpcManager fighters cleanly via pausedForCinematic +
 * finishCinematicForNpc (never creates a duplicate NPC manager or competing animation controller).
 *
 * State Machine:
 *   INACTIVE -> RING_MENU -> ENTERING_RING -> SPARRING -> ROUND_END -> EXITING_RING -> INACTIVE
 */
public final class BoxingSparringSystem {

    public enum SparringPhase {
        INACTIVE,
        RING_MENU,
        ENTERING_RING,
        SPARRING,
        ROUND_END,
        EXITING_RING
    }

    // Existing Championship SparringRing geometry (GymEquipmentBuilder: x2d=1240, y2d=690, w2d=410, h2d=340)
    public static final float RING_CENTER_X = GymZoneBuilder.toWorldX(1240 + 410 * 0.5f); // 10.90m
    public static final float RING_CENTER_Z = GymZoneBuilder.toWorldZ(690 + 340 * 0.5f);  //  5.60m
    public static final float RING_FLOOR_Y = 0.405f;

    // Safe inner-rope fighter boundaries (0.70m inside all four taut ropes -> zero rope clipping!)
    private static final float RING_MIN_X = RING_CENTER_X - 3.20f;
    private static final float RING_MAX_X = RING_CENTER_X + 3.20f;
    private static final float RING_MIN_Z = RING_CENTER_Z - 2.50f;
    private static final float RING_MAX_Z = RING_CENTER_Z + 2.50f;

    // Safe West entry/exit step coordinate just outside the ring platform collider
    public static final Vector3f RING_EXIT_POINT = new Vector3f(6.15f, 0f, RING_CENTER_Z);
    private static final Vector3f RING_NPC_SAFE_FALLBACK = new Vector3f(7.20f, 0f, -0.40f);

    private static final float MIN_FIGHTER_SEPARATION = 0.86f;
    private static final float ROUND_DURATION = 60.0f;
    private static final float ENTER_DURATION = 0.72f;
    private static final float ROUND_END_DURATION = 2.60f;
    private static final float EXIT_DURATION = 0.42f;

    private static final Set<String> ELIGIBLE_BOXER_IDS = Set.of(
            "coach_kai", "rex", "big_marcus", "viktor", "chad"
    );

    private static final class FighterState {
        final Vector3f pos = new Vector3f();
        float yaw = 0f;
        float stamina = 100f;
        int cleanHits = 0;

        BoxingMove activeMove = null;
        BoxingMove queuedMove = null;
        float moveTimer = 0f;
        boolean impactFired = false;
        float attackCooldown = 0f;
        float slipCooldown = 0f;
        float slipDir = 1f;
        boolean blockHeld = false;

        HitReactionKind reaction = HitReactionKind.NONE;
        float reactionTimer = 0f;
        float reactionDuration = 0.30f;

        float moveFwdInput = 0f;
        float moveStrafeInput = 0f;
        float knockbackSpeed = 0f;
        final Vector3f knockbackDir = new Vector3f();

        void resetForRound(float x, float z, float startYaw) {
            pos.set(x, RING_FLOOR_Y, z);
            yaw = startYaw;
            stamina = 100f;
            cleanHits = 0;
            activeMove = null;
            queuedMove = null;
            moveTimer = 0f;
            impactFired = false;
            attackCooldown = 0.25f;
            slipCooldown = 0f;
            blockHeld = false;
            reaction = HitReactionKind.NONE;
            reactionTimer = 0f;
            moveFwdInput = 0f;
            moveStrafeInput = 0f;
            knockbackSpeed = 0f;
        }
    }

    private final AssetManager assetManager;
    private final BoxingTrainingUI ui;
    private final Random rng = new Random(4044);

    private SparringPhase phase = SparringPhase.INACTIVE;
    private float phaseTimer = 0f;
    private float roundTimer = ROUND_DURATION;
    private float rhythmTime = 0f;

    private final FighterState playerF = new FighterState();
    private final FighterState npcF = new FighterState();
    private NpcAgent activeOpponent = null;
    private final Vector3f savedNpcFloorPos = new Vector3f();
    private float savedNpcYaw = 0f;
    private List<SparringOpponentEntry> menuEntries = List.of();

    // Tactical NPC AI brain state
    private float npcDecisionTimer = 0.55f;
    private float npcStrafeBias = 1f;
    private float npcBlockTimer = 0f;
    private final java.util.ArrayDeque<BoxingMove> npcPlannedCombo = new java.util.ArrayDeque<>(3);
    private float npcAggression = 0.55f;
    private float npcDefenseRate = 0.34f;
    private float npcSlipRate = 0.16f;

    // Broadcast camera & HUD callout
    private String calloutLine = "Touch gloves! Keep your guard up.";
    private float calloutTimer = 0f;
    private final Vector3f smoothedCamPos = new Vector3f();
    private final Vector3f smoothedCamLook = new Vector3f();
    private boolean camInitialized = false;
    private boolean verifyFreezeMode = false;

    // Scratch vectors
    private final Vector3f targetWorld = new Vector3f();
    private final Vector3f targetChar = new Vector3f();
    private final Quaternion tmpInvRot = new Quaternion();

    public BoxingSparringSystem(AssetManager assetManager, BoxingTrainingUI ui) {
        this.assetManager = assetManager;
        this.ui = ui;
    }

    public static boolean isEligibleBoxerId(String npcId) {
        return npcId != null && ELIGIBLE_BOXER_IDS.contains(npcId);
    }

    public static boolean isNearBoxingRing(Vector3f playerPos) {
        if (playerPos == null) {
            return false;
        }
        // Generous apron/steps detection around the Championship Boxing Ring (outside collider!)
        float dx = playerPos.x - RING_CENTER_X;
        float dz = playerPos.z - RING_CENTER_Z;
        return Math.abs(dx) <= 5.60f && Math.abs(dz) <= 4.70f;
    }

    public SparringPhase getPhase() {
        return phase;
    }

    public boolean isRingMenuOpen() {
        return phase == SparringPhase.RING_MENU;
    }

    public boolean isSparringActive() {
        return phase == SparringPhase.ENTERING_RING
                || phase == SparringPhase.SPARRING
                || phase == SparringPhase.ROUND_END
                || phase == SparringPhase.EXITING_RING;
    }

    public boolean isAnyActive() {
        return phase != SparringPhase.INACTIVE;
    }

    public String getPromptHint(Vector3f playerPos) {
        if (phase == SparringPhase.SPARRING) {
            return "Sparring: [J/K/U/4/5] Punches | [L] Block | [Space] Slip | [WASD] Footwork | [R] Reset | [E/Esc] End";
        }
        if (phase == SparringPhase.ENTERING_RING) {
            return "Stepping into the Championship Boxing Ring...";
        }
        if (phase == SparringPhase.ROUND_END) {
            return "Round complete! Press [E] or [Esc] to exit ring.";
        }
        if (phase == SparringPhase.INACTIVE && isNearBoxingRing(playerPos)) {
            return "Press [E] at Boxing Ring — Start Sparring";
        }
        return "";
    }

    public boolean openRingMenu(NpcManager npcManager) {
        if (phase != SparringPhase.INACTIVE || npcManager == null) {
            return false;
        }
        List<SparringOpponentEntry> list = new ArrayList<>();
        addOpponentIfPresent(npcManager, list, "coach_kai", "Technical Coach — Sharp jabs & guard", "PRO");
        addOpponentIfPresent(npcManager, list, "rex", "Combat Brawler — Heavy hooks & crosses", "HARD");
        addOpponentIfPresent(npcManager, list, "big_marcus", "Heavyweight — Power cross & uppercut", "MEDIUM");
        addOpponentIfPresent(npcManager, list, "viktor", "Veteran Striker — High guard & counters", "PRO");
        if (list.isEmpty()) {
            addOpponentIfPresent(npcManager, list, "chad", "Athletic Gym Regular — Balanced sparring pace", "NORMAL");
        }
        if (list.isEmpty()) {
            return false;
        }
        this.menuEntries = list;
        this.phase = SparringPhase.RING_MENU;
        ui.openRingMenu(list);
        return true;
    }

    private void addOpponentIfPresent(NpcManager npcManager, List<SparringOpponentEntry> out,
                                      String id, String style, String diff) {
        NpcAgent agent = npcManager.findAgentById(id);
        if (agent != null && agent.isActiveInGym()) {
            out.add(new SparringOpponentEntry(id, agent.getDefinition().getDisplayName(), style, diff));
        }
    }

    public void closeRingMenu() {
        if (phase == SparringPhase.RING_MENU) {
            ui.closeRingMenu();
            phase = SparringPhase.INACTIVE;
        }
    }

    public String handleRingMenuChoice(int choiceNum,
                                       PlayerController player,
                                       PlayerModel playerModel,
                                       NpcManager npcManager) {
        if (phase != SparringPhase.RING_MENU) {
            return null;
        }
        int idx = choiceNum - 1;
        if (idx < 0 || idx >= menuEntries.size()) {
            return null;
        }
        SparringOpponentEntry picked = menuEntries.get(idx);
        ui.closeRingMenu();
        NpcAgent npc = npcManager.findAgentById(picked.npcId());
        return startSparring(npc, player, playerModel, npcManager);
    }

    /**
     * Launches a controlled 60-second sparring round in the Championship Boxing Ring against an eligible NPC.
     * Prevents multiple simultaneous sessions and cleanly pauses the opponent's wandering AI.
     */
    public String startSparring(NpcAgent opponent,
                                PlayerController player,
                                PlayerModel playerModel,
                                NpcManager npcManager) {
        if (phase != SparringPhase.INACTIVE && phase != SparringPhase.RING_MENU) {
            return null;
        }
        if (opponent == null || !opponent.isActiveInGym()) {
            closeRingMenu();
            return "No eligible boxing partner available right now.";
        }
        ui.closeRingMenu();

        this.activeOpponent = opponent;
        this.savedNpcFloorPos.set(opponent.getPosition().x, 0f, opponent.getPosition().z);
        this.savedNpcYaw = opponent.getFacingYaw();

        // Safely pause opponent's normal AI & clear any carried gym props before putting on boxing gloves!
        if (opponent.getReservedSpot() != null) {
            npcManager.getReservations().release(opponent.getReservedSpot().getId(), opponent.getDefinition().getId());
        }
        opponent.getExerciseRunner().detachAllProps();
        opponent.setPausedForCinematic(true);
        opponent.setBodyPitch(0f);

        // Configure opponent boxing style profile
        configureOpponentStyle(opponent.getDefinition().getId());

        // Position both fighters cleanly on the canvas facing each other in orthodox guard
        resetFighterPositions(player, playerModel, opponent, true);
        roundTimer = ROUND_DURATION;
        rhythmTime = 0f;
        camInitialized = false;
        verifyFreezeMode = false;
        calloutLine = "DING! Sparring vs " + opponent.getDefinition().getDisplayName() + " — Guard up!";
        calloutTimer = 2.5f;

        // Equip rich crimson (red corner) & royal blue (blue corner) championship boxing gloves!
        BoxingPoseEngine.attachSessionGloves(assetManager,
                playerModel.getAttachmentsNode("hand_l"),
                playerModel.getAttachmentsNode("hand_r"),
                new ColorRGBA(0.46f, 0.012f, 0.015f, 1f));
        var npcSkin = opponent.getInstance().getSkinningControl();
        if (npcSkin != null) {
            BoxingPoseEngine.attachSessionGloves(assetManager,
                    npcSkin.getAttachmentsNode("hand_l"),
                    npcSkin.getAttachmentsNode("hand_r"),
                    new ColorRGBA(0.012f, 0.065f, 0.44f, 1f));
        }

        phase = SparringPhase.ENTERING_RING;
        phaseTimer = 0f;
        SoundFX.playRingBell(1);
        return "Sparring started vs " + opponent.getDefinition().getDisplayName() + "!";
    }

    private void configureOpponentStyle(String id) {
        npcDecisionTimer = 0.75f;
        npcBlockTimer = 0f;
        npcPlannedCombo.clear();
        npcStrafeBias = rng.nextBoolean() ? 1f : -1f;
        if ("coach_kai".equals(id)) {
            npcAggression = 0.62f; npcDefenseRate = 0.42f; npcSlipRate = 0.20f;
        } else if ("rex".equals(id)) {
            npcAggression = 0.76f; npcDefenseRate = 0.28f; npcSlipRate = 0.14f;
        } else if ("viktor".equals(id)) {
            npcAggression = 0.56f; npcDefenseRate = 0.44f; npcSlipRate = 0.14f;
        } else {
            npcAggression = 0.60f; npcDefenseRate = 0.30f; npcSlipRate = 0.12f;
        }
    }

    /** Resets both fighters cleanly to center-ring neutral starting positions without restarting the match. */
    public String resetRingPositions(PlayerController player, PlayerModel playerModel) {
        if (phase != SparringPhase.SPARRING || activeOpponent == null) {
            return null;
        }
        resetFighterPositions(player, playerModel, activeOpponent, false);
        calloutLine = "Positions reset to center ring — Box!";
        calloutTimer = 1.6f;
        SoundFX.playRingBell(1);
        return "Ring positions reset.";
    }

    private void resetFighterPositions(PlayerController player, PlayerModel playerModel, NpcAgent opponent, boolean resetScores) {
        float pStam = playerF.stamina;
        float nStam = npcF.stamina;
        int pHits = playerF.cleanHits;
        int nHits = npcF.cleanHits;

        playerF.resetForRound(RING_CENTER_X - 0.66f, RING_CENTER_Z, FastMath.HALF_PI);
        npcF.resetForRound(RING_CENTER_X + 0.66f, RING_CENTER_Z, -FastMath.HALF_PI);
        if (!resetScores) {
            playerF.stamina = pStam;
            npcF.stamina = nStam;
            playerF.cleanHits = pHits;
            npcF.cleanHits = nHits;
        }
        npcPlannedCombo.clear();
        npcBlockTimer = 0f;

        if (player != null) {
            player.getPosition().set(playerF.pos);
            player.setFacingYaw(playerF.yaw);
        }
        if (playerModel != null) {
            playerModel.setRootTransform(playerF.pos, playerF.yaw, 0f);
        }
        if (opponent != null) {
            opponent.getPosition().set(npcF.pos);
            opponent.setFacingYaw(npcF.yaw);
        }
    }

    // --- Player Sparring Inputs (reusing existing combat/movement keys cleanly) ---
    public boolean triggerPlayerPunch(BoxingMove move) {
        if (phase != SparringPhase.SPARRING || move == null || !move.isAttack()) {
            return false;
        }
        if (playerF.reactionTimer > 0.14f) {
            return false; // Briefly stunned mid-reaction -> prevents broken animation overlap!
        }
        if (playerF.activeMove == null && playerF.attackCooldown <= 0f) {
            startFighterMove(playerF, move, true);
            maybeTriggerNpcDefense(move);
            return true;
        }
        if (playerF.activeMove != null && playerF.activeMove.isAttack()
                && (playerF.moveTimer / playerF.activeMove.getDuration()) >= 0.42f) {
            playerF.queuedMove = move;
            return true;
        }
        return false;
    }

    public void setPlayerBlockHeld(boolean held) {
        playerF.blockHeld = held;
    }

    public boolean triggerPlayerSlip() {
        if (phase != SparringPhase.SPARRING || playerF.activeMove != null || playerF.slipCooldown > 0f) {
            return false;
        }
        playerF.slipDir = (playerF.moveStrafeInput < -0.1f) ? -1f : 1f;
        startFighterMove(playerF, BoxingMove.DODGE_SLIP, true);
        playerF.slipCooldown = 0.72f;
        return true;
    }

    public void setPlayerFootwork(float fwd, float strafe) {
        playerF.moveFwdInput = FastMath.clamp(fwd, -1f, 1f);
        playerF.moveStrafeInput = FastMath.clamp(strafe, -1f, 1f);
    }

    public String requestEndSparring() {
        if (phase == SparringPhase.RING_MENU) {
            closeRingMenu();
            return "Left Boxing Ring.";
        }
        if (phase == SparringPhase.ENTERING_RING || phase == SparringPhase.SPARRING || phase == SparringPhase.ROUND_END) {
            phase = SparringPhase.EXITING_RING;
            phaseTimer = 0f;
            SoundFX.playRingBell(2);
            return "Ending sparring session...";
        }
        return null;
    }

    /** Hard cleanup guarantee: restores player to gym floor, detaches gloves, resumes NPC AI cleanly. */
    public void forceExitCleanly(PlayerController player, PlayerModel playerModel, NpcManager npcManager) {
        ui.hideAll();
        if (playerModel != null) {
            BoxingPoseEngine.detachSessionGloves(
                    playerModel.getAttachmentsNode("hand_l"),
                    playerModel.getAttachmentsNode("hand_r")
            );
            playerModel.getAnimController().setManualPoseMode(false);
            playerModel.getAnimController().setPelvisDrop(0f);
        }
        if (player != null) {
            player.getPosition().set(RING_EXIT_POINT);
            player.setFacingYaw(-FastMath.HALF_PI);
            if (playerModel != null) {
                playerModel.setRootTransform(RING_EXIT_POINT, -FastMath.HALF_PI, 0f);
            }
        }
        if (activeOpponent != null) {
            var npcSkin = activeOpponent.getInstance().getSkinningControl();
            if (npcSkin != null) {
                BoxingPoseEngine.detachSessionGloves(
                        npcSkin.getAttachmentsNode("hand_l"),
                        npcSkin.getAttachmentsNode("hand_r")
                );
            }
            activeOpponent.getInstance().getAnimController().setPelvisDrop(0f);
            // Restore NPC safely outside the ring collider before resuming AI!
            Vector3f safePos = isNearBoxingRing(savedNpcFloorPos) ? RING_NPC_SAFE_FALLBACK : savedNpcFloorPos;
            activeOpponent.getPosition().set(safePos.x, 0f, safePos.z);
            activeOpponent.setFacingYaw(savedNpcYaw);
            if (npcManager != null) {
                npcManager.finishCinematicForNpc(activeOpponent);
            } else {
                activeOpponent.getInstance().getAnimController().setManualPoseMode(false);
                activeOpponent.setPausedForCinematic(false);
            }
            activeOpponent = null;
        }
        phase = SparringPhase.INACTIVE;
        phaseTimer = 0f;
        verifyFreezeMode = false;
    }

    /**
     * Main per-frame update for Championship Ring Sparring (footwork, NPC AI, hit detection,
     * analytical IK boxing poses, hit reactions, broadcast camera, and HUD).
     */
    public String update(float dt,
                         PlayerController player,
                         PlayerModel playerModel,
                         NpcManager npcManager,
                         CharacterStats playerStats,
                         Camera cam,
                         GymCollisionWorld collision,
                         boolean allowCameraControl) {
        if (phase == SparringPhase.INACTIVE || phase == SparringPhase.RING_MENU) {
            if (phase == SparringPhase.RING_MENU && !isNearBoxingRing(player.getPosition())) {
                closeRingMenu();
            }
            return null;
        }
        if (activeOpponent == null) {
            forceExitCleanly(player, playerModel, npcManager);
            return null;
        }

        rhythmTime += dt;
        phaseTimer += dt;
        if (calloutTimer > 0f) {
            calloutTimer -= dt;
        }

        CharacterAnimationController playerAnim = playerModel.getAnimController();
        CharacterAnimationController npcAnim = activeOpponent.getInstance().getAnimController();
        String statusReturn = null;

        switch (phase) {
            case ENTERING_RING -> {
                float t = smoothStep(FastMath.clamp(phaseTimer / ENTER_DURATION, 0f, 1f));
                playerAnim.setManualPoseMode(true);
                playerAnim.setManualBlendRate(14f);
                npcAnim.setManualPoseMode(true);
                npcAnim.setManualBlendRate(14f);

                applyFighterRootTransforms(player, playerModel);
                playerAnim.clearManualTargets();
                npcAnim.clearManualTargets();
                BoxingPoseEngine.applyBoxingPose(playerAnim, t, rhythmTime, 0f, 0f, null, 0f, null, false, 0f, HitReactionKind.NONE, 0f);
                BoxingPoseEngine.applyBoxingPose(npcAnim, t, rhythmTime + 1.1f, 0f, 0f, null, 0f, null, false, 0f, HitReactionKind.NONE, 0f);

                ui.updateSparringHud(activeOpponent.getDefinition().getDisplayName(),
                        playerF.stamina, npcF.stamina, playerF.cleanHits, npcF.cleanHits, roundTimer, calloutLine);

                if (phaseTimer >= ENTER_DURATION) {
                    phase = SparringPhase.SPARRING;
                    phaseTimer = 0f;
                }
            }
            case SPARRING -> {
                if (!verifyFreezeMode) {
                    roundTimer = Math.max(0f, roundTimer - dt);
                    updateFighterTimers(playerF, dt);
                    updateFighterTimers(npcF, dt);
                    updateNpcBoxerAI(dt);
                    updateRingMovementAndSpacing(dt);
                    resolveActiveStrikes(dt, playerModel);

                    // Check round completion
                    if (roundTimer <= 0f || playerF.stamina <= 0f || npcF.stamina <= 0f) {
                        statusReturn = finishRoundAndAward(playerStats);
                    }
                }

                applyFighterRootTransforms(player, playerModel);
                applyFighterBoxingPose(playerAnim, playerF, npcF, playerModel, null);
                applyFighterBoxingPose(npcAnim, npcF, playerF, null, activeOpponent);

                ui.updateSparringHud(activeOpponent.getDefinition().getDisplayName(),
                        playerF.stamina, npcF.stamina, playerF.cleanHits, npcF.cleanHits, roundTimer, calloutLine);
            }
            case ROUND_END -> {
                applyFighterRootTransforms(player, playerModel);
                playerAnim.setManualPoseMode(true);
                playerAnim.setManualBlendRate(9f);
                npcAnim.setManualPoseMode(true);
                npcAnim.setManualBlendRate(9f);
                playerAnim.clearManualTargets();
                npcAnim.clearManualTargets();
                BoxingPoseEngine.applyBoxingPose(playerAnim, 0.35f, rhythmTime, 0f, 0f, null, 0f, null, false, 0f, HitReactionKind.NONE, 0f);
                BoxingPoseEngine.applyBoxingPose(npcAnim, 0.35f, rhythmTime + 0.9f, 0f, 0f, null, 0f, null, false, 0f, HitReactionKind.NONE, 0f);

                ui.updateSparringHud(activeOpponent.getDefinition().getDisplayName(),
                        playerF.stamina, npcF.stamina, playerF.cleanHits, npcF.cleanHits, 0f, calloutLine);

                if (phaseTimer >= ROUND_END_DURATION) {
                    phase = SparringPhase.EXITING_RING;
                    phaseTimer = 0f;
                }
            }
            case EXITING_RING -> {
                if (phaseTimer >= EXIT_DURATION) {
                    forceExitCleanly(player, playerModel, npcManager);
                    statusReturn = "Exited Championship Boxing Ring — returned to normal gameplay.";
                }
            }
            default -> {}
        }

        if (allowCameraControl && cam != null && phase != SparringPhase.INACTIVE) {
            updateBroadcastRingCamera(cam, collision, dt);
        }
        return statusReturn;
    }

    private void updateFighterTimers(FighterState f, float dt) {
        if (f.attackCooldown > 0f) f.attackCooldown = Math.max(0f, f.attackCooldown - dt);
        if (f.slipCooldown > 0f) f.slipCooldown = Math.max(0f, f.slipCooldown - dt);
        if (f.reactionTimer > 0f) {
            f.reactionTimer = Math.max(0f, f.reactionTimer - dt);
            if (f.reactionTimer <= 0f) {
                f.reaction = HitReactionKind.NONE;
            }
        }
        // Gradual stamina recovery when guarding or circling between exchanges
        if (f.activeMove == null && f.reactionTimer <= 0f) {
            f.stamina = Math.min(100f, f.stamina + dt * 3.8f);
        }
    }

    private void updateNpcBoxerAI(float dt) {
        if (npcBlockTimer > 0f) {
            npcBlockTimer = Math.max(0f, npcBlockTimer - dt);
            npcF.blockHeld = npcBlockTimer > 0f;
        } else {
            npcF.blockHeld = false;
        }

        float dist = distXZ(npcF.pos, playerF.pos);
        npcDecisionTimer -= dt;

        // Tactical spacing & lateral circling around player
        if (npcF.activeMove != null || npcF.reactionTimer > 0f) {
            npcF.moveFwdInput = 0f;
            npcF.moveStrafeInput = 0f;
        } else if (dist > 1.24f) {
            npcF.moveFwdInput = 0.85f;
            npcF.moveStrafeInput = npcStrafeBias * 0.35f;
        } else if (dist < 0.96f) {
            npcF.moveFwdInput = -0.75f;
            npcF.moveStrafeInput = npcStrafeBias * 0.65f;
        } else {
            // Ideal striking pocket: circle smoothly & mix feints/strikes
            npcF.moveFwdInput = (dist > 1.10f) ? 0.25f : -0.15f;
            npcF.moveStrafeInput = npcStrafeBias * 0.72f;
        }

        // Execute queued NPC combination punches cleanly without overlap!
        if (npcF.activeMove == null && npcF.attackCooldown <= 0f && npcF.reactionTimer <= 0f && !npcPlannedCombo.isEmpty()) {
            if (dist <= 1.32f) {
                BoxingMove next = npcPlannedCombo.poll();
                startFighterMove(npcF, next, false);
                return;
            }
        }

        if (npcDecisionTimer <= 0f) {
            npcDecisionTimer = 0.65f + rng.nextFloat() * 0.85f;
            if (rng.nextFloat() < 0.42f) {
                npcStrafeBias = -npcStrafeBias;
            }

            if (npcF.activeMove == null && npcF.reactionTimer <= 0f && dist <= 1.32f) {
                float roll = rng.nextFloat();
                if (roll < npcAggression) {
                    planNpcCombination();
                } else if (roll < npcAggression + 0.22f) {
                    npcBlockTimer = 0.65f + rng.nextFloat() * 0.45f;
                    npcF.blockHeld = true;
                }
            }
        }
    }

    private void planNpcCombination() {
        npcPlannedCombo.clear();
        int pattern = rng.nextInt(6);
        switch (pattern) {
            case 0 -> npcPlannedCombo.add(BoxingMove.JAB);
            case 1 -> { npcPlannedCombo.add(BoxingMove.JAB); npcPlannedCombo.add(BoxingMove.CROSS); }
            case 2 -> { npcPlannedCombo.add(BoxingMove.JAB); npcPlannedCombo.add(BoxingMove.CROSS); npcPlannedCombo.add(BoxingMove.LEFT_HOOK); }
            case 3 -> { npcPlannedCombo.add(BoxingMove.LEFT_HOOK); npcPlannedCombo.add(BoxingMove.RIGHT_HOOK); }
            case 4 -> { npcPlannedCombo.add(BoxingMove.JAB); npcPlannedCombo.add(BoxingMove.UPPERCUT); }
            default -> { npcPlannedCombo.add(BoxingMove.JAB); npcPlannedCombo.add(BoxingMove.JAB); npcPlannedCombo.add(BoxingMove.CROSS); }
        }
        BoxingMove first = npcPlannedCombo.poll();
        if (first != null) {
            startFighterMove(npcF, first, false);
        }
    }

    /** Reactive NPC defense when the player throws a strike: authentic blocking or head slip! */
    private void maybeTriggerNpcDefense(BoxingMove incoming) {
        if (npcF.activeMove != null || npcF.reactionTimer > 0f) {
            return;
        }
        float dist = distXZ(npcF.pos, playerF.pos);
        if (dist > 1.55f) {
            return;
        }
        float roll = rng.nextFloat();
        if (roll < npcSlipRate && npcF.slipCooldown <= 0f) {
            npcF.slipDir = rng.nextBoolean() ? 1f : -1f;
            startFighterMove(npcF, BoxingMove.DODGE_SLIP, false);
            npcF.slipCooldown = 1.25f;
        } else if (roll < npcSlipRate + npcDefenseRate) {
            npcBlockTimer = 0.55f;
            npcF.blockHeld = true;
        }
    }

    private void updateRingMovementAndSpacing(float dt) {
        stepFighterInRing(playerF, npcF, dt, 1.85f);
        stepFighterInRing(npcF, playerF, dt, 1.45f);

        // Enforce minimum body separation so fighters never walk inside each other
        float dx = npcF.pos.x - playerF.pos.x;
        float dz = npcF.pos.z - playerF.pos.z;
        float dist = FastMath.sqrt(dx * dx + dz * dz);
        if (dist < MIN_FIGHTER_SEPARATION) {
            float nx = (dist > 1e-4f) ? (dx / dist) : 1f;
            float nz = (dist > 1e-4f) ? (dz / dist) : 0f;
            float push = (MIN_FIGHTER_SEPARATION - dist) * 0.5f;
            playerF.pos.x -= nx * push;
            playerF.pos.z -= nz * push;
            npcF.pos.x += nx * push;
            npcF.pos.z += nz * push;
        }

        // Strict inner-ring rope clamp (prevents stepping or punching outside ropes!)
        clampInsideRing(playerF.pos);
        clampInsideRing(npcF.pos);

        // Keep both boxers squared up & continuously facing each other
        playerF.yaw = FastMath.atan2(npcF.pos.x - playerF.pos.x, npcF.pos.z - playerF.pos.z);
        npcF.yaw = FastMath.atan2(playerF.pos.x - npcF.pos.x, playerF.pos.z - npcF.pos.z);
    }

    private void stepFighterInRing(FighterState self, FighterState other, float dt, float moveSpeed) {
        float dx = other.pos.x - self.pos.x;
        float dz = other.pos.z - self.pos.z;
        float len = FastMath.sqrt(dx * dx + dz * dz);
        float fwdX = (len > 1e-4f) ? (dx / len) : 1f;
        float fwdZ = (len > 1e-4f) ? (dz / len) : 0f;
        // Right perpendicular of facing vector
        float rightX = -fwdZ;
        float rightZ = fwdX;

        float speedScale = (self.activeMove != null || self.blockHeld) ? 0.35f : 1.0f;
        self.pos.x += (fwdX * self.moveFwdInput + rightX * self.moveStrafeInput) * moveSpeed * speedScale * dt;
        self.pos.z += (fwdZ * self.moveFwdInput + rightZ * self.moveStrafeInput) * moveSpeed * speedScale * dt;

        // Smooth controlled step-back recoil from landed hits
        if (self.knockbackSpeed > 0.01f) {
            self.pos.x += self.knockbackDir.x * self.knockbackSpeed * dt;
            self.pos.z += self.knockbackDir.z * self.knockbackSpeed * dt;
            self.knockbackSpeed = Math.max(0f, self.knockbackSpeed - dt * 5.2f);
        }
        self.pos.y = RING_FLOOR_Y;
    }

    private void resolveActiveStrikes(float dt, PlayerModel playerModel) {
        advanceFighterStrike(playerF, npcF, true, dt);
        advanceFighterStrike(npcF, playerF, false, dt);
    }

    private void advanceFighterStrike(FighterState attacker, FighterState defender, boolean isPlayerAttacker, float dt) {
        if (attacker.activeMove == null) {
            return;
        }
        attacker.moveTimer += dt;
        float normT = attacker.moveTimer / attacker.activeMove.getDuration();

        // Register contact STRICTLY at exact impact marker!
        if (attacker.activeMove.isAttack() && !attacker.impactFired && normT >= attacker.activeMove.getImpactNormTime()) {
            attacker.impactFired = true;
            evaluateStrikeContact(attacker, defender, attacker.activeMove, isPlayerAttacker);
        }

        // Smooth queued combo follow-up
        if (attacker.queuedMove != null && normT >= 0.85f) {
            BoxingMove next = attacker.queuedMove;
            attacker.queuedMove = null;
            startFighterMove(attacker, next, isPlayerAttacker);
            if (isPlayerAttacker) {
                maybeTriggerNpcDefense(next);
            }
            return;
        }

        if (normT >= 1.0f) {
            attacker.activeMove = null;
            attacker.moveTimer = 0f;
            attacker.attackCooldown = isPlayerAttacker ? 0.08f : (npcPlannedCombo.isEmpty() ? 0.36f : 0.06f);
        }
    }

    private void evaluateStrikeContact(FighterState attacker, FighterState defender,
                                       BoxingMove move, boolean isPlayerAttacker) {
        float dist = distXZ(attacker.pos, defender.pos);
        String oppName = activeOpponent != null ? activeOpponent.getDefinition().getDisplayName() : "Opponent";

        if (dist > move.getEffectiveRange()) {
            calloutLine = (isPlayerAttacker ? "Your " : oppName + "'s ") + move.getDisplayName() + " fell short!";
            calloutTimer = 1.2f;
            return;
        }
        if (defender.activeMove == BoxingMove.DODGE_SLIP) {
            SoundFX.playGloveWhoosh();
            calloutLine = (isPlayerAttacker ? oppName + " slipped your " : "Nice slip! Evaded ") + move.getDisplayName() + "!";
            calloutTimer = 1.4f;
            return;
        }

        // Pushback unit direction away from attacker
        float dx = defender.pos.x - attacker.pos.x;
        float dz = defender.pos.z - attacker.pos.z;
        float len = Math.max(1e-4f, FastMath.sqrt(dx * dx + dz * dz));

        if (defender.blockHeld && defender.activeMove == null) {
            // Crisp Defensive Block Absorption!
            defender.reaction = HitReactionKind.BLOCKED_IMPACT;
            defender.reactionDuration = 0.22f;
            defender.reactionTimer = 0.22f;
            defender.stamina = Math.max(0f, defender.stamina - move.getSparringDamage() * 0.24f);
            defender.knockbackDir.set(dx / len, 0f, dz / len);
            defender.knockbackSpeed = 0.45f;
            SoundFX.playBlock();
            calloutLine = (isPlayerAttacker ? oppName + " blocked your " : "Blocked " + oppName + "'s ") + move.getDisplayName() + "!";
            calloutTimer = 1.4f;
            return;
        }

        // CLEAN HIT CONNECTED!
        attacker.cleanHits++;
        defender.stamina = Math.max(0f, defender.stamina - move.getSparringDamage());
        defender.reaction = switch (move) {
            case LEFT_HOOK -> HitReactionKind.HOOK_FROM_LEFT;
            case RIGHT_HOOK -> HitReactionKind.HOOK_FROM_RIGHT;
            case UPPERCUT -> HitReactionKind.UPPERCUT_CHIN;
            default -> HitReactionKind.STRAIGHT_HEAD;
        };
        defender.reactionDuration = move.isHeavyStrike() ? 0.36f : 0.26f;
        defender.reactionTimer = defender.reactionDuration;
        defender.knockbackDir.set(dx / len, 0f, dz / len);
        defender.knockbackSpeed = move.isHeavyStrike() ? 0.92f : 0.56f;

        // Interrupt defender windup on clean heavy counter-hit
        if (move.isHeavyStrike() && defender.activeMove != null && defender.moveTimer < defender.activeMove.getDuration() * 0.35f) {
            defender.activeMove = null;
            defender.queuedMove = null;
        }

        if (move.isHeavyStrike()) {
            SoundFX.playHeavyHit();
        } else {
            SoundFX.playPunch();
        }
        calloutLine = (isPlayerAttacker ? "CLEAN " : oppName + " landed ") + move.getDisplayName().toUpperCase() + "!";
        calloutTimer = 1.6f;
    }

    private void startFighterMove(FighterState f, BoxingMove move, boolean isPlayer) {
        f.activeMove = move;
        f.moveTimer = 0f;
        f.impactFired = false;
        SoundFX.playGloveWhoosh();
        if (move.isAttack()) {
            f.stamina = Math.max(4f, f.stamina - (move.isHeavyStrike() ? 2.4f : 1.2f));
        }
    }

    private String finishRoundAndAward(CharacterStats stats) {
        phase = SparringPhase.ROUND_END;
        phaseTimer = 0f;
        SoundFX.playRingBell(3);

        boolean playerWon = (npcF.stamina <= 0f)
                || (playerF.stamina > 0f && (playerF.cleanHits > npcF.cleanHits
                || (playerF.cleanHits == npcF.cleanHits && playerF.stamina >= npcF.stamina)));
        String oppName = activeOpponent != null ? activeOpponent.getDefinition().getDisplayName() : "Opponent";

        if (stats != null) {
            stats.addMuscleGain(MuscleGroup.ARMS, 0.45);
            stats.addMuscleGain(MuscleGroup.SHOULDERS, 0.35);
            stats.addMuscleGain(MuscleGroup.CORE, 0.30);
            stats.addXp(playerWon ? 45 : 25);
            stats.addCash(playerWon ? 25 : 10);
        }

        calloutLine = playerWon
                ? ("BELL! You outboxed " + oppName + " (" + playerF.cleanHits + " - " + npcF.cleanHits + ")! +$25 & +45 XP")
                : ("BELL! Tough round vs " + oppName + " (" + playerF.cleanHits + " - " + npcF.cleanHits + ")! +$10 & +25 XP");
        return calloutLine;
    }

    private void applyFighterRootTransforms(PlayerController player, PlayerModel playerModel) {
        if (player != null) {
            player.getPosition().set(playerF.pos);
            player.setFacingYaw(playerF.yaw);
        }
        if (playerModel != null) {
            playerModel.setRootTransform(playerF.pos, playerF.yaw, 0f);
        }
        if (activeOpponent != null) {
            activeOpponent.getPosition().set(npcF.pos);
            activeOpponent.setFacingYaw(npcF.yaw);
        }
    }

    private void applyFighterBoxingPose(CharacterAnimationController anim,
                                        FighterState self, FighterState opponent,
                                        PlayerModel playerModel, NpcAgent npcAgent) {
        anim.setManualPoseMode(true);
        anim.setManualBlendRate(22.0f);
        anim.clearManualTargets();

        float moveNormT = (self.activeMove != null)
                ? FastMath.clamp(self.moveTimer / self.activeMove.getDuration(), 0f, 1f)
                : 0f;

        Vector3f strikeTargetChar = null;
        if (self.activeMove != null && self.activeMove.isAttack()) {
            // Compute exact physical target on opponent's head/chin/guard in world space!
            float dx = self.pos.x - opponent.pos.x;
            float dz = self.pos.z - opponent.pos.z;
            float len = Math.max(1e-4f, FastMath.sqrt(dx * dx + dz * dz));
            float toAttX = dx / len;
            float toAttZ = dz / len;
            float sideX = -toAttZ;
            float sideZ = toAttX;

            float aimY = (self.activeMove == BoxingMove.UPPERCUT) ? 1.44f : 1.54f;
            float frontPad = opponent.blockHeld ? 0.27f : 0.20f;
            float latOff = switch (self.activeMove) {
                case LEFT_HOOK -> -0.10f;
                case RIGHT_HOOK -> 0.10f;
                default -> 0f;
            };
            targetWorld.set(
                    opponent.pos.x + toAttX * frontPad + sideX * latOff,
                    RING_FLOOR_Y + aimY,
                    opponent.pos.z + toAttZ * frontPad + sideZ * latOff
            );

            if (playerModel != null) {
                strikeTargetChar = playerModel.worldToCharSpace(targetWorld, targetChar);
            } else if (npcAgent != null) {
                float scale = npcAgent.getDefinition().getAppearance().getHeightScale();
                tmpInvRot.fromAngleAxis(-self.yaw, Vector3f.UNIT_Y);
                targetChar.set(targetWorld).subtractLocal(self.pos);
                tmpInvRot.multLocal(targetChar);
                if (scale > 0.01f) {
                    targetChar.divideLocal(scale);
                }
                strikeTargetChar = targetChar;
            }
        }

        float react01 = 0f;
        if (self.reaction != HitReactionKind.NONE && self.reactionTimer > 0f && self.reactionDuration > 0.01f) {
            float u = 1.0f - FastMath.clamp(self.reactionTimer / self.reactionDuration, 0f, 1f);
            // Fast snap back, smooth recovery to guard!
            react01 = (u < 0.25f) ? (u / 0.25f) : (1.0f - smoothStep((u - 0.25f) / 0.75f));
        }

        BoxingPoseEngine.applyBoxingPose(
                anim, 1f, rhythmTime + (npcAgent != null ? 1.3f : 0f),
                self.moveFwdInput, self.moveStrafeInput,
                self.activeMove, moveNormT, strikeTargetChar,
                self.blockHeld && self.activeMove == null, self.slipDir,
                self.reaction, react01
        );
    }

    /**
     * Clean elevated ringside broadcast camera keeping both boxers head-to-feet clearly visible
     * inside the championship ring without clipping into perimeter walls or corner posts.
     */
    private void updateBroadcastRingCamera(Camera cam, GymCollisionWorld collision, float dt) {
        Vector3f mid = playerF.pos.add(npcF.pos).multLocal(0.5f);
        float dx = npcF.pos.x - playerF.pos.x;
        float dz = npcF.pos.z - playerF.pos.z;
        float len = Math.max(1e-4f, FastMath.sqrt(dx * dx + dz * dz));
        // Perpendicular ringside direction preferring the open North-West view looking South-East into ring!
        float sx = -dz / len;
        float sz = dx / len;
        if (sz > 0.25f) {
            sx = -sx;
            sz = -sz;
        }
        Vector3f desiredPos = new Vector3f(
                FastMath.clamp(mid.x + sx * 3.75f - 0.45f, 5.2f, 16.4f),
                RING_FLOOR_Y + 1.52f,
                FastMath.clamp(mid.z + sz * 3.75f, 1.3f, 9.8f)
        );
        Vector3f desiredLook = new Vector3f(mid.x, RING_FLOOR_Y + 1.08f, mid.z);

        if (!camInitialized) {
            smoothedCamPos.set(desiredPos);
            smoothedCamLook.set(desiredLook);
            camInitialized = true;
        } else {
            float k = Math.min(1f, dt * 6.5f);
            smoothedCamPos.interpolateLocal(desiredPos, k);
            smoothedCamLook.interpolateLocal(desiredLook, k);
        }
        cam.setLocation(smoothedCamPos);
        cam.lookAt(smoothedCamLook, Vector3f.UNIT_Y);
    }

    /** Verification snapshot helper for --verify-boxing (cleanly freezes a live contact or reaction exchange). */
    public void setVerifySparringExchange(BoxingMove playerMove, BoxingMove npcMove,
                                          boolean playerBlock, boolean npcBlock,
                                          HitReactionKind playerReact, HitReactionKind npcReact,
                                          String banner, PlayerController player, PlayerModel playerModel) {
        this.verifyFreezeMode = true;
        this.phase = SparringPhase.SPARRING;
        // Close realistic striking range (~1.00m) so gloves visibly connect with opponent's head/guard!
        playerF.pos.set(RING_CENTER_X - 0.50f, RING_FLOOR_Y, RING_CENTER_Z);
        npcF.pos.set(RING_CENTER_X + 0.50f, RING_FLOOR_Y, RING_CENTER_Z);
        playerF.yaw = FastMath.HALF_PI;
        npcF.yaw = -FastMath.HALF_PI;

        playerF.activeMove = playerMove;
        playerF.moveTimer = (playerMove != null && playerMove.isAttack())
                ? playerMove.getDuration() * playerMove.getImpactNormTime() : 0f;
        playerF.blockHeld = playerBlock;
        playerF.reaction = playerReact != null ? playerReact : HitReactionKind.NONE;
        playerF.reactionDuration = 0.36f;
        playerF.reactionTimer = (playerF.reaction != HitReactionKind.NONE) ? 0.27f : 0f;

        npcF.activeMove = npcMove;
        npcF.moveTimer = (npcMove != null && npcMove.isAttack())
                ? npcMove.getDuration() * npcMove.getImpactNormTime() : 0f;
        npcF.blockHeld = npcBlock;
        npcF.reaction = npcReact != null ? npcReact : HitReactionKind.NONE;
        npcF.reactionDuration = 0.36f;
        npcF.reactionTimer = (npcF.reaction != HitReactionKind.NONE) ? 0.27f : 0f;

        if (playerReact == HitReactionKind.NONE && npcReact != HitReactionKind.NONE && npcReact != HitReactionKind.BLOCKED_IMPACT) {
            playerF.cleanHits++;
            npcF.stamina = Math.max(20f, npcF.stamina - 15f);
        } else if (npcReact == HitReactionKind.NONE && playerReact != HitReactionKind.NONE && playerReact != HitReactionKind.BLOCKED_IMPACT) {
            npcF.cleanHits++;
            playerF.stamina = Math.max(20f, playerF.stamina - 14f);
        }

        this.calloutLine = banner;
        applyFighterRootTransforms(player, playerModel);
    }

    private static void clampInsideRing(Vector3f pos) {
        pos.x = FastMath.clamp(pos.x, RING_MIN_X, RING_MAX_X);
        pos.z = FastMath.clamp(pos.z, RING_MIN_Z, RING_MAX_Z);
        pos.y = RING_FLOOR_Y;
    }

    private static float distXZ(Vector3f a, Vector3f b) {
        float dx = a.x - b.x;
        float dz = a.z - b.z;
        return FastMath.sqrt(dx * dx + dz * dz);
    }

    private static float smoothStep(float x) {
        float t = FastMath.clamp(x, 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
