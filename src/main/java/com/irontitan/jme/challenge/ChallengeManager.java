package com.irontitan.jme.challenge;

import com.irontitan.audio.SoundFX;
import com.irontitan.jme.PlayerController;
import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.character.NpcManager;
import com.irontitan.jme.character.NpcManager.NpcAgent;
import com.irontitan.jme.exercise.ExerciseInteractionManager;
import com.irontitan.jme.exercise.ExerciseInteractionManager.ExerciseEventListener;
import com.irontitan.jme.exercise.ExerciseInteractionManager.StationBinding;
import com.irontitan.jme.exercise.ExerciseType;
import com.irontitan.jme.npc.GymActivitySpot;
import com.irontitan.model.CharacterStats;
import com.jme3.asset.AssetManager;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Orchestrates playable Fitness Challenges & real animation-driven NPC Competitions:
 * - Strength (Bench Press, Deadlift, Squat, Shoulder Press)
 * - Endurance (Treadmill Run, Spin Cycling, Outdoor Plank Hold)
 * - Repetition (Max Push-Ups, Max Pull-Ups, Max Bodyweight Squats)
 *
 * Counts ONLY genuinely completed repetitions / sustained exercise duration from
 * ExerciseInteractionManager, while driving the NPC opponent using the real character
 * animation system (synchronized rep cycles, zero fake random scores!).
 */
public final class ChallengeManager implements ExerciseEventListener {

    public static final Vector3f KIOSK_POS = new Vector3f(-3.80f, 0f, -5.60f);
    public static final float KIOSK_INTERACT_RADIUS = 2.40f;

    private final List<ChallengeDefinition> challenges = ChallengeDefinition.createAllChallenges();
    private final Set<String> completedChallengeIds = new HashSet<>();
    private final Set<String> unlockedBadges = new HashSet<>();
    private final ChallengeUI ui;
    private final ExerciseInteractionManager exerciseManager;
    private final NpcManager npcManager;
    private final CharacterStats playerStats;

    private ChallengeDefinition activeChallenge = null;
    private NpcAgent activeOpponent = null;
    private String preferredOpponentId = null;
    private float playerProgress = 0f;
    private float npcProgress = 0f;
    private float npcRepAccum = 0f;
    private float timeRemaining = 0f;
    private boolean playerStartedExercise = false;
    private int challengesWon = 0;

    private final Vector3f savedOppPos = new Vector3f();
    private float savedOppYaw = 0f;
    private boolean oppUsingRunner = false;
    private final float[] oppYawPitchScratch = new float[2];

    public ChallengeManager(AssetManager assetManager, Node guiNode,
                            ExerciseInteractionManager exerciseManager,
                            NpcManager npcManager,
                            CharacterStats playerStats,
                            int screenW, int screenH) {
        this.ui = new ChallengeUI(assetManager, guiNode, screenW, screenH);
        this.exerciseManager = exerciseManager;
        this.npcManager = npcManager;
        this.playerStats = playerStats;
        this.exerciseManager.addEventListener(this);
    }

    public List<ChallengeDefinition> getChallenges() {
        return challenges;
    }

    public Set<String> getUnlockedBadges() {
        return Collections.unmodifiableSet(unlockedBadges);
    }

    public int getChallengesWon() {
        return challengesWon;
    }

    public boolean isMenuOpen() {
        return ui.isMenuOpen();
    }

    public boolean isChallengeActive() {
        return activeChallenge != null;
    }

    public ChallengeDefinition getActiveChallenge() {
        return activeChallenge;
    }

    public boolean isNearKiosk(Vector3f playerPos) {
        float dx = playerPos.x - KIOSK_POS.x;
        float dz = playerPos.z - KIOSK_POS.z;
        return dx * dx + dz * dz <= KIOSK_INTERACT_RADIUS * KIOSK_INTERACT_RADIUS;
    }

    public String getPromptHint(Vector3f playerPos) {
        if (isChallengeActive()) {
            return "Challenge Active: " + activeChallenge.getTitle();
        }
        if (isNearKiosk(playerPos)) {
            return "Press [E] to Start Fitness Challenge (Challenge Board)";
        }
        return "";
    }

    public void openMenu(String optionalOpponentNpcId) {
        if (isChallengeActive() || isMenuOpen()) {
            return;
        }
        this.preferredOpponentId = optionalOpponentNpcId;
        String oppName = resolveOpponentName(optionalOpponentNpcId);
        ui.openMenu(challenges, completedChallengeIds, oppName);
    }

