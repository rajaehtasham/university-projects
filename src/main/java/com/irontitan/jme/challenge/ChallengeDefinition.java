package com.irontitan.jme.challenge;

import com.irontitan.jme.character.CharacterAnimationController.AnimState;
import com.irontitan.jme.exercise.ExerciseType;
import com.jme3.math.Vector3f;

import java.util.List;

/**
 * Immutable specification for a playable Iron Titan Gym Fitness Challenge,
 * linking exact player station, NPC opponent station/lane, real exercise animation,
 * target reps or duration, and CharacterStats rewards & achievement badge.
 */
public final class ChallengeDefinition {

    private final String id;
    private final String title;
    private final String description;
    private final ChallengeCategory category;
    private final ExerciseType exerciseType;
    private final String playerStationNode;
    private final String opponentSpotId; // Existing GymActivitySpot ID when an adjacent machine exists, else null
    private final Vector3f opponentFallbackOffset; // Offset from player station for side-by-side competition
    private final String defaultOpponentId;
    private final AnimState opponentAnim;
    private final float opponentRepDuration; // Real animated rep pace for NPC opponent
    private final float targetValue;         // Valid reps or sustained seconds
    private final float timeLimitSeconds;
    private final int rewardCash;
    private final int rewardXp;
    private final int rewardRespect;
    private final String badgeName;

    public ChallengeDefinition(String id, String title, String description, ChallengeCategory category,
                               ExerciseType exerciseType, String playerStationNode,
                               String opponentSpotId, Vector3f opponentFallbackOffset,
                               String defaultOpponentId, AnimState opponentAnim, float opponentRepDuration,
                               float targetValue, float timeLimitSeconds,
                               int rewardCash, int rewardXp, int rewardRespect, String badgeName) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.category = category;
        this.exerciseType = exerciseType;
        this.playerStationNode = playerStationNode;
        this.opponentSpotId = opponentSpotId;
        this.opponentFallbackOffset = opponentFallbackOffset;
        this.defaultOpponentId = defaultOpponentId;
        this.opponentAnim = opponentAnim;
        this.opponentRepDuration = opponentRepDuration;
        this.targetValue = targetValue;
        this.timeLimitSeconds = timeLimitSeconds;
        this.rewardCash = rewardCash;
        this.rewardXp = rewardXp;
        this.rewardRespect = rewardRespect;
        this.badgeName = badgeName;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public ChallengeCategory getCategory() { return category; }
    public ExerciseType getExerciseType() { return exerciseType; }
    public String getPlayerStationNode() { return playerStationNode; }
    public String getOpponentSpotId() { return opponentSpotId; }
    public Vector3f getOpponentFallbackOffset() { return opponentFallbackOffset; }
    public String getDefaultOpponentId() { return defaultOpponentId; }
    public AnimState getOpponentAnim() { return opponentAnim; }
    public float getOpponentRepDuration() { return opponentRepDuration; }
    public float getTargetValue() { return targetValue; }
    public float getTimeLimitSeconds() { return timeLimitSeconds; }
    public boolean isDurationBased() { return exerciseType.isDurationBased(); }
    public int getRewardCash() { return rewardCash; }
    public int getRewardXp() { return rewardXp; }
    public int getRewardRespect() { return rewardRespect; }
    public String getBadgeName() { return badgeName; }

    public String getObjectiveText() {
        if (isDurationBased()) {
            return "Sustain " + (int) targetValue + "s on " + exerciseType.getDisplayName();
        }
        return "Complete " + (int) targetValue + " valid reps of " + exerciseType.getDisplayName();
    }

    public static List<ChallengeDefinition> createAllChallenges() {
        return List.of(
                // A. STRENGTH CHALLENGES
                new ChallengeDefinition(
                        "bench_showdown", "Bench Press Showdown",
                        "Out-press Big Marcus with 5 clean competition bench reps!",
                        ChallengeCategory.STRENGTH, ExerciseType.BENCH_PRESS,
                        "Bench_1", "Bench_2", new Vector3f(2.4f, 0f, 0f),
                        "big_marcus", AnimState.BENCH_PRESS, 2.75f,
                        5f, 45f, 22, 95, 20, "Iron Chest Champion"
                ),
                new ChallengeDefinition(
                        "deadlift_record", "Deadlift Power Challenge",
                        "Pull 5 full biomechanical deadlifts with controlled lockout vs Viktor!",
                        ChallengeCategory.STRENGTH, ExerciseType.BARBELL_DEADLIFT,
                        "DeadliftPlatform_1", null, new Vector3f(2.2f, 0f, 0.2f),
                        "viktor", AnimState.DEADLIFT, 3.60f,
                        5f, 50f, 28, 120, 30, "Deadlift Titan"
                ),
                new ChallengeDefinition(
                        "squat_strength", "Barbell Squat Challenge",
                        "Complete 6 deep controlled back squats head-to-head vs Mia!",
                        ChallengeCategory.STRENGTH, ExerciseType.BARBELL_SQUAT,
                        "SquatRack_1", "SquatRack_2", new Vector3f(2.2f, 0f, 0f),
                        "mia", AnimState.SQUAT, 2.90f,
                        6f, 50f, 24, 105, 25, "Squat Rack Monarch"
                ),
                new ChallengeDefinition(
                        "shoulder_press_pro", "Overhead Press Challenge",
                        "Lock out 6 strict overhead shoulder presses against Alex!",
                        ChallengeCategory.STRENGTH, ExerciseType.SHOULDER_PRESS,
                        "ShoulderPressMachine_1", null, new Vector3f(1.8f, 0f, -0.4f),
                        "alex", AnimState.SHOULDER_PRESS, 2.65f,
                        6f, 45f, 20, 90, 20, "Boulder Shoulders"
                ),

                // B. ENDURANCE CHALLENGES
                new ChallengeDefinition(
                        "treadmill_endurance", "Treadmill Sprint Endurance",
                        "Sustain 16 seconds of high-pace running next to Elena!",
                        ChallengeCategory.ENDURANCE, ExerciseType.TREADMILL_RUN,
                        "Treadmill_1", "Treadmill_2", new Vector3f(2.1f, 0f, 0f),
                        "elena", AnimState.RUNNING, 1.0f,
                        16f, 35f, 18, 85, 18, "Cardio Engine"
                ),
                new ChallengeDefinition(
                        "cycling_endurance", "Spin Cycle Endurance",
                        "Hold 16 seconds of relentless pedaling against Daniel!",
                        ChallengeCategory.ENDURANCE, ExerciseType.SPIN_CYCLING,
                        "SpinBike_1", "SpinBike_2", new Vector3f(-2.5f, 0f, 4.0f),
                        "daniel", AnimState.CYCLING, 1.0f,
                        16f, 35f, 18, 85, 18, "Spin Tour Finisher"
                ),
                new ChallengeDefinition(
                        "plank_hold", "Outdoor Plank Hold",
                        "Hold a rock-solid outdoor forearm plank for 14 seconds vs Coach Maya!",
                        ChallengeCategory.ENDURANCE, ExerciseType.PLANKS,
                        "StreetPlankMat_1", null, new Vector3f(1.5f, 0f, 0f),
                        "coach_maya", AnimState.PLANK, 1.0f,
                        14f, 35f, 20, 95, 22, "Steel Core"
                ),

                // C. REPETITION CHALLENGES (STREET WORKOUT)
                new ChallengeDefinition(
                        "max_pushups", "Max Street Push-Ups",
                        "Knock out 7 strict outdoor push-ups faster than Coach Kai!",
                        ChallengeCategory.REPETITION, ExerciseType.PUSH_UPS,
                        "StreetPushUpMat_1", null, new Vector3f(1.5f, 0f, 0f),
                        "coach_kai", AnimState.PUSH_UP, 2.25f,
                        7f, 45f, 20, 90, 20, "Calisthenics Warrior"
                ),
                new ChallengeDefinition(
                        "max_pullups", "Outdoor Pull-Up Duel",
                        "Complete 5 full-range street pull-ups side-by-side vs Mia!",
                        ChallengeCategory.REPETITION, ExerciseType.PULL_UPS,
                        "StreetPullUp_1", "StreetPullUp_2", new Vector3f(2.2f, 0f, 0f),
                        "mia", AnimState.PULL_UP, 2.75f,
                        5f, 45f, 25, 110, 28, "Bar King"
                ),
                new ChallengeDefinition(
                        "max_bw_squats", "Bodyweight Squat Blitz",
                        "Complete 8 deep turf bodyweight squats faster than Chad!",
                        ChallengeCategory.REPETITION, ExerciseType.BODYWEIGHT_SQUATS,
                        "StreetSquatPad_1", null, new Vector3f(1.5f, 0f, 0f),
                        "chad", AnimState.BODYWEIGHT_SQUAT, 2.20f,
                        8f, 45f, 18, 85, 18, "Turf Sprinter"
                )
        );
    }
}