    public void closeMenu() {
        preferredOpponentId = null;
        ui.closeMenu();
    }

    public void cycleCategory() {
        if (!ui.isMenuOpen()) {
            return;
        }
        ChallengeCategory[] vals = ChallengeCategory.values();
        ChallengeCategory next = vals[(ui.getSelectedCategory().ordinal() + 1) % vals.length];
        ui.setSelectedCategory(next, challenges, completedChallengeIds, resolveOpponentName(preferredOpponentId));
    }

    /**
     * Handles [1-4] selection in the active category tab of ChallengeUI.
     */
    public String handleMenuSelection(int oneBasedIndex, PlayerController player, PlayerModel model) {
        if (!ui.isMenuOpen()) {
            return null;
        }
        List<ChallengeDefinition> filtered = challenges.stream()
                .filter(c -> c.getCategory() == ui.getSelectedCategory())
                .toList();
        int idx = oneBasedIndex - 1;
        if (idx < 0 || idx >= filtered.size()) {
            return null;
        }
        ChallengeDefinition chosen = filtered.get(idx);
        ui.closeMenu();
        return startChallenge(chosen, player, model);
    }

    /**
     * Starts a Fitness Challenge immediately: places player at the challenge station,
     * assigns & animates a real NPC rival on the adjacent station/lane, and begins tracking!
     */
    public String startChallenge(ChallengeDefinition def, PlayerController player, PlayerModel model) {
        if (def == null || isChallengeActive()) {
            return null;
        }
        StationBinding binding = exerciseManager.findStationByNodeName(def.getPlayerStationNode());
        if (binding == null) {
            return "Challenge station unavailable.";
        }

        // Ensure player has full competition energy to compete fairly
        if (playerStats.getEnergy() < 40.0) {
            playerStats.restoreEnergy(40.0);
        }

        // Clear any NPC occupying player's chosen challenge station first
        String occId = npcManager.getReservations().getNpcOccupantForSceneNode(def.getPlayerStationNode());
        if (occId != null) {
            NpcAgent occ = npcManager.findAgentById(occId);
            if (occ != null) {
                occ.setPausedForCinematic(true);
                occ.setPausedForCinematic(false);
                npcManager.getReservations().releaseAllFor(occId);
            }
        }

        // Position player smoothly near station approach and launch real ExerciseController!
        player.getPosition().set(binding.getPosition().x, 0f, binding.getPosition().z + 1.15f);
        String startMsg = exerciseManager.startStationDirectly(def.getPlayerStationNode(), player, model);
        if (startMsg == null) {
            return "Could not start " + def.getTitle() + ".";
        }

        // Assign real animated NPC opponent right beside the player or on adjacent paired station!
        NpcAgent opp = pickOpponent(def);
        setupNpcOpponent(opp, def, binding.getPosition());

        this.activeChallenge = def;
        this.activeOpponent = opp;
        this.playerProgress = 0f;
        this.npcProgress = 0f;
        this.npcRepAccum = 0f;
        this.timeRemaining = def.getTimeLimitSeconds();
        this.playerStartedExercise = true;
        this.preferredOpponentId = null;

        SoundFX.playChallengeStart();
        String oppLabel = opp != null ? opp.getDefinition().getDisplayName() : "Gym Target";
        ui.updateActiveHud(def, 0f, 0f, oppLabel, timeRemaining, false);
        return "CHALLENGE STARTED: " + def.getTitle() + " vs " + oppLabel + "!";
    }

    private NpcAgent pickOpponent(ChallengeDefinition def) {
        if (preferredOpponentId != null) {
            NpcAgent pref = npcManager.findAgentById(preferredOpponentId);
            if (pref != null && pref.isActiveInGym()) {
                return pref;
            }
        }
        NpcAgent defOpp = npcManager.findAgentById(def.getDefaultOpponentId());
        if (defOpp != null && defOpp.isActiveInGym()) {
            return defOpp;
        }
        for (NpcAgent a : npcManager.getAgents()) {
            if (a.isActiveInGym()) {
                return a;
            }
        }
        return null;
    }

    private void setupNpcOpponent(NpcAgent opp, ChallengeDefinition def, Vector3f playerStationPos) {
        if (opp == null) {
            return;
        }
        savedOppPos.set(opp.getPosition());
        savedOppYaw = opp.getFacingYaw();
        oppUsingRunner = false;
        npcManager.getReservations().releaseAllFor(opp.getDefinition().getId());
        opp.setPausedForCinematic(true); // Pause autonomous wander so ChallengeManager controls their real exercise anim!

        GymActivitySpot adjSpot = def.getOpponentSpotId() != null
                ? npcManager.getReservations().getSpot(def.getOpponentSpotId())
                : null;
        if (adjSpot != null) {
            // Clear any third-party occupant on the rival's adjacent machine first
            String existingOpp = npcManager.getReservations().getOccupant(adjSpot.getId());
            if (existingOpp != null && !existingOpp.equals(opp.getDefinition().getId())) {
                NpcAgent other = npcManager.findAgentById(existingOpp);
                if (other != null) {
                    other.setPausedForCinematic(true);
                    other.setPausedForCinematic(false);
                }
                npcManager.getReservations().releaseAllFor(existingOpp);
            }
            npcManager.getReservations().tryReserve(adjSpot.getId(), opp.getDefinition().getId());
            opp.getPosition().set(adjSpot.getActivePos());
            opp.setFacingYaw(adjSpot.getActiveYaw());
            opp.setBodyPitch(adjSpot.getActivePitch());
            opp.getExerciseRunner().startActivity(
                    adjSpot, adjSpot.getActivePos(), adjSpot.getActiveYaw(),
                    def.getOpponentAnim(), 5, def.getTimeLimitSeconds() + 15f, 1.0f);
            oppUsingRunner = true;
        } else {
            Vector3f off = def.getOpponentFallbackOffset();
            float y = (def.getOpponentAnim() == AnimState.PUSH_UP || def.getOpponentAnim() == AnimState.PLANK) ? 0.14f : 0f;
            float pitch = (def.getOpponentAnim() == AnimState.PUSH_UP || def.getOpponentAnim() == AnimState.PLANK)
                    ? (FastMath.HALF_PI - 0.18f) : 0f;
            opp.getPosition().set(playerStationPos.x + off.x, y, playerStationPos.z + off.z);
            opp.setFacingYaw(0f);
            opp.setBodyPitch(pitch);
            opp.getInstance().getAnimController().setManualPoseMode(false);
            opp.getInstance().getAnimController().setLocomotionState(def.getOpponentAnim());
            if (def.getOpponentAnim() == AnimState.SHOULDER_PRESS) {
                opp.getExerciseRunner().attachDumbbellsProp(opp.getInstance());
            } else if (def.getOpponentAnim() == AnimState.DEADLIFT) {
                opp.getExerciseRunner().syncExternalDeadliftBarbell(opp.getInstance(), 0f);
            }
        }
    }

    public String update(float dt) {
        ui.update(dt);
        if (activeChallenge == null) {
            return null;
        }

        timeRemaining -= dt;
        String oppName = activeOpponent != null ? activeOpponent.getDefinition().getDisplayName() : "Target";

        // Drive NPC opponent's real animated exercise progression (using real NpcExerciseRunner + props)!
        if (activeOpponent != null && exerciseManager.isActive()) {
            AnimState anim = activeChallenge.getOpponentAnim();
            if (oppUsingRunner && activeOpponent.getExerciseRunner() != null) {
                oppYawPitchScratch[0] = activeOpponent.getFacingYaw();
                oppYawPitchScratch[1] = 0f;
                activeOpponent.getExerciseRunner().update(dt, activeOpponent.getInstance(),
                        activeOpponent.getPosition(), oppYawPitchScratch);
                activeOpponent.setFacingYaw(oppYawPitchScratch[0]);
                activeOpponent.setBodyPitch(oppYawPitchScratch[1]);
            } else {
                activeOpponent.getInstance().getAnimController().setLocomotionState(anim);
                if (anim == AnimState.DEADLIFT && activeOpponent.getExerciseRunner() != null) {
                    activeOpponent.getExerciseRunner().syncExternalDeadliftBarbell(
                            activeOpponent.getInstance(), activeOpponent.getFacingYaw());
                }
            }
            if (activeChallenge.isDurationBased()) {
                // Endurance rival maintains steady pace slightly trailing player so player can win with focus!
                npcProgress += dt * 0.92f;
            } else {
                npcRepAccum += dt;
                if (npcRepAccum >= activeChallenge.getOpponentRepDuration()) {
                    npcRepAccum -= activeChallenge.getOpponentRepDuration();
                    npcProgress += 1f;
                }
            }
        }

        ui.updateActiveHud(activeChallenge, playerProgress, npcProgress, oppName, timeRemaining, !exerciseManager.isActive());

        // Check completion conditions
        if (playerProgress >= activeChallenge.getTargetValue()) {
            return finishChallenge(true, oppName, "Reached target first!");
        }
        if (npcProgress >= activeChallenge.getTargetValue()) {
            return finishChallenge(false, oppName, oppName + " hit the target first!");
        }
        if (timeRemaining <= 0f) {
            boolean won = playerProgress >= npcProgress && playerProgress > 0f;
            return finishChallenge(won, oppName, "Time expired!");
        }
        // If player manually quit exercise early before reaching target -> evaluate immediately!
        if (playerStartedExercise && !exerciseManager.isActive()) {
            boolean won = playerProgress >= activeChallenge.getTargetValue();
            return finishChallenge(won, oppName, "Exercise ended early (incomplete reps do not count).");
        }
        return null;
    }

    public String forfeitChallenge() {
        if (activeChallenge == null) {
            return null;
        }
        String oppName = activeOpponent != null ? activeOpponent.getDefinition().getDisplayName() : "Target";
        return finishChallenge(false, oppName, "Challenge forfeited.");
    }

    private String finishChallenge(boolean victory, String oppName, String reason) {
        ChallengeDefinition finished = activeChallenge;
        float pScore = playerProgress;
        float nScore = npcProgress;

        // Release NPC opponent cleanly back into living gym AI
        if (activeOpponent != null) {
            if (activeOpponent.getExerciseRunner() != null) {
                activeOpponent.getExerciseRunner().abortAndResetToFloor(
                        activeOpponent.getInstance(), activeOpponent.getPosition());
            }
            npcManager.getReservations().releaseAllFor(activeOpponent.getDefinition().getId());
            activeOpponent.getPosition().set(savedOppPos.x, 0f, savedOppPos.z);
            activeOpponent.setFacingYaw(savedOppYaw);
            activeOpponent.setBodyPitch(0f);
            activeOpponent.getInstance().getAnimController().setManualPoseMode(false);
            activeOpponent.getInstance().getAnimController().setLocomotionState(AnimState.IDLE);
            activeOpponent.setPausedForCinematic(false);
            activeOpponent = null;
        }
        oppUsingRunner = false;

        // Safely wrap up player's active exercise
        if (exerciseManager.isActive()) {
            exerciseManager.requestFinish();
        }

        activeChallenge = null;
        playerStartedExercise = false;
        ui.hideActiveHud();

        String unit = finished.isDurationBased() ? "s" : " reps";
        String scoreText = finished.isDurationBased()
                ? String.format("You %.1f%s vs %s %.1f%s", pScore, unit, oppName, nScore, unit)
                : String.format("You %d%s vs %s %d%s", (int) pScore, unit, oppName, (int) nScore, unit);

        if (victory) {
            challengesWon++;
            completedChallengeIds.add(finished.getId());
            unlockedBadges.add(finished.getBadgeName());
            playerStats.addCash(finished.getRewardCash());
            playerStats.addXp(finished.getRewardXp());
            playerStats.addRespect(finished.getRewardRespect());
            SoundFX.playChallengeWin();
            String rewardLine = scoreText + " | +$" + finished.getRewardCash()
                    + "  +" + finished.getRewardXp() + " XP  [" + finished.getBadgeName() + "]";
            ui.showResult("VICTORY: " + finished.getTitle() + "!", rewardLine, true);
            return "CHALLENGE WON! " + rewardLine;
        } else {
            // Participation XP even on loss
            playerStats.addXp(15);
            String summary = scoreText + " — " + reason + " (+15 XP)";
            ui.showResult("CHALLENGE COMPLETE: " + oppName + " WINS", summary, false);
            return "Challenge Result: " + summary;
        }
    }

    @Override
    public void onValidRepCompleted(ExerciseType type, String stationNodeName, int sessionReps) {
        if (activeChallenge == null || activeChallenge.isDurationBased()) {
            return;
        }
        if (type == activeChallenge.getExerciseType()) {
            playerProgress += 1f;
        }
    }

    @Override
    public void onDurationTick(ExerciseType type, String stationNodeName, float totalActiveSeconds, float dt) {
        if (activeChallenge == null || !activeChallenge.isDurationBased()) {
            return;
        }
        if (type == activeChallenge.getExerciseType()) {
            playerProgress += dt;
        }
    }

    private String resolveOpponentName(String npcId) {
        if (npcId == null) return null;
        NpcAgent a = npcManager.findAgentById(npcId);
        return a != null ? a.getDefinition().getDisplayName() : null;
    }
}
